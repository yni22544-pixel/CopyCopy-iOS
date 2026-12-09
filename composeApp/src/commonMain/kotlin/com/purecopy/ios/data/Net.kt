package com.purecopy.ios.data

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.client.statement.readRawBytes
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

class ApiException(message: String) : Exception(message)

internal object Net {
    val hotHosts = listOf(
        "mapi.hotmangasd.com",
        "mapi.hotmangasf.com",
        "mapi.hotmangasg.com",
        "mapi.fgjfghkkcenter.club",
    )

    val apiHosts = listOf(
        "api.copy202601.com",
        "api.copy2000.online",
        "api.2026copy.com",
        "api.mangacopy.com",
        "api.copy-manga.com",
    )

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    var client: HttpClient = buildHttpClient(ProxyConfig.load())
        private set

    /** 代理或账号设置变更后重建客户端（旧客户端保留给在途请求）。 */
    fun reloadClient() {
        client = buildHttpClient(ProxyConfig.load())
    }

    fun applyProxy() = reloadClient()

    /** 当前主 API 域名（用于设置页展示）。 */
    fun currentHostLabel(): String = NodeSwitcher.currentLabel()

    /** 图床 CDN 重写：把图片域名换成用户选的 CDN。 */
    fun imageUrl(url: String): String {
        val pref = NodeSwitcher.cdnPreferred()
        if (pref.isBlank() || url.isBlank() || url.startsWith("local:")) return url
        if (ImageHostRoots.none { url.contains(it) }) return url
        val scheme = if (url.startsWith("http://")) "http://" else "https://"
        val rest = url.removePrefix("http://").removePrefix("https://")
        val slash = rest.indexOf('/')
        val path = if (slash >= 0) rest.substring(slash) else "/"
        return scheme + pref + path
    }

    /** 保存数据源设置后重建客户端（UA/代理变化需要）。 */
    fun applySourceSettings() = reloadClient()

    /** 把用户指定的优先节点排到最前（仅对 API 节点生效）。 */
    private fun ordered(hosts: List<String>): List<String> {
        val preferred = NodeSwitcher.preferred()
        if (preferred.isBlank() || hosts != apiHosts) return hosts
        return listOf(preferred) + hosts.filter { it != preferred }
    }

    suspend fun getJson(
        hosts: List<String>,
        path: String,
        params: Map<String, String> = emptyMap(),
    ): JsonObject {
        var last: Throwable? = null
        for (host in ordered(hosts)) {
            try {
                val text = request("https://$host$path", params)
                return unwrap(text)
            } catch (t: Throwable) {
                last = t
            }
        }
        throw ApiException(last?.message ?: "所有节点均不可达")
    }

    suspend fun getJsonSafe(
        hosts: List<String>,
        path: String,
        params: Map<String, String> = emptyMap(),
    ): JsonObject? = runCatching { getJson(hosts, path, params) }.getOrNull()

    suspend fun request(url: String, params: Map<String, String> = emptyMap()): String {
        val region = NodeSwitcher.regionCode()
        val merged = if (region.isNotBlank() && url.contains("api.")) {
            params + ("region" to region)
        } else {
            params
        }
        val resp = client.get(url) {
            merged.forEach { (k, v) -> parameter(k, v) }
        }
        val text = resp.bodyAsText()
        if (resp.status.value !in 200..299 && text.trimStart().startsWith("<")) {
            throw ApiException("节点维护或限流 (HTTP ${resp.status.value})")
        }
        if (text.isBlank()) throw ApiException("节点无响应 (HTTP ${resp.status.value})")
        return text
    }

    suspend fun getTextAt(url: String): String = request(url)

    /** 表单 POST（登录接口用）。字段值统一做 URL 编码。 */
    suspend fun postForm(host: String, path: String, fields: Map<String, String>): JsonObject {
        val body = fields.entries.joinToString("&") { (k, v) ->
            "${encode(k)}=${encode(v)}"
        }
        val resp = client.post("https://$host$path") {
            contentType(ContentType.Application.FormUrlEncoded)
            setBody(body)
        }
        val text = resp.bodyAsText()
        if (text.isBlank()) throw ApiException("登录接口无响应 (HTTP ${resp.status.value})")
        return unwrap(text)
    }

    private fun encode(value: String): String = buildString {
        value.encodeToByteArray().forEach { byte ->
            val c = byte.toInt() and 0xFF
            val ch = c.toChar()
            if (ch.isLetterOrDigit() || ch == '-' || ch == '_' || ch == '.' || ch == '~') {
                append(ch)
            } else {
                append('%')
                append("0123456789ABCDEF"[c shr 4])
                append("0123456789ABCDEF"[c and 0x0F])
            }
        }
    }

    suspend fun getBytes(url: String): ByteArray {
        val resp = client.get(url) {
            header("Accept", "image/avif,image/webp,image/png,image/*,*/*;q=0.8")
            header("Referer", "https://mangacopy.com/")
        }
        if (resp.status.value !in 200..299) throw ApiException("下载失败 (HTTP ${resp.status.value})")
        return resp.readRawBytes()
    }

    fun unwrap(body: String): JsonObject {
        val root = runCatching { json.parseToJsonElement(body).jsonObject }
            .getOrElse { throw ApiException("响应不是合法 JSON") }
        val code = (root["code"] as? JsonPrimitive)?.contentOrNull?.toIntOrNull()
        if (code != null && code != 200) {
            val msg = (root["message"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            throw ApiException(if (msg.isNotBlank()) msg else "接口返回错误 ($code)")
        }
        val results = root["results"]
        if (results is kotlinx.serialization.json.JsonNull) {
            throw ApiException("接口返回空数据（该内容可能需要登录）")
        }
        return if (results is JsonObject) results else root
    }
}
