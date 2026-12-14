package com.mymesag.forward

import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.mymesag.data.SecureStorage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 转发配置持久化。
 *
 * 凭据（token / device key / 加签 secret / 含 token 的 URL）一律走 [SecureStorage] 的
 * Keystore AES/GCM 加密，加密失败直接抛出由调用方提示，绝不降级明文落盘。
 * 配置与凭据都是**本机私有**：不参与配对、不随 groupToken 下发、不写入 SentNotifyCache。
 */
class ForwardConfigStore(
    private val dataStore: DataStore<Preferences>,
    private val secure: SecureStorage
) {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    val channels: Flow<List<ForwardChannelConfig>> = dataStore.data.map { prefs ->
        decodeChannels(prefs[KEY_CHANNELS])
    }

    val records: Flow<List<ForwardRecord>> = dataStore.data.map { prefs ->
        runCatching {
            json.decodeFromString(ListSerializer(ForwardRecord.serializer()), prefs[KEY_RECORDS] ?: "[]")
        }.getOrDefault(emptyList())
    }

    suspend fun savedChannels(): List<ForwardChannelConfig> =
        decodeChannels(dataStore.data.first()[KEY_CHANNELS])

    suspend fun channel(id: String): ForwardChannelConfig? = savedChannels().firstOrNull { it.id == id }

    suspend fun saveChannel(cfg: ForwardChannelConfig) {
        val list = savedChannels().toMutableList()
        list.removeAll { it.id == cfg.id }
        list.add(cfg)
        dataStore.edit { it[KEY_CHANNELS] = json.encodeToString(ListSerializer(ForwardChannelConfig.serializer()), list) }
    }

    suspend fun setEnabled(id: String, enabled: Boolean) {
        val cfg = channel(id) ?: ForwardChannelConfig(id = id)
        saveChannel(cfg.copy(enabled = enabled))
    }

    suspend fun secrets(id: String): Map<String, String> {
        val enc = dataStore.data.first()[secretsKey(id)] ?: return emptyMap()
        val plain = secure.decryptOrNull(enc)
        if (plain == null) {
            Log.e(TAG, "secrets decryption failed for $id, clearing (need re-enter)")
            dataStore.edit { it.remove(secretsKey(id)) }
            return emptyMap()
        }
        return runCatching {
            json.decodeFromString(MapSerializer(String.serializer(), String.serializer()), plain)
        }.getOrDefault(emptyMap())
    }

    /** Keystore 不可用时抛出，调用方必须提示用户且不得声称已保存。 */
    suspend fun saveSecrets(id: String, values: Map<String, String>) {
        val enc = secure.encrypt(json.encodeToString(MapSerializer(String.serializer(), String.serializer()), values))
        dataStore.edit { it[secretsKey(id)] = enc }
    }

    suspend fun addRecord(record: ForwardRecord) {
        val list = records.first().toMutableList()
        list.add(0, record.copy(title = record.title.take(40), detail = record.detail.take(200)))
        while (list.size > MAX_RECORDS) list.removeAt(list.size - 1)
        dataStore.edit { it[KEY_RECORDS] = json.encodeToString(ListSerializer(ForwardRecord.serializer()), list) }
    }

    suspend fun todayCount(id: String): Int =
        dataStore.data.first()[dailyKey(id, today())] ?: 0

    /** 返回自增后的当日计数；同时清掉往日计数键，避免无限堆积。 */
    suspend fun bumpToday(id: String): Int {
        val day = today()
        val key = dailyKey(id, day)
        var result = 0
        dataStore.edit { prefs ->
            val prefix = "forward_daily_${id}_"
            prefs.asMap().keys.filter { it.name.startsWith(prefix) && it.name != key.name }
                .forEach { prefs.remove(it) }
            result = (prefs[key] ?: 0) + 1
            prefs[key] = result
        }
        return result
    }

    private fun decodeChannels(raw: String?): List<ForwardChannelConfig> = runCatching {
        json.decodeFromString(ListSerializer(ForwardChannelConfig.serializer()), raw ?: "[]")
    }.getOrDefault(emptyList())

    private fun today(): String = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())

    private fun secretsKey(id: String) = stringPreferencesKey("forward_secrets_$id")

    private fun dailyKey(id: String, day: String) = intPreferencesKey("forward_daily_${id}_$day")

    companion object {
        private const val TAG = "ForwardStore"
        private const val MAX_RECORDS = 50
        private val KEY_CHANNELS = stringPreferencesKey("forward_channels")
        private val KEY_RECORDS = stringPreferencesKey("forward_records")
    }
}