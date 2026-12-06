package com.namiplayer.app.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.TransferListener
import com.namiplayer.app.network.SmbDataSource
import com.namiplayer.app.security.EncryptedVaultDataSource

/**
 * Scheme-routing Media3 DataSource supporting:
 * - `smb://` -> Live seekable SMBv2/v3 LAN streaming (`SmbDataSource`)
 * - `namivault://` -> On-the-fly AES-256-CTR memory decryption (`EncryptedVaultDataSource`)
 * - `http/https/content/file/asset` -> Standard `DefaultDataSource` + OkHttp
 */
@OptIn(UnstableApi::class)
class NamiCompositeDataSourceFactory(
    private val context: Context,
    private val baseHttpFactory: DataSource.Factory,
    private val smbUser: String = "",
    private val smbPass: String = ""
) : DataSource.Factory {

    override fun createDataSource(): DataSource = NamiCompositeDataSource(
        defaultSource = DefaultDataSource.Factory(context, baseHttpFactory).createDataSource(),
        smbSource = SmbDataSource(smbUser, smbPass),
        vaultSource = EncryptedVaultDataSource(context)
    )
}

@OptIn(UnstableApi::class)
private class NamiCompositeDataSource(
    private val defaultSource: DataSource,
    private val smbSource: DataSource,
    private val vaultSource: DataSource
) : DataSource {

    private var activeSource: DataSource? = null
    private val listeners = mutableListOf<TransferListener>()

    override fun addTransferListener(transferListener: TransferListener) {
        listeners.add(transferListener)
        defaultSource.addTransferListener(transferListener)
        smbSource.addTransferListener(transferListener)
        vaultSource.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        val scheme = dataSpec.uri.scheme?.lowercase().orEmpty()
        activeSource = when (scheme) {
            "smb" -> smbSource
            "namivault" -> vaultSource
            else -> defaultSource
        }
        return activeSource!!.open(dataSpec)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        return activeSource?.read(buffer, offset, length) ?: -1
    }

    override fun getUri(): Uri? = activeSource?.uri

    override fun getResponseHeaders(): MutableMap<String, MutableList<String>> {
        return activeSource?.responseHeaders ?: mutableMapOf()
    }

    override fun close() {
        try {
            activeSource?.close()
        } finally {
            activeSource = null
        }
    }
}
