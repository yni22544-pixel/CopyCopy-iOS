package com.purecopy.ios.data

/** 拷贝账号资料。 */
data class CopyProfile(
    val token: String,
    val userId: String = "",
    val username: String = "",
    val nickname: String = "",
    val avatar: String = "",
)

internal fun base64Encode(bytes: ByteArray): String {
    val table = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
    val out = StringBuilder((bytes.size + 2) / 3 * 4)
    var i = 0
    while (i < bytes.size) {
        val b0 = bytes[i].toInt() and 0xFF
        val b1 = if (i + 1 < bytes.size) bytes[i + 1].toInt() and 0xFF else 0
        val b2 = if (i + 2 < bytes.size) bytes[i + 2].toInt() and 0xFF else 0
        out.append(table[b0 shr 2])
        out.append(table[((b0 and 0x03) shl 4) or (b1 shr 4)])
        out.append(if (i + 1 < bytes.size) table[((b1 and 0x0F) shl 2) or (b2 shr 6)] else '=')
        out.append(if (i + 2 < bytes.size) table[b2 and 0x3F] else '=')
        i += 3
    }
    return out.toString()
}

/** 登录辅助的 web 域名（网页通道）。 */
internal val WebLoginHosts = listOf(
    "mangacopy.com",
    "copy-manga.com",
    "2026copy.com",
    "copy2026.com",
)
