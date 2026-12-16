package com.mymesag.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** 持久化 MQTT 连接配置（阶段 6：前台服务据此自动重连；含账号认证；密码加密存储）。 */
class MqttConfigStore(private val dataStore: DataStore<Preferences>, private val secure: SecureStorage) {

    val brokerUrl: Flow<String?> = dataStore.data.map { it[KEY_BROKER] }
    val clientId: Flow<String?> = dataStore.data.map { it[KEY_CLIENT] }
    val deviceTag: Flow<String?> = dataStore.data.map { it[KEY_DEVICE_TAG] }
    val forwardDeviceTag: Flow<String?> = dataStore.data.map { it[KEY_FORWARD_TAG] }
    val keepAliveSeconds: Flow<Int> = dataStore.data.map { it[KEY_KEEPALIVE] ?: DEFAULT_KEEPALIVE }

    suspend fun savedBrokerUrl(): String? = dataStore.data.first()[KEY_BROKER]

    suspend fun savedClientId(): String? = dataStore.data.first()[KEY_CLIENT]

    suspend fun savedDeviceTag(): String? = dataStore.data.first()[KEY_DEVICE_TAG]

    /** 只改同步标签：save() 会连带重写 broker 与密码，输入框逐字落盘不能走那条路。 */
    suspend fun saveDeviceTag(tag: String) {
        dataStore.edit { if (tag.isBlank()) it.remove(KEY_DEVICE_TAG) else it[KEY_DEVICE_TAG] = tag }
    }

    suspend fun savedForwardDeviceTag(): String? = dataStore.data.first()[KEY_FORWARD_TAG]

    /** 转发标签与同步标签各存一个键，互不影响；新键不从旧值迁移，升级后为空。 */
    suspend fun saveForwardDeviceTag(tag: String) {
        dataStore.edit { if (tag.isBlank()) it.remove(KEY_FORWARD_TAG) else it[KEY_FORWARD_TAG] = tag }
    }

    suspend fun savedKeepAlive(): Int = dataStore.data.first()[KEY_KEEPALIVE] ?: DEFAULT_KEEPALIVE

    suspend fun saveKeepAlive(seconds: Int) {
        dataStore.edit { it[KEY_KEEPALIVE] = seconds }
    }

    suspend fun savedUsername(): String? = dataStore.data.first()[KEY_USERNAME]

    suspend fun savedPassword(): String? {
        val v = dataStore.data.first()[KEY_PASSWORD] ?: return null
        val decoded = secure.decryptOrNull(v)
        if (decoded == null) {
            // 解密失败（Keystore 失效），需要重新输入密码
            android.util.Log.e("MqttConfigStore", "password decryption failed, clearing stored password")
            dataStore.edit { it.remove(KEY_PASSWORD) }
        }
        return decoded
    }

    suspend fun savedCaCertPem(): String? = dataStore.data.first()[KEY_CA_CERT]

    suspend fun save(
        brokerUrl: String,
        clientId: String,
        username: String? = null,
        password: String? = null,
        caCertPem: String? = null,
        deviceTag: String? = null
    ) {
        dataStore.edit {
            it[KEY_BROKER] = brokerUrl
            it[KEY_CLIENT] = clientId
            if (username != null) it[KEY_USERNAME] = username else it.remove(KEY_USERNAME)
            if (password != null) it[KEY_PASSWORD] = secure.encrypt(password) else it.remove(KEY_PASSWORD)
            if (caCertPem != null) it[KEY_CA_CERT] = caCertPem else it.remove(KEY_CA_CERT)
            if (deviceTag != null) it[KEY_DEVICE_TAG] = deviceTag else it.remove(KEY_DEVICE_TAG)
        }
    }

    companion object {
        private val KEY_BROKER = stringPreferencesKey("mqtt_broker_url")
        private val KEY_CLIENT = stringPreferencesKey("mqtt_client_id")
        private val KEY_USERNAME = stringPreferencesKey("mqtt_username")
        private val KEY_PASSWORD = stringPreferencesKey("mqtt_password")
        private val KEY_CA_CERT = stringPreferencesKey("mqtt_ca_cert")
        private val KEY_DEVICE_TAG = stringPreferencesKey("mqtt_device_tag")
        private val KEY_FORWARD_TAG = stringPreferencesKey("forward_device_tag")
        private val KEY_KEEPALIVE = intPreferencesKey("mqtt_keepalive")

        const val DEFAULT_KEEPALIVE = 60

        /** 两个标签各自独立存值，但字符规则只有这一套，避免两处判据漂移。 */
        const val DEVICE_TAG_MAX = 16
        val DEVICE_TAG_REGEX = Regex("^[A-Za-z0-9]{1,$DEVICE_TAG_MAX}$")

        /** 输入过滤与上面的正则同一套字符规则，过滤后必然通过校验（中文、空格、连字符都挡掉）。 */
        fun sanitizeDeviceTag(text: String): String =
            text.filter { it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' }.take(DEVICE_TAG_MAX)
    }
}
