package com.namiplayer.app.security

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import javax.crypto.Cipher

/**
 * Custom Media3 DataSource that decrypts AES-256-CTR Private Vault videos ON-THE-FLY in memory
 * with full O(1) byte-range seeking — ZERO unencrypted temp files are ever written to storage!
 *
 * URI format: `namivault://file/<vaultFileName>`
 */
@OptIn(UnstableApi::class)
class EncryptedVaultDataSource(private val context: Context) : BaseDataSource(/* isNetwork = */ false) {

    class Factory(private val context: Context) : DataSource.Factory {
        override fun createDataSource(): DataSource = EncryptedVaultDataSource(context)
    }

    private var uri: Uri? = null
    private var raf: RandomAccessFile? = null
    private var cipher: Cipher? = null
    private var isEncrypted = false
    private var bytesRemaining: Long = 0L
    private var opened = false
    private val readScratch = ByteArray(64 * 1024)

    override fun open(dataSpec: DataSpec): Long {
        uri = dataSpec.uri
        transferInitializing(dataSpec)

        val fileName = dataSpec.uri.lastPathSegment
            ?: throw IOException("Missing vault filename in ${dataSpec.uri}")
        val vaultFile = File(File(context.filesDir, ".nami_vault"), fileName)
        if (!vaultFile.exists()) throw IOException("Vault file not found: $fileName")

        val fileHandle = RandomAccessFile(vaultFile, "r")
        raf = fileHandle
        try {
            val magic = ByteArray(VaultCrypto.HEADER_MAGIC.size)
            val hasHeader = fileHandle.length() >= VaultCrypto.HEADER_SIZE &&
                fileHandle.read(magic) == magic.size &&
                magic.contentEquals(VaultCrypto.HEADER_MAGIC)

            isEncrypted = hasHeader
            val totalPlainLength: Long

            if (hasHeader) {
                val baseIv = ByteArray(VaultCrypto.IV_SIZE)
                fileHandle.readFully(baseIv)
                totalPlainLength = fileHandle.length() - VaultCrypto.HEADER_SIZE
                val pos = dataSpec.position.coerceAtLeast(0L)
                if (pos > totalPlainLength) throw IOException("Seek out of bounds")
                fileHandle.seek(VaultCrypto.HEADER_SIZE + pos)
                cipher = VaultCrypto.createSeekedDecryptCipher(baseIv, pos)
                bytesRemaining = if (dataSpec.length != C.LENGTH_UNSET.toLong()) {
                    minOf(dataSpec.length, totalPlainLength - pos)
                } else {
                    totalPlainLength - pos
                }
            } else {
                // Backward compatibility with legacy v3 unencrypted vault files
                totalPlainLength = fileHandle.length()
                val pos = dataSpec.position.coerceAtLeast(0L)
                if (pos > totalPlainLength) throw IOException("Seek out of bounds")
                fileHandle.seek(pos)
                cipher = null
                bytesRemaining = if (dataSpec.length != C.LENGTH_UNSET.toLong()) {
                    minOf(dataSpec.length, totalPlainLength - pos)
                } else {
                    totalPlainLength - pos
                }
            }

            opened = true
            transferStarted(dataSpec)
            return bytesRemaining
        } catch (e: Exception) {
            close()
            throw if (e is IOException) e else IOException("Vault stream error: ${e.message}", e)
        }
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (bytesRemaining == 0L) return C.RESULT_END_OF_INPUT

        val fileHandle = raf ?: return C.RESULT_END_OF_INPUT
        val toRead = minOf(length.toLong(), bytesRemaining, readScratch.size.toLong()).toInt()

        return if (isEncrypted) {
            val readCount = fileHandle.read(readScratch, 0, toRead)
            if (readCount <= 0) return C.RESULT_END_OF_INPUT
            val c = cipher
            if (c != null) {
                if (offset >= 0 && buffer.size - offset >= readCount) {
                    c.update(readScratch, 0, readCount, buffer, offset)
                } else {
                    val dec = c.update(readScratch, 0, readCount) ?: readScratch
                    System.arraycopy(dec, 0, buffer, offset, minOf(dec.size, readCount))
                }
            } else {
                System.arraycopy(readScratch, 0, buffer, offset, readCount)
            }
            bytesRemaining -= readCount
            bytesTransferred(readCount)
            readCount
        } else {
            val readCount = fileHandle.read(buffer, offset, toRead)
            if (readCount <= 0) return C.RESULT_END_OF_INPUT
            bytesRemaining -= readCount
            bytesTransferred(readCount)
            readCount
        }
    }

    override fun getUri(): Uri? = uri

    override fun close() {
        uri = null
        cipher = null
        runCatching { raf?.close() }
        raf = null
        if (opened) {
            opened = false
            transferEnded()
        }
    }
}
