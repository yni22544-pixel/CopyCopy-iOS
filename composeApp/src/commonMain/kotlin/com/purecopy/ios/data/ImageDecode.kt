package com.purecopy.ios.data

import androidx.compose.ui.graphics.ImageBitmap

/** 把本地缓存的图片字节解码成可绘制的位图（离线漫画用）。 */
expect fun decodeImageBitmap(bytes: ByteArray): ImageBitmap?
