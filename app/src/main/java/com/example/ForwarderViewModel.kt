package com.example

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.os.PowerManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

data class ForwarderUiState(
    val cloudApiUrlInput: String = "",
    val apiSecretInput: String = "",
    val isSecretVisible: Boolean = false,
    val urlError: String? = null,
    val secretError: String? = null,
    val savedCloudApiUrl: String = "",
    val savedApiSecret: String = "",
    val isSmsPermissionGranted: Boolean = false,
    val isIgnoringBatteryOptimizations: Boolean = false,
    val logs: List<SmsLogEntry> = emptyList()
) {
    val isEndpointConfigured: Boolean
        get() = savedCloudApiUrl.isNotBlank() && savedApiSecret.isNotBlank()

    val isSystemReady: Boolean
        get() = isSmsPermissionGranted && isEndpointConfigured
}

class ForwarderViewModel(application: Application) : AndroidViewModel(application) {

    private val store = ForwarderStore.getInstance(application)

    private val _uiState = MutableStateFlow(
        ForwarderUiState(
            cloudApiUrlInput = store.getConfig().cloudApiUrl,
            apiSecretInput = store.getConfig().apiSecretKey,
            savedCloudApiUrl = store.getConfig().cloudApiUrl,
            savedApiSecret = store.getConfig().apiSecretKey,
            isSmsPermissionGranted = checkSmsPermission(application),
            isIgnoringBatteryOptimizations = checkIgnoringBatteryOptimizations(application),
            logs = store.logsFlow.value
        )
    )
    val uiState: StateFlow<ForwarderUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            store.configFlow.collect { config ->
                _uiState.update { state ->
                    state.copy(
                        savedCloudApiUrl = config.cloudApiUrl,
                        savedApiSecret = config.apiSecretKey
                    )
                }
            }
        }
        viewModelScope.launch {
            store.logsFlow.collect { logs ->
                _uiState.update { state -> state.copy(logs = logs) }
            }
        }
    }

    fun onCloudApiUrlChange(newUrl: String) {
        _uiState.update { it.copy(cloudApiUrlInput = newUrl, urlError = null) }
    }

    fun onApiSecretChange(newSecret: String) {
        _uiState.update { it.copy(apiSecretInput = newSecret, secretError = null) }
    }

    fun toggleSecretVisibility() {
        _uiState.update { it.copy(isSecretVisible = !it.isSecretVisible) }
    }

    fun saveConfiguration(): Boolean {
        val current = _uiState.value
        val trimmedUrl = current.cloudApiUrlInput.trim()
        val trimmedSecret = current.apiSecretInput.trim()

        val parsedUrl = trimmedUrl.toHttpUrlOrNull()
        val urlInvalid = trimmedUrl.isEmpty() || parsedUrl == null
        val secretInvalid = trimmedSecret.isEmpty()

        if (urlInvalid || secretInvalid) {
            _uiState.update {
                it.copy(
                    urlError = if (urlInvalid) getApplication<Application>().getString(R.string.config_validation_url_error) else null,
                    secretError = if (secretInvalid) getApplication<Application>().getString(R.string.config_validation_secret_error) else null
                )
            }
            return false
        }

        store.saveConfig(cloudApiUrl = trimmedUrl, apiSecretKey = trimmedSecret)
        _uiState.update {
            it.copy(
                cloudApiUrlInput = trimmedUrl,
                apiSecretInput = trimmedSecret,
                urlError = null,
                secretError = null
            )
        }
        return true
    }

    fun refreshSystemStatus() {
        val app = getApplication<Application>()
        store.refreshFromPrefs()
        _uiState.update {
            it.copy(
                isSmsPermissionGranted = checkSmsPermission(app),
                isIgnoringBatteryOptimizations = checkIgnoringBatteryOptimizations(app)
            )
        }
    }

    fun clearLogs() {
        store.clearLogs()
    }

    private fun checkSmsPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECEIVE_SMS
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun checkIgnoringBatteryOptimizations(context: Context): Boolean {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        return powerManager?.isIgnoringBatteryOptimizations(context.packageName) ?: false
    }
}
