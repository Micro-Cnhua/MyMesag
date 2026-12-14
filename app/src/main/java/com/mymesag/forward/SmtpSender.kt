package com.mymesag.forward

import java.util.Properties
import javax.mail.AuthenticationFailedException
import javax.mail.Authenticator
import javax.mail.Message
import javax.mail.MessagingException
import javax.mail.PasswordAuthentication
import javax.mail.Provider
import javax.mail.SendFailedException
import javax.mail.Session
import javax.mail.internet.AddressException
import javax.mail.internet.InternetAddress
import javax.mail.internet.MimeMessage

/**
 * 邮箱投递：SMTP over TLS，与 webhook 并列的第二种传输。
 * 结果同样交给 ForwardDispatcher 统一脱敏、记录与退避。
 *
 * 只提供加密连接（SSL / STARTTLS），没有明文选项——授权码明文上行等同于泄露。
 */
object SmtpSender {

    private const val TIMEOUT_MS = "15000"

    fun send(
        host: String,
        portText: String,
        security: String,
        user: String,
        password: String,
        to: String,
        fromName: String,
        subject: String,
        body: String
    ): RawResponse {
        val h = host.trim()
        if (h.isBlank()) return fail("请填写 SMTP 服务器地址")
        val port = portText.trim().toIntOrNull()
            ?: return fail("端口必须是数字：SSL 用 465，STARTTLS 用 587")
        if (port !in 1..65535) return fail("端口超出范围：$port")

        val recipients = try {
            InternetAddress.parse(to, true)
        } catch (e: AddressException) {
            return fail("收件邮箱格式不正确：${e.message}")
        }
        if (recipients.isEmpty()) return fail("请填写收件邮箱")

        val from = try {
            InternetAddress(user, fromName.ifBlank { "MyMesag" }, "UTF-8").apply { validate() }
        } catch (e: AddressException) {
            return fail("发件邮箱格式不正确：${e.message}")
        }

        val props = Properties().apply {
            put("mail.smtp.host", h)
            put("mail.smtp.port", port.toString())
            put("mail.smtp.auth", "true")
            put("mail.smtp.connectiontimeout", TIMEOUT_MS)
            put("mail.smtp.timeout", TIMEOUT_MS)
            put("mail.smtp.writetimeout", TIMEOUT_MS)
            // JavaMail 默认不校验证书主机名，必须显式打开，否则中间人可冒充服务器收走授权码
            put("mail.smtp.ssl.checkserveridentity", "true")
            put("mail.smtp.ssl.protocols", "TLSv1.2 TLSv1.3")
            if (security == "STARTTLS") {
                put("mail.smtp.starttls.enable", "true")
                // required：升级失败即断开，绝不退回明文发送授权码
                put("mail.smtp.starttls.required", "true")
            } else {
                put("mail.smtp.ssl.enable", "true")
            }
        }

        return try {
            val session = Session.getInstance(props, object : Authenticator() {
                override fun getPasswordAuthentication() = PasswordAuthentication(user, password)
            })
            // 显式注册传输实现，不依赖 APK 内 META-INF/javamail.default.providers 能否被读到
            session.addProvider(
                Provider(
                    Provider.Type.TRANSPORT,
                    "smtp",
                    com.sun.mail.smtp.SMTPTransport::class.java.name,
                    "MyMesag",
                    "1.6.7"
                )
            )
            val msg = MimeMessage(session).apply {
                setFrom(from)
                setRecipients(Message.RecipientType.TO, recipients)
                // 主题里的换行可能被折行成额外邮件头，先压平
                setSubject(subject.replace("\r", " ").replace("\n", " ").take(200), "UTF-8")
                setText(body, "UTF-8")
            }
            val transport = session.getTransport("smtp")
            try {
                transport.connect(h, port, user, password)
                transport.sendMessage(msg, msg.allRecipients)
            } finally {
                runCatching { transport.close() }
            }
            RawResponse(250, "250 已投递到收件服务器", null, false, "SMTP")
        } catch (e: AuthenticationFailedException) {
            fail("账号或授权码被拒绝。请确认填的是 SMTP 授权码，不是邮箱登录密码")
        } catch (e: SendFailedException) {
            fail("服务器拒收：${e.message ?: describeError(e)}")
        } catch (e: MessagingException) {
            fail(describeError(e), retryable = true)
        } catch (e: Exception) {
            fail(describeError(e), retryable = true)
        }
    }

    private fun fail(detail: String, retryable: Boolean = false): RawResponse =
        RawResponse(0, "", detail, retryable, "SMTP")
}