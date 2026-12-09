package com.purecopy.ios.data

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import java.net.InetSocketAddress
import java.net.Proxy

internal actual fun buildHttpClient(proxy: ProxyConfig?): HttpClient = HttpClient(OkHttp) {
    applyDefaultSettings()
    if (proxy != null && proxy.usable) {
        engine {
            config {
                proxy(
                    Proxy(
                        if (proxy.socks) Proxy.Type.SOCKS else Proxy.Type.HTTP,
                        InetSocketAddress(proxy.host, proxy.port),
                    ),
                )
            }
        }
    }
}
