package com.purecopy.ios.data

import kotlinx.serialization.Serializable

@Serializable
enum class ContentType { MANGA, NOVEL }

@Serializable
data class WorkSummary(
    val contentType: ContentType,
    val pathWord: String,
    val title: String,
    val cover: String = "",
    val brief: String = "",
    val authors: List<String> = emptyList(),
    val popular: Int = 0,
    val statusDisplay: String = "",
    val lastChapterName: String? = null,
    val lastChapterId: String? = null,
    val rank: Int = 0,
)

@Serializable
data class ThemeTag(
    val name: String,
    val pathWord: String,
    val count: Int = 0,
)

@Serializable
data class GroupMeta(
    val pathWord: String = "default",
    val name: String = "默认",
    val count: Int = 0,
)

@Serializable
data class WorkDetail(
    val contentType: ContentType,
    val pathWord: String,
    val title: String,
    val alias: String = "",
    val cover: String = "",
    val brief: String = "",
    val authors: List<String> = emptyList(),
    val themes: List<String> = emptyList(),
    val statusDisplay: String = "",
    val regionDisplay: String = "",
    val popular: Int = 0,
    val groups: List<GroupMeta> = emptyList(),
    val isLocked: Boolean = false,
    val lastChapterName: String = "",
)

@Serializable
data class ChapterItem(
    val id: String,
    val name: String,
    val index: Int = 0,
    val group: String = "default",
)

@Serializable
data class MangaPage(
    val index: Int,
    val url: String,
)

@Serializable
data class MangaChapter(
    val chapterId: String,
    val chapterName: String,
    val prevId: String? = null,
    val nextId: String? = null,
    val isLong: Boolean = false,
    val pages: List<MangaPage> = emptyList(),
)

@Serializable
data class NovelBlock(
    val type: String,
    val text: String,
)

@Serializable
data class NovelVolume(
    val volumeId: String,
    val volumeName: String,
    val prevId: String? = null,
    val nextId: String? = null,
    val blocks: List<NovelBlock> = emptyList(),
    val isLocked: Boolean = false,
)

fun List<WorkSummary>.withType(type: ContentType): List<WorkSummary> = map { it.copy(contentType = type) }
