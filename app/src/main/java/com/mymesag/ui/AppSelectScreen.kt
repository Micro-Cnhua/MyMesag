package com.mymesag.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mymesag.model.AppFilterConfig

private val chineseRegex = Regex("[一-龥]")

private fun sortApps(list: List<AppFilterConfig>): List<AppFilterConfig> =
    list.sortedWith(
        compareByDescending<AppFilterConfig> { chineseRegex.containsMatchIn(it.appName) }
            .thenBy { it.appName.startsWith("com.", ignoreCase = true) }
            .thenBy { it.appName.lowercase() }
    )

@Composable
fun AppSelectScreen(
    onBack: () -> Unit,
    viewModel: AppSelectViewModel = viewModel()
) {
    val apps by viewModel.appList.collectAsState()
    val query by viewModel.query.collectAsState()
    val enabledCount = apps.count { it.enabled }

    val enabledApps = sortApps(apps.filter { it.enabled })
    val disabledApps = sortApps(apps.filter { !it.enabled })

    Column(modifier = Modifier.fillMaxSize()) {
        FDetailHeader("应用选择", onBack)

        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            FMeta("已开启 $enabledCount / ${apps.size} 个应用")
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { viewModel.setQuery(it) },
                placeholder = { Text("搜索应用名或包名") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { viewModel.setQuery("") }) {
                            Icon(AppIcons.Clear, contentDescription = "清除")
                        }
                    }
                },
                leadingIcon = { Icon(AppIcons.Search, contentDescription = null) },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FButton(
                    text = "全选",
                    onClick = { viewModel.selectAll() },
                    modifier = Modifier.weight(1f)
                )
                FButton(
                    text = "反选",
                    onClick = { viewModel.invertSelection() },
                    modifier = Modifier.weight(1f)
                )
                FButton(
                    text = "清空",
                    onClick = { viewModel.clearAll() },
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "自服务同步和第三方转发共用该名单，名单外的应用均不进行转发。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)
        ) {
            if (enabledApps.isNotEmpty()) {
                item(key = "header_enabled") { FSection("已开启同步 (${enabledApps.size})") }
                items(enabledApps, key = { it.pkg }) { app ->
                    AppRow(app) { checked -> viewModel.toggleApp(app.pkg, app.appName, checked) }
                    FDivider()
                }
            }
            if (disabledApps.isNotEmpty()) {
                item(key = "header_disabled") {
                    Spacer(Modifier.height(10.dp))
                    FSection("未开启同步 (${disabledApps.size})")
                }
                items(disabledApps, key = { it.pkg }) { app ->
                    AppRow(app) { checked -> viewModel.toggleApp(app.pkg, app.appName, checked) }
                    FDivider()
                }
            }
        }
    }
}

@Composable
private fun AppRow(app: AppFilterConfig, onToggle: (Boolean) -> Unit) {
    FRow(
        title = app.appName,
        desc = app.pkg,
        icon = if (app.enabled) AppIcons.CheckCircle else AppIcons.List,
        trailing = { FSwitch(checked = app.enabled, onCheckedChange = onToggle) }
    )
}