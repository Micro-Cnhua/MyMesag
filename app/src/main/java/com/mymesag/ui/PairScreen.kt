package com.mymesag.ui

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.mymesag.data.MqttConnection
import com.mymesag.network.MqttState

@Composable
fun PairScreen(onBack: () -> Unit, viewModel: PairingViewModel = viewModel()) {
    val scanLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        result.contents?.let { viewModel.onScanned(it) }
    }
    val context = LocalContext.current
    val imageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val bitmap = runCatching {
            context.contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it) }
        }.getOrNull()
        viewModel.onImageResult(bitmap?.let { QrCode.decode(it) })
    }
    val mqttState by MqttConnection.manager.state.collectAsState()
    val mqttConnected = mqttState == MqttState.CONNECTED

    Column(modifier = Modifier.fillMaxSize()) {
        FDetailHeader("设备配对", onBack)

        FPage(modifier = Modifier.weight(1f)) {
            if (!mqttConnected) {
                FNotice(
                    text = "请先连接 MQTT 服务器后再进行设备配对",
                    tone = FNoticeTone.ERROR,
                    icon = AppIcons.CloudOff
                )
            }

            FSection("我的指纹")

            FCard {
                Column(
                    modifier = Modifier.padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        viewModel.myFingerprint,
                        style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))

                    if (viewModel.myQrContent.isNotEmpty()) {
                        val qr = remember(viewModel.myQrContent) { QrCode.encode(viewModel.myQrContent) }
                        Image(
                            bitmap = qr.asImageBitmap(),
                            contentDescription = "配对二维码",
                            modifier = Modifier.size(220.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "让对方扫描此二维码",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            FNotice(
                text = "请勿轻易泄露配对二维码，二维码包含重要配对信息！",
                tone = FNoticeTone.ERROR,
                icon = AppIcons.Warning
            )

            FSection("扫描配对")

            FCard {
                Column(modifier = Modifier.padding(14.dp)) {
                    FButton(
                        text = "扫描对方二维码",
                        onClick = {
                            scanLauncher.launch(ScanOptions().apply {
                                setPrompt("扫描对方二维码")
                            })
                        },
                        filled = true,
                        enabled = mqttConnected,
                        icon = AppIcons.QrCodeScanner,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    FButton(
                        text = "从相册选择二维码图片",
                        onClick = { imageLauncher.launch("image/*") },
                        enabled = mqttConnected,
                        icon = AppIcons.QrCode,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            FNotice(
                text = "如使用图片扫码配对，请在配对成功后将带有配对二维码的截图完全删除，以防止信息泄露！",
                tone = FNoticeTone.WARN
            )

            if (viewModel.peerFingerprint.isNotEmpty()) {
                FSection("对方指纹")
                FCard {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            viewModel.peerFingerprint,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "请人工确认：两侧指纹一致后再继续",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        FButton(
                            text = if (viewModel.paired) "已配对" else "确认配对",
                            onClick = { viewModel.confirmPairing() },
                            filled = true,
                            enabled = mqttConnected && !viewModel.paired,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            if (viewModel.pairedDevices.isNotEmpty()) {
                FSection("已配对设备 (${viewModel.pairedDevices.size})")
                FCard {
                    viewModel.pairedDevices.forEachIndexed { index, info ->
                        if (index > 0) FDivider()
                        FRow(
                            title = info.deviceName,
                            desc = info.deviceId,
                            icon = AppIcons.DevicesOther,
                            trailing = {
                                IconButton(onClick = { viewModel.removeDevice(info.deviceId) }) {
                                    Icon(
                                        AppIcons.Delete,
                                        contentDescription = "移除",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        )
                    }
                    FDivider()
                    Column(modifier = Modifier.padding(14.dp)) {
                        FButton(
                            text = "全量重置",
                            onClick = { viewModel.resetAll() },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            if (viewModel.status.isNotEmpty()) {
                FMeta(viewModel.status)
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}