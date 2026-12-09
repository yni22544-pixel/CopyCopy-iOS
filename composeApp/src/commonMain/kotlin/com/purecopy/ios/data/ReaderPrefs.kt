package com.purecopy.ios.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
enum class MangaReadMode(val label: String) {
    WEBTOON("条漫竖滑"),
    LEFT_TO_RIGHT("左到右翻页"),
    RIGHT_TO_LEFT("日漫右到左"),
}

@Serializable
enum class NovelPageMode(val label: String) {
    SCROLL("上下滚动"),
    SLIDE("左右平移"),
}

@Serializable
enum class NovelTheme(val label: String, val background: Long, val text: Long) {
    PAPER("纯白纸张", 0xFFFFFFFF, 0xFF1F2329),
    PARCHMENT("暖色羊皮", 0xFFF5ECD7, 0xFF3A2E20),
    MINT("护眼青绿", 0xFFE8F1E4, 0xFF22301F),
    DARK("柔和暗夜", 0xFF1C1F24, 0xFFCFD6DF),
}

@Serializable
data class ReaderPrefs(
    val mangaMode: MangaReadMode = MangaReadMode.WEBTOON,
    val mangaKeepScreenOn: Boolean = true,
    val autoNextChapter: Boolean = true,
    val tapToTurnPage: Boolean = true,
    val novelAutoNextVolume: Boolean = true,
    val chapterDesc: Boolean = false,
    val novelPageMode: NovelPageMode = NovelPageMode.SCROLL,
    val novelTheme: NovelTheme = NovelTheme.PARCHMENT,
    val fontSizeSp: Float = 18f,
    val lineHeightMultiplier: Float = 1.65f,
    val paragraphSpacingDp: Float = 12f,
    val horizontalPaddingDp: Float = 20f,
    val useSerifFont: Boolean = false,
    /** 小说字体族：sans（默认）/ serif（宋体）/ mono（等宽）。 */
    val novelFont: String = "sans",
    val t2sGlobal: Boolean = true,
    val t2sNovel: Boolean = true,
    // 首页「继续阅读」卡片是否显示（卡片上的 × 也会把它关掉）
    val showContinueCard: Boolean = true,
    // 阅读过的书是否自动加入默认书架
    val autoAddShelf: Boolean = true,
    // 书架筛选：当前书架 / 排序 / 正倒序
    val shelfKey: String = DEFAULT_SHELF,
    val shelfSort: ShelfSort = ShelfSort.RECENT,
    val shelfDesc: Boolean = true,
)

object ReaderSettings {
    private const val KEY = "reader_prefs_v2"
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        // 旧版本写下的 prefs 里若有 null/缺字段，不要让整份配置解析失败回默认值
        coerceInputValues = true
        explicitNulls = false
    }

    var prefs by mutableStateOf(load())
        private set

    private fun load(): ReaderPrefs {
        val raw = Store.get(KEY) ?: return ReaderPrefs()
        return runCatching { json.decodeFromString<ReaderPrefs>(raw) }.getOrDefault(ReaderPrefs())
    }

    fun update(transform: (ReaderPrefs) -> ReaderPrefs) {
        val next = transform(prefs)
        prefs = next
        Store.put(KEY, json.encodeToString(next))
    }

    /** 从本地重新读一遍（WebDAV 恢复后调用）。 */
    fun reload() {
        prefs = load()
    }

    /** 恢复默认阅读偏好。 */
    fun reset() {
        update { ReaderPrefs() }
    }
}
