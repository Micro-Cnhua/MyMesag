package com.mymesag.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 同步与第三方转发共用的时间头，带月日：邮件可能几小时后才读，合并的多条也可能跨天。 */
fun timeHead(ts: Long): String =
    SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(ts))