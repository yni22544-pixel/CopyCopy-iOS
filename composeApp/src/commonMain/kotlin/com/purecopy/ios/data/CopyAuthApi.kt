package com.purecopy.ios.data

import kotlin.random.Random

/** 拷贝账号登录 / Token 校验 / 云端收藏拉取。 */
object CopyAuthApi {
    /** 账号密码登录：先走 App 接口，失败再走网页通道。 */
    suspend fun login(username: String, password: String): CopyProfile {
        val appError = runCatching { loginViaApp(username, password) }
        appError.getOrNull()?.let { return it }
        val web = runCatching { loginViaWeb(username, password) }
        return web.getOrNull()
            ?: throw ApiException(appError.exceptionOrNull()?.message ?: web.exceptionOrNull()?.message ?: "登录失败")
    }

    private suspend fun loginViaApp(username: String, password: String): CopyProfile {
        val salt = Random.nextInt(0, 9999)
        val encoded = base64Encode("$password-$salt".encodeToByteArray())
        val fields = mapOf(
            "username" to username.trim(),
            "password" to encoded,
            "salt" to salt.toString(),
        )
        var last: Throwable? = null
        for (host in Net.apiHosts) {
            val r = runCatching { Net.postForm(host, "/api/v3/login", fields) }
            r.getOrNull()?.let { results ->
                val token = results.strOrEmpty("token")
                if (token.isNotBlank()) return profileOf(results, token, username)
            }
            last = r.exceptionOrNull() ?: last
        }
        throw ApiException(last?.message ?: "App 通道登录失败")
    }

    private suspend fun loginViaWeb(username: String, password: String): CopyProfile {
        val salt = Random.nextInt(100_000, 999_999)
        val encoded = base64Encode("$password-$salt".encodeToByteArray())
        val fields = mapOf(
            "username" to username.trim(),
            "password" to encoded,
            "salt" to salt.toString(),
            "platform" to "2",
            "version" to "2025.12.10",
            "source" to "freeSite",
        )
        var last: Throwable? = null
        for (host in WebLoginHosts + Net.apiHosts) {
            val r = runCatching { Net.postForm(host, "/api/kb/web/login", fields) }
            r.getOrNull()?.let { results ->
                val token = results.strOrEmpty("token")
                if (token.isNotBlank()) return profileOf(results, token, username)
            }
            last = r.exceptionOrNull() ?: last
        }
        throw ApiException(last?.message ?: "网页通道登录失败")
    }

    /** 用 Token 拉一次会员信息，验证是否仍然有效。 */
    suspend fun verify(token: String): CopyProfile {
        val clean = token.trim()
        if (clean.isBlank()) throw ApiException("Token 为空")
        val saved = Auth.token
        // 校验期间临时带上候选 Token
        Auth.save(clean)
        return try {
            val results = Net.getJson(Net.apiHosts, "/api/v3/member/info")
            profileOf(results, clean, Auth.username)
        } catch (t: Throwable) {
            if (saved.isNotBlank()) Auth.save(saved) else Auth.clear()
            throw t
        }
    }

    /** 云端收藏（漫画/小说），最多 200 条。 */
    suspend fun remoteCollections(type: ContentType, token: String): List<WorkSummary> {
        val clean = token.trim()
        if (clean.isBlank()) throw ApiException("请先登录")
        val saved = Auth.token
        Auth.save(clean)
        try {
            val path = if (type == ContentType.MANGA) "/api/v3/member/collect/comics" else "/api/v3/member/collect/books"
            val key = if (type == ContentType.MANGA) "comic" else "book"
            val all = mutableListOf<WorkSummary>()
            var offset = 0
            while (offset < 200) {
                val params = mapOf(
                    "free_type" to "1",
                    "limit" to "20",
                    "offset" to offset.toString(),
                    "ordering" to "-datetime_modifier",
                )
                val j = Net.getJson(Net.apiHosts, path, params)
                val list = (j["list"] as? kotlinx.serialization.json.JsonArray)
                    ?: kotlinx.serialization.json.JsonArray(emptyList())
                list.forEach { el ->
                    val o = el as? kotlinx.serialization.json.JsonObject
                    val inner = o?.get(key) as? kotlinx.serialization.json.JsonObject
                    val summary = inner?.let { summaryOf(it, type) }
                    if (summary != null) all += summary
                }
                val total = (j["total"] as? kotlinx.serialization.json.JsonPrimitive)?.content?.toIntOrNull() ?: all.size
                if (list.isEmpty() || all.size >= total) break
                offset += list.size
            }
            return all
        } finally {
            if (saved.isNotBlank()) Auth.save(saved) else Auth.clear()
        }
    }

    private fun summaryOf(
        o: kotlinx.serialization.json.JsonObject,
        type: ContentType,
    ): WorkSummary? {
        val pathWord = o.strOrEmpty("path_word")
        val title = o.strOrEmpty("name").ifBlank { o.strOrEmpty("title") }
        if (pathWord.isBlank() || title.isBlank()) return null
        val author = when (val a = o["author"]) {
            is kotlinx.serialization.json.JsonArray -> a.mapNotNull {
                (it as? kotlinx.serialization.json.JsonPrimitive)?.content?.takeIf(String::isNotBlank)
            }
            is kotlinx.serialization.json.JsonObject -> listOfNotNull(
                (a["name"] as? kotlinx.serialization.json.JsonPrimitive)?.content,
            )
            else -> emptyList()
        }
        return WorkSummary(
            contentType = type,
            pathWord = pathWord,
            title = title,
            cover = o.strOrEmpty("cover"),
            authors = author,
            popular = (o["popular"] as? kotlinx.serialization.json.JsonPrimitive)?.content?.toIntOrNull() ?: 0,
            statusDisplay = o.strOrEmpty("status").let { s ->
                when (s) {
                    "0" -> "连载中"
                    "1" -> "已完结"
                    else -> s
                }
            },
        )
    }

    private fun profileOf(
        results: kotlinx.serialization.json.JsonObject,
        token: String,
        fallbackName: String,
    ): CopyProfile = CopyProfile(
        token = token,
        userId = results.strOrEmpty("user_id"),
        username = results.strOrEmpty("username").ifBlank { fallbackName.trim() },
        nickname = results.strOrEmpty("nickname"),
        avatar = results.strOrEmpty("avatar"),
    )

    private fun kotlinx.serialization.json.JsonObject.strOrEmpty(key: String): String =
        (this[key] as? kotlinx.serialization.json.JsonPrimitive)?.content.orEmpty()
}
