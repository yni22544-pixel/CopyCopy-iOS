package com.purecopy.ios.data

import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

data class Paged(
    val items: List<WorkSummary>,
    val total: Int,
)

/**
 * 拷贝漫画（CopyManga）最小可用客户端：只走 JSON API，不做 Web 解密兜底。
 */
object CopySource {

    private fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject
    private fun JsonObject.arr(key: String): JsonArray = (this[key] as? JsonArray) ?: JsonArray(emptyList())
    private fun JsonObject.str(key: String): String {
        val el = this[key] ?: return ""
        if (el is kotlinx.serialization.json.JsonNull) return ""
        return (el as? JsonPrimitive)?.content ?: ""
    }
    private fun JsonObject.bool(key: String, fallback: Boolean = false): Boolean {
        val el = this[key] as? JsonPrimitive ?: return fallback
        return el.content == "true" || el.content == "1"
    }
    private fun JsonObject.int(key: String, fallback: Int = 0): Int {
        val el = this[key] as? JsonPrimitive ?: return fallback
        return el.intOrNull ?: el.content.toIntOrNull() ?: fallback
    }
    private fun JsonElement.asObj(): JsonObject? = this as? JsonObject

    private fun comicSummary(o: JsonObject): WorkSummary? {
        val path = o.str("path_word")
        if (path.isBlank()) return null
        val last = o.obj("last_chapter")
        return WorkSummary(
            contentType = ContentType.MANGA,
            pathWord = path,
            title = o.str("name"),
            cover = o.str("cover"),
            brief = o.str("brief"),
            authors = o.arr("author").mapNotNull { it.asObj()?.str("name")?.ifBlank { null } },
            popular = o.int("popular"),
            statusDisplay = o.obj("status")?.str("display").orEmpty(),
            lastChapterName = last?.str("name")?.ifBlank { null },
            lastChapterId = last?.str("uuid")?.ifBlank { null } ?: o.str("last_chapter_id").ifBlank { null },
        )
    }

    private fun novelSummary(o: JsonObject): WorkSummary? {
        val path = o.str("path_word")
        if (path.isBlank()) return null
        val last = o.obj("last_chapter")
        return WorkSummary(
            contentType = ContentType.NOVEL,
            pathWord = path,
            title = o.str("name"),
            cover = o.str("cover"),
            brief = o.str("brief"),
            authors = o.arr("author").mapNotNull { it.asObj()?.str("name")?.ifBlank { null } },
            popular = o.int("popular"),
            statusDisplay = o.obj("status")?.str("display").orEmpty(),
            lastChapterName = last?.str("name")?.ifBlank { null },
            lastChapterId = last?.str("id")?.ifBlank { null } ?: o.str("last_chapter_id").ifBlank { null },
        )
    }

    private fun paged(o: JsonObject, type: ContentType): Paged {
        val items = o.arr("list").mapNotNull { el ->
            val obj = el.asObj() ?: return@mapNotNull null
            if (type == ContentType.MANGA) comicSummary(obj) else novelSummary(obj)
        }
        return Paged(items, o.int("total", items.size))
    }

    private suspend fun listRequest(path: String, params: Map<String, String>, type: ContentType): Paged {
        if (type == ContentType.NOVEL) {
            return paged(Net.getJson(Net.apiHosts, path, params), type)
        }
        // 漫画目录：按「数据源」决定先走官方 API 还是镜像；空了再试另一侧（限时，避免长时间空白）
        val first = runCatching { Net.getJson(NodeSwitcher.primaryApiHosts(), path, params) }.getOrNull()
        if (first != null) {
            val page = paged(first, type)
            if (page.items.isNotEmpty() || page.total > 0) return page
        }
        val second = withTimeoutOrNull(9_000) {
            runCatching { Net.getJson(NodeSwitcher.secondaryApiHosts(), path, params) }.getOrNull()
        }
        if (second != null) {
            val page = paged(second, type)
            if (page.items.isNotEmpty() || page.total > 0) return page
        }
        if (first != null) return paged(first, type)
        throw ApiException("漫画列表暂时取不到，切到小说或稍后再试")
    }

    suspend fun popular(type: ContentType, offset: Int, limit: Int): Paged = listRequest(
        path = if (type == ContentType.MANGA) "/api/v3/comics" else "/api/v3/books",
        params = buildMap {
            put("ordering", "-popular")
            put("limit", limit.toString())
            put("offset", offset.toString())
            put("platform", "3")
        },
        type = type,
    )

    suspend fun latest(type: ContentType, offset: Int, limit: Int): Paged = listRequest(
        path = if (type == ContentType.MANGA) "/api/v3/comics" else "/api/v3/books",
        params = buildMap {
            put("ordering", "-datetime_updated")
            put("limit", limit.toString())
            put("offset", offset.toString())
            put("platform", "3")
        },
        type = type,
    )

    suspend fun search(type: ContentType, keyword: String, offset: Int, limit: Int): Paged {
        val q = keyword.trim()
        if (q.isEmpty()) return Paged(emptyList(), 0)
        return if (type == ContentType.MANGA) {
            val params = mapOf(
                "platform" to "3",
                "q" to q,
                "limit" to limit.toString(),
                "offset" to offset.toString(),
                "free_type" to "1",
                "_update" to "true",
            )
            val j = runCatching { Net.getJson(Net.apiHosts, "/api/v3/search/comic", params) }.getOrNull()
                ?: withTimeoutOrNull(9_000) {
                    runCatching { Net.getJson(Net.hotHosts, "/api/v3/search/comic", params) }.getOrNull()
                }
                ?: throw ApiException("漫画搜索暂时不可用")
            paged(j, type)
        } else {
            listRequest(
                path = "/api/v3/search/books",
                params = mapOf("q" to q, "limit" to limit.toString(), "offset" to offset.toString()),
                type = type,
            )
        }
    }

    suspend fun detail(type: ContentType, pathWord: String): WorkDetail {
        return if (type == ContentType.MANGA) {
            val j = runCatching { Net.getJson(Net.apiHosts, "/api/v3/comic2/$pathWord", mapOf("platform" to "3")) }
                .getOrNull()
                ?: withTimeoutOrNull(9_000) {
                    runCatching { Net.getJson(Net.hotHosts, "/api/v3/comic2/$pathWord", mapOf("platform" to "3")) }
                        .getOrNull()
                }
                ?: throw ApiException("漫画详情获取失败，换个节点再试")
            val comic = j.obj("comic") ?: j
            val groups = j.obj("groups")?.entries?.mapNotNull { (key, v) ->
                val g = v.asObj() ?: return@mapNotNull null
                GroupMeta(
                    pathWord = g.str("path_word").ifBlank { key },
                    name = g.str("name").ifBlank { key },
                    count = g.int("count"),
                )
            }?.takeIf { it.isNotEmpty() } ?: listOf(GroupMeta("default", "默认"))
            WorkDetail(
                contentType = ContentType.MANGA,
                pathWord = comic.str("path_word").ifBlank { pathWord },
                title = comic.str("name"),
                alias = comic.str("alias"),
                cover = comic.str("cover"),
                brief = comic.str("brief"),
                authors = comic.arr("author").mapNotNull { it.asObj()?.str("name")?.ifBlank { null } },
                themes = comic.arr("theme").mapNotNull { it.asObj()?.str("name")?.ifBlank { null } },
                statusDisplay = comic.obj("status")?.str("display").orEmpty(),
                regionDisplay = comic.obj("region")?.str("display").orEmpty(),
                popular = comic.int("popular"),
                groups = groups,
                isLocked = j.bool("is_lock"),
                lastChapterName = comic.obj("last_chapter")?.str("name").orEmpty(),
            )
        } else {
            val j = Net.getJson(Net.apiHosts, "/api/v3/book/$pathWord")
            val book = j.obj("book") ?: j
            WorkDetail(
                contentType = ContentType.NOVEL,
                pathWord = book.str("path_word").ifBlank { pathWord },
                title = book.str("name"),
                alias = book.str("alias"),
                cover = book.str("cover"),
                brief = book.str("brief"),
                authors = book.arr("author").mapNotNull { it.asObj()?.str("name")?.ifBlank { null } },
                themes = book.arr("theme").mapNotNull { it.asObj()?.str("name")?.ifBlank { null } },
                statusDisplay = book.obj("status")?.str("display").orEmpty(),
                regionDisplay = book.obj("region")?.str("display").orEmpty(),
                popular = book.int("popular"),
                groups = listOf(GroupMeta("volumes", "分卷目录")),
                isLocked = j.bool("is_lock"),
                lastChapterName = book.obj("last_chapter")?.str("name").orEmpty(),
            )
        }
    }

    suspend fun chapters(type: ContentType, pathWord: String, group: String): List<ChapterItem> {
        return if (type == ContentType.MANGA) {
            // 官方接口对游客常返回空目录，空也要回落另一侧再试一次。
            val fromPrimary = runCatching { fetchChapterPages(NodeSwitcher.primaryApiHosts(), pathWord, group) }
                .getOrNull().orEmpty()
            if (fromPrimary.isNotEmpty()) {
                fromPrimary
            } else {
                withTimeoutOrNull(12_000) {
                    runCatching { fetchChapterPages(NodeSwitcher.secondaryApiHosts(), pathWord, group) }.getOrNull()
                }.orEmpty().ifEmpty {
                    throw ApiException("章节目录为空：镜像可能遇到 210/下架限制，可以在设置里切数据源或换节点再试")
                }
            }
        } else {
            val j = Net.getJson(Net.apiHosts, "/api/v3/book/$pathWord/volumes")
            j.arr("list").mapNotNull { el ->
                val o = el.asObj() ?: return@mapNotNull null
                val id = o.str("id")
                if (id.isBlank()) return@mapNotNull null
                ChapterItem(id = id, name = o.str("name"), group = "volumes", index = o.int("index"))
            }
        }
    }

    private suspend fun fetchChapterPages(hosts: List<String>, pathWord: String, group: String): List<ChapterItem> {
        val all = mutableListOf<ChapterItem>()
        var offset = 0
        var guard = 0
        while (guard++ < 30) {
            val params = mapOf("limit" to "100", "offset" to offset.toString())
            val j = Net.getJson(hosts, "/api/v3/comic/$pathWord/group/$group/chapters", params)
            val batch = j.arr("list").mapNotNull { el ->
                val o = el.asObj() ?: return@mapNotNull null
                val id = o.str("uuid")
                if (id.isBlank()) return@mapNotNull null
                ChapterItem(id = id, name = o.str("name"), group = group, index = o.int("index"))
            }
            all += batch
            val total = j.int("total", all.size)
            if (batch.isEmpty() || all.size >= total || batch.size < 100) break
            offset += batch.size
        }
        return all
    }

    /** 题材标签（分类页用）。 */
    suspend fun themes(type: ContentType): List<ThemeTag> {
        val path = if (type == ContentType.MANGA) "/api/v3/theme/comic/count" else "/api/v3/theme/book/count"
        val params = mapOf("free_type" to "1", "limit" to "500", "offset" to "0")
        val j = runCatching { Net.getJson(Net.apiHosts, path, params) }.getOrNull()
            ?: withTimeoutOrNull(9_000) {
                runCatching { Net.getJson(Net.hotHosts, path, params) }.getOrNull()
            }
            ?: throw ApiException("题材列表暂时不可用")
        return j.arr("list").mapNotNull { el ->
            val o = el.asObj() ?: return@mapNotNull null
            val pw = o.str("path_word")
            val name = o.str("name")
            if (pw.isBlank() || name.isBlank()) return@mapNotNull null
            ThemeTag(name = name, pathWord = pw, count = o.int("count"))
        }
    }

    /** 按题材筛选作品。 */
    suspend fun byTheme(
        type: ContentType,
        theme: String,
        ordering: String,
        offset: Int,
        limit: Int,
    ): Paged = listRequest(
        path = if (type == ContentType.MANGA) "/api/v3/comics" else "/api/v3/books",
        params = buildMap {
            if (theme.isNotBlank()) put("theme", theme)
            put("ordering", ordering)
            put("limit", limit.toString())
            put("offset", offset.toString())
            put("platform", "3")
            if (type == ContentType.MANGA) put("free_type", "1")
        },
        type = type,
    )

    /** 排行榜：type 1 漫画 / 2 小说；dateType day / week / month。 */
    suspend fun ranks(type: Int, dateType: String, audience: String = "male"): List<WorkSummary> {
        if (type == 2) {
            // 小说没有官方日/周榜接口：日、周按更新排序，月榜按人气排序（与原版一致）
            val ordering = if (dateType == "month") "-popular" else "-datetime_updated"
            val params = mapOf("ordering" to ordering, "limit" to "60", "offset" to "0", "platform" to "3")
            val j = runCatching { Net.getJson(Net.apiHosts, "/api/v3/books", params) }.getOrNull()
                ?: throw ApiException("小说榜暂时不可用")
            return paged(j, ContentType.NOVEL).items.mapIndexed { i, w -> w.copy(rank = i + 1) }
        }
        val params = mapOf(
            "type" to type.toString(),
            "date_type" to dateType,
            "audience_type" to audience,
            "platform" to "3",
        )
        val j = runCatching { Net.getJson(Net.apiHosts, "/api/v3/ranks", params) }.getOrNull()
            ?: withTimeoutOrNull(9_000) {
                runCatching { Net.getJson(Net.hotHosts, "/api/v3/ranks", params) }.getOrNull()
            }
            ?: throw ApiException("排行榜暂时不可用")
        return j.arr("list").mapIndexedNotNull { i, el ->
            val o = el.asObj() ?: return@mapIndexedNotNull null
            val work = o.obj("comic") ?: o.obj("book") ?: return@mapIndexedNotNull null
            val path = work.str("path_word")
            if (path.isBlank()) return@mapIndexedNotNull null
            WorkSummary(
                contentType = if (type == 1) ContentType.MANGA else ContentType.NOVEL,
                pathWord = path,
                title = work.str("name"),
                cover = work.str("cover"),
                authors = work.arr("author").mapNotNull { it.asObj()?.str("name")?.ifBlank { null } },
                statusDisplay = work.obj("status")?.str("display").orEmpty(),
                popular = work.int("popular", el.asObj()?.int("popular") ?: 0),
                lastChapterName = work.obj("last_chapter")?.str("name").orEmpty(),
                rank = i + 1,
            )
        }
    }

    suspend fun mangaChapter(pathWord: String, chapterId: String): MangaChapter {
        val params = mapOf("platform" to "3")
        val candidates = listOf(
            "/api/v3/comic/$pathWord/chapter2/$chapterId",
            "/api/v3/comic/$pathWord/chapter/$chapterId",
        )
        var j: JsonObject? = null
        var lastMessage: String? = null
        fun usable(root: JsonObject?): Boolean {
            if (root == null) return false
            val code = (root["code"] as? JsonPrimitive)?.intOrNull ?: 0
            if (code != 0 && code != 200) {
                root.str("message").takeIf { it.isNotBlank() }?.let { lastMessage = it }
                return false
            }
            val ch = root.obj("chapter") ?: root
            return ch.arr("contents").isNotEmpty() || ch.arr("words").isNotEmpty()
        }
        // 1) 镜像先试（官方接口对游客经常 code 210 / results=null）
        for (path in candidates) {
            j = withTimeoutOrNull(12_000) {
                runCatching { Net.getJson(Net.hotHosts, path, params) }.getOrNull()
            }
            if (usable(j)) break
            j = null
        }
        // 2) 官方节点
        if (j == null) {
            for (path in candidates) {
                j = runCatching { Net.getJson(Net.apiHosts, path, params) }.getOrNull()
                if (usable(j)) break
                j = null
            }
        }
        val root = j ?: throw ApiException(
            lastMessage?.let { "章节图片获取失败：$it" }
                ?: "章节图片获取失败：该话可能在当前节点被限制，换节点或填 Token 重试",
        )
        val ch = root.obj("chapter") ?: root
        val urls = ch.arr("contents").mapNotNull { it.asObj()?.str("url")?.ifBlank { null }?.let(::absolute)?.let(Net::imageUrl) }
        val words = ch.arr("words").mapNotNull { (it as? JsonPrimitive)?.intOrNull }
        val ordered = if (words.size == urls.size && words.isNotEmpty()) {
            urls.indices.sortedBy { words[it] }.map { urls[it] }
        } else {
            urls
        }
        if (ordered.isEmpty()) throw ApiException("本章没有可显示的图片（可能被锁定）")
        return MangaChapter(
            chapterId = ch.str("uuid").ifBlank { chapterId },
            chapterName = ch.str("name"),
            prevId = ch.str("prev").ifBlank { null },
            nextId = ch.str("next").ifBlank { null },
            isLong = ch.bool("is_long"),
            pages = ordered.mapIndexed { i, u -> MangaPage(i, u) },
        )
    }

    suspend fun novelVolume(pathWord: String, volumeId: String): NovelVolume {
        val j = Net.getJson(Net.apiHosts, "/api/v3/book/$pathWord/volume/$volumeId")
        val vol = j.obj("volume") ?: j
        val locked = j.bool("is_lock")
        val txtAddr = vol.str("txt_addr")
        val txtEncoding = vol.str("txt_encoding")
        val entries = vol.arr("contents").mapNotNull { el ->
            val o = el.asObj() ?: return@mapNotNull null
            NovelEntry(
                name = o.str("name"),
                contentType = o.int("content_type"),
                content = o.str("content"),
                startLines = o.int("start_lines", -1),
                endLines = o.int("end_lines", -1),
            )
        }
        val base = NovelVolume(
            volumeId = vol.str("id").ifBlank { volumeId },
            volumeName = vol.str("name"),
            prevId = vol.str("prev").ifBlank { null },
            nextId = vol.str("next").ifBlank { null },
            blocks = emptyList(),
            isLocked = locked,
        )
        if (locked || txtAddr.isBlank()) return base

        val bytes = runCatching { Net.getBytes(txtAddr) }.getOrNull()
            ?: return base
        val text = decodeBytesOrNull(bytes, txtEncoding) ?: bytes.decodeToString()
        return base.copy(blocks = buildNovelBlocks(text, entries, vol.str("name")))
    }

    private data class NovelEntry(
        val name: String,
        val contentType: Int,
        val content: String,
        val startLines: Int,
        val endLines: Int,
    )

    private fun blockOf(line: String): NovelBlock? {
        val t = decodeNumericReferences(line).trim()
        if (t.isEmpty()) return null
        val url = imageUrlIn(t)
        return if (url != null) NovelBlock("image", Net.imageUrl(absolute(url))) else NovelBlock("paragraph", t)
    }

    private val imgTagRegex = Regex("""(?is)<img[^>]*\bsrc\s*=\s*["']?([^"' >]+)""")
    private val imgMarkerRegex = Regex("""(?is)\[\[?\s*img\s*[:：]?\s*([^\]\s]+)\s*\]?\]""")
    private val bareImageRegex = Regex("""(?i)^(https?:)?//\S+\.(jpg|jpeg|png|webp|gif)(\?\S*)?$""")

    private fun imageUrlIn(text: String): String? {
        imgTagRegex.find(text)?.let { return it.groupValues[1].trim() }
        imgMarkerRegex.find(text)?.let { return it.groupValues[1].trim() }
        if (bareImageRegex.matches(text)) return text
        return null
    }

    private fun buildNovelBlocks(text: String, entries: List<NovelEntry>, volumeName: String): List<NovelBlock> {
        val lines = text.split(Regex("""\r\n|\n|\r"""))
        val blocks = mutableListOf<NovelBlock>()
        val name = volumeName.trim()

        if (entries.isEmpty()) {
            if (name.isNotEmpty()) blocks += NovelBlock("heading", name)
            lines.forEach { line -> blockOf(line)?.let { blocks += it } }
            return blocks
        }

        var lastHeading = name
        entries.forEach { entry ->
            val section = decodeNumericReferences(entry.name.trim())
            when (entry.contentType) {
                2 -> {
                    val url = entry.content.trim()
                    if (url.isNotEmpty()) {
                        blocks += NovelBlock("image", absolute(url))
                        if (section.isNotEmpty()) blocks += NovelBlock("caption", section)
                    }
                }
                else -> {
                    if (section.isNotEmpty() && section != lastHeading) {
                        blocks += NovelBlock("heading", section)
                        lastHeading = section
                    }
                    val start = entry.startLines.coerceAtLeast(0)
                    val end = if (entry.endLines <= 0) lines.size else entry.endLines.coerceAtMost(lines.size)
                    if (start < end) {
                        for (i in start until end) {
                            blockOf(lines[i])?.let { blocks += it }
                        }
                    }
                }
            }
        }

        if (blocks.isEmpty()) {
            if (name.isNotEmpty()) blocks += NovelBlock("heading", name)
            lines.forEach { line -> blockOf(line)?.let { blocks += it } }
        }
        return blocks
    }

    fun absolute(raw: String): String = when {
        raw.startsWith("http://") || raw.startsWith("https://") -> raw
        raw.startsWith("//") -> "https:$raw"
        else -> "https:$raw"
    }

    fun coverUrl(raw: String): String = absolute(raw)
}
