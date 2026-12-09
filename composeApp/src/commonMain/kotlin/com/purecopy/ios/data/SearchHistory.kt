package com.purecopy.ios.data

/** 本地搜索历史（最多 12 条，最近在前）。 */
object SearchHistory {
    private const val KEY = "search_history_v1"
    private const val LIMIT = 12

    fun all(): List<String> =
        (Store.get(KEY) ?: "").split('\n').map { it.trim() }.filter { it.isNotEmpty() }

    fun add(keyword: String) {
        val q = keyword.trim()
        if (q.isEmpty()) return
        val list = all().filterNot { it == q }.toMutableList()
        list.add(0, q)
        Store.put(KEY, list.take(LIMIT).joinToString("\n"))
    }

    fun remove(keyword: String) {
        Store.put(KEY, all().filterNot { it == keyword }.joinToString("\n"))
    }

    fun clear() {
        Store.put(KEY, "")
    }
}
