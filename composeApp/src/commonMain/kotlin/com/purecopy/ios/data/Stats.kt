package com.purecopy.ios.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class ReadingStats(
    val seconds: Long = 0L,
    val days: List<String> = emptyList(),
)

/** 阅读时长/天数统计：只存总数与去重后的日期，轻量。 */
object Stats {
    private const val KEY = "stats_v1"
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun load(): ReadingStats {
        val raw = Store.get(KEY) ?: return ReadingStats()
        return runCatching { json.decodeFromString<ReadingStats>(raw) }.getOrDefault(ReadingStats())
    }

    fun record(seconds: Long) {
        if (seconds <= 0L) return
        val cur = load()
        val today = formatDate(nowMillis())
        val days = if (cur.days.contains(today)) cur.days else cur.days + today
        Store.put(KEY, json.encodeToString(ReadingStats(cur.seconds + seconds, days)))
    }

    /** 形如「2.4 小时 · 5 天」，没有记录时返回 null。 */
    fun summary(): String? {
        val s = load()
        if (s.seconds <= 0L) return null
        val minutes = s.seconds / 60
        val hours = minutes / 60
        val time = if (hours >= 1) {
            val frac = ((minutes % 60) * 10 / 60).coerceIn(0, 9)
            "$hours.$frac 小时"
        } else {
            "$minutes 分钟"
        }
        return "$time · ${s.days.size} 天"
    }
}
