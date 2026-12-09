package com.purecopy.ios.data

import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/** WebDAV 备份配置（坚果云 / Alist / Nextcloud 都走标准 WebDAV）。 */
@Serializable
data class WebDavConfig(
    val url: String = "",
    val user: String = "",
    val password: String = "",
) {
    val ready: Boolean get() = url.startsWith("http") && user.isNotBlank() && password.isNotBlank()
}

object WebDav {
    private const val KEY = "webdav_v1"
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    // 需要备份的本地键：书架、历史、阅读偏好、节点、代理、序号
    private val BACKUP_KEYS = listOf(
        "shelf_v1",
        "shelf_seq",
        "history_v1",
        "reader_prefs_v2",
        "hosts_v1",
        "proxy_v1",
    )

    fun load(): WebDavConfig {
        val raw = Store.get(KEY) ?: return WebDavConfig()
        return runCatching { json.decodeFromString<WebDavConfig>(raw) }.getOrDefault(WebDavConfig())
    }

    fun save(config: WebDavConfig) {
        val payload = buildJsonObject {
            put("url", config.url.trim())
            put("user", config.user.trim())
            put("password", config.password)
        }
        Store.put(KEY, payload.toString())
    }

    suspend fun upload(): String {
        val cfg = load()
        if (!cfg.ready) throw ApiException("先填 WebDAV 地址、账号和密码")
        val payload = buildJsonObject {
            put("app", "copycopy-ios")
            put("version", 1)
            put("exportedAt", nowMillis())
            putJsonObject("data") {
                BACKUP_KEYS.forEach { key ->
                    Store.get(key)?.let { value -> put(key, value) }
                }
            }
        }
        val client = buildHttpClient(ProxyConfig.load())
        try {
            val resp = client.put(cfg.url.trim()) {
                header(HttpHeaders.Authorization, basicAuth(cfg.user.trim(), cfg.password))
                contentType(ContentType.Application.Json)
                setBody(payload.toString())
            }
            if (resp.status.value !in 200..299) {
                throw ApiException("上传失败 (HTTP ${resp.status.value})：${resp.bodyAsText().take(120)}")
            }
            return "已备份 ${BACKUP_KEYS.count { Store.get(it) != null }} 项到云端"
        } finally {
            client.close()
        }
    }

    suspend fun restore(): String {
        val cfg = load()
        if (!cfg.ready) throw ApiException("先填 WebDAV 地址、账号和密码")
        val client = buildHttpClient(ProxyConfig.load())
        try {
            val resp = client.get(cfg.url.trim()) {
                header(HttpHeaders.Authorization, basicAuth(cfg.user.trim(), cfg.password))
            }
            val body = resp.bodyAsText()
            if (resp.status.value !in 200..299) throw ApiException("读取失败 (HTTP ${resp.status.value})")
            val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
                ?: throw ApiException("备份文件不是合法 JSON")
            val data = root["data"] as? JsonObject ?: throw ApiException("备份里没有数据")
            var count = 0
            data.forEach { (key, element) ->
                val value = (element as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull
                if (key in BACKUP_KEYS && value != null) {
                    Store.put(key, value)
                    count++
                }
            }
            ReaderSettings.reload()
            Library.invalidate()
            Net.applySourceSettings()
            return "已恢复 $count 项本地数据"
        } finally {
            client.close()
        }
    }

    private fun basicAuth(user: String, password: String): String {
        val raw = "$user:$password"
        val b64 = base64(raw.encodeToByteArray())
        return "Basic $b64"
    }

    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

    private fun base64(bytes: ByteArray): String {
        val out = StringBuilder((bytes.size + 2) / 3 * 4)
        var i = 0
        while (i < bytes.size) {
            val b0 = bytes[i].toInt() and 0xFF
            val b1 = if (i + 1 < bytes.size) bytes[i + 1].toInt() and 0xFF else -1
            val b2 = if (i + 2 < bytes.size) bytes[i + 2].toInt() and 0xFF else -1
            out.append(ALPHABET[b0 shr 2])
            out.append(ALPHABET[((b0 and 0x03) shl 4) or (if (b1 >= 0) b1 shr 4 else 0)])
            out.append(if (b1 >= 0) ALPHABET[((b1 and 0x0F) shl 2) or (if (b2 >= 0) b2 shr 6 else 0)] else '=')
            out.append(if (b2 >= 0) ALPHABET[b2 and 0x3F] else '=')
            i += 3
        }
        return out.toString()
    }
}
