package com.purecopy.ios.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** 应用内代理设置：默认关闭，走系统网络。 */
@Serializable
data class ProxyConfig(
    val enabled: Boolean = false,
    val host: String = "",
    val port: Int = 0,
    val socks: Boolean = false,
) {
    val usable: Boolean get() = enabled && host.isNotBlank() && port in 1..65535

    companion object {
        private const val KEY = "proxy_v1"
        private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

        fun load(): ProxyConfig {
            val raw = Store.get(KEY) ?: return ProxyConfig()
            return runCatching { json.decodeFromString<ProxyConfig>(raw) }.getOrDefault(ProxyConfig())
        }

        fun save(value: ProxyConfig) {
            Store.put(KEY, json.encodeToString(value))
        }
    }
}
