package com.namiplayer.app.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.namiplayer.app.AppContainer
import com.namiplayer.app.data.local.VaultItemEntity
import com.namiplayer.app.data.preferences.PinHasher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class VaultUiState(
    val isUnlocked: Boolean = false,
    val isDecoySession: Boolean = false,
    val isPinConfigured: Boolean = false,
    val isDecoyPinConfigured: Boolean = false,
    val biometricEnabled: Boolean = true,
    val pinError: String? = null,
    val statusMessage: String? = null,
    val isBusy: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class VaultViewModel(private val container: AppContainer) : ViewModel() {
    private val vaultRepo = container.privateVaultRepository
    private val settingsRepo = container.settingsRepository

    private val _uiState = MutableStateFlow(VaultUiState())
    val uiState: StateFlow<VaultUiState> = _uiState.asStateFlow()

    private val decoyModeFlow = MutableStateFlow(false)

    val vaultItems: StateFlow<List<VaultItemEntity>> = decoyModeFlow
        .flatMapLatest { decoy -> vaultRepo.observeVaultItems(decoyMode = decoy) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            settingsRepo.settingsFlow.collect { settings ->
                _uiState.update {
                    it.copy(
                        isPinConfigured = settings.vaultPinConfigured,
                        isDecoyPinConfigured = settings.vaultDecoyPinConfigured,
                        biometricEnabled = settings.vaultBiometricEnabled
                    )
                }
            }
        }
    }

    fun createPin(pin: String) {
        if (pin.length < 4) {
            _uiState.update { it.copy(pinError = "PIN must be at least 4 digits") }
            return
        }
        viewModelScope.launch {
            settingsRepo.saveVaultPin(pin)
            decoyModeFlow.value = false
            _uiState.update {
                it.copy(
                    isPinConfigured = true,
                    isUnlocked = true,
                    isDecoySession = false,
                    pinError = null,
                    statusMessage = "AES-256 Encrypted Vault PIN configured"
                )
            }
        }
    }

    fun saveDecoyPin(decoyPin: String) {
        if (decoyPin.length < 4) {
            _uiState.update { it.copy(statusMessage = "Decoy PIN must be 4 digits") }
            return
        }
        viewModelScope.launch {
            val (realSalt, realHash) = settingsRepo.vaultPinCredentialsFlow.first()
            if (PinHasher.verify(decoyPin, realSalt, realHash)) {
                _uiState.update { it.copy(statusMessage = "Decoy PIN must be different from your Real PIN") }
                return@launch
            }
            settingsRepo.saveVaultDecoyPin(decoyPin)
            _uiState.update { it.copy(isDecoyPinConfigured = true, statusMessage = "Decoy PIN configured") }
        }
    }

    fun clearDecoyPin() {
        viewModelScope.launch {
            settingsRepo.clearVaultDecoyPin()
            _uiState.update { it.copy(isDecoyPinConfigured = false, statusMessage = "Decoy PIN removed") }
        }
    }

    fun verifyPin(pin: String) {
        viewModelScope.launch {
            val (realSalt, realHash) = settingsRepo.vaultPinCredentialsFlow.first()
            if (PinHasher.verify(pin, realSalt, realHash)) {
                decoyModeFlow.value = false
                _uiState.update { it.copy(isUnlocked = true, isDecoySession = false, pinError = null) }
                return@launch
            }
            val (decoySalt, decoyHash) = settingsRepo.vaultDecoyPinCredentialsFlow.first()
            if (PinHasher.verify(pin, decoySalt, decoyHash)) {
                decoyModeFlow.value = true
                _uiState.update { it.copy(isUnlocked = true, isDecoySession = true, pinError = null) }
                return@launch
            }
            _uiState.update { it.copy(pinError = "Incorrect PIN. Try again.") }
        }
    }

    fun unlockViaBiometric() {
        decoyModeFlow.value = false
        _uiState.update { it.copy(isUnlocked = true, isDecoySession = false, pinError = null) }
    }

    fun lockVault() {
        decoyModeFlow.value = false
        _uiState.update { it.copy(isUnlocked = false, isDecoySession = false, pinError = null) }
    }

    fun importFileUri(uri: Uri) {
        viewModelScope.launch {
            val isDecoy = _uiState.value.isDecoySession
            _uiState.update { it.copy(isBusy = true) }
            vaultRepo.importUriToVault(uri, isDecoy = isDecoy)
                .onSuccess { item ->
                    _uiState.update {
                        it.copy(isBusy = false, statusMessage = "AES-256 Encrypted \"${item.originalTitle}\"")
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, statusMessage = "Import failed: ${err.message}") }
                }
        }
    }

    fun restoreToPublicGallery(item: VaultItemEntity) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            vaultRepo.restoreFromVault(item)
                .onSuccess {
                    _uiState.update {
                        it.copy(isBusy = false, statusMessage = "Decrypted & restored \"${item.originalTitle}\" to Movies/NamiPlayer")
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, statusMessage = "Restore failed: ${err.message}") }
                }
        }
    }

    fun deleteItemPermanently(item: VaultItemEntity) {
        viewModelScope.launch {
            vaultRepo.deletePermanently(item)
            _uiState.update { it.copy(statusMessage = "Permanently deleted \"${item.originalTitle}\"") }
        }
    }

    fun getPlayableUri(item: VaultItemEntity): Uri = vaultRepo.getPlayableUri(item)

    fun consumeMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = VaultViewModel(container) as T
    }
}
