package com.mymesag.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** numbered=false 的分组里条目之间没有先后顺序，用小圆点而不是序号。 */
private data class TutorialSection(val title: String, val numbered: Boolean = true, val steps: List<String>)

private val TUTORIAL_INTRO = listOf(
    "一共有两类方式，你可以选择其一或者全部配置：",
    "自服务同步（需要自建 MQTT 服务器）或第三方转发（无需自建服务器，使用第三方平台）"
)

private val TUTORIAL_SECTIONS = listOf(
    TutorialSection(
        "选择 自服务同步页",
        steps = listOf(
            "在「连接参数」填写服务器并连接",
            "在「扫码配对新设备」两台设备互相扫码",
            "在「本机角色」控制发送 / 接收方向"
        )
    ),
    TutorialSection(
        "选择 第三方转发页",
        steps = listOf(
            "选择第三方平台，根据内部步骤填写完对应内容后点「发送测试消息」",
            "选择需要同步信息的应用，可单独设置，但前提是在通用化设置页中的应用已开启",
            "打开「启用此渠道」才会转发真实通知（测试消息不受该限制）"
        )
    ),
    TutorialSection(
        "通用化设置(打开 设置页)",
        numbered = false,
        steps = listOf(
            "在「应用选择」勾选要同步的应用，名单外的应用不会同步",
            "在「设置 › 后台运行」授予电池优化白名单和自启动"
        )
    )
)

/**
 * 顶部停靠的教程面板：占布局空间而非浮层，面板多高，下方界面就从多高开始，
 * 任何高度都不遮挡内容。底边拖拽实时调整高度，✕ 或返回键收起。
 * 高度状态由调用方持有，收起再展开时保留上次尺寸。
 */
@Composable
fun TutorialPanel(
    height: Dp,
    maxHeight: Dp,
    onHeightChange: (Dp) -> Unit,
    onClose: () -> Unit
) {
    val density = LocalDensity.current
    val minPanel = 148.dp
    val maxLimitDp = maxHeight.coerceAtLeast(minPanel)
    val panelHeight = height.coerceIn(minPanel, maxLimitDp)

    val currentHeight by rememberUpdatedState(panelHeight)
    val minLimit by rememberUpdatedState(minPanel)
    val maxLimit by rememberUpdatedState(maxLimitDp)
    val applyHeight by rememberUpdatedState(onHeightChange)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(panelHeight)
            .background(MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(start = 14.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "使用教程",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    "上下拖动显示完整内容",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onClose) {
                Icon(AppIcons.Clear, contentDescription = "关闭教程")
            }
        }

        FDivider()

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(14.dp)
        ) {
            TUTORIAL_INTRO.forEach { line ->
                Text(
                    line,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
            TUTORIAL_SECTIONS.forEach { section ->
                TutorialSectionHeader(section.title)
                section.steps.forEachIndexed { index, step ->
                    TutorialStep(if (section.numbered) "${index + 1}" else null, step)
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "右上角 ✕ 或返回键可收起。展开期间仍可操作下方界面",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        FDivider()

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 34.dp)
                .pointerInput(Unit) {
                    detectVerticalDragGestures { change, dragAmount ->
                        change.consume()
                        val delta = with(density) { dragAmount.toDp() }
                        applyHeight((currentHeight + delta).coerceIn(minLimit, maxLimit))
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .width(36.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurfaceVariant)
            )
        }
    }
}

@Composable
private fun TutorialSectionHeader(title: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(MaterialTheme.colorScheme.outlineVariant)
        )
    }
}

@Composable
private fun TutorialStep(num: String?, text: String) {
    Row(
        modifier = Modifier.padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(20.dp),
            contentAlignment = Alignment.Center
        ) {
            if (num != null) {
                Surface(
                    shape = MaterialTheme.shapes.extraSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Text(
                            num,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurfaceVariant)
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}