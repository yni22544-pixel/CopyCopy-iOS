package com.purecopy.ios.data

import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin

internal actual fun buildHttpClient(proxy: ProxyConfig?): HttpClient = HttpClient(Darwin) {
    applyDefaultSettings()
    if (proxy != null && proxy.usable) {
        val dictionary: Map<Any?, Any?> = if (proxy.socks) {
            mapOf(
                "SOCKSEnable" to 1,
                "SOCKSProxy" to proxy.host,
                "SOCKSPort" to proxy.port,
            )
        } else {
            mapOf(
                "HTTPEnable" to 1,
                "HTTPProxy" to proxy.host,
                "HTTPPort" to proxy.port,
                "HTTPSEnable" to 1,
                "HTTPSProxy" to proxy.host,
                "HTTPSPort" to proxy.port,
            )
        }
        engine {
            configureSession {
                connectionProxyDictionary = dictionary
            }
        }
    }
}
