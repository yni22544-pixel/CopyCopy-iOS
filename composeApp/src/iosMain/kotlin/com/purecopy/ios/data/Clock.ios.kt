package com.purecopy.ios.data

import platform.CoreFoundation.CFAbsoluteTimeGetCurrent
import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSLocale

/** 2001-01-01 与 1970-01-01 的秒差。 */
private const val CF_EPOCH_OFFSET_SECONDS = 978_307_200.0

actual fun nowMillis(): Long =
    ((CFAbsoluteTimeGetCurrent() + CF_EPOCH_OFFSET_SECONDS) * 1000.0).toLong()

actual fun formatDate(millis: Long): String {
    if (millis <= 0L) return ""
    val formatter = NSDateFormatter()
    formatter.dateFormat = "yyyy.MM.dd"
    formatter.locale = NSLocale(localeIdentifier = "zh_CN_POSIX")
    val date = NSDate(
        timeIntervalSinceReferenceDate = millis / 1000.0 - CF_EPOCH_OFFSET_SECONDS,
    )
    return formatter.stringFromDate(date)
}
