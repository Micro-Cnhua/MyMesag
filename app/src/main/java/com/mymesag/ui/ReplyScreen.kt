package com.mymesag.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun ReplyScreen(
    replyToId: String,
    pkg: String,
    targetDeviceId: String,
    appName: String,
    originalContent: String,
    markReadMode: Boolean = false,
    onDone: () -> Unit,
    viewModel: ReplyViewModel = viewModel()
) {
    var text by remember { mutableStateOf("") }
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(state) {
        if (state is ReplyUiState.Success) {
            val msg = if (markReadMode) "已标记已读" else "远程回复成功"
            Toast.makeText(context.applicationContext, msg, Toast.LENGTH_SHORT).show()
            onDone()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        FDetailHeader(if (markReadMode) "标记已读 $appName" else "回复 $appName", onDone)

        FPage(modifier = Modifier.weight(1f)) {
            FCard {
                FRow(
                    title = appName,
                    desc = if (markReadMode) "将远程标记对方消息为已读" else "消息将通过本机发送",
                    icon = AppIcons.Chat
                )
            }

            when (val s = state) {
                is ReplyUiState.Sending -> {
                    FCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("发送中，等待对方回执…", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                is ReplyUiState.Failed -> {
                    FNotice(
                        title = "回复失败",
                        text = s.message,
                        tone = FNoticeTone.ERROR,
                        icon = AppIcons.Error
                    )
                }
                else -> Unit
            }

            if (originalContent.isNotBlank()) {
                FCard {
                    Column(modifier = Modifier.padding(14.dp)) {
                        FMeta("对方发来的内容")
                        Spacer(Modifier.height(6.dp))
                        Text(
                            originalContent,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (!markReadMode) {
                FCard {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("回复内容", style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = text,
                            onValueChange = { text = it },
                            placeholder = { Text("输入回复内容") },
                            minLines = 3,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FButton(text = "取消", onClick = onDone, modifier = Modifier.weight(1f))
                if (markReadMode) {
                    FButton(
                        text = if (state is ReplyUiState.Sending) "标记中…" else "标记已读",
                        onClick = { viewModel.markRead(replyToId, pkg, targetDeviceId) },
                        filled = true,
                        enabled = state !is ReplyUiState.Sending,
                        modifier = Modifier.weight(2f)
                    )
                } else {
                    FButton(
                        text = if (state is ReplyUiState.Sending) "发送中…" else "发送",
                        onClick = { viewModel.send(replyToId, pkg, targetDeviceId, text) },
                        filled = true,
                        enabled = text.isNotBlank() && state !is ReplyUiState.Sending,
                        icon = AppIcons.Send,
                        modifier = Modifier.weight(2f)
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}