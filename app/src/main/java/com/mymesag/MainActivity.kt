package com.mymesag

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.mymesag.data.MqttAutoConnect
import com.mymesag.ui.AppIcons
import com.mymesag.ui.AppSelectScreen
import com.mymesag.ui.FBottomBar
import com.mymesag.ui.FNavItem
import com.mymesag.ui.ForwardChannelScreen
import com.mymesag.ui.ForwardChannelsScreen
import com.mymesag.ui.HomeScreen
import com.mymesag.ui.MqttTestScreen
import com.mymesag.ui.MyMesagTheme
import com.mymesag.ui.PairScreen
import com.mymesag.ui.SettingsScreen
import com.mymesag.ui.SyncScreen
import com.mymesag.ui.TutorialPanel
import com.mymesag.ui.UserManualScreen
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestRuntimePermissions()
        setContent {
            val themeMode by com.mymesag.ui.ThemeManager.themeMode.collectAsState()
            MyMesagTheme(themeMode = themeMode) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    var screen by remember { mutableStateOf(Screen.TABS) }
                    var tab by remember { mutableStateOf(MainTab.HOME) }
                    var forwardChannelId by remember { mutableStateOf("") }
                    var showTutorial by remember { mutableStateOf(false) }
                    var tutorialHeight by remember { mutableStateOf(340.dp) }

                    BackHandler(enabled = showTutorial || screen != Screen.TABS || tab != MainTab.HOME) {
                        when {
                            showTutorial -> showTutorial = false
                            screen != Screen.TABS -> screen = Screen.TABS
                            else -> tab = MainTab.HOME
                        }
                    }

                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.statusBars)
                    ) {
                        val maxPanel = maxHeight * 0.7f
                        Column(modifier = Modifier.fillMaxSize()) {
                            if (showTutorial) {
                                TutorialPanel(
                                    height = tutorialHeight,
                                    maxHeight = maxPanel,
                                    onHeightChange = { tutorialHeight = it },
                                    onClose = { showTutorial = false }
                                )
                            }
                            Box(modifier = Modifier.weight(1f)) {
                                when (screen) {
                                    Screen.TABS -> Scaffold(
                                        // 状态栏内边距已由外层统一处理，这里只保留底部，避免重复留白
                                        contentWindowInsets = WindowInsets.systemBars.only(WindowInsetsSides.Bottom),
                                        bottomBar = {
                                            FBottomBar(
                                                items = listOf(
                                                    FNavItem(AppIcons.Home, "首页"),
                                                    FNavItem(AppIcons.Cloud, "自服务同步"),
                                                    FNavItem(AppIcons.Send, "第三方转发"),
                                                    FNavItem(AppIcons.Settings, "设置")
                                                ),
                                                selectedIndex = tab.ordinal,
                                                onSelect = { tab = MainTab.entries[it] }
                                            )
                                        }
                                    ) { padding ->
                                        Box(modifier = Modifier.padding(padding)) {
                                            when (tab) {
                                                MainTab.HOME -> HomeScreen(
                                                    onOpenSync = { tab = MainTab.SYNC },
                                                    onOpenForward = { tab = MainTab.FORWARD },
                                                    onOpenApps = { screen = Screen.APPS },
                                                    onOpenMqtt = { screen = Screen.MQTT },
                                                    onOpenPair = { screen = Screen.PAIR },
                                                    onOpenTutorial = { showTutorial = true }
                                                )
                                                MainTab.SYNC -> SyncScreen(
                                                    onOpenMqtt = { screen = Screen.MQTT },
                                                    onOpenPair = { screen = Screen.PAIR },
                                                    onOpenTutorial = { showTutorial = true }
                                                )
                                                MainTab.FORWARD -> ForwardChannelsScreen(
                                                    onOpenChannel = { id ->
                                                        forwardChannelId = id
                                                        screen = Screen.FORWARD_CHANNEL
                                                    },
                                                    onOpenTutorial = { showTutorial = true }
                                                )
                                                MainTab.SETTINGS -> SettingsScreen(
                                                    onOpenApps = { screen = Screen.APPS },
                                                    onOpenManual = { screen = Screen.MANUAL },
                                                    onOpenTutorial = { showTutorial = true }
                                                )
                                            }
                                        }
                                    }
                                    Screen.APPS -> AppSelectScreen(onBack = { screen = Screen.TABS })
                                    Screen.MQTT -> MqttTestScreen(onBack = { screen = Screen.TABS })
                                    Screen.PAIR -> PairScreen(onBack = { screen = Screen.TABS })
                                    Screen.MANUAL -> UserManualScreen(onBack = { screen = Screen.TABS })
                                    Screen.FORWARD_CHANNEL -> ForwardChannelScreen(
                                        channelId = forwardChannelId,
                                        onBack = { screen = Screen.TABS }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // 回前台兜底：无论进程/前台服务是否重建，打开 App 即确保 MQTT 已连接（已连接则直接返回）。
        val app = application as MyMesagApp
        lifecycleScope.launch { MqttAutoConnect.ensureConnected(app) }
    }

    private fun requestRuntimePermissions() {
        val permissions = mutableListOf<String>()
        fun need(p: String) =
            ContextCompat.checkSelfPermission(this, p) != PackageManager.PERMISSION_GRANTED

        if (need(Manifest.permission.READ_PHONE_STATE)) permissions.add(Manifest.permission.READ_PHONE_STATE)
        if (need(Manifest.permission.READ_CONTACTS)) permissions.add(Manifest.permission.READ_CONTACTS)
        if (Build.VERSION.SDK_INT >= 33 && need(Manifest.permission.POST_NOTIFICATIONS)) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (permissions.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, permissions.toTypedArray(), 1)
        }
    }
}

private enum class Screen { TABS, APPS, MQTT, PAIR, MANUAL, FORWARD_CHANNEL }
private enum class MainTab { HOME, SYNC, FORWARD, SETTINGS }