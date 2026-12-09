package com.purecopy.ios.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** 外观：跟随系统 / 浅色 / 深色。改完立即生效（Compose 状态驱动）。 */
object ThemeMode {
    private const val KEY = "theme_mode"

    const val SYSTEM = "system"
    const val LIGHT = "light"
    const val DARK = "dark"

    /** 当前外观，UI 直接读它即可跟着变。 */
    var current by mutableStateOf(initial())
        private set

    private fun initial(): String = Store.get(KEY) ?: SYSTEM

    fun load(): String = current

    fun save(mode: String) {
        current = mode
        Store.put(KEY, mode)
    }
}
