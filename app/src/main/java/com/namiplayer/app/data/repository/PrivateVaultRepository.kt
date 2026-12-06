package com.namiplayer.app.data.repository

import android.content.ContentValues
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.namiplayer.app.data.local.VaultDao
import com.namiplayer.app.data.local.VaultItemEntity
import com.namiplayer.app.data.model.VideoItem
import com.namiplayer.app.security.VaultCrypto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class PrivateVaultRepository(
    private val context: Context,
    private val vaultDao: VaultDao
) {
    private val vaultDir: File
        get() {
            val dir = File(context.filesDir, ".nami_vault")
            if (!dir.exists()) {
                dir.mkdirs()
                File(dir, ".nomedia").createNewFile()
            }
            return dir
        }

    fun observeVaultItems(decoyMode: Boolean = false): Flow<List<VaultItemEntity>> =
        vaultDao.observeVaultItemsByMode(decoyMode)

    fun observeVaultCount(): Flow<Int> = vaultDao.observeCount()

    fun getFileForVaultItem(item: VaultItemEntity): File = File(vaultDir, item.vaultFileName)

    /**
     * Returns `namivault://file/<name>` for AES-256-CTR encrypted items so EncryptedVaultDataSource
     * streams & seeks them in memory with ZERO plaintext written to disk!
     */
    fun getPlayableUri(item: VaultItemEntity): Uri {
        val file = getFileForVaultItem(item)
        return if (item.isEncrypted || VaultCrypto.isEncryptedFile(file)) {
            Uri.parse("namivault://file/${item.vaultFileName}")
        } else {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }
    }

    suspend fun importVideoToVault(
        video: VideoItem,
        deleteOriginal: Boolean,
        isDecoy: Boolean = false
    ): Result<VaultItemEntity> =
        withContext(Dispatchers.IO) {
            runCatching {
                val vaultFileName = "vault_${UUID.randomUUID()}.nenc"
                val destFile = File(vaultDir, vaultFileName)

                val plainSize = context.contentResolver.openInputStream(video.uri)?.use { input ->
                    FileOutputStream(destFile).use { output ->
                        VaultCrypto.encryptStream(input, output)
                    }
                } ?: error("Unable to open source video")

                val entity = VaultItemEntity(
                    originalTitle = video.title,
                    originalDisplayName = video.displayName,
                    originalFolderPath = video.folderPath,
                    vaultFileName = vaultFileName,
                    mimeType = video.mimeType,
                    durationMs = video.durationMs,
                    sizeBytes = plainSize,
                    width = video.width,
                    height = video.height,
                    isEncrypted = true,
                    isDecoy = isDecoy
                )
                val id = vaultDao.insert(entity)

                if (deleteOriginal) {
                    runCatching { context.contentResolver.delete(video.uri, null, null) }
                }

                entity.copy(id = id)
            }
        }

    suspend fun importUriToVault(uri: Uri, isDecoy: Boolean = false): Result<VaultItemEntity> =
        withContext(Dispatchers.IO) {
            runCatching {
                var displayName = "Private_Video_${System.currentTimeMillis()}.mp4"
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (cursor.moveToFirst() && nameIndex >= 0) {
                        displayName = cursor.getString(nameIndex) ?: displayName
                    }
                }
                val mimeType = context.contentResolver.getType(uri) ?: "video/mp4"

                var duration = 0L
                var width = 0
                var height = 0
                runCatching {
                    val mmr = MediaMetadataRetriever()
                    mmr.setDataSource(context, uri)
                    duration = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                    width = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                    height = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                    mmr.release()
                }

                val vaultFileName = "vault_${UUID.randomUUID()}.nenc"
                val destFile = File(vaultDir, vaultFileName)

                val plainSize = context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(destFile).use { output ->
                        VaultCrypto.encryptStream(input, output)
                    }
                } ?: error("Could not read selected file")

                val entity = VaultItemEntity(
                    originalTitle = displayName.substringBeforeLast('.'),
                    originalDisplayName = displayName,
                    originalFolderPath = "Movies/NamiPlayer",
                    vaultFileName = vaultFileName,
                    mimeType = mimeType,
                    durationMs = duration,
                    sizeBytes = plainSize,
                    width = width,
                    height = height,
                    isEncrypted = true,
                    isDecoy = isDecoy
                )
                val id = vaultDao.insert(entity)
                entity.copy(id = id)
            }
        }

    suspend fun restoreFromVault(item: VaultItemEntity): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val sourceFile = getFileForVaultItem(item)
            require(sourceFile.exists()) { "Vault file no longer exists" }

            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, item.originalDisplayName)
                put(MediaStore.Video.Media.MIME_TYPE, item.mimeType)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/NamiPlayer")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
            }

            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            }

            val restoredUri = context.contentResolver.insert(collection, values)
                ?: error("Could not allocate destination in Movies")

            context.contentResolver.openOutputStream(restoredUri)?.use { out ->
                if (item.isEncrypted || VaultCrypto.isEncryptedFile(sourceFile)) {
                    VaultCrypto.decryptStream(sourceFile, out)
                } else {
                    sourceFile.inputStream().use { input ->
                        input.copyTo(out, bufferSize = 64 * 1024)
                    }
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val complete = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
                context.contentResolver.update(restoredUri, complete, null, null)
            }

            sourceFile.delete()
            vaultDao.delete(item)
            restoredUri
        }
    }

    suspend fun deletePermanently(item: VaultItemEntity) = withContext(Dispatchers.IO) {
        val file = getFileForVaultItem(item)
        if (file.exists()) file.delete()
        vaultDao.delete(item)
    }
}
