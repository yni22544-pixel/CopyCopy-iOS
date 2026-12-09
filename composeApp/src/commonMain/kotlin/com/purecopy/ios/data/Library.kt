package com.purecopy.ios.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class ShelfEntry(
    val type: ContentType,
    val pathWord: String,
    val title: String,
    val cover: String = "",
    val author: String = "",
    val group: String = "default",
    val chapterId: String? = null,
    val chapterName: String? = null,
    val pageIndex: Int = 0,
    val pageTotal: Int = 0,
    val updatedAt: Long = 0L,
    val addedAt: Long = 0L,
    val lastReadAt: Long = 0L,
    /** 旧字段：单书架归属，仅用于兼容老数据。 */
    val shelf: String = DEFAULT_SHELF,
    /** 所属书架集合；一本书可以同时在多个书架里。 */
    val shelves: List<String> = emptyList(),
) {
    /** 唯一标识（书架列表用）。 */
    val key: String get() = (if (type == ContentType.MANGA) "M:" else "N:") + pathWord

    /** 最后读到的单元名（章节名）。 */
    val lastUnitName: String get() = chapterName.orEmpty()

    /** 本话读到百分之几。 */
    val progress: String
        get() {
            if (pageTotal <= 0) return ""
            val pct = ((pageIndex + 1) * 100 / pageTotal).coerceIn(0, 100)
            return pct.toString() + "%"
        }
}

/** 一本书实际所属的书架（兼容老数据）。 */
fun ShelfEntry.shelfKeys(): List<String> =
    if (shelves.isNotEmpty()) shelves.distinct() else listOf(shelf)

/** 默认书架的 key（显示名可改，key 不变，避免迁移旧数据）。 */
const val DEFAULT_SHELF = "default"

/** 书架排序方式。 */
@Serializable
enum class ShelfSort(val label: String) {
    RECENT("最近阅读"),
    ADDED("加入时间"),
    TITLE("书名"),
}

/** 本地书架 + 阅读进度，存在平台 KV 里。 */
object Library {
    private const val KEY = "shelf_v1"
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private var cache: MutableList<ShelfEntry>? = null

    private fun load(): MutableList<ShelfEntry> {
        cache?.let { return it }
        val raw = Store.get(KEY)
        val list = if (raw.isNullOrBlank()) {
            mutableListOf()
        } else {
            runCatching { json.decodeFromString<List<ShelfEntry>>(raw).toMutableList() }
                .getOrElse { mutableListOf() }
        }
        cache = list
        return list
    }

    private fun persist() {
        val list = cache ?: return
        Store.put(KEY, json.encodeToString(list))
    }

    /** 丢掉内存缓存，让下次读取走 Store（WebDAV 恢复后调用）。 */
    fun invalidate() {
        cache = null
    }

    private fun nextSeq(): Long {
        val wall = nowMillis()
        val prev = Store.get("shelf_seq")?.toLongOrNull() ?: 0L
        val seq = maxOf(prev + 1L, wall)
        Store.put("shelf_seq", seq.toString())
        return seq
    }

    fun all(sort: ShelfSort = ShelfSort.RECENT, titleDesc: Boolean = false): List<ShelfEntry> {
        val list = load().toList()
        return when (sort) {
            ShelfSort.RECENT -> list.sortedByDescending { maxOf(it.lastReadAt, it.updatedAt) }
            ShelfSort.ADDED -> list.sortedByDescending { it.addedAt }
            ShelfSort.TITLE -> if (titleDesc) list.sortedByDescending { it.title } else list.sortedBy { it.title }
        }
    }

    // ---- 多书架 ----

    private const val KEY_SHELVES = "shelves_v1"
    private const val KEY_DEFAULT_NAME = "default_shelf_name_v1"

    fun defaultShelfName(): String = Store.get(KEY_DEFAULT_NAME).orEmpty().ifBlank { "默认书架" }

    fun renameDefaultShelf(name: String) {
        val n = name.trim()
        if (n.isNotBlank()) Store.put(KEY_DEFAULT_NAME, n)
    }

    fun customShelves(): List<String> =
        Store.get(KEY_SHELVES).orEmpty()
            .split('\n')
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()

    private fun saveCustom(list: List<String>) = Store.put(KEY_SHELVES, list.joinToString("\n"))

    fun createShelf(name: String): Boolean {
        val n = name.trim()
        if (n.isBlank() || n == defaultShelfName() || n in customShelves()) return false
        saveCustom(customShelves() + n)
        return true
    }

    /** 自定义书架改名；默认书架改名走 renameDefaultShelf。 */
    fun renameShelf(key: String, name: String): Boolean {
        val n = name.trim()
        if (key == DEFAULT_SHELF || n.isBlank() || n == defaultShelfName()) return false
        val customs = customShelves()
        if (n in customs && n != key) return false
        val list = load()
        var changed = false
        for (i in list.indices) {
            val keys = list[i].shelfKeys()
            if (key in keys) {
                list[i] = list[i].copy(shelves = keys.map { if (it == key) n else it }, shelf = n)
                changed = true
            }
        }
        saveCustom(customs.map { if (it == key) n else it })
        if (changed) persist()
        return true
    }

    fun removeShelf(key: String) {
        if (key == DEFAULT_SHELF) return
        val list = load()
        for (i in list.indices) {
            val keys = list[i].shelfKeys()
            if (key in keys) {
                val next = keys.filter { it != key }.ifEmpty { listOf(DEFAULT_SHELF) }
                list[i] = list[i].copy(shelves = next, shelf = next.first())
            }
        }
        saveCustom(customShelves().filter { it != key })
        persist()
    }

    /** 默认书架在前，其余按创建顺序；值为书数（同一本书在多个书架各计一次）。 */
    fun shelves(): List<Pair<String, Int>> {
        val counts = mutableMapOf<String, Int>()
        load().forEach { e -> e.shelfKeys().forEach { k -> counts[k] = (counts[k] ?: 0) + 1 } }
        return buildList {
            add(DEFAULT_SHELF to (counts[DEFAULT_SHELF] ?: 0))
            customShelves().forEach { add(it to (counts[it] ?: 0)) }
        }
    }

    fun shelfName(key: String): String = if (key == DEFAULT_SHELF) defaultShelfName() else key

    fun entries(shelfKey: String, sort: ShelfSort, desc: Boolean = true): List<ShelfEntry> {
        val list = load().filter { shelfKey in it.shelfKeys() }
        return when (sort) {
            ShelfSort.RECENT ->
                if (desc) list.sortedByDescending { maxOf(it.lastReadAt, it.updatedAt) }
                else list.sortedBy { maxOf(it.lastReadAt, it.updatedAt) }
            ShelfSort.ADDED ->
                if (desc) list.sortedByDescending { it.addedAt } else list.sortedBy { it.addedAt }
            ShelfSort.TITLE ->
                if (desc) list.sortedByDescending { it.title } else list.sortedBy { it.title }
        }
    }

    /** 这本书在哪些书架里。 */
    fun membership(type: ContentType, pathWord: String): List<String> =
        find(type, pathWord)?.shelfKeys().orEmpty()

    /** 直接把一本书的书架归属设成 keys（空集合 = 从书架移除）。 */
    fun setMembership(summary: WorkSummary, keys: Set<String>, group: String = "default") {
        val list = load()
        val idx = list.indexOfFirst { it.type == summary.contentType && it.pathWord == summary.pathWord }
        val merged = keys.filter { it.isNotBlank() }.ifEmpty {
            if (idx >= 0) listOf(DEFAULT_SHELF) else emptyList()
        }
        if (idx >= 0) {
            if (keys.isEmpty()) {
                list.removeAt(idx)
            } else {
                list[idx] = list[idx].copy(shelves = merged, shelf = merged.first())
            }
        } else if (merged.isNotEmpty()) {
            val now = nextSeq()
            list.add(
                ShelfEntry(
                    type = summary.contentType,
                    pathWord = summary.pathWord,
                    title = summary.title,
                    cover = summary.cover,
                    group = group,
                    updatedAt = now,
                    addedAt = now,
                    shelf = merged.first(),
                    shelves = merged,
                ),
            )
        }
        persist()
    }

    fun removeMany(entries: List<ShelfEntry>) {
        val list = load()
        val keys = entries.map { it.type to it.pathWord }.toSet()
        val before = list.size
        list.removeAll { (it.type to it.pathWord) in keys }
        if (list.size != before) persist()
    }

    fun find(type: ContentType, pathWord: String): ShelfEntry? =
        load().firstOrNull { it.type == type && it.pathWord == pathWord }

    fun isOnShelf(type: ContentType, pathWord: String): Boolean = find(type, pathWord) != null

    /** 把云端收藏并进本地书架，返回新增条数（已存在的保持本地进度）。 */
    fun mergeRemote(type: ContentType, items: List<WorkSummary>): Int {
        val list = load()
        val existing = list.map { it.type to it.pathWord }.toSet()
        var added = 0
        val now = nextSeq()
        items.forEach { w ->
            val key = type to w.pathWord
            if (key in existing) return@forEach
            list += ShelfEntry(
                type = type,
                pathWord = w.pathWord,
                title = w.title,
                cover = w.cover,
                addedAt = now,
                updatedAt = now,
            )
            added++
        }
        if (added > 0) persist()
        return added
    }

    /** 切换「是否在某个书架里」，返回切换后是否在这个书架。 */
    fun toggle(summary: WorkSummary, shelfKey: String = DEFAULT_SHELF): Boolean {
        val list = load()
        val idx = list.indexOfFirst { it.type == summary.contentType && it.pathWord == summary.pathWord }
        if (idx >= 0) {
            val keys = list[idx].shelfKeys()
            val next = if (shelfKey in keys) keys - shelfKey else keys + shelfKey
            return if (next.isEmpty()) {
                list.removeAt(idx)
                persist()
                false
            } else {
                list[idx] = list[idx].copy(shelves = next, shelf = next.first())
                persist()
                true
            }
        }
        val now = nextSeq()
        list.add(
            ShelfEntry(
                type = summary.contentType,
                pathWord = summary.pathWord,
                title = summary.title,
                cover = summary.cover,
                updatedAt = now,
                addedAt = now,
                shelf = shelfKey,
                shelves = listOf(shelfKey),
            ),
        )
        persist()
        return true
    }

    fun remove(type: ContentType, pathWord: String) {
        val list = load()
        val idx = list.indexOfFirst { it.type == type && it.pathWord == pathWord }
        if (idx >= 0) {
            list.removeAt(idx)
            persist()
        }
    }

    fun saveProgress(
        type: ContentType,
        pathWord: String,
        group: String,
        chapterId: String,
        chapterName: String,
        title: String = "",
        cover: String = "",
        author: String = "",
        pageIndex: Int = 0,
        pageTotal: Int = 0,
    ) {
        val list = load()
        val idx = list.indexOfFirst { it.type == type && it.pathWord == pathWord }
        // 没开「自动加入默认书架」时，只更新已在架上的书，不新建
        if (idx < 0 && !ReaderSettings.prefs.autoAddShelf) return
        val now = nextSeq()
        if (idx >= 0) {
            list[idx] = list[idx].copy(
                title = title.ifBlank { list[idx].title },
                cover = cover.ifBlank { list[idx].cover },
                author = author.ifBlank { list[idx].author },
                group = group,
                chapterId = chapterId,
                chapterName = chapterName,
                pageIndex = pageIndex,
                pageTotal = pageTotal,
                updatedAt = now,
                lastReadAt = now,
            )
        } else {
            list.add(
                ShelfEntry(
                    type = type,
                    pathWord = pathWord,
                    title = title.ifBlank { pathWord },
                    cover = cover,
                    author = author.ifBlank { DetailCache.detail(type, pathWord)?.authors?.joinToString(" / ").orEmpty() },
                    group = group,
                    chapterId = chapterId,
                    chapterName = chapterName,
                    pageIndex = pageIndex,
                    pageTotal = pageTotal,
                    updatedAt = now,
                    addedAt = now,
                    lastReadAt = now,
                ),
            )
        }
        persist()
    }

    // ---- 最近浏览 ----

    private const val HISTORY_KEY = "history_v1"

    fun history(): List<HistoryEntry> {
        val raw = Store.get(HISTORY_KEY) ?: return emptyList()
        return runCatching { json.decodeFromString<List<HistoryEntry>>(raw) }.getOrDefault(emptyList())
    }

    fun recordHistory(type: ContentType, pathWord: String, title: String, cover: String) {
        if (pathWord.isBlank() || title.isBlank()) return
        val list = history().filterNot { it.type == type && it.pathWord == pathWord }.toMutableList()
        list.add(0, HistoryEntry(type, pathWord, title, cover, nextSeq()))
        Store.put(HISTORY_KEY, json.encodeToString(list.take(30)))
    }

    fun clearHistory() {
        Store.put(HISTORY_KEY, "[]")
    }
}

/** 记住每本书上次选中的章节组（默认/单行本/其它汉化版）。 */
object GroupMemory {
    fun get(pathWord: String): String? =
        Store.get("group_$pathWord")?.takeIf { it.isNotBlank() }

    fun set(pathWord: String, group: String) {
        Store.put("group_$pathWord", group)
    }
}

@Serializable
data class HistoryEntry(
    val type: ContentType,
    val pathWord: String,
    val title: String,
    val cover: String = "",
    val at: Long = 0L,
)
