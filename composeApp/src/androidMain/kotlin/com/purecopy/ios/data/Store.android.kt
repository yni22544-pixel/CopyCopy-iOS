package com.purecopy.ios.data

import android.content.Context

actual object Store {
    private val prefs by lazy {
        CopyApp.appContext.getSharedPreferences("copycopy", Context.MODE_PRIVATE)
    }

    actual fun get(key: String): String? = prefs.getString(key, null)

    actual fun put(key: String, value: String?) {
        prefs.edit().apply {
            if (value == null) remove(key) else putString(key, value)
        }.apply()
    }
}
