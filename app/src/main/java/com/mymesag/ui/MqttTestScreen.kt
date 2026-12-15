package com.mymesag.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mymesag.data.MqttConfigStore
import com.mymesag.network.MqttState

@Composable
fun MqttTestScreen(onBack: () -> Unit, viewModel: MqttViewModel = viewModel()) {
    val state by viewModel.state.collectAsState()
    val log = viewModel.log

    Column(modifier = Modifier.fillMaxSize()) {
        FDetailHeader("服务器连接", onBack)

        FPage(modifier = Modifier.weight(1f)) {
            StatusCard(state)

            FSection("连接配置")

            FCard {
                Column(modifier = Modifier.padding(14.dp)) {
                    OutlinedTextField(
                        value = viewModel.brokerUrl,
                        onValueChange = { viewModel.brokerUrl = it },
                        label = { Text("Broker 地址") },
                        placeholder = { Text("ssl://host:8883（推荐）或 tcp://host:1883") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = viewModel.clientId,
                        onValueChange = { viewModel.clientId = it },
                        label = { Text("Client ID") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = viewModel.deviceTag,
                        onValueChange = {
                            viewModel.deviceTag = MqttConfigStore.sanitizeDeviceTag(it)
                            viewModel.deviceTagError = null
                        },
                        label = { Text("设备标签（不超过${MqttConfigStore.DEVICE_TAG_MAX}位英文/数字）") },
                        placeholder = { Text("用于多机时区分来源，如 Phone001") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        isError = viewModel.deviceTagError != null,
                        supportingText = viewModel.deviceTagError?.let { { Text(it) } },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = viewModel.username,
                        onValueChange = { viewModel.username = it },
                        label = { Text("用户名（可选）") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = viewModel.password,
                        onValueChange = { viewModel.password = it },
                        label = { Text("密码（可选）") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = viewModel.caCertPem,
                        onValueChange = { viewModel.caCertPem = it },
                        label = { Text("CA 证书 PEM（ssl:// 自签时选填）") },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FButton(
                            text = "连接",
                            onClick = viewModel::connect,
                            filled = true,
                            enabled = state == MqttState.DISCONNECTED || state == MqttState.ERROR,
                            modifier = Modifier.weight(1f)
                        )
                        FButton(
                            text = "断开",
                            onClick = viewModel::disconnect,
                            enabled = state != MqttState.DISCONNECTED,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            FSection("订阅测试")

            FCard {
                Column(modifier = Modifier.padding(14.dp)) {
                    OutlinedTextField(
                        value = viewModel.subscribeTopic,
                        onValueChange = { viewModel.subscribeTopic = it },
                        label = { Text("订阅主题") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    FButton(
                        text = "订阅",
                        onClick = viewModel::subscribe,
                        enabled = state == MqttState.CONNECTED,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            FSection("发布测试")

            FCard {
                Column(modifier = Modifier.padding(14.dp)) {
                    OutlinedTextField(
                        value = viewModel.publishTopic,
                        onValueChange = { viewModel.publishTopic = it },
                        label = { Text("发布主题") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = viewModel.publishPayload,
                        onValueChange = { viewModel.publishPayload = it },
                        label = { Text("消息内容") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    FButton(
                        text = "发布",
                        onClick = viewModel::publish,
                        enabled = state == MqttState.CONNECTED,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            FSection("测试日志")

            FCard {
                Column(modifier = Modifier.padding(14.dp)) {
                    if (log.isEmpty()) {
                        Text(
                            "暂无日志",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        for (entry in log) {
                            FMeta(entry, modifier = Modifier.padding(vertical = 1.dp))
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun StatusCard(state: MqttState) {
    val ok = state == MqttState.CONNECTED
    val text = when (state) {
        MqttState.DISCONNECTED -> "未连接"
        MqttState.CONNECTING -> "连接中…"
        MqttState.CONNECTED -> "已连接"
        MqttState.RECONNECTING -> "重连中…"
        MqttState.ERROR -> "连接错误"
    }
    val color = when {
        ok -> LocalStatusColors.current.ok
        state == MqttState.ERROR -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    FCard {
        FRow(
            title = "当前状态",
            icon = when (state) {
                MqttState.DISCONNECTED -> AppIcons.CloudQueue
                MqttState.CONNECTING -> AppIcons.CloudUpload
                MqttState.CONNECTED -> AppIcons.CloudDone
                MqttState.RECONNECTING -> AppIcons.Refresh
                MqttState.ERROR -> AppIcons.CloudOff
            },
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FStatusDot(ok = ok)
                    Spacer(Modifier.width(8.dp))
                    Text(text, style = MaterialTheme.typography.titleSmall, color = color)
                }
            }
        )
    }
}