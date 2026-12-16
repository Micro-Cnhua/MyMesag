package com.mymesag.ui

import android.app.Application
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mymesag.MyMesagApp
import com.mymesag.data.MqttAutoConnect
import com.mymesag.data.MqttConfigStore
import com.mymesag.data.MqttConnection
import com.mymesag.network.MqttConfig
import kotlinx.coroutines.launch

class MqttViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as MyMesagApp
    private val manager = MqttConnection.manager
    val state = manager.state

    private val _log = mutableStateListOf<String>()
    val log: List<String> = _log

    var brokerUrl by mutableStateOf("")
    var clientId by mutableStateOf(newClientId())
    var deviceTag by mutableStateOf("")
    var deviceTagError by mutableStateOf<String?>(null)
    var username by mutableStateOf("")
    var password by mutableStateOf("")
    var caCertPem by mutableStateOf("")
    var subscribeTopic by mutableStateOf("test/mymesag")
    var publishTopic by mutableStateOf("test/mymesag")
    var publishPayload by mutableStateOf("Hello from MyMesag")

    init {
        viewModelScope.launch {
            app.mqttConfigStore.savedDeviceTag()?.let { deviceTag = it }
        }
        viewModelScope.launch {
            manager.messages.collect { msg ->
                _log.add(0, "[${msg.topic}] ${msg.payload}")
            }
        }
    }

    /** 输入即落盘：标签不必等点[连接]才保存，connect() 里的 save() 仍会带上同一个值。 */
    fun updateDeviceTag(text: String) {
        deviceTag = MqttConfigStore.sanitizeDeviceTag(text)
        deviceTagError = null
        viewModelScope.launch { app.mqttConfigStore.saveDeviceTag(deviceTag) }
    }

    fun connect() {
        val broker = brokerUrl.trim()
        if (broker.isBlank()) {
            Toast.makeText(app, "请先填写 MQTT 服务器地址", Toast.LENGTH_SHORT).show()
            return
        }
        if (!BROKER_REGEX.matches(broker)) {
            Toast.makeText(app, "服务器地址格式不正确，应如 ssl://主机:8883", Toast.LENGTH_SHORT).show()
            return
        }
        val cid = clientId.trim().ifBlank { newClientId() }
        val tag = deviceTag.trim()
        if (tag.isNotEmpty() && !MqttConfigStore.DEVICE_TAG_REGEX.matches(tag)) {
            deviceTagError = "设备标签须为不超过 ${MqttConfigStore.DEVICE_TAG_MAX} 位英文或数字"
            return
        }
        deviceTagError = null
        val user = username.trim().ifBlank { null }
        val pass = password.ifBlank { null }
        if (MqttAutoConnect.credentialsExposed(broker, user, pass)) {
            Toast.makeText(app, "明文连接会泄露账号密码，请改用 ssl:// 地址", Toast.LENGTH_LONG).show()
            return
        }
        if (MqttAutoConnect.isPlaintext(broker)) {
            Toast.makeText(app, "明文连接：主题与消息元数据对链路可见", Toast.LENGTH_LONG).show()
        }
        val ca = caCertPem.trim().ifBlank { null }
        _log.add(0, "→ 连接 $broker")
        viewModelScope.launch {
            val saved = runCatching { app.mqttConfigStore.save(broker, cid, user, pass, ca, tag) }.isSuccess
            if (!saved) {
                Toast.makeText(app, "本机安全存储不可用，配置未保存，请检查系统密钥库后重试", Toast.LENGTH_LONG).show()
                return@launch
            }
            val keepAlive = app.mqttConfigStore.savedKeepAlive()
            manager.connect(
                MqttConfig(
                    brokerUrl = broker, clientId = cid, username = user, password = pass,
                    keepAliveSeconds = keepAlive, caCertPem = ca
                )
            )
        }
    }

    fun disconnect() {
        _log.add(0, "→ 断开连接")
        manager.disconnect()
    }

    fun subscribe() {
        val t = subscribeTopic.trim()
        if (t.isNotEmpty()) {
            _log.add(0, "→ 订阅 $t")
            manager.subscribe(t)
        }
    }

    fun publish() {
        val t = publishTopic.trim()
        if (t.isNotEmpty()) {
            _log.add(0, "→ 发布 $t : $publishPayload")
            manager.publish(t, publishPayload)
        }
    }

    private fun newClientId() = MqttAutoConnect.newClientId()

    companion object {
        private val BROKER_REGEX = Regex("^(tcp|ssl|ws|wss)://[^\\s/:]+(:\\d{1,5})?$")
    }
}
