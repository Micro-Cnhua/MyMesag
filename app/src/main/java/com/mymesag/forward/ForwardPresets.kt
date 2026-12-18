package com.mymesag.forward

import android.util.Base64
import com.mymesag.util.timeHead
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.net.URLEncoder
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * 渠道预设表。字段名与业务码以各服务官方文档为准，接入前用详情页的「发送测试消息」实测一次。
 */
object ForwardPresets {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private fun intField(body: String, name: String): Int? = runCatching {
        json.parseToJsonElement(body).jsonObject[name]?.jsonPrimitive?.intOrNull
    }.getOrNull()

    private fun boolField(body: String, name: String): Boolean? = runCatching {
        json.parseToJsonElement(body).jsonObject[name]?.jsonPrimitive?.booleanOrNull
    }.getOrNull()

    /** 所有渠道预设的标题都从这里出，时间头与设备标签只在这一处拼。群聊只到群名，与自服务同步一致。 */
    private fun title(p: ForwardPayload): String {
        val base = when {
            p.isGroup && p.title.isNotBlank() -> p.title
            p.title.isBlank() -> p.appName
            else -> "${p.appName} · ${p.title}"
        }
        return p.head() + base
    }

    private fun body(p: ForwardPayload): String = p.text.ifBlank { p.title }

    /** 去掉外层引号的 JSON 转义，供自定义模板安全嵌入 "..." 之中。 */
    private fun esc(s: String): String {
        val quoted = JsonPrimitive(s).toString()
        return quoted.substring(1, quoted.length - 1)
    }

    private fun fill(template: String, p: ForwardPayload): String = template
        .replace("{title}", esc(title(p)))
        .replace("{body}", esc(body(p)))
        .replace("{app}", esc(p.appName))
        .replace("{pkg}", esc(p.pkg))
        .replace("{contact}", esc(p.contact))
        .replace("{device}", esc(p.deviceTag))
        .replace("{timeText}", esc(timeHead(p.ts)))
        // {time} 保持 epoch 毫秒原值，改了会破坏用户已经写好的模板
        .replace("{time}", p.ts.toString())

    private fun dingTalkUrl(token: String, secret: String): String {
        val base = "https://oapi.dingtalk.com/robot/send?access_token=$token"
        if (secret.isBlank()) return base
        val ts = System.currentTimeMillis()
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        val sign = Base64.encodeToString(
            mac.doFinal("$ts\n$secret".toByteArray(Charsets.UTF_8)),
            Base64.NO_WRAP
        )
        return "$base&timestamp=$ts&sign=" + URLEncoder.encode(sign, "UTF-8")
    }

    val bark = ForwardPreset(
        id = "bark",
        title = "Bark（iOS）",
        subtitle = "推送到 iPhone / iPad 的 Bark App",
        secrets = listOf(SecretField("key", "Device Key", "Bark App 首页给出的那串 key")),
        options = listOf(
            OptionField("server", "服务器地址", "https://api.day.app", "自建服务器改这里，必须 https"),
            OptionField("group", "通知分组", "MyMesag", "iOS 通知中心按此归组"),
            OptionField("sound", "提示音", "", "留空用默认，如 bell / alarm"),
            OptionField("level", "中断级别", "active", "active / timeSensitive / passive", listOf("active", "timeSensitive", "passive"))
        ),
        perMinute = 60,
        build = { p, s, o ->
            val server = (o["server"] ?: "https://api.day.app").trimEnd('/')
            WebhookRequest(
                url = "$server/push",
                body = buildJsonObject {
                    put("device_key", s["key"].orEmpty())
                    put("title", title(p))
                    put("body", body(p))
                    put("group", o["group"] ?: "MyMesag")
                    put("level", o["level"] ?: "active")
                    val sound = o["sound"].orEmpty()
                    if (sound.isNotBlank()) put("sound", sound)
                }.toString()
            )
        },
        ok = { code, b -> code == 200 && (intField(b, "code") ?: 200) == 200 }
    )

    val pushplus = ForwardPreset(
        id = "pushplus",
        title = "pushplus",
        subtitle = "微信公众号推送，有每日额度",
        secrets = listOf(SecretField("token", "Token", "pushplus 官网的一对一推送 token")),
        options = listOf(
            OptionField("template", "内容格式", "txt", "txt / html / markdown / json", listOf("txt", "html", "markdown", "json")),
            OptionField("channel", "推送渠道", "wechat", "wechat / webhook / cp / mail", listOf("wechat", "webhook", "cp", "mail"))
        ),
        perMinute = 30,
        build = { p, s, o ->
            WebhookRequest(
                url = "https://www.pushplus.plus/send",
                body = buildJsonObject {
                    put("token", s["token"].orEmpty())
                    put("title", title(p).take(100))
                    put("content", body(p))
                    put("template", o["template"] ?: "txt")
                    put("channel", o["channel"] ?: "wechat")
                }.toString()
            )
        },
        ok = { code, b -> code == 200 && intField(b, "code") == 200 }
    )

    val wxpusher = ForwardPreset(
        id = "wxpusher",
        title = "WxPusher",
        subtitle = "微信推送，UID 单发或主题群发",
        secrets = listOf(
            SecretField("appToken", "appToken", "WxPusher 后台的应用 token"),
            SecretField("uid", "UID", "单发填用户 UID；与主题 ID 至少填一个", required = false),
            SecretField("topicId", "主题 ID", "群发填主题 ID；与 UID 至少填一个", required = false)
        ),
        options = emptyList(),
        perMinute = 30,
        build = { p, s, _ ->
            val uid = s["uid"].orEmpty()
            val topic = s["topicId"].orEmpty()
            WebhookRequest(
                url = "https://wxpusher.zjiecode.com/api/send/message",
                body = buildJsonObject {
                    put("appToken", s["appToken"].orEmpty())
                    put("summary", title(p).take(100))
                    put("content", body(p))
                    put("contentType", 1)
                    if (uid.isNotBlank()) put("uids", JsonArray(listOf(JsonPrimitive(uid))))
                    if (topic.isNotBlank()) put("topicIds", JsonArray(listOf(JsonPrimitive(topic))))
                }.toString()
            )
        },
        ok = { code, b -> code == 200 && (intField(b, "code") == 1000 || boolField(b, "success") == true) }
    )

    val dingtalk = ForwardPreset(
        id = "dingtalk",
        title = "钉钉机器人",
        subtitle = "群机器人 webhook，20 条/分钟",
        secrets = listOf(
            SecretField("accessToken", "access_token", "webhook 地址里 access_token= 后面那串"),
            SecretField("secret", "加签 secret", "安全设置选「加签」时填，SEC 开头", required = false)
        ),
        options = listOf(
            OptionField("keyword", "自定义关键词", "", "安全设置选「自定义关键词」时必填，会拼在消息开头")
        ),
        perMinute = 20,
        build = { p, s, o ->
            val keyword = o["keyword"].orEmpty()
            val content = if (keyword.isBlank()) "${title(p)}\n${body(p)}" else "$keyword\n${title(p)}\n${body(p)}"
            WebhookRequest(
                url = dingTalkUrl(s["accessToken"].orEmpty(), s["secret"].orEmpty()),
                body = buildJsonObject {
                    put("msgtype", "text")
                    put("text", buildJsonObject { put("content", content) })
                }.toString()
            )
        },
        ok = { code, b -> code == 200 && intField(b, "errcode") == 0 }
    )

    val wecom = ForwardPreset(
        id = "wecom",
        title = "企业微信机器人",
        subtitle = "群机器人 webhook，20 条/分钟",
        secrets = listOf(
            SecretField("key", "webhook key", "群机器人 webhook 地址里 key= 后面那串")
        ),
        options = emptyList(),
        perMinute = 20,
        build = { p, s, _ ->
            WebhookRequest(
                url = "https://qyapi.weixin.qq.com/cgi-bin/webhook/send?key=" + s["key"].orEmpty(),
                body = buildJsonObject {
                    put("msgtype", "text")
                    put("text", buildJsonObject {
                        put("content", utf8Take("${title(p)}\n${body(p)}", 2048))
                    })
                }.toString()
            )
        },
        ok = { code, b -> code == 200 && intField(b, "errcode") == 0 }
    )

    /** 飞书加签：把「timestamp\n密钥」当 HMAC 的 key、对空串签名再 Base64，与钉钉的用法不同。 */
    private fun feishuSign(timestamp: String, secret: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec("$timestamp\n$secret".toByteArray(Charsets.UTF_8), "HmacSHA256"))
        return Base64.encodeToString(mac.doFinal(ByteArray(0)), Base64.NO_WRAP)
    }

    val feishu = ForwardPreset(
        id = "feishu",
        title = "飞书机器人",
        subtitle = "群机器人 webhook，支持加签与关键词",
        secrets = listOf(
            SecretField("url", "Webhook 地址", "飞书群机器人设置里复制的完整地址，必须 https"),
            SecretField(
                "secret", "加签密钥",
                "安全设置选「签名校验」时填；留空则不带 timestamp/sign",
                required = false
            )
        ),
        options = listOf(
            OptionField("keyword", "自定义关键词", "", "安全设置选「自定义关键词」时必填，会拼在消息开头")
        ),
        perMinute = 20,
        build = { p, s, o ->
            val keyword = o["keyword"].orEmpty()
            val text = if (keyword.isBlank()) "${title(p)}\n${body(p)}"
            else "$keyword\n${title(p)}\n${body(p)}"
            val secret = s["secret"].orEmpty()
            WebhookRequest(
                url = s["url"].orEmpty(),
                body = buildJsonObject {
                    put("msg_type", "text")
                    // 飞书单条文本上限约 20KB，合并后的长通知按字节截断
                    put("content", buildJsonObject { put("text", utf8Take(text, 20000)) })
                    if (secret.isNotBlank()) {
                        val ts = (System.currentTimeMillis() / 1000).toString()
                        put("timestamp", ts)
                        put("sign", feishuSign(ts, secret))
                    }
                }.toString()
            )
        },
        // 新版返回 code:0，旧版 StatusCode:0；两者都缺就判失败，不做「200 即成功」的假阳性
        ok = { code, b -> code == 200 && (intField(b, "code") ?: intField(b, "StatusCode")) == 0 }
    )

    val email = ForwardPreset(
        id = "email",
        title = "邮箱",
        subtitle = "SMTP 发到你自己的邮箱，需要授权码",
        secrets = listOf(
            SecretField("user", "发件邮箱", "用来登录 SMTP 的邮箱地址", masked = false),
            SecretField("password", "SMTP 授权码", "不是邮箱登录密码。QQ / 163 在邮箱设置里开启 SMTP 服务后生成"),
            SecretField("to", "收件邮箱", "接收通知的邮箱，可以和发件邮箱相同", masked = false)
        ),
        options = listOf(
            OptionField("host", "SMTP 服务器", "smtp.qq.com", "QQ smtp.qq.com / 163 smtp.163.com / Gmail smtp.gmail.com"),
            OptionField("port", "端口", "465", "SSL 填 465，STARTTLS 填 587"),
            OptionField(
                "security", "加密方式", "SSL",
                "SSL 直接加密（465）；STARTTLS 连上后升级加密（587）",
                listOf("SSL", "STARTTLS")
            ),
            OptionField("fromName", "发件人名称", "MyMesag", "收件箱里显示的名字")
        ),
        perMinute = 20,
        ok = { code, _ -> code == 250 },
        sendDirect = { p, s, o ->
            SmtpSender.send(
                host = o["host"] ?: "smtp.qq.com",
                portText = o["port"] ?: "465",
                security = o["security"] ?: "SSL",
                user = s["user"].orEmpty(),
                password = s["password"].orEmpty(),
                to = s["to"].orEmpty(),
                fromName = o["fromName"] ?: "MyMesag",
                subject = title(p),
                body = body(p)
            )
        }
    )

    val custom = ForwardPreset(
        id = "custom",
        title = "自定义 Webhook",
        subtitle = "Telegram / Server酱 / 飞书 / n8n 等任意 HTTP 接口",
        secrets = listOf(
            SecretField("url", "请求地址", "含 token 的地址按凭据加密保存，必须 https")
        ),
        options = listOf(
            OptionField("method", "请求方法", "POST", "POST / GET", listOf("POST", "GET")),
            OptionField(
                "body",
                "请求体模板",
                "{\"title\":\"{title}\",\"content\":\"{body}\"}",
                "占位符 {title} {body} {app} {pkg} {contact} {device} {timeText} {time}，已自动 JSON 转义；GET 时忽略。" +
                    "{title} 自带时间头与设备标签，{timeText} 是月-日 时:分，{time} 为毫秒原值"
            ),
            OptionField("contentType", "Content-Type", "application/json; charset=utf-8")
        ),
        perMinute = 30,
        build = { p, s, o ->
            val method = (o["method"] ?: "POST").uppercase()
            val rawUrl = s["url"].orEmpty()
            if (method == "GET") {
                WebhookRequest(url = fill(rawUrl, p), method = "GET")
            } else {
                // 清空输入框存的是空串而非 null，?: 兜不住，会发出 0 字节的 JSON 请求
                val template = o["body"]?.takeIf { it.isNotBlank() }
                    ?: "{\"title\":\"{title}\",\"content\":\"{body}\"}"
                val type = o["contentType"]?.takeIf { it.isNotBlank() }
                    ?: "application/json; charset=utf-8"
                WebhookRequest(
                    url = rawUrl,
                    method = method,
                    body = fill(template, p),
                    contentType = type
                )
            }
        },
        // 自定义接口无法预知业务码，只按 HTTP 状态判定；失败详情在发送记录里可见
        ok = { code, _ -> code in 200..299 }
    )

    val all: List<ForwardPreset> = listOf(bark, pushplus, wxpusher, dingtalk, wecom, feishu, email, custom)

    fun byId(id: String): ForwardPreset? = all.firstOrNull { it.id == id }

    /** 企业微信 text.content 上限 2048 字节，合并后的长通知要按字节截断，不能按字符。 */
    private fun utf8Take(s: String, maxBytes: Int): String {
        val bytes = s.toByteArray(Charsets.UTF_8)
        if (bytes.size <= maxBytes) return s
        var end = maxBytes - 3
        while (end > 0 && (bytes[end].toInt() and 0xC0) == 0x80) end--
        return String(bytes, 0, end, Charsets.UTF_8) + "…"
    }
}