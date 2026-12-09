package com.purecopy.ios.data

/**
 * 极简键值存储：Android 用 SharedPreferences，iOS 用 NSUserDefaults。
 */
expect object Store {
    fun get(key: String): String?
    fun put(key: String, value: String?)
}
