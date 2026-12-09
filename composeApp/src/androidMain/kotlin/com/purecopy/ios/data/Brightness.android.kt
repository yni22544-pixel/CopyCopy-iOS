package com.purecopy.ios.data

/** Android 端暂不接管系统亮度（窗口属性需要在 Activity 里改）。 */
actual fun currentBrightness(): Float = 1f

actual fun setBrightness(value: Float) = Unit
