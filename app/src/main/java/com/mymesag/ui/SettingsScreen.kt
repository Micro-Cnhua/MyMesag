package com.mymesag.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mymesag.notification.KeepAliveGuide
import com.mymesag.notification.NotificationAccess
import com.mymesag.notification.RomCompatibility

@Composable
fun SettingsScreen(
    onOpenApps: () -> Unit,
    onOpenManual: () -> Unit,
    onOpenTutorial: () -> Unit,
    viewModel: AppSelectViewModel = viewModel(),
    updateViewModel: UpdateViewModel = viewModel()
) {
    val context = LocalContext.current
    val syncVerification by viewModel.syncVerification.collectAsState()
    var showVerifyWarning by remember { mutableStateOf(false) }

    val themeMode by ThemeManager.themeMode.collectAsState()
    val romType = remember { RomCompatibility.detectRomType().name }
    val romInstructions = remember { RomCompatibility.getKeepAliveInstructions(context) }
    val romWarning = remember { RomCompatibility.getRomSpecificWarnings() }

    FPage {
        FPageHeader(
            title = "设置",
            subtitle = "同步范围、后台运行与帮助",
            action = { FButton(text = "使用教程", onClick = onOpenTutorial, icon = AppIcons.MenuBook) }
        )

        FSection("同步范围")

        FCard {
            FRow(
                title = "应用选择",
                desc = "自服务同步和第三方转发共用该名单",
                icon = AppIcons.ListAlt,
                onClick = onOpenApps
            )
            FDivider()
            FRow(
                title = "同步验证码短信",
                desc = "默认关闭。开启后验证码也会同步",
                icon = AppIcons.Chat,
                trailing = {
                    FSwitch(checked = syncVerification, onCheckedChange = { checked ->
                        if (checked && !syncVerification) {
                            showVerifyWarning = true
                        } else {
                            viewModel.setSyncVerification(checked)
                        }
                    })
                }
            )
        }

        FSection("权限")

        FCard {
            FRow(
                title = "通知使用权",
                desc = "允许本应用读取其他应用的通知",
                icon = AppIcons.Notifications,
                onClick = { NotificationAccess.openSettings(context) }
            )
            FDivider()
            FRow(
                title = "通知权限",
                desc = "允许本应用自己弹出通知",
                icon = AppIcons.Settings,
                onClick = { NotificationAccess.openAppInfo(context) }
            )
        }

        FSection("后台运行")

        FCard {
            FRow(
                title = "电池优化白名单",
                desc = "息屏后仍能保持连接",
                icon = AppIcons.BatteryFull,
                onClick = { context.startActivity(KeepAliveGuide.batteryOptimizationIntent(context)) }
            )
            FDivider()
            FRow(
                title = "自启动设置",
                desc = "重启手机后自动恢复同步",
                icon = AppIcons.PowerSettingsNew,
                onClick = { context.startActivity(KeepAliveGuide.autoStartIntent(context)) }
            )
        }

        if (romWarning != null) {
            FNotice(
                title = "系统注意事项",
                text = romWarning,
                tone = FNoticeTone.ERROR,
                icon = AppIcons.Warning
            )
        }

        FNotice(
            title = "$romType 保活指南",
            text = romInstructions,
            tone = FNoticeTone.WARN
        )

        FSection("外观")

        FCard {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    "切换浅色 / 深色，或跟随系统自动切换",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FChip(themeMode == ThemeMode.SYSTEM, "跟随系统") { ThemeManager.setThemeMode(ThemeMode.SYSTEM) }
                    FChip(themeMode == ThemeMode.LIGHT, "浅色") { ThemeManager.setThemeMode(ThemeMode.LIGHT) }
                    FChip(themeMode == ThemeMode.DARK, "深色") { ThemeManager.setThemeMode(ThemeMode.DARK) }
                }
            }
        }

        FSection("帮助")

        FCard(onClick = onOpenManual) {
            FRow(
                title = "额外帮助",
                desc = "查看在线额外帮助",
                icon = AppIcons.MenuBook
            )
        }

        FSection("关于")

        FCard {
            FRow(
                title = "MyMesag",
                desc = "把通知送到你需要的地方",
                icon = AppIcons.Info,
                trailing = { FMeta("v${updateViewModel.currentVersion}") }
            )
        }

        Spacer(Modifier.height(4.dp))
    }

    if (showVerifyWarning) {
        AlertDialog(
            onDismissRequest = { showVerifyWarning = false },
            title = { Text("风险警告") },
            text = {
                Text(
                    "同步验证码短信会通过网络传输验证码内容，存在验证码被窃取、账号被盗用的风险。\n\n" +
                        "开启后将同时打开「发送通知」并启用「短信」应用同步。\n\n" +
                        "请务必确保你连接的 MQTT 服务器是你自己信任、可控的服务器，否则验证码可能被第三方截获。"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showVerifyWarning = false
                        viewModel.setSyncVerification(true)
                        viewModel.setSyncSendEnabled(true)
                        viewModel.enableSmsApps()
                    }
                ) { Text("我已了解风险，开启") }
            },
            dismissButton = {
                TextButton(onClick = { showVerifyWarning = false }) { Text("取消") }
            }
        )
    }
}