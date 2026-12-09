package com.purecopy.ios.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

actual fun nowMillis(): Long = System.currentTimeMillis()

actual fun formatDate(millis: Long): String {
    if (millis <= 0L) return ""
    return SimpleDateFormat("yyyy.MM.dd", Locale.CHINA).format(Date(millis))
}
