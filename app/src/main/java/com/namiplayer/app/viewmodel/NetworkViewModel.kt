package com.namiplayer.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.namiplayer.app.AppContainer
import com.namiplayer.app.data.local.NetworkSourceEntity
import com.namiplayer.app.data.model.NetworkProtocol
import com.namiplayer.app.data.model.WebDavEntry
import com.namiplayer.app.network.DlnaCastManager
import com.namiplayer.app.network.DlnaDevice
import com.namiplayer.app.network.SmbClientManager
import com.namiplayer.app.network.WifiTransferStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class NetworkBrowserState(
    val activeSource: NetworkSourceEntity? = null,
    val currentUrl: String = "",
    val historyStack: List<String> = emptyList(),
    val entries: List<WebDavEntry> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val downloadingName: String? = null,
    val downloadProgress: Float = 0f,
    val dlnaDevices: List<DlnaDevice> = emptyList(),
    val isScanningDlna: Boolean = false,
    val statusMessage: String? = null
)

class NetworkViewModel(
    application: Application,
    private val container: AppContainer
) : AndroidViewModel(application) {
    private val repo = container.networkRepository
    private val wifiServer = container.wifiTransferServer

    val savedSources: StateFlow<List<NetworkSourceEntity>> = repo.observeSources()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val wifiStatus: StateFlow<WifiTransferStatus> = wifiServer.status

    private val _browserState = MutableStateFlow(NetworkBrowserState())
    val browserState: StateFlow<NetworkBrowserState> = _browserState.asStateFlow()

    fun saveNetworkSource(
        name: String,
        protocol: NetworkProtocol,
        url: String,
        username: String = "",
        password: String = "",
        customHeaders: String = ""
    ) {
        if (url.isBlank()) return
        val normalizedUrl = if (protocol == NetworkProtocol.SMB_SHARE && !url.trim().startsWith("smb://", ignoreCase = true)) {
            "smb://${url.trim().trimStart('/')}"
        } else url.trim()

        viewModelScope.launch {
            repo.saveSource(
                NetworkSourceEntity(
                    name = name.ifBlank { normalizedUrl.substringAfter("://").substringBefore("/") },
                    protocol = protocol.name,
                    url = normalizedUrl,
                    username = username.trim(),
                    password = password,
                    customHeaders = customHeaders.trim()
                )
            )
            postMessage("Saved \"${name.ifBlank { "Network Source" }}\"")
        }
    }

    fun deleteSource(source: NetworkSourceEntity) {
        viewModelScope.launch {
            repo.deleteSource(source)
            postMessage("Removed ${source.name}")
        }
    }

    fun openRemoteSource(source: NetworkSourceEntity) {
        viewModelScope.launch {
            repo.markUsed(source.id)
            _browserState.update {
                it.copy(
                    activeSource = source,
                    currentUrl = source.url,
                    historyStack = emptyList(),
                    isLoading = true,
                    error = null
                )
            }
            fetchDirectory(source, source.url)
        }
    }

    fun openWebDavSource(source: NetworkSourceEntity) = openRemoteSource(source)

    fun navigateIntoDirectory(entry: WebDavEntry) {
        val source = _browserState.value.activeSource ?: return
        val prevUrl = _browserState.value.currentUrl
        _browserState.update {
            it.copy(
                historyStack = it.historyStack + prevUrl,
                currentUrl = entry.fullUrl,
                isLoading = true,
                error = null
            )
        }
        viewModelScope.launch { fetchDirectory(source, entry.fullUrl) }
    }

    fun navigateUpDirectory(): Boolean {
        val stack = _browserState.value.historyStack
        val source = _browserState.value.activeSource ?: return false
        if (stack.isEmpty()) {
            closeBrowser()
            return true
        }
        val parentUrl = stack.last()
        _browserState.update {
            it.copy(
                historyStack = stack.dropLast(1),
                currentUrl = parentUrl,
                isLoading = true,
                error = null
            )
        }
        viewModelScope.launch { fetchDirectory(source, parentUrl) }
        return true
    }

    fun closeBrowser() {
        _browserState.update { it.copy(activeSource = null, currentUrl = "", historyStack = emptyList(), entries = emptyList(), error = null) }
    }

    private suspend fun fetchDirectory(source: NetworkSourceEntity, url: String) {
        val proto = runCatching { NetworkProtocol.valueOf(source.protocol) }.getOrDefault(NetworkProtocol.WEBDAV)
        val result = if (proto == NetworkProtocol.SMB_SHARE || url.startsWith("smb://", ignoreCase = true)) {
            SmbClientManager.listDirectory(url, source.username, source.password)
        } else {
            repo.listWebDavDirectory(url, source.username, source.password)
        }
        result
            .onSuccess { entries ->
                _browserState.update { it.copy(entries = entries, isLoading = false, error = null) }
            }
            .onFailure { err ->
                _browserState.update {
                    it.copy(isLoading = false, error = err.message ?: "Unable to connect to server")
                }
            }
    }

    fun downloadRemoteFile(entry: WebDavEntry) {
        val source = _browserState.value.activeSource ?: return
        val proto = runCatching { NetworkProtocol.valueOf(source.protocol) }.getOrDefault(NetworkProtocol.WEBDAV)
        viewModelScope.launch {
            _browserState.update { it.copy(downloadingName = entry.name, downloadProgress = 0f) }
            val res = if (proto == NetworkProtocol.SMB_SHARE || entry.fullUrl.startsWith("smb://", ignoreCase = true)) {
                SmbClientManager.downloadFile(
                    context = getApplication(),
                    smbUrl = entry.fullUrl,
                    fileName = entry.name,
                    username = source.username,
                    password = source.password
                ) { p -> _browserState.update { it.copy(downloadProgress = p) } }
            } else {
                repo.downloadRemoteFileToDevice(
                    url = entry.fullUrl,
                    fileName = entry.name,
                    username = source.username,
                    password = source.password
                ) { p -> _browserState.update { it.copy(downloadProgress = p) } }
            }

            res.onSuccess {
                _browserState.update {
                    it.copy(
                        downloadingName = null,
                        downloadProgress = 0f,
                        statusMessage = "Downloaded ${entry.name} to Downloads/NamiPlayer"
                    )
                }
            }.onFailure { err ->
                _browserState.update {
                    it.copy(
                        downloadingName = null,
                        downloadProgress = 0f,
                        statusMessage = "Download failed: ${err.message}"
                    )
                }
            }
        }
    }

    fun scanDlnaDevices() {
        viewModelScope.launch {
            _browserState.update { it.copy(isScanningDlna = true) }
            val found = DlnaCastManager.discoverRenderers(timeoutMs = 2400)
            _browserState.update {
                it.copy(
                    dlnaDevices = found,
                    isScanningDlna = false,
                    statusMessage = if (found.isEmpty()) "No DLNA Smart TVs discovered on Wi-Fi" else "Found ${found.size} Smart TV / DLNA device(s)"
                )
            }
        }
    }

    fun toggleWifiTransfer() {
        if (wifiServer.status.value.isRunning) wifiServer.stop() else wifiServer.start()
    }

    fun postMessage(msg: String) { _browserState.update { it.copy(statusMessage = msg) } }
    fun consumeMessage() { _browserState.update { it.copy(statusMessage = null) } }

    override fun onCleared() {
        wifiServer.stop()
        super.onCleared()
    }

    class Factory(
        private val application: Application,
        private val container: AppContainer
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = NetworkViewModel(application, container) as T
    }
}
