package com.purecopy.ios.data

import java.nio.charset.Charset

actual fun decodeBytesOrNull(bytes: ByteArray, encoding: String): String? {
    val normalized = encoding.trim().lowercase().replace("-", "").replace("_", "")
    val charsetName = when (normalized) {
        "", "utf8" -> "UTF-8"
        "gbk", "gb2312", "cp936", "gb18030" -> "GB18030"
        else -> encoding.trim().ifBlank { "UTF-8" }
    }
    return try {
        String(bytes, Charset.forName(charsetName)).removePrefix("\uFEFF")
    } catch (t: Throwable) {
        runCatching { String(bytes, Charsets.UTF_8).removePrefix("\uFEFF") }.getOrNull()
    }
}
