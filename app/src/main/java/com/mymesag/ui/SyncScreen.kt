package com.mymesag.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mymesag.MyMesagApp
import com.mymesag.data.MqttAutoConnect
import com.mymesag.data.MqttConfigStore
import com.mymesag.data.MqttConnection
import com.mymesag.network.MqttConfig
import com.mymesag.network.MqttState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 自服务同步：自建 MQTT 服务器 + 配对设备，通知离开本机前先加密。
 */
@Composable
fun SyncScreen(
    onOpenMqtt: () -> Unit,
    onOpenPair: () -> Unit,
    onOpenTutorial: () -> Unit,
    viewModel: AppSelectViewModel = viewModel()
) {
    val context = LocalContext.current
    val app = context.applicationContext as MyMesagApp
    val scope = rememberCoroutineScope()

    val syncSendEnabled by viewModel.syncSendEnabled.collectAsState()
    val syncReceiveEnabled by viewModel.syncReceiveEnabled.collectAsState()

    var mqttState by remember { mutableStateOf(MqttConnection.manager.state.value) }
    var pairedDevices by remember { mutableStateOf(0) }
    var savedBroker by remember { mutableStateOf<String?>(null) }
    var keepAlive by remember { mutableStateOf(MqttConfigStore.DEFAULT_KEEPALIVE) }

    LaunchedEffect(Unit) { keepAlive = app.mqttConfigStore.savedKeepAlive() }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                mqttState = MqttConnection.manager.state.value
                scope.launch {
                    pairedDevices = app.pairingManager.pairedDeviceIds().size
                    savedBroker = app.mqttConfigStore.savedBrokerUrl()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(Unit) {
        val job = scope.launch { MqttConnection.manager.state.collect { mqttState = it } }
        onDispose { job.cancel() }
    }

    val connected = mqttState == MqttState.CONNECTED

    FPage {
        FPageHeader(
            title = "自服务同步",
            subtitle = "自建服务器 · 通知发送前先加密，只有配对设备收到后能解开",
            action = { FButton(text = "使用教程", onClick = onOpenTutorial, icon = AppIcons.MenuBook) }
        )

        FCard {
            FRow(
                title = "服务器连接",
                desc = savedBroker ?: "还没配置服务器",
                icon = if (connected) AppIcons.CloudDone else AppIcons.CloudOff,
                onClick = onOpenMqtt,
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FStatusDot(ok = connected)
                        Text(
                            when (mqttState) {
                                MqttState.CONNECTED -> "已连接"
                                MqttState.CONNECTING -> "连接中"
                                MqttState.RECONNECTING -> "重连中"
                                MqttState.DISCONNECTED -> "未连接"
                                MqttState.ERROR -> "错误"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (connected) LocalStatusColors.current.ok
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                }
            )
            FDivider()
            FRow(
                title = "连接参数",
                desc = "服务器地址、账号、证书",
                icon = AppIcons.Router,
                onClick = onOpenMqtt
            )
        }

        FSection("我的设备")

        FCard {
            FRow(
                title = "已配对设备",
                desc = if (pairedDevices > 0) "查看、移除已配对的设备" else "还没有配对任何设备",
                icon = AppIcons.DevicesOther,
                onClick = onOpenPair,
                trailing = {
                    Text(
                        "$pairedDevices 台",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            )
            FDivider()
            FRow(
                title = "扫码配对新设备",
                desc = "两台设备互相扫码即可，不需要手动填密钥",
                icon = AppIcons.QrCodeScanner,
                onClick = onOpenPair
            )
        }

        FSection("本机角色")

        FCard {
            FRow(
                title = "发送通知",
                desc = "把本机通知采集后发给其他设备",
                trailing = { FSwitch(syncSendEnabled) { viewModel.setSyncSendEnabled(it) } }
            )
            FDivider()
            FRow(
                title = "接收通知",
                desc = "接收并显示其他设备发来的通知",
                trailing = { FSwitch(syncReceiveEnabled) { viewModel.setSyncReceiveEnabled(it) } }
            )
        }

        FSection("心跳间隔")

        FCard {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    "间隔越长越省电，但断线发现越慢。修改后自动重连生效。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(60, 120, 300, 600).forEach { seconds ->
                        FChip(selected = keepAlive == seconds, label = "${seconds}秒") {
                            keepAlive = seconds
                            scope.launch {
                                app.mqttConfigStore.saveKeepAlive(seconds)
                                val broker = app.mqttConfigStore.savedBrokerUrl()
                                val clientId = app.mqttConfigStore.savedClientId()
                                if (!broker.isNullOrBlank() && !clientId.isNullOrBlank()) {
                                    val username = app.mqttConfigStore.savedUsername()
                                    val password = app.mqttConfigStore.savedPassword()
                                    if (MqttAutoConnect.credentialsExposed(broker, username, password)) {
                                        Toast.makeText(
                                            context,
                                            "明文连接会泄露账号密码，请改用 ssl:// 地址",
                                            Toast.LENGTH_LONG
                                        ).show()
                                        return@launch
                                    }
                                    val caCertPem = app.mqttConfigStore.savedCaCertPem()
                                    MqttConnection.manager.disconnect()
                                    delay(500)
                                    MqttConnection.manager.connect(
                                        MqttConfig(
                                            brokerUrl = broker, clientId = clientId,
                                            username = username, password = password,
                                            keepAliveSeconds = seconds,
                                            caCertPem = caCertPem
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        FSection("详细说明")

        FNotice(
            title = "断网补发",
            text = "断网期间产生的通知会记在本机，重新连上服务器后自动补发，不需要手动操作。新加入设备组的设备只从加入那一刻开始收新消息，不会收到历史通知。",
            icon = AppIcons.CloudQueue
        )

        FNotice(
            title = "加密范围",
            text = "通知内容在离开本机前用配对时协商的密钥加密，服务器只能看到密文。建议连接自己信任的服务器。",
            icon = AppIcons.VerifiedUser
        )

        Spacer(Modifier.height(4.dp))
    }
}