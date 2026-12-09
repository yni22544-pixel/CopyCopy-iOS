package com.purecopy.ios.data

/** 墙钟毫秒。用于书架「加入时间」等展示。 */
expect fun nowMillis(): Long

/** 2026.12.01 这种日期格式。 */
expect fun formatDate(millis: Long): String
