package com.purecopy.ios.data

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.HttpClientEngineConfig
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.header

internal const val COPY_APP_UA = "COPY/3.1.1 (iPhone; iOS 17.0; Scale/3.00)"
private const val COPY_APP_VERSION = "3.1.1"
private const val COPY_APP_VERSION_CODE = "311"

internal fun currentUserAgent(): String {
    val hosts = HostsConfig.load()
    return hosts.uaCustom.ifBlank { UaPresets.resolve(hosts.ua) }
}

/**
 * 拷贝 App 的日期头（UTC+8 的 yyyy.MM.dd）。接口的 WAF 会校验它，
 * 缺了会被直接断连（表现是列表/详情一直空白）。
 */
internal fun copyAppDateString(): String {
    val days = (nowMillis() + 8L * 3_600_000L) / 86_400_000L
    var z = days + 719_468L
    val era = (if (z >= 0) z else z - 146_096L) / 146_097L
    val doe = z - era * 146_097L
    val yoe = (doe - doe / 1_460L + doe / 36_524L - doe / 146_096L) / 365L
    val y = yoe + era * 400L
    val doy = doe - (365L * yoe + yoe / 4L - yoe / 100L)
    val mp = (5L * doy + 2L) / 153L
    val d = doy - (153L * mp + 2L) / 5L + 1L
    val m = if (mp < 10L) mp + 3L else mp - 9L
    val year = if (m <= 2L) y + 1L else y
    return "$year.${m.toString().padStart(2, '0')}.${d.toString().padStart(2, '0')}"
}

internal fun <T : HttpClientEngineConfig> HttpClientConfig<T>.applyDefaultSettings() {
    install(HttpTimeout) {
        val timeoutMs = HostsConfig.load().timeoutSec.coerceIn(5, 120) * 1000L
        requestTimeoutMillis = timeoutMs
        connectTimeoutMillis = minOf(12_000L, timeoutMs)
        socketTimeoutMillis = timeoutMs
    }
    val ua = currentUserAgent()
    defaultRequest {
        header("User-Agent", ua)
        header("Accept", "application/json,text/plain,*/*")
        // 拷贝 App 的伪装头：接口 WAF 会校验，缺 dt/deviceinfo 时漫画列表会被掐断
        header("source", "copyApp")
        header("platform", "3")
        header("version", COPY_APP_VERSION)
        header("versioncode", COPY_APP_VERSION_CODE)
        header("webp", "1")
        header("Referer", "com.copymanga.app-$COPY_APP_VERSION")
        header("dt", copyAppDateString())
        header("deviceinfo", "iPhone14,2,ios,17.0")
        header("Authorization", "Token ${Auth.token}")
    }
    expectSuccess = false
}

/** 按平台创建带（可选）代理的客户端。 */
internal expect fun buildHttpClient(proxy: ProxyConfig?): HttpClient
