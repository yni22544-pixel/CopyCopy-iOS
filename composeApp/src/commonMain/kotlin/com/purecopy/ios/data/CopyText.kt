package com.purecopy.ios.data

/**
 * 按服务端返回的 txt_encoding 解码小说正文。
 * 服务端多数是 GBK/GB18030，直接按 UTF-8 读会整篇乱码。
 * 解码失败返回 null，交给调用方回退。
 */
expect fun decodeBytesOrNull(bytes: ByteArray, encoding: String): String?

/** 把 `&#65;` 这类数字实体还原成字符，过滤掉控制字符与代理区。 */
internal val numericRefRegex = Regex("""&#(?:([0-9]+)|[xX]([0-9a-fA-F]+));""")

internal fun decodeNumericReferences(text: String): String {
    if (!text.contains("&#")) return text
    return numericRefRegex.replace(text) { m ->
        val dec = m.groupValues[1]
        val hex = m.groupValues[2]
        val codePoint = if (dec.isNotEmpty()) dec.toIntOrNull(10) else hex.toIntOrNull(16)
        if (codePoint == null ||
            codePoint < 0x20 ||
            codePoint in 0x7F..0x9F ||
            codePoint in 0xD800..0xDFFF ||
            codePoint == 0x2028 ||
            codePoint == 0x2029 ||
            codePoint > 0x10FFFF
        ) {
            m.value
        } else {
            codePointToString(codePoint)
        }
    }
}

private fun codePointToString(cp: Int): String {
    if (cp <= 0xFFFF) return cp.toChar().toString()
    val v = cp - 0x10000
    val hi = (0xD800 + (v shr 10)).toChar()
    val lo = (0xDC00 + (v and 0x3FF)).toChar()
    return charArrayOf(hi, lo).concatToString()
}
