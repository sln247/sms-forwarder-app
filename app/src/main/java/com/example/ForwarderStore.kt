package com.example

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ForwarderConfig(
    val cloudApiUrl: String = ForwarderStore.DEFAULT_CLOUD_API_URL,
    val apiSecretKey: String = ""
)

class ForwarderStore private constructor(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _configFlow = MutableStateFlow(readConfig())
    val configFlow: StateFlow<ForwarderConfig> = _configFlow.asStateFlow()

    // Strong reference is required because SharedPreferences keeps listeners in a WeakHashMap.
    private val preferenceListener =
        SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            when (key) {
                KEY_CLOUD_API_URL, KEY_API_SECRET_KEY, null -> {
                    _configFlow.value = readConfig()
                }
            }
        }

    init {
        prefs.registerOnSharedPreferenceChangeListener(preferenceListener)
    }

    fun getConfig(): ForwarderConfig = readConfig()

    fun saveConfig(cloudApiUrl: String, apiSecretKey: String) {
        val cleanUrl = cloudApiUrl.trim()
        val cleanSecret = apiSecretKey.trim()
        val encryptedSecret = if (cleanSecret.isEmpty()) "" else SecretCipher.encrypt(cleanSecret)
        prefs.edit()
            .putString(KEY_CLOUD_API_URL, cleanUrl)
            .putString(KEY_API_SECRET_KEY, encryptedSecret)
            .apply()
        _configFlow.value = ForwarderConfig(cloudApiUrl = cleanUrl, apiSecretKey = cleanSecret)
    }

    fun refreshFromPrefs() {
        _configFlow.value = readConfig()
    }

    private fun readConfig(): ForwarderConfig {
        val storedUrl = prefs.getString(KEY_CLOUD_API_URL, null)
        val effectiveUrl = if (storedUrl.isNullOrBlank()) DEFAULT_CLOUD_API_URL else storedUrl

        val rawStoredSecret = prefs.getString(KEY_API_SECRET_KEY, "") ?: ""
        val plainSecret = if (rawStoredSecret.isEmpty()) {
            ""
        } else if (SecretCipher.isEncrypted(rawStoredSecret)) {
            SecretCipher.decrypt(rawStoredSecret)
        } else {
            // Migrate legacy plaintext secret to Keystore-encrypted format.
            val encrypted = SecretCipher.encrypt(rawStoredSecret)
            if (encrypted != rawStoredSecret) {
                prefs.edit().putString(KEY_API_SECRET_KEY, encrypted).apply()
            }
            rawStoredSecret
        }

        return ForwarderConfig(
            cloudApiUrl = effectiveUrl,
            apiSecretKey = plainSecret
        )
    }

    companion object {
        private const val PREFS_NAME = "pay_relay_prefs"
        private const val KEY_CLOUD_API_URL = "cloud_api_url"
        private const val KEY_API_SECRET_KEY = "api_secret_key"
        const val DEFAULT_CLOUD_API_URL = "https://payment-api-2-c2k8.onrender.com/receive-sms"

        @Volatile
        private var instance: ForwarderStore? = null

        fun getInstance(context: Context): ForwarderStore {
            return instance ?: synchronized(this) {
                instance ?: ForwarderStore(context).also { instance = it }
            }
        }
    }
}
