package com.purecopy.ios.data

import kotlinx.cinterop.ExperimentalForeignApi
import platform.UIKit.UIScreen

@OptIn(ExperimentalForeignApi::class)
actual fun currentBrightness(): Float = UIScreen.mainScreen.brightness.toFloat()

@OptIn(ExperimentalForeignApi::class)
actual fun setBrightness(value: Float) {
    UIScreen.mainScreen.brightness = clampBrightness(value).toDouble()
}
