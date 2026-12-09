package com.purecopy.ios.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** 数据源设置：接口优先节点、图床 CDN、地区参数、UA 伪装。 */
@Serializable
data class HostsConfig(
    val apiHost: String = "",
    val cdnHost: String = "",
    val region: String = "",
    val ua: String = "",
    val uaCustom: String = "",
    val timeoutSec: Int = 25,
    val preferHot: Boolean = false,
) {
    companion object {
        private const val KEY = "hosts_v1"
        private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

        fun load(): HostsConfig {
            val raw = Store.get(KEY) ?: return HostsConfig()
            return runCatching { json.decodeFromString<HostsConfig>(raw) }.getOrDefault(HostsConfig())
        }

        fun save(value: HostsConfig) {
            Store.put(KEY, json.encodeToString(value))
        }
    }
}

object NodeSwitcher {
    /** 内置 API 节点（顺序即默认轮询顺序）。 */
    val apiPresets = listOf(
        "api.copy202601.com",
        "api.copy2000.online",
        "api.2026copy.com",
        "api.mangacopy.com",
        "api.copy-manga.com",
    )

    val hotPresets = listOf(
        "mapi.hotmangasd.com",
        "mapi.hotmangasf.com",
        "mapi.hotmangasg.com",
        "mapi.fgjfghkkcenter.club",
    )

    /** 图床 CDN 预设（漫画图片域名）。 */
    val cdnPresets = listOf(
        "mangacopy.com",
        "copy-manga.com",
        "2026copy.com",
        "copy2026.com",
        "copy2000.online",
    )

    fun preferred(): String = HostsConfig.load().apiHost.trim().removePrefix("https://").trimEnd('/')

    fun orderedApi(): List<String> {
        val p = preferred()
        if (p.isBlank()) return apiPresets
        return listOf(p) + apiPresets.filter { it != p }
    }

    fun orderedHot(): List<String> = hotPresets

    fun currentLabel(): String = preferred().ifBlank { apiPresets.first() }

    fun cdnPreferred(): String = HostsConfig.load().cdnHost.trim()
        .removePrefix("https://").trimEnd('/')

    fun cdnLabel(): String = cdnPreferred().ifBlank { "自动（跟随接口返回）" }

    fun regionCode(): String = HostsConfig.load().region.trim()

    fun regionLabel(): String = when (regionCode()) {
        "" -> "自动"
        "CN" -> "中国大陆"
        "HK" -> "香港"
        "TW" -> "台湾"
        else -> regionCode()
    }

    /** 数据源：false=拷贝官方 API，true=海外镜像（hotmangas）。 */
    fun preferHot(): Boolean = HostsConfig.load().preferHot

    fun sourceLabel(): String = if (preferHot()) "拷贝镜像" else "拷贝官方"

    fun setPreferHot(value: Boolean) {
        val cfg = HostsConfig.load()
        HostsConfig.save(cfg.copy(preferHot = value))
        Net.applySourceSettings()
    }

    fun primaryApiHosts(): List<String> = if (preferHot()) hotPresets else orderedApi()

    fun secondaryApiHosts(): List<String> = if (preferHot()) orderedApi() else hotPresets
}

/** UA 伪装预设。自动 = 拷贝 App 的 UA，最稳。 */
object UaPresets {
    private const val APP =
        "COPY/3.1.1 (iPhone; iOS 17.0; Scale/3.00)"

    private const val IOS_SAFARI =
        "Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) AppleWebKit/605.1.15 " +
            "(KHTML, like Gecko) Version/17.0 Mobile/15E148 Safari/604.1"

    private const val ANDROID_CHROME =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/124.0.0.0 Mobile Safari/537.36"

    private const val DESKTOP =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/126.0.0.0 Safari/537.36"

    val keys = listOf("", "ios", "android", "desktop")

    fun label(key: String): String = when (key) {
        "" -> "自动（拷贝 App）"
        "ios" -> "iPhone Safari"
        "android" -> "Android Chrome"
        "desktop" -> "桌面 Chrome"
        else -> key
    }

    fun resolve(key: String): String = when (key) {
        "ios" -> IOS_SAFARI
        "android" -> ANDROID_CHROME
        "desktop" -> DESKTOP
        else -> APP
    }

    fun current(): String = HostsConfig.load().ua
}

/** 图片域名根，用来换 CDN 时替换 host。 */
internal val ImageHostRoots = listOf(
    "mangacopy.com",
    "copy-manga.com",
    "2026copy.com",
    "copy2026.com",
    "copy2000.online",
    "copy202601.com",
    "hotmangas",
    "fgjfghkkcenter",
)
