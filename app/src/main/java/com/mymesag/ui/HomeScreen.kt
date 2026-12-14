package com.mymesag.ui

import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mymesag.MyMesagApp
import com.mymesag.data.MqttAutoConnect
import com.mymesag.data.MqttConnection
import com.mymesag.network.MqttConfig
import com.mymesag.network.MqttState
import com.mymesag.notification.NotificationAccess
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar

@Composable
fun HomeScreen(
    onOpenSync: () -> Unit,
    onOpenForward: () -> Unit,
    onOpenApps: () -> Unit,
    onOpenMqtt: () -> Unit,
    onOpenPair: () -> Unit,
    onOpenTutorial: () -> Unit,
    updateViewModel: UpdateViewModel = viewModel(),
    forwardViewModel: ForwardChannelsViewModel = viewModel()
) {
    val context = LocalContext.current
    val app = context.applicationContext as MyMesagApp
    val scope = remember { CoroutineScope(SupervisorJob() + Dispatchers.Main) }
    val status = LocalStatusColors.current

    val update by updateViewModel.update.collectAsState()

    var mqttState by remember { mutableStateOf(MqttConnection.manager.state.value) }
    var notificationAccess by remember { mutableStateOf(false) }
    var pairedDevices by remember { mutableStateOf(0) }
    var savedBroker by remember { mutableStateOf<String?>(null) }
    var keepAlive by remember { mutableStateOf(120) }

    val channels by forwardViewModel.channels.collectAsState()
    val records by forwardViewModel.records.collectAsState()
    val dropped by forwardViewModel.dropped.collectAsState()
    val testing by forwardViewModel.testing.collectAsState()
    val testSummary by forwardViewModel.testSummary.collectAsState()

    LaunchedEffect(testSummary) {
        testSummary?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            forwardViewModel.clearTestSummary()
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                mqttState = MqttConnection.manager.state.value
                notificationAccess = NotificationAccess.isGranted(context)
                scope.launch {
                    pairedDevices = app.pairingManager.pairedDeviceIds().size
                    savedBroker = app.mqttConfigStore.savedBrokerUrl()
                    keepAlive = app.mqttConfigStore.savedKeepAlive()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(Unit) {
        val job = scope.launch {
            MqttConnection.manager.state.collect { mqttState = it }
        }
        onDispose { job.cancel() }
    }

    val connected = mqttState == MqttState.CONNECTED
    val syncColor = when (mqttState) {
        MqttState.CONNECTED -> status.ok
        MqttState.CONNECTING, MqttState.RECONNECTING -> status.warn
        else -> MaterialTheme.colorScheme.error
    }
    val syncLabel = when (mqttState) {
        MqttState.CONNECTED -> "已连接"
        MqttState.CONNECTING -> "连接中"
        MqttState.RECONNECTING -> "重连中"
        MqttState.DISCONNECTED -> "未连接"
        MqttState.ERROR -> "错误"
    }

    val enabledChannels = channels.count { it.enabled }
    val totalChannels = forwardViewModel.presets.size
    val dayStart = remember(records) { startOfToday() }
    val today = records.filter { it.ts >= dayStart }
    val todayFailed = today.count { !it.ok }
    val forwardColor = when {
        enabledChannels == 0 -> MaterialTheme.colorScheme.onSurfaceVariant
        todayFailed > 0 || dropped > 0 -> status.warn
        else -> status.ok
    }
    val forwardLabel = when {
        enabledChannels == 0 -> "未启用"
        todayFailed > 0 || dropped > 0 -> "有失败"
        else -> "$enabledChannels 个启用"
    }

    val reconnect: () -> Unit = {
        scope.launch {
            val broker = app.mqttConfigStore.savedBrokerUrl()
            val clientId = app.mqttConfigStore.savedClientId()
            val username = app.mqttConfigStore.savedUsername()
            val password = app.mqttConfigStore.savedPassword()
            // 先校验再断开，避免拒绝后把用户留在离线状态
            if (broker != null && MqttAutoConnect.credentialsExposed(broker, username, password)) {
                Toast.makeText(
                    context, "明文连接会泄露账号密码，请改用 ssl:// 地址",
                    Toast.LENGTH_LONG
                ).show()
                return@launch
            }
            MqttConnection.manager.disconnect()
            delay(500)
            val caCertPem = app.mqttConfigStore.savedCaCertPem()
            val keep = app.mqttConfigStore.savedKeepAlive()
            if (!broker.isNullOrBlank() && !clientId.isNullOrBlank()) {
                MqttConnection.manager.connect(
                    MqttConfig(
                        brokerUrl = broker,
                        clientId = clientId,
                        username = username,
                        password = password,
                        keepAliveSeconds = keep,
                        caCertPem = caCertPem
                    )
                )
            }
        }
    }

    val rebind: () -> Unit = {
        val intent = android.content.Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        Toast.makeText(
            context,
            "请在通知使用权设置中：先关闭 MyMesag，等待 3 秒，再重新开启",
            Toast.LENGTH_LONG
        ).show()
    }

    FPage {
        FPageHeader(
            title = "MyMesag",
            subtitle = "把消息送到你需要的地方",
            meta = "v${updateViewModel.currentVersion}",
            action = { FButton(text = "使用教程", onClick = onOpenTutorial, icon = AppIcons.MenuBook) }
        )

        update?.let { info ->
            FCard(onClick = { updateViewModel.openRelease(context, info.url) }) {
                FRow(
                    title = "发现新版本 ${info.tagName}",
                    desc = "点击前往下载最新版本",
                    icon = AppIcons.SystemUpdate,
                    trailing = { Icon(AppIcons.ChevronRight, null, modifier = Modifier.size(18.dp)) }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            RouteCard(
                modifier = Modifier.weight(1f),
                name = "自服务同步",
                kind = "自服务",
                desc = "自建服务器\n消息先加密再转发",
                icon = AppIcons.Cloud,
                dotColor = syncColor,
                statusText = syncLabel,
                statusColor = syncColor,
                meta = "$pairedDevices 台配对 · ${keepAlive}s",
                onClick = onOpenSync
            )
            RouteCard(
                modifier = Modifier.weight(1f),
                name = "第三方转发",
                kind = "第三方",
                desc = "第三方平台\n内容不加密",
                icon = AppIcons.Send,
                dotColor = forwardColor,
                statusText = forwardLabel,
                statusColor = forwardColor,
                meta = "今日 ${today.size} 条 · 失败 $todayFailed",
                onClick = onOpenForward
            )
        }

        FSection("通用化设置")

        FCard {
            FRow(
                title = "应用选择",
                desc = "选择你需要同步给其他设备的应用",
                icon = AppIcons.ListAlt,
                onClick = onOpenApps,
                trailing = {
                    Icon(
                        AppIcons.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            )
            FDivider()
            FRow(
                title = "通知使用权",
                desc = if (notificationAccess) "已授予，可采集本机通知" else "未授予，无法采集本机通知",
                icon = if (notificationAccess) AppIcons.Notifications else AppIcons.NotificationsOff,
                onClick = { NotificationAccess.openSettings(context) },
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FStatusDot(ok = notificationAccess)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (notificationAccess) "已开启" else "未开启",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (notificationAccess) status.ok
                            else MaterialTheme.colorScheme.error
                        )
                    }
                }
            )
            FDivider()
            FRow(
                title = "重新开关通知监听器",
                desc = "当本机通知无法被截取时，请点击此处",
                icon = AppIcons.Refresh,
                onClick = rebind
            )
        }

        FSection("运行状态")

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                ColumnHead("自服务同步", syncColor)
                FCard {
                    FMiniRow(
                        label = "MQTT 连接",
                        value = syncLabel,
                        valueColor = syncColor,
                        onClick = onOpenMqtt
                    )
                    FDivider()
                    FMiniRow(
                        label = "配对设备",
                        value = "$pairedDevices 台",
                        valueColor = if (pairedDevices > 0) null else MaterialTheme.colorScheme.error,
                        onClick = onOpenPair
                    )
                    FDivider()
                    FMiniRow(
                        label = "服务器",
                        value = shortBroker(savedBroker),
                        onClick = onOpenMqtt
                    )
                    FDivider()
                    FMiniRow(
                        label = "心跳间隔",
                        value = "$keepAlive 秒",
                        onClick = onOpenSync
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                ColumnHead("第三方转发", forwardColor)
                FCard {
                    FMiniRow(
                        label = "启用渠道",
                        value = "$enabledChannels / $totalChannels",
                        valueColor = if (enabledChannels > 0) null else MaterialTheme.colorScheme.error,
                        onClick = onOpenForward
                    )
                    FDivider()
                    FMiniRow(
                        label = "今日发送",
                        value = "${today.size} 条",
                        onClick = onOpenForward
                    )
                    FDivider()
                    FMiniRow(
                        label = "最近失败",
                        value = if (todayFailed > 0) "$todayFailed 条" else "无",
                        valueColor = if (todayFailed > 0) status.warn else status.ok,
                        onClick = onOpenForward
                    )
                    FDivider()
                    FMiniRow(
                        label = "队列丢弃",
                        value = "$dropped 条",
                        valueColor = if (dropped > 0) MaterialTheme.colorScheme.error else null,
                        onClick = onOpenForward
                    )
                }
            }
        }

        FSection("排查问题")

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                ColumnHead("自服务同步")
                FCard {
                    FMiniRow(label = "重连 MQTT 服务器", value = "重连", onClick = reconnect)
                    FDivider()
                    FMiniRow(label = "检查配对与密钥", value = "核对", onClick = onOpenPair)
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                ColumnHead("第三方转发")
                FCard {
                    FMiniRow(
                        label = "逐个发送测试消息",
                        value = if (testing) "测试中" else "$enabledChannels 个",
                        onClick = { forwardViewModel.testAll() }
                    )
                    FDivider()
                    FMiniRow(
                        label = "查看发送记录",
                        value = "${records.size} 条",
                        onClick = onOpenForward
                    )
                }
            }
        }

        if (!notificationAccess) {
            FNotice(
                title = "通知使用权未授予",
                text = "请先在上方「通用化设置」里开启通知使用权。",
                tone = FNoticeTone.ERROR,
                icon = AppIcons.Warning
            )
        }

        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun RouteCard(
    name: String,
    kind: String,
    desc: String,
    icon: ImageVector,
    dotColor: Color,
    statusText: String,
    statusColor: Color,
    meta: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FCard(onClick = onClick, modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.weight(1f))
                Text(
                    kind,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(3.dp))
            Text(
                desc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                FStatusDot(color = dotColor)
                Spacer(Modifier.width(6.dp))
                Text(statusText, style = MaterialTheme.typography.labelSmall, color = statusColor)
            }
            Spacer(Modifier.height(8.dp))
            FDivider()
            Spacer(Modifier.height(6.dp))
            Text(
                meta,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ColumnHead(text: String, dotColor: Color? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 2.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (dotColor != null) {
            FStatusDot(color = dotColor)
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun startOfToday(): Long {
    val c = Calendar.getInstance()
    c.set(Calendar.HOUR_OF_DAY, 0)
    c.set(Calendar.MINUTE, 0)
    c.set(Calendar.SECOND, 0)
    c.set(Calendar.MILLISECOND, 0)
    return c.timeInMillis
}

/** 分栏宽度有限，长域名折成「前4…后4:端口」，完整地址在连接参数页。 */
private fun shortBroker(url: String?): String {
    if (url.isNullOrBlank()) return "未配置"
    val rest = url.substringAfter("://", url)
    val host = rest.substringBefore(':').substringBefore('/')
    val port = rest.substringAfterLast(':', "")
    val short = if (host.length > 8) host.take(4) + "…" + host.takeLast(4) else host
    return if (port.isNotEmpty() && port.all { it.isDigit() }) "$short:$port" else short
}