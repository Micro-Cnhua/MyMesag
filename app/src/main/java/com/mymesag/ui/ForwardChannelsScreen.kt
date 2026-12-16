package com.mymesag.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mymesag.data.MqttConfigStore
import com.mymesag.forward.ForwardPreset
import com.mymesag.forward.ForwardRecord
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ForwardChannelsScreen(
    onOpenChannel: (String) -> Unit,
    onOpenTutorial: () -> Unit,
    viewModel: ForwardChannelsViewModel = viewModel()
) {
    val channels by viewModel.channels.collectAsState()
    val records by viewModel.records.collectAsState()
    val dropped by viewModel.dropped.collectAsState()

    LaunchedEffect(Unit) { viewModel.loadDeviceTag() }

    FPage {
        FPageHeader(
            title = "第三方转发",
            subtitle = "第三方平台 · 使用第三方服务，内容不加密",
            action = { FButton(text = "使用教程", onClick = onOpenTutorial, icon = AppIcons.MenuBook) }
        )

        FNotice(
            title = "隐私提醒",
            text = "开启后通知内容会明文经第三方服务器投递，设备间的端到端加密在这条路径上不再生效。" +
                "请只使用你自己信任的服务。凭据保存在本机密钥库，不参与配对、不会同步给其他设备。",
            tone = FNoticeTone.WARN,
            icon = AppIcons.Warning
        )

        FNotice(
            title = "和自服务同步的关系",
            text = "这是一条区分于自服务同步的转发渠道，两者之间独立" +
                "只转发本机采集的通知，其他设备接收同步信息需要打开对应第三方平台查看。",
            icon = AppIcons.CloudQueue
        )

        FSection("消息头")

        OutlinedTextField(
            value = viewModel.deviceTag,
            onValueChange = { viewModel.updateDeviceTag(it) },
            label = { Text("设备标签（不超过${MqttConfigStore.DEVICE_TAG_MAX}位英文/数字）") },
            supportingText = {
                Text(
                    "转发标题形如「12-14 20:31 · [Phone001] 微信 · 张三」，时间取通知到达本机的时刻。" +
                        "多台设备都开转发时靠标签区分来源；这个标签只用于转发，与自服务同步的标签各自独立，留空则只显示时间。"
                )
            },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth()
        )

        FSection("接收平台")

        viewModel.presets.forEach { preset ->
            val cfg = channels.firstOrNull { it.id == preset.id }
            ChannelCard(
                preset = preset,
                enabled = cfg?.enabled ?: false,
                configured = cfg != null,
                last = viewModel.lastRecordOf(preset.id),
                onToggle = { viewModel.setEnabled(preset.id, it) },
                onOpen = { onOpenChannel(preset.id) }
            )
        }

        if (dropped > 0) {
            FNotice(
                text = "队列已满，累计丢弃 $dropped 条待转发通知",
                tone = FNoticeTone.ERROR,
                icon = AppIcons.Error
            )
        }

        if (records.isNotEmpty()) {
            FSection("发送记录")
            FCard {
                records.take(10).forEachIndexed { index, r ->
                    if (index > 0) FDivider()
                    RecordRow(r)
                }
            }
        }

        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun ChannelCard(
    preset: ForwardPreset,
    enabled: Boolean,
    configured: Boolean,
    last: ForwardRecord?,
    onToggle: (Boolean) -> Unit,
    onOpen: () -> Unit
) {
    FCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpen),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    presetIcon(preset.id),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(preset.title, style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        preset.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        when {
                            !configured -> "未配置，点击填写密钥"
                            last == null -> "已配置，尚未发送"
                            else -> "${formatTime(last.ts)} · ${if (last.ok) "成功" else "失败"} · ${last.detail}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        // 成功详情现在带响应体，可能很长；完整内容在下方「发送记录」里看
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = if (last != null && !last.ok) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            FSwitch(checked = enabled, onCheckedChange = onToggle)
        }
    }
}

@Composable
private fun RecordRow(r: ForwardRecord) {
    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FStatusDot(ok = r.ok)
            Spacer(Modifier.width(8.dp))
            Text(
                if (r.ok) "成功" else "失败",
                style = MaterialTheme.typography.labelMedium,
                color = if (r.ok) LocalStatusColors.current.ok else MaterialTheme.colorScheme.error
            )
            Spacer(Modifier.width(8.dp))
            FMeta("${presetTitle(r.channelId)} · ${formatTime(r.ts)}")
        }
        if (r.title.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                r.title,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            r.detail,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun presetTitle(id: String): String =
    com.mymesag.forward.ForwardPresets.byId(id)?.title ?: id

private fun presetIcon(id: String): ImageVector = when (id) {
    "bark" -> AppIcons.Devices
    "pushplus" -> AppIcons.Chat
    "wxpusher" -> AppIcons.Notifications
    "dingtalk" -> AppIcons.Subscriptions
    "wecom" -> AppIcons.Groups
    "feishu" -> AppIcons.Send
    "email" -> AppIcons.Email
    else -> AppIcons.CloudUpload
}

private fun formatTime(ts: Long): String =
    SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(ts))