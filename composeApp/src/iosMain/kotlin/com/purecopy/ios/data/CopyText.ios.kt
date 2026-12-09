package com.purecopy.ios.data

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData
import platform.Foundation.NSString
import platform.Foundation.create

/** NSUTF8StringEncoding */
private const val NS_UTF8: ULong = 4u

/** CFStringConvertEncodingToNSStringEncoding(kCFStringEncodingGB_18030_2000) */
private const val NS_GB18030: ULong = 0x80000632u

@OptIn(ExperimentalForeignApi::class)
private fun ByteArray.toNSData(): NSData =
    usePinned { pinned ->
        NSData.create(bytes = pinned.addressOf(0), length = size.toULong())
    }

actual fun decodeBytesOrNull(bytes: ByteArray, encoding: String): String? {
    if (bytes.isEmpty()) return ""
    val normalized = encoding.trim().lowercase().replace("-", "").replace("_", "")
    val isGb = normalized == "gbk" || normalized == "gb2312" ||
        normalized == "cp936" || normalized == "gb18030"
    val candidates = if (isGb) listOf(NS_GB18030, NS_UTF8) else listOf(NS_UTF8, NS_GB18030)
    val data = bytes.toNSData()
    for (enc in candidates) {
        val decoded = runCatching {
            NSString.create(data = data, encoding = enc)?.toString()
        }.getOrNull()
        if (!decoded.isNullOrEmpty()) return decoded.removePrefix("\uFEFF")
    }
    return null
}
