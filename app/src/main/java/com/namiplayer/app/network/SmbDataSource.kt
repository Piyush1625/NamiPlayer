package com.namiplayer.app.network

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import com.hierynomus.msdtyp.AccessMask
import com.hierynomus.mssmb2.SMB2CreateDisposition
import com.hierynomus.mssmb2.SMB2ShareAccess
import com.hierynomus.smbj.share.File as SmbFile
import java.io.IOException
import java.util.EnumSet

/**
 * Live seekable Media3 DataSource for direct SMBv2/v3 streaming powered by [SmbConnectionPool].
 * Reuses pooled TCP/SMB sessions across Media3 seeks so scrubbing 4K MKVs & 24-bit FLACs is instant!
 */
@OptIn(UnstableApi::class)
class SmbDataSource(
    private val username: String = "",
    private val password: String = ""
) : BaseDataSource(/* isNetwork = */ true) {

    class Factory(
        private val username: String = "",
        private val password: String = ""
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource = SmbDataSource(username, password)
    }

    private var uri: Uri? = null
    private var smbFile: SmbFile? = null
    private var activePooledShare: SmbConnectionPool.PooledShare? = null
    private var activeTarget: SmbTarget? = null
    private var currentOffset: Long = 0L
    private var bytesRemaining: Long = 0L
    private var opened = false

    override fun open(dataSpec: DataSpec): Long {
        uri = dataSpec.uri
        transferInitializing(dataSpec)

        val target = SmbUrlParser.parse(dataSpec.uri.toString())
            ?: throw IOException("Invalid SMB URI: ${dataSpec.uri}")
        activeTarget = target

        try {
            val (pooled, file) = openRemoteFileWithRetry(target)
            activePooledShare = pooled
            pooled.activeReaders.incrementAndGet()
            smbFile = file

            val fileSize = file.fileInformation.standardInformation.endOfFile
            val startPos = dataSpec.position.coerceAtLeast(0L)
            if (startPos > fileSize) throw IOException("SMB seek position past EOF")
            currentOffset = startPos
            bytesRemaining = if (dataSpec.length != C.LENGTH_UNSET.toLong()) {
                minOf(dataSpec.length, fileSize - startPos)
            } else {
                fileSize - startPos
            }

            opened = true
            transferStarted(dataSpec)
            return bytesRemaining
        } catch (e: Exception) {
            close()
            throw IOException("SMB stream error: ${e.message}", e)
        }
    }

    private fun openRemoteFileWithRetry(target: SmbTarget): Pair<SmbConnectionPool.PooledShare, SmbFile> {
        return runCatching {
            val pooled = SmbConnectionPool.acquireShare(target, username, password)
            val file = pooled.diskShare.openFile(
                target.path,
                EnumSet.of(AccessMask.GENERIC_READ),
                null,
                SMB2ShareAccess.ALL,
                SMB2CreateDisposition.FILE_OPEN,
                null
            )
            pooled to file
        }.getOrElse {
            SmbConnectionPool.invalidate(target, username)
            val fresh = SmbConnectionPool.acquireShare(target, username, password)
            val file = fresh.diskShare.openFile(
                target.path,
                EnumSet.of(AccessMask.GENERIC_READ),
                null,
                SMB2ShareAccess.ALL,
                SMB2CreateDisposition.FILE_OPEN,
                null
            )
            fresh to file
        }
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (bytesRemaining == 0L) return C.RESULT_END_OF_INPUT

        val file = smbFile ?: return C.RESULT_END_OF_INPUT
        val toRead = minOf(length.toLong(), bytesRemaining, 256L * 1024L).toInt()
        activePooledShare?.touch()

        val readCount = try {
            file.read(buffer, currentOffset, offset, toRead)
        } catch (firstErr: Exception) {
            // Transparent SMBv2/v3 mid-stream reconnect if NAS/router dropped an idle TCP session
            val target = activeTarget ?: throw IOException("SMB read error: ${firstErr.message}", firstErr)
            runCatching { smbFile?.close() }
            smbFile = null
            activePooledShare?.activeReaders?.decrementAndGet()
            activePooledShare = null
            SmbConnectionPool.invalidate(target, username)
            try {
                val (freshPool, freshFile) = openRemoteFileWithRetry(target)
                activePooledShare = freshPool
                freshPool.activeReaders.incrementAndGet()
                smbFile = freshFile
                freshPool.touch()
                freshFile.read(buffer, currentOffset, offset, toRead)
            } catch (retryErr: Exception) {
                throw IOException("SMB stream interrupted: ${retryErr.message}", retryErr)
            }
        }
        if (readCount <= 0) return C.RESULT_END_OF_INPUT

        currentOffset += readCount
        bytesRemaining -= readCount
        bytesTransferred(readCount)
        return readCount
    }

    override fun getUri(): Uri? = uri

    override fun close() {
        uri = null
        activeTarget = null
        // Only close the lightweight SMB2 File handle; keep the underlying TCP/Session warm in SmbConnectionPool!
        runCatching { smbFile?.close() }
        smbFile = null
        activePooledShare?.let { pooled ->
            pooled.touch()
            pooled.activeReaders.decrementAndGet()
        }
        activePooledShare = null
        if (opened) {
            opened = false
            transferEnded()
        }
    }
}
