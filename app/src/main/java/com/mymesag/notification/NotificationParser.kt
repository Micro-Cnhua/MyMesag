package com.mymesag.notification

import android.util.Log
import com.mymesag.model.NotificationEvent

/**
 * 应用特定的通知解析器
 * 针对不同应用的通知格式优化联系人和内容提取
 */
object NotificationParser {

    private const val TAG = "NotificationParser"

    /** 微信/QQ 等把未读计数挂在正文前（如「[2条]测试员2: 你好」），它不是消息内容，解析前先剥掉。 */
    private val unreadCountPrefix = Regex("^\\[\\d+条]\\s*")

    data class ParsedNotification(
        val contact: String,
        val message: String,
        val isGroup: Boolean = false,
        val groupName: String? = null
    )

    /**
     * 解析通知，根据应用类型使用不同的解析策略
     */
    fun parse(event: NotificationEvent): ParsedNotification =
        parse(event.pkg, event.appName, event.title, event.text)

    /** 转发旁路在采集点就要渲染，手上还没有 NotificationEvent，用原始字段走同一套解析。 */
    fun parse(pkg: String, appName: String, title: String, text: String): ParsedNotification {
        val clean = unreadCountPrefix.replace(text, "")
        return when (pkg) {
            "com.tencent.mm" -> parseWeChat(title, clean)
            "com.tencent.mobileqq" -> parseQQ(title, clean)
            "com.tencent.tim" -> parseTIM(title, clean)
            "com.google.android.apps.messaging" -> parseGoogleMessages(title, clean)
            "com.whatsapp" -> parseWhatsApp(title, clean)
            "org.telegram.messenger" -> parseTelegram(title, clean)
            else -> {
                val isSms = pkg.endsWith(".mms")
                    || pkg.endsWith(".messaging")
                    || pkg.endsWith(".conversations")
                if (isSms) parseSMS(title, clean) else parseGeneric(appName, title, clean)
            }
        }
    }

    /**
     * 微信通知解析
     * 格式：
     * - 私聊：标题=联系人，正文=消息
     * - 群聊：标题=群名，正文="联系人: 消息"
     */
    private fun parseWeChat(title: String, text: String): ParsedNotification {
        // 如果是群聊，正文格式通常是 "联系人名: 消息内容"
        val colonIdx = text.indexOfFirst { it == ':' || it == '：' }
        if (colonIdx > 0 && colonIdx < 20) { // 联系人名通常不会太长
            val contact = text.substring(0, colonIdx).trim()
            val message = text.substring(colonIdx + 1).trim()
            return ParsedNotification(
                contact = contact,
                message = message,
                isGroup = true,
                groupName = title
            )
        }

        // 私聊
        return ParsedNotification(
            contact = title,
            message = text,
            isGroup = false
        )
    }

    /**
     * QQ 通知解析
     * 格式类似微信
     */
    private fun parseQQ(title: String, text: String): ParsedNotification {
        // QQ 群聊格式
        val colonIdx = text.indexOfFirst { it == ':' || it == '：' }
        if (colonIdx > 0 && colonIdx < 20) {
            val contact = text.substring(0, colonIdx).trim()
            val message = text.substring(colonIdx + 1).trim()
            return ParsedNotification(
                contact = contact,
                message = message,
                isGroup = true,
                groupName = title
            )
        }

        return ParsedNotification(
            contact = title,
            message = text,
            isGroup = false
        )
    }

    /**
     * TIM 通知解析
     * 与 QQ 类似
     */
    private fun parseTIM(title: String, text: String): ParsedNotification {
        return parseQQ(title, text) // TIM 格式与 QQ 相同
    }

    /**
     * 短信通知解析
     * 格式：标题可能是号码或联系人，正文是内容
     */
    private fun parseSMS(title: String, text: String): ParsedNotification {
        // 尝试从标题提取联系人
        val contact = when {
            title.isBlank() -> "未知号码"
            title.matches(Regex("\\+?\\d+")) -> title // 纯数字，是号码
            else -> title // 联系人名称
        }

        return ParsedNotification(
            contact = contact,
            message = text,
            isGroup = false
        )
    }

    /**
     * Google Messages 解析
     */
    private fun parseGoogleMessages(title: String, text: String): ParsedNotification {
        return parseSMS(title, text) // 格式类似短信
    }

    /**
     * WhatsApp 解析
     * 格式：
     * - 私聊：标题=联系人，正文=消息
     * - 群聊：标题=群名，正文="联系人: 消息"
     */
    private fun parseWhatsApp(title: String, text: String): ParsedNotification {
        val colonIdx = text.indexOfFirst { it == ':' || it == '：' }
        if (colonIdx > 0 && colonIdx < 20) {
            val contact = text.substring(0, colonIdx).trim()
            val message = text.substring(colonIdx + 1).trim()
            return ParsedNotification(
                contact = contact,
                message = message,
                isGroup = true,
                groupName = title
            )
        }

        return ParsedNotification(
            contact = title,
            message = text,
            isGroup = false
        )
    }

    /**
     * Telegram 解析
     */
    private fun parseTelegram(title: String, text: String): ParsedNotification {
        // Telegram 群聊格式
        val colonIdx = text.indexOfFirst { it == ':' || it == '：' }
        if (colonIdx > 0 && colonIdx < 20) {
            val contact = text.substring(0, colonIdx).trim()
            val message = text.substring(colonIdx + 1).trim()
            return ParsedNotification(
                contact = contact,
                message = message,
                isGroup = true,
                groupName = title
            )
        }

        return ParsedNotification(
            contact = title,
            message = text,
            isGroup = false
        )
    }

    /**
     * 通用解析器：未内置识别的应用（企业微信/钉钉/飞书等）走这里。
     * 正文形如「联系人名: 消息」时按群聊排布，群名取标题，发言人由接收端放到正文行首。
     */
    private fun parseGeneric(appName: String, title: String, text: String): ParsedNotification {
        // 尝试从正文提取联系人（格式："联系人名: 消息"）
        val colonIdx = text.indexOfFirst { it == ':' || it == '：' }
        if (colonIdx > 0 && colonIdx < 20) {
            val contact = text.substring(0, colonIdx).trim()
            val message = text.substring(colonIdx + 1).trim()
            // 标题非空才认群聊：没有群名可显示时认了会让标题只剩时间头
            val isGroup = title.isNotBlank()
            return ParsedNotification(
                contact = contact,
                message = message,
                isGroup = isGroup,
                groupName = if (isGroup) title else null
            )
        }

        // 使用标题作为联系人
        return ParsedNotification(
            contact = title.ifBlank { appName },
            message = text,
            isGroup = false
        )
    }
}