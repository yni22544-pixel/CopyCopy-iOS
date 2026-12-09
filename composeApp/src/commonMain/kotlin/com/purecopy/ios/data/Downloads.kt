package com.purecopy.ios.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class DownloadEntry(
    val id: String,
    val kind: String,
    val pathWord: String,
    val title: String,
    val cover: String = "",
    val author: String = "",
    val unitId: String,
    val unitName: String,
    val total: Int = 0,
    val done: Int = 0,
    val bytes: Long = 0,
    val state: String = "running",
    val error: String = "",
    val updatedAt: Long = 0,
)

/** 离线缓存：漫画按话存图，小说按卷存文本。 */
object Downloads {
    private const val KEY = "downloads_v1"
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val _entries = MutableStateFlow<List<DownloadEntry>>(emptyList())
    val entries: StateFlow<List<DownloadEntry>> = _entries

    private var loaded = false

    /** 批量缓存的取消令牌：每次 beginBatch 自增，循环里用 isActive 判断是否继续。 */
    private var batchToken = 0

    /** 全局下载作用域：离开详情/阅读页也不中断缓存。 */
    val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    /** 批量缓存的界面状态（放在全局，退出页面后依然能看见进度）。 */
    var batchRunning by mutableStateOf(false)
        private set
    var batchLabel by mutableStateOf("")
        private set

    fun startBatch(
        type: ContentType,
        title: String,
        cover: String,
        pathWord: String,
        chapters: List<ChapterItem>,
        author: String = "",
    ) {
        if (batchRunning || chapters.isEmpty()) return
        batchRunning = true
        batchLabel = "0/${chapters.size}"
        val token = beginBatch()
        scope.launch {
            var i = 0
            for (ch in chapters) {
                if (!isActive(token)) break
                i += 1
                batchLabel = "$i/${chapters.size}"
                runCatching {
                    if (type == ContentType.MANGA) {
                        if (!isCached(pathWord, ch.id, "MANGA", ch.id)) {
                            downloadManga(title, cover, pathWord, ch.id, ch.name, author)
                        }
                    } else {
                        if (!isCached(pathWord, ch.id, "NOVEL", ch.id)) {
                            downloadNovel(title, cover, pathWord, ch.id, ch.name, author)
                        }
                    }
                }
            }
            batchLabel = ""
            batchRunning = false
        }
    }

    fun loadIfNeeded() {
        if (loaded) return
        loaded = true
        val raw = Store.get(KEY) ?: return
        _entries.value = runCatching {
            json.decodeFromString<List<DownloadEntry>>(raw)
        }.getOrDefault(emptyList())
    }

    private fun persist() {
        runCatching { Store.put(KEY, json.encodeToString(_entries.value)) }
    }

    private fun upsert(entry: DownloadEntry) {
        val list = _entries.value.toMutableList()
        val idx = list.indexOfFirst { it.id == entry.id }
        if (idx >= 0) list[idx] = entry.copy(updatedAt = nowMillis()) else list.add(0, entry.copy(updatedAt = nowMillis()))
        _entries.value = list
        persist()
    }

    private fun dirFor(entry: DownloadEntry): String =
        if (entry.kind == "MANGA") "dl/m/${entry.pathWord}/${entry.unitId}" else "dl/n/${entry.pathWord}"

    fun remove(id: String) {
        val entry = _entries.value.firstOrNull { it.id == id } ?: return
        runCatching { FileStore.delete(dirFor(entry)) }
        if (entry.kind == "NOVEL") runCatching { FileStore.delete(novelPath(entry.pathWord, entry.unitId)) }
        _entries.value = _entries.value.filterNot { it.id == id }
        persist()
    }

    fun removeAll() {
        _entries.value.forEach { entry ->
            runCatching { FileStore.delete(dirFor(entry)) }
            if (entry.kind == "NOVEL") runCatching { FileStore.delete(novelPath(entry.pathWord, entry.unitId)) }
        }
        _entries.value = emptyList()
        persist()
    }

    fun totalBytes(): Long = _entries.value.sumOf { it.bytes }

    fun failedCount(): Int = _entries.value.count { it.state == "failed" }

    fun runningCount(): Int = _entries.value.count { it.state == "running" }

    suspend fun retry(entry: DownloadEntry) {
        if (entry.kind == "MANGA") {
            downloadManga(entry.title, entry.cover, entry.pathWord, entry.unitId, entry.unitName, entry.author)
        } else {
            downloadNovel(entry.title, entry.cover, entry.pathWord, entry.unitId, entry.unitName, entry.author)
        }
    }

    fun beginBatch(): Int {
        batchToken += 1
        return batchToken
    }

    fun cancelBatch() {
        batchToken += 1
    }

    fun isActive(token: Int): Boolean = token == batchToken

    fun mangaDir(pathWord: String, chapterId: String): String = "dl/m/$pathWord/$chapterId"

    fun novelPath(pathWord: String, volumeId: String): String = "dl/n/$pathWord/$volumeId.txt"

    fun cachedPageCount(pathWord: String, chapterId: String): Int =
        FileStore.list(mangaDir(pathWord, chapterId)).count { it.endsWith(".bin") }

    fun isCached(pathWord: String, chapterId: String, kind: String, unitId: String): Boolean =
        if (kind == "NOVEL") FileStore.exists(novelPath(pathWord, unitId)) else cachedPageCount(pathWord, chapterId) > 0

    fun readPage(pathWord: String, chapterId: String, index: Int): ByteArray? =
        FileStore.readBytes("${mangaDir(pathWord, chapterId)}/$index.bin")

    fun readNovel(pathWord: String, volumeId: String): String? =
        FileStore.readText(novelPath(pathWord, volumeId))

    suspend fun downloadManga(
        title: String,
        cover: String,
        pathWord: String,
        chapterId: String,
        chapterName: String,
        author: String = "",
    ) {
        val id = "M:$pathWord:$chapterId"
        var entry = DownloadEntry(
            id = id,
            kind = "MANGA",
            pathWord = pathWord,
            title = title,
            cover = cover,
            author = author,
            unitId = chapterId,
            unitName = chapterName,
            state = "running",
        )
        upsert(entry)
        try {
            val chapter = CopySource.mangaChapter(pathWord, chapterId)
            entry = entry.copy(total = chapter.pages.size, error = "")
            upsert(entry)
            chapter.pages.forEachIndexed { index, page ->
                if (FileStore.exists("${mangaDir(pathWord, chapterId)}/$index.bin")) {
                    entry = entry.copy(done = index + 1)
                    upsert(entry)
                    return@forEachIndexed
                }
                val bytes = Net.getBytes(page.url)
                FileStore.write("${mangaDir(pathWord, chapterId)}/$index.bin", bytes)
                entry = entry.copy(done = index + 1, bytes = entry.bytes + bytes.size)
                upsert(entry)
            }
            upsert(entry.copy(state = "done"))
        } catch (t: Throwable) {
            upsert(entry.copy(state = "failed", error = (t.message ?: t.toString()).take(120)))
        }
    }

    suspend fun downloadNovel(
        title: String,
        cover: String,
        pathWord: String,
        volumeId: String,
        volumeName: String,
        author: String = "",
    ) {
        val id = "N:$pathWord:$volumeId"
        val entry = DownloadEntry(
            id = id,
            kind = "NOVEL",
            pathWord = pathWord,
            title = title,
            cover = cover,
            author = author,
            unitId = volumeId,
            unitName = volumeName,
            state = "running",
        )
        upsert(entry)
        try {
            val volume = CopySource.novelVolume(pathWord, volumeId)
            if (volume.isLocked) throw ApiException("这一卷需要登录或购买")
            val text = buildString {
                volume.blocks.forEach { block ->
                    when (block.type) {
                        "heading" -> append("## ").append(block.text).append('\n')
                        "image" -> append("![img] ").append(block.text).append('\n')
                        "caption" -> append("> ").append(block.text).append('\n')
                        else -> append(block.text).append('\n')
                    }
                }
            }
            val data = text.encodeToByteArray()
            FileStore.write(novelPath(pathWord, volumeId), data)
            upsert(
                entry.copy(
                    state = "done",
                    done = volume.blocks.size,
                    total = volume.blocks.size,
                    bytes = data.size.toLong(),
                    error = "",
                ),
            )
        } catch (t: Throwable) {
            upsert(entry.copy(state = "failed", error = (t.message ?: t.toString()).take(120)))
        }
    }

    fun parseNovelText(text: String): List<NovelBlock> = text.lineSequence()
        .filter { it.isNotBlank() }
        .map { line ->
            when {
                line.startsWith("## ") -> NovelBlock("heading", line.removePrefix("## "))
                line.startsWith("![img] ") -> NovelBlock("image", line.removePrefix("![img] "))
                line.startsWith("> ") -> NovelBlock("caption", line.removePrefix("> "))
                else -> NovelBlock("paragraph", line)
            }
        }
        .toList()
}
