package com.purecopy.ios.data

/** 详情页内存缓存：从阅读器退回时不再重新拉接口，10 分钟内直接复用。 */
object DetailCache {
    private const val TTL_MS = 10 * 60 * 1000L

    private class Entry(
        val detail: WorkDetail,
        val groups: MutableMap<String, List<ChapterItem>> = mutableMapOf(),
        var at: Long,
    )

    private val entries = mutableMapOf<String, Entry>()

    private fun key(type: ContentType, pathWord: String) = "${type.name}:$pathWord"

    fun detail(type: ContentType, pathWord: String): WorkDetail? = entries[key(type, pathWord)]?.detail

    fun chapters(type: ContentType, pathWord: String, group: String): List<ChapterItem>? =
        entries[key(type, pathWord)]?.groups?.get(group)

    fun fresh(type: ContentType, pathWord: String): Boolean {
        val entry = entries[key(type, pathWord)] ?: return false
        return nowMillis() - entry.at < TTL_MS
    }

    fun putDetail(type: ContentType, pathWord: String, detail: WorkDetail) {
        val k = key(type, pathWord)
        val entry = entries[k]
        if (entry == null) {
            entries[k] = Entry(detail, at = nowMillis())
        } else {
            entries[k] = Entry(detail, entry.groups, nowMillis())
        }
    }

    fun putChapters(type: ContentType, pathWord: String, group: String, list: List<ChapterItem>) {
        val entry = entries[key(type, pathWord)] ?: return
        entry.groups[group] = list
        entry.at = nowMillis()
    }

    fun drop(type: ContentType, pathWord: String) {
        entries.remove(key(type, pathWord))
    }
}
