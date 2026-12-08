package com.example

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class SmsLogStatus {
    SUCCESS,
    PENDING,
    FAILED
}

data class ForwarderConfig(
    val cloudApiUrl: String = "",
    val apiSecretKey: String = ""
)

data class SmsLogEntry(
    val id: String,
    val sender: String,
    val messagePreview: String,
    val status: SmsLogStatus,
    val detail: String,
    val timestampMillis: Long
)

class ForwarderStore private constructor(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val logLock = Any()

    private val _configFlow = MutableStateFlow(readConfig())
    val configFlow: StateFlow<ForwarderConfig> = _configFlow.asStateFlow()

    private val _logsFlow = MutableStateFlow(readLogs())
    val logsFlow: StateFlow<List<SmsLogEntry>> = _logsFlow.asStateFlow()

    // Strong reference is required because SharedPreferences keeps listeners in a WeakHashMap.
    private val preferenceListener =
        SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            when (key) {
                KEY_CLOUD_API_URL, KEY_API_SECRET_KEY -> {
                    _configFlow.value = readConfig()
                }
                KEY_LOGS_JSON -> {
                    _logsFlow.value = readLogs()
                }
                null -> {
                    _configFlow.value = readConfig()
                    _logsFlow.value = readLogs()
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
        prefs.edit()
            .putString(KEY_CLOUD_API_URL, cleanUrl)
            .putString(KEY_API_SECRET_KEY, cleanSecret)
            .apply()
        _configFlow.value = ForwarderConfig(cloudApiUrl = cleanUrl, apiSecretKey = cleanSecret)
    }

    fun createPendingLog(sender: String, rawMessage: String, detail: String = "Sending to cloud"): SmsLogEntry {
        val entry = SmsLogEntry(
            id = UUID.randomUUID().toString(),
            sender = sender,
            messagePreview = rawMessage.replace('\n', ' ').trim().take(120),
            status = SmsLogStatus.PENDING,
            detail = detail,
            timestampMillis = System.currentTimeMillis()
        )
        synchronized(logLock) {
            val updated = (listOf(entry) + readLogs()).take(MAX_LOG_ENTRIES)
            writeLogs(updated)
        }
        return entry
    }

    fun updateLogStatus(logId: String, status: SmsLogStatus, detail: String) {
        synchronized(logLock) {
            val current = readLogs()
            val updated = current.map { entry ->
                if (entry.id == logId) {
                    entry.copy(status = status, detail = detail)
                } else {
                    entry
                }
            }
            writeLogs(updated)
        }
    }

    fun clearLogs() {
        synchronized(logLock) {
            prefs.edit().remove(KEY_LOGS_JSON).apply()
            _logsFlow.value = emptyList()
        }
    }

    fun refreshFromPrefs() {
        _configFlow.value = readConfig()
        _logsFlow.value = readLogs()
    }

    private fun readConfig(): ForwarderConfig {
        return ForwarderConfig(
            cloudApiUrl = prefs.getString(KEY_CLOUD_API_URL, "") ?: "",
            apiSecretKey = prefs.getString(KEY_API_SECRET_KEY, "") ?: ""
        )
    }

    private fun readLogs(): List<SmsLogEntry> {
        val rawJson = prefs.getString(KEY_LOGS_JSON, null) ?: return emptyList()
        return try {
            val array = JSONArray(rawJson)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val statusName = obj.optString("status", SmsLogStatus.PENDING.name)
                    val status = runCatching { SmsLogStatus.valueOf(statusName) }
                        .getOrDefault(SmsLogStatus.PENDING)
                    add(
                        SmsLogEntry(
                            id = obj.optString("id"),
                            sender = obj.optString("sender"),
                            messagePreview = obj.optString("messagePreview"),
                            status = status,
                            detail = obj.optString("detail"),
                            timestampMillis = obj.optLong("timestampMillis")
                        )
                    )
                }
            }.take(MAX_LOG_ENTRIES)
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun writeLogs(entries: List<SmsLogEntry>) {
        val trimmed = entries.take(MAX_LOG_ENTRIES)
        val array = JSONArray()
        for (entry in trimmed) {
            val obj = JSONObject().apply {
                put("id", entry.id)
                put("sender", entry.sender)
                put("messagePreview", entry.messagePreview)
                put("status", entry.status.name)
                put("detail", entry.detail)
                put("timestampMillis", entry.timestampMillis)
            }
            array.put(obj)
        }
        prefs.edit().putString(KEY_LOGS_JSON, array.toString()).apply()
        _logsFlow.value = trimmed
    }

    companion object {
        private const val PREFS_NAME = "pay_relay_prefs"
        private const val KEY_CLOUD_API_URL = "cloud_api_url"
        private const val KEY_API_SECRET_KEY = "api_secret_key"
        private const val KEY_LOGS_JSON = "sms_logs_json"
        const val MAX_LOG_ENTRIES = 5

        @Volatile
        private var instance: ForwarderStore? = null

        fun getInstance(context: Context): ForwarderStore {
            return instance ?: synchronized(this) {
                instance ?: ForwarderStore(context).also { instance = it }
            }
        }
    }
}
