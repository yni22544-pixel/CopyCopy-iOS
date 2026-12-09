package com.purecopy.ios.data

/** 阅读时的屏幕亮度（0–1）；iOS 可调，Android 走系统亮度。 */
expect fun currentBrightness(): Float

expect fun setBrightness(value: Float)

fun clampBrightness(value: Float): Float = value.coerceIn(0.02f, 1f)
