package com.mymesag.forward

import com.mymesag.util.timeHead
import kotlinx.serialization.Serializable

/**
 * 转发旁路的数据模型。
 *
 * 只携带投递所需的最小字段：不含设备 ID、groupToken、序号、会话密钥等任何同步协议内部字段，
 * 这些没有理由出境到第三方服务器。
 */
data class ForwardPayload(
    val stableKey: String,
    val pkg: String,
    val appName: String,
    /** 采集点已解析：群聊存群名，私聊存原通知标题。 */
    val title: String,
    /** 采集点已解析：剥掉未读计数前缀，群聊再冠上「发言人: 」。 */
    val text: String,
    val contact: String,
    /** 通知到达本机的时刻，不是投递时刻：合并窗口与重试退避不该污染消息时间。 */
    val ts: Long,
    val isVerification: Boolean,
    /** 用户自填的转发标签，独立于自服务同步的标签；不是 deviceId，不涉及配对。 */
    val deviceTag: String = "",
    /** 群聊标题只到群名、不拼应用名，与自服务同步同一套排布。 */
    val isGroup: Boolean = false
) {
    /** 标题前缀。转发与配对无关，标签非空就显示，不套用同步端的配对台数判据。 */
    fun head(): String {
        val tag = if (deviceTag.isBlank()) "" else "[$deviceTag] "
        return "${timeHead(ts)} · $tag"
    }

    fun line(): String {
        val t = title.ifBlank { contact }
        val head = timeHead(ts)
        return if (t.isBlank()) "$head $text" else "$head $t\n$text"
    }
}

/**
 * 合并窗口内同应用的多条通知拼成一条投递。
 * 标题取最新一条的时刻，正文里每条各自带自己的时间，先后顺序不会丢。
 * 合并键是「渠道|应用」，聚合的是多个会话，所以不按群聊排布。
 */
fun mergePayloads(list: List<ForwardPayload>): ForwardPayload {
    val last = list.last()
    if (list.size == 1) return last
    return last.copy(
        title = "${list.size}条新通知",
        text = list.joinToString("\n\n") { it.line() },
        contact = "",
        isVerification = list.any { it.isVerification },
        isGroup = false
    )
}

@Serializable
data class ForwardChannelConfig(
    val id: String,
    val enabled: Boolean = false,
    /** 单独选择时勾选的应用；空集 = 全不选，一条都不转发。跟随全局时忽略此集合。 */
    val apps: Set<String> = emptySet(),
    val options: Map<String, String> = emptyMap(),
    val mergeSeconds: Int = 10,
    /** 0 = 不限。 */
    val dailyLimit: Int = 0,
    val includeVerification: Boolean = false,
    /** null 只出现在旧配置里：旧语义是「apps 为空即跟随全局」，据此推断，不动用户已存的选择。 */
    val followGlobalApps: Boolean? = null
) {
    val useGlobalApps: Boolean get() = followGlobalApps ?: apps.isEmpty()
}

@Serializable
data class ForwardRecord(
    val ts: Long,
    val channelId: String,
    val title: String,
    val ok: Boolean,
    val detail: String,
    val attempts: Int
)

data class WebhookRequest(
    val url: String,
    val method: String = "POST",
    val body: String? = null,
    val contentType: String = "application/json; charset=utf-8"
)

data class RawResponse(
    val httpCode: Int,
    val body: String,
    val error: String?,
    val retryable: Boolean,
    val protocol: String = "HTTP"
)

data class SecretField(
    val key: String,
    val label: String,
    val hint: String = "",
    val required: Boolean = true,
    /** 邮箱地址这类非机密字段不遮罩，否则用户无法核对自己填了什么。 */
    val masked: Boolean = true
)

data class OptionField(
    val key: String,
    val label: String,
    val default: String,
    val hint: String = "",
    val choices: List<String> = emptyList()
)

/**
 * 声明式渠道预设：多数目标本质都是「带 token 的一次 HTTPS POST」，
 * 因此只实现一个通用引擎 + 若干预设，而不是逐个集成。
 * 邮箱走 SMTP 而非 HTTP，用 [sendDirect] 自带投递实现，与 [build] 二选一。
 */
data class ForwardPreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val secrets: List<SecretField>,
    val options: List<OptionField>,
    /** 令牌桶：每分钟最多投递几条。 */
    val perMinute: Int,
    /** 业务码校验：pushplus/wxpusher/钉钉/企业微信都在 HTTP 200 里返回业务错误，200 不等于成功。 */
    val ok: (Int, String) -> Boolean,
    val build: ((ForwardPayload, Map<String, String>, Map<String, String>) -> WebhookRequest)? = null,
    val sendDirect: ((ForwardPayload, Map<String, String>, Map<String, String>) -> RawResponse)? = null
)