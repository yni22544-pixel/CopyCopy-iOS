package com.purecopy.ios.data

import platform.UIKit.UIApplication

actual fun setKeepScreenOn(on: Boolean) {
    runCatching { UIApplication.sharedApplication.idleTimerDisabled = on }
}
