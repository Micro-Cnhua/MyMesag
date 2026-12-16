package com.mymesag.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mymesag.MyMesagApp
import com.mymesag.data.MqttConfigStore
import com.mymesag.forward.ForwardChannelConfig
import com.mymesag.forward.ForwardPresets
import com.mymesag.forward.ForwardRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ForwardChannelsViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as MyMesagApp

    val channels: StateFlow<List<ForwardChannelConfig>> = app.forwardConfigStore.channels
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val records: StateFlow<List<ForwardRecord>> = app.forwardConfigStore.records
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val dropped: StateFlow<Int> = app.forwardDispatcher.dropped

    val presets = ForwardPresets.all

    var deviceTag by mutableStateOf("")

    /**
     * 进入页面时读一次，不持续 collect：DataStore 的回流会把用户正在输入的值打回去。
     * 转发标签独立存 forward_device_tag，与自服务同步的标签互不影响。
     */
    fun loadDeviceTag() {
        viewModelScope.launch { deviceTag = app.mqttConfigStore.savedForwardDeviceTag().orEmpty() }
    }

    fun updateDeviceTag(text: String) {
        deviceTag = MqttConfigStore.sanitizeDeviceTag(text)
        viewModelScope.launch { app.mqttConfigStore.saveForwardDeviceTag(deviceTag) }
    }

    private val _testing = MutableStateFlow(false)
    val testing: StateFlow<Boolean> = _testing

    private val _testSummary = MutableStateFlow<String?>(null)
    val testSummary: StateFlow<String?> = _testSummary

    fun configOf(id: String): ForwardChannelConfig =
        channels.value.firstOrNull { it.id == id } ?: ForwardChannelConfig(id = id)

    fun lastRecordOf(id: String): ForwardRecord? = records.value.firstOrNull { it.channelId == id }

    fun setEnabled(id: String, enabled: Boolean) {
        viewModelScope.launch { app.forwardConfigStore.setEnabled(id, enabled) }
    }

    /** 首页「逐个发送测试消息」：只测已启用的渠道，串行避免撞令牌桶。 */
    fun testAll() {
        if (_testing.value) return
        viewModelScope.launch {
            val targets = channels.value.filter { it.enabled }.map { it.id }
            if (targets.isEmpty()) {
                _testSummary.value = "没有启用的转发渠道，请先在「第三方转发」里启用一个"
                return@launch
            }
            _testing.value = true
            var ok = 0
            try {
                targets.forEach { id ->
                    if (app.forwardDispatcher.testSend(id).ok) ok++
                }
            } finally {
                _testing.value = false
            }
            _testSummary.value = "$ok / ${targets.size} 个渠道投递成功，详情见「第三方转发 › 发送记录」"
        }
    }

    fun clearTestSummary() {
        _testSummary.value = null
    }
}