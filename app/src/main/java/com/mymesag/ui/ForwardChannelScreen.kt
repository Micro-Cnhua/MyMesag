package com.mymesag.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun ForwardChannelScreen(
    channelId: String,
    onBack: () -> Unit,
    viewModel: ForwardChannelViewModel = viewModel()
) {
    LaunchedEffect(channelId) { viewModel.load(channelId) }
    val edit by viewModel.edit.collectAsState()
    val appList by viewModel.appList.collectAsState()
    val query by viewModel.searchQuery.collectAsState()
    var showVerifyWarning by remember { mutableStateOf(false) }
    var limitText by remember { mutableStateOf("") }

    LaunchedEffect(edit?.config?.id) {
        limitText = (edit?.config?.dailyLimit ?: 0).toString()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        FDetailHeader(edit?.preset?.title ?: "转发渠道", onBack)

        val e = edit
        if (e == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Column
        }

        val cfg = e.config
        val followGlobal = cfg.useGlobalApps

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                FCard {
                    FRow(
                        title = "启用此渠道",
                        desc = "今日已发送 ${e.todayCount} 条" +
                            if (cfg.dailyLimit > 0) " / 上限 ${cfg.dailyLimit} 条" else "",
                        trailing = {
                            FSwitch(cfg.enabled) { viewModel.setEnabled(it) }
                        }
                    )
                }
            }

            item { FSection("第 1 步 · 填写密钥") }
            items(e.preset.secrets, key = { it.key }) { field ->
                OutlinedTextField(
                    value = e.secrets[field.key].orEmpty(),
                    onValueChange = { viewModel.setSecret(field.key, it) },
                    label = { Text(field.label + if (field.required) " *" else "") },
                    supportingText = { Text(field.hint) },
                    visualTransformation = if (field.masked) PasswordVisualTransformation()
                    else VisualTransformation.None,
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (e.preset.options.isNotEmpty()) {
                item { FSection("第 2 步 · 可选设置") }
                items(e.preset.options, key = { it.key }) { opt ->
                    if (opt.choices.isNotEmpty()) {
                        FCard {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(opt.label, style = MaterialTheme.typography.bodyLarge)
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    opt.choices.forEach { c ->
                                        FChip(
                                            selected = (cfg.options[opt.key] ?: opt.default) == c,
                                            label = c
                                        ) { viewModel.setOption(opt.key, c) }
                                    }
                                }
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = cfg.options[opt.key] ?: opt.default,
                            onValueChange = { viewModel.setOption(opt.key, it) },
                            label = { Text(opt.label) },
                            supportingText = { Text(opt.hint) },
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            item { FSection("第 3 步 · 投递控制") }

            item {
                FCard {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("合并窗口", style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "同一应用在窗口内的多条通知合并成一条投递可省额度",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0, 5, 10, 30).forEach { s ->
                                FChip(
                                    selected = cfg.mergeSeconds == s,
                                    label = if (s == 0) "不合并" else "${s}秒"
                                ) { viewModel.setMergeSeconds(s) }
                            }
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = limitText,
                    onValueChange = {
                        limitText = it.filter { c -> c.isDigit() }.take(6)
                        viewModel.setDailyLimit(limitText.toIntOrNull() ?: 0)
                    },
                    label = { Text("每日上限（0 = 不限）") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                FCard {
                    FRow(
                        title = "转发验证码短信",
                        desc = "默认关闭。还需在「设置 › 同步范围」里全局开启验证码同步才会生效",
                        trailing = {
                            FSwitch(
                                checked = cfg.includeVerification,
                                onCheckedChange = { checked ->
                                    if (checked) showVerifyWarning = true
                                    else viewModel.setIncludeVerification(false)
                                }
                            )
                        }
                    )
                }
            }

            item { FSection("应用范围") }

            item {
                FCard {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("选择方式", style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            if (followGlobal) "跟随「应用选择」页的名单，全局开启的应用都会转发"
                            else "只转发下面勾选的应用；全不选则一条都不发",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FChip(selected = followGlobal, label = "跟随全局应用选择") {
                                viewModel.setFollowGlobal(true)
                            }
                            FChip(selected = !followGlobal, label = "单独选择") {
                                viewModel.setFollowGlobal(false)
                            }
                        }
                    }
                }
            }

            if (!followGlobal) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FButton(
                            text = "全选",
                            onClick = { viewModel.selectAllApps() },
                            modifier = Modifier.weight(1f)
                        )
                        FButton(
                            text = "反选",
                            onClick = { viewModel.invertApps() },
                            modifier = Modifier.weight(1f)
                        )
                        FButton(
                            text = "清空",
                            onClick = { viewModel.clearApps() },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item {
                    FMeta("已选 ${cfg.apps.size} 个应用 · 全局未开启的应用即使勾选也不会转发")
                }
                item {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { viewModel.setQuery(it) },
                        placeholder = { Text("搜索应用名或包名") },
                        leadingIcon = { Icon(AppIcons.Search, contentDescription = null) },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    FCard {
                        Column {
                            appList.forEachIndexed { index, app ->
                                if (index > 0) FDivider()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = app.pkg in cfg.apps,
                                        onCheckedChange = { viewModel.toggleApp(app.pkg, it) },
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = MaterialTheme.colorScheme.primary,
                                            checkmarkColor = MaterialTheme.colorScheme.onPrimary
                                        )
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(app.appName, style = MaterialTheme.typography.bodyMedium)
                                        FMeta(app.pkg)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    FButton(
                        text = "保存",
                        onClick = { viewModel.save() },
                        filled = true,
                        enabled = !e.busy,
                        modifier = Modifier.weight(1f)
                    )
                    FButton(
                        text = if (e.busy) "处理中…" else "发送测试消息",
                        onClick = { viewModel.test() },
                        enabled = !e.busy,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (e.message != null) {
                item {
                    Text(
                        e.message!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (e.message == "已保存") LocalStatusColors.current.ok
                        else MaterialTheme.colorScheme.error
                    )
                }
            }

            val result = e.testResult
            if (result != null) {
                item {
                    FCard {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                FStatusDot(ok = result.ok)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    if (result.ok) "测试消息已发送" else "测试发送失败",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (result.ok) LocalStatusColors.current.ok
                                    else MaterialTheme.colorScheme.error
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                result.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (showVerifyWarning) {
        AlertDialog(
            onDismissRequest = { showVerifyWarning = false },
            title = { Text("风险警告") },
            text = {
                Text(
                    "转发验证码会把验证码内容明文交给第三方服务器，存在被窃取、账号被盗用的风险，" +
                        "且这条路径不受设备间端到端加密保护。\n\n" +
                        "请确认你使用的接收服务是你自己信任、可控的。"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showVerifyWarning = false
                        viewModel.setIncludeVerification(true)
                    }
                ) { Text("我已了解风险，开启") }
            },
            dismissButton = {
                TextButton(onClick = { showVerifyWarning = false }) { Text("取消") }
            }
        )
    }
}