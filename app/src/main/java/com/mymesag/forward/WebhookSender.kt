package com.mymesag.forward

import java.net.HttpURLConnection
import java.net.URL

/**
 * 通用 webhook 投递：沿用项目既有的 HttpURLConnection，不引入新的网络依赖。
 * 凭据脱敏后再交给上层记录/显示，任何情况下不把 token 写进日志。
 */
object WebhookSender {

    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 15_000
    private const val DETAIL_MAX = 300

    fun send(req: WebhookRequest): RawResponse {
        if (!req.url.startsWith("https://")) {
            return RawResponse(0, "", "仅支持 https:// 地址，明文 HTTP 会泄露凭据与内容", false)
        }
        var conn: HttpURLConnection? = null
        return try {
            conn = URL(req.url).openConnection() as HttpURLConnection
            conn.connectTimeout = CONNECT_TIMEOUT_MS
            conn.readTimeout = READ_TIMEOUT_MS
            conn.requestMethod = req.method
            conn.setRequestProperty("Accept", "application/json")
            if (req.body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", req.contentType)
                conn.outputStream.use { it.write(req.body.toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            RawResponse(
                httpCode = code,
                body = text.take(DETAIL_MAX),
                error = null,
                retryable = code >= 500 || code == 429
            )
        } catch (e: Exception) {
            RawResponse(0, "", describeError(e), true)
        } finally {
            conn?.disconnect()
        }
    }

    /** 把凭据明文从待显示文本里抹掉（响应体常回显 token / URL）。 */
    fun redact(text: String, secrets: Collection<String>): String {
        var out = text
        for (s in secrets) {
            if (s.length >= 4) out = out.replace(s, "***")
        }
        return out
    }
}

/** 平台异常（如 NetworkOnMainThreadException）不带 message，直接拼接会显示成「: null」。 */
internal fun describeError(e: Throwable): String {
    val msg = e.message?.takeIf { it.isNotBlank() }
    return if (msg == null) e.javaClass.simpleName else "${e.javaClass.simpleName}: $msg"
}