package com.purecopy.ios.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.purecopy.ios.data.ChapterItem
import com.purecopy.ios.data.ChineseConverter
import com.purecopy.ios.data.ContentType
import com.purecopy.ios.data.CopySource
import com.purecopy.ios.data.DetailCache
import com.purecopy.ios.data.Downloads
import com.purecopy.ios.data.GroupMemory
import com.purecopy.ios.data.Library
import com.purecopy.ios.data.ReaderSettings
import com.purecopy.ios.data.WorkDetail
import com.purecopy.ios.data.WorkSummary
import kotlinx.coroutines.launch

@Composable
fun DetailScreen(
    type: ContentType,
    pathWord: String,
    onBack: () -> Unit,
    onOpenManga: (String, String, String, String, Int) -> Unit,
    onOpenNovel: (String, String, String) -> Unit,
    onOpenAuthor: (String) -> Unit,
    onOpenWork: (ContentType, String) -> Unit = { _, _ -> },
    onTagClick: (String, ContentType) -> Unit = { _, _ -> },
) {
    var detail by remember { mutableStateOf(DetailCache.detail(type, pathWord)) }
    var chapters by remember { mutableStateOf(emptyList<ChapterItem>()) }
    var group by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(detail == null) }
    var chaptersLoading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val prefs = ReaderSettings.prefs
    val orderedChapters = if (prefs.chapterDesc) chapters.reversed() else chapters
    var siblings by remember { mutableStateOf(emptyList<WorkSummary>()) }
    var siblingTried by remember { mutableStateOf(false) }
    var onShelf by remember { mutableStateOf(Library.isOnShelf(type, pathWord)) }
    var progress by remember { mutableStateOf(Library.find(type, pathWord)) }
    val scope = rememberCoroutineScope()
    var showBatchPick by remember { mutableStateOf(false) }
    var batchPicked by remember { mutableStateOf<Set<String>>(emptySet()) }
    var shelfPickerOpen by remember { mutableStateOf(false) }

    fun startBatch(list: List<ChapterItem>) {
        val d = detail ?: return
        if (list.isEmpty()) return
        Downloads.startBatch(type, d.title, d.cover, pathWord, list, d.authors.joinToString(" / "))
    }

    fun pickGroup(d: WorkDetail): String {
        val remembered = GroupMemory.get(pathWord)
        return d.groups.firstOrNull { g -> g.pathWord == remembered }?.pathWord
            ?: d.groups.firstOrNull()?.pathWord
            ?: "default"
    }

    LaunchedEffect(Unit) {
        val cached = DetailCache.detail(type, pathWord)
        if (cached != null && DetailCache.fresh(type, pathWord)) {
            detail = cached
            group = pickGroup(cached)
            loading = false
            return@LaunchedEffect
        }
        loading = cached == null
        error = null
        runCatching { CopySource.detail(type, pathWord) }
            .onSuccess {
                DetailCache.putDetail(type, pathWord, it)
                detail = it
                group = pickGroup(it)
                Library.recordHistory(it.contentType, it.pathWord, it.title, it.cover)
            }
            .onFailure { if (cached == null) error = it.message ?: it.toString() }
        loading = false
    }

    LaunchedEffect(group) {
        val g = group ?: return@LaunchedEffect
        DetailCache.chapters(type, pathWord, g)?.let {
            chapters = it
            return@LaunchedEffect
        }
        chaptersLoading = true
        runCatching { CopySource.chapters(type, pathWord, g) }
            .onSuccess {
                DetailCache.putChapters(type, pathWord, g, it)
                chapters = it
                if (it.isEmpty() && !siblingTried) {
                    siblingTried = true
                    val name = detail?.title ?: return@onSuccess
                    val key = name.take(6)
                    siblings = runCatching {
                        CopySource.search(type, key, 0, 12).items
                    }.getOrDefault(emptyList())
                        .filter { w -> w.pathWord != pathWord && w.title.contains(key) }
                        .take(6)
                }
            }
        chaptersLoading = false
    }

    when {
        loading -> Column(Modifier.fillMaxSize()) {
            TopBar("详情", onBack = onBack)
            LoadingBox()
        }

        error != null -> Column(Modifier.fillMaxSize()) {
            TopBar("详情", onBack = onBack)
            ErrorBox(error!!)
        }

        detail == null -> Column(Modifier.fillMaxSize()) {
            TopBar("详情", onBack = onBack)
            EmptyBox("没有数据")
        }

        else -> {
            val d = detail!!
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 28.dp),
            ) {
                item {
                    TopBar(ChineseConverter.uiText(d.title), onBack = onBack)
                }
                item {
                    Header(
                        detail = d,
                        onShelf = onShelf,
                        progressName = progress?.chapterName,
                        onOpenAuthor = onOpenAuthor,
                        onTagClick = { tag -> onTagClick(tag, type) },
                        onToggleShelf = {
                            val summary = WorkSummary(
                                contentType = type,
                                pathWord = d.pathWord,
                                title = d.title,
                                cover = d.cover,
                                brief = d.brief,
                                authors = d.authors,
                            )
                            if (onShelf) {
                                shelfPickerOpen = true
                            } else {
                                shelfPickerOpen = true
                            }
                        },
                        onContinue = {
                            val p = progress
                            if (p?.chapterId != null) {
                                if (type == ContentType.MANGA) {
                                    onOpenManga(pathWord, p.chapterId, p.chapterName ?: "", p.group, p.pageIndex)
                                } else {
                                    onOpenNovel(pathWord, p.chapterId, p.chapterName ?: "")
                                }
                            }
                        },
                        onReadFirst = {
                            val first = chapters.firstOrNull() ?: return@Header
                            if (type == ContentType.MANGA) {
                                onOpenManga(pathWord, first.id, first.name, group ?: "default", 0)
                            } else {
                                onOpenNovel(pathWord, first.id, first.name)
                            }
                        },
                    )
                }
                if (d.groups.size > 1) {
                    item {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            d.groups.forEach { g ->
                                FilterChip(
                                    selected = g.pathWord == group,
                                    onClick = {
                                        group = g.pathWord
                                        GroupMemory.set(pathWord, g.pathWord)
                                    },
                                    label = { Text("${g.name} ${g.count}".trim(), fontSize = 12.sp) },
                                )
                            }
                        }
                    }
                }
                item {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 8.dp, top = 14.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (type == ContentType.MANGA) "章节（${chapters.size}）" else "分卷（${chapters.size}）",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = {
                                ReaderSettings.update { it.copy(chapterDesc = !it.chapterDesc) }
                            },
                        ) {
                            Text(if (prefs.chapterDesc) "倒序" else "正序", fontSize = 12.sp)
                        }
                        TextButton(
                            onClick = {
                                if (Downloads.batchRunning) Downloads.cancelBatch() else showBatchPick = true
                            },
                            enabled = chapters.isNotEmpty(),
                        ) {
                            Text(
                                if (Downloads.batchRunning) "停止 ${Downloads.batchLabel}" else "批量下载",
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
                if (chaptersLoading) {
                    item { LoadingBox("加载目录…") }
                } else {
                    items(orderedChapters, key = { it.id }) { ch ->
                        ChapterRow(
                            chapter = ch,
                            isLatest = d.lastChapterName == ch.name,
                            onClick = {
                                if (type == ContentType.MANGA) {
                                    onOpenManga(pathWord, ch.id, ch.name, group ?: "default", 0)
                                } else {
                                    onOpenNovel(pathWord, ch.id, ch.name)
                                }
                            },
                        )
                    }
                }
                // 210 兜底：目录为空时自动找同名作品
                if (chapters.isEmpty() && !chaptersLoading) {
                    item {
                        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp)) {
                            Text(
                                "当前节点返回空目录，这部作品可能下架或已合并。",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                            )
                            if (siblings.isNotEmpty()) {
                                Text(
                                    "找到这些同名作品，点开看看：",
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(top = 10.dp),
                                )
                                siblings.forEach { w ->
                                    TextButton(onClick = { onOpenWork(w.contentType, w.pathWord) }) {
                                        Text(
                                            w.title + if (w.authors.isNotEmpty()) "（${w.authors.first()}）" else "",
                                            fontSize = 13.sp,
                                        )
                                    }
                                }
                            } else if (siblingTried) {
                                Text(
                                    "没找到同名作品，可以去「我的 → 网络与工具」换个接口节点再试。",
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(top = 8.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (shelfPickerOpen) {
        val d = detail
        if (d != null) {
            val shelves = Library.shelves()
            val summary = WorkSummary(
                contentType = type,
                pathWord = d.pathWord,
                title = d.title,
                cover = d.cover,
                brief = d.brief,
                authors = d.authors,
            )
            var picked by remember { mutableStateOf(Library.membership(type, pathWord).toSet()) }
            var newShelf by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { shelfPickerOpen = false },
                title = { Text("管理书架归属", fontSize = 16.sp) },
                text = {
                    Column {
                        shelves.forEach { (key, count) ->
                            val checked = key in picked
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        picked = if (checked) picked - key else picked + key
                                    }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(checked = checked, onCheckedChange = null)
                                Text(Library.shelfName(key), fontSize = 14.sp, modifier = Modifier.weight(1f))
                                Text("$count 本", fontSize = 12.sp, color = MaterialTheme.colorScheme.outline)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = newShelf,
                                onValueChange = { newShelf = it },
                                singleLine = true,
                                placeholder = { Text("新建书架", fontSize = 12.sp) },
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = {
                                val n = newShelf.trim()
                                if (Library.createShelf(n)) {
                                    picked = picked + n
                                    newShelf = ""
                                }
                            }) { Text("新建", fontSize = 12.sp) }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        Library.setMembership(summary, picked)
                        onShelf = Library.isOnShelf(type, pathWord)
                        progress = Library.find(type, pathWord)
                        shelfPickerOpen = false
                    }) { Text("保存") }
                },
                dismissButton = {
                    TextButton(onClick = { shelfPickerOpen = false }) { Text("取消") }
                },
            )
        }
    }

    if (showBatchPick) {
        var draft by remember { mutableStateOf(batchPicked.ifEmpty { chapters.map { it.id }.toSet() }) }
        AlertDialog(
            onDismissRequest = { showBatchPick = false },
            title = { Text("选择要下载的章节（${draft.size}/${chapters.size}）", fontSize = 16.sp) },
            text = {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = {
                            draft = if (draft.size == chapters.size) emptySet() else chapters.map { it.id }.toSet()
                        }) { Text("全选", fontSize = 13.sp) }
                        TextButton(onClick = { draft = chapters.filter { !Downloads.isCached(pathWord, it.id, if (type == ContentType.MANGA) "MANGA" else "NOVEL", it.id) }.map { it.id }.toSet() }) {
                            Text("只选未下载", fontSize = 13.sp)
                        }
                    }
                    LazyColumn(Modifier.height(380.dp)) {
                        items(orderedChapters, key = { it.id }) { ch ->
                            Row(
                                Modifier.fillMaxWidth().clickable {
                                    draft = if (draft.contains(ch.id)) draft - ch.id else draft + ch.id
                                }.padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = draft.contains(ch.id),
                                    onCheckedChange = {
                                        draft = if (draft.contains(ch.id)) draft - ch.id else draft + ch.id
                                    },
                                )
                                Text(ch.name, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    batchPicked = draft
                    startBatch(chapters.filter { draft.contains(it.id) })
                    showBatchPick = false
                }) { Text("开始下载（${draft.size}）") }
            },
            dismissButton = { TextButton(onClick = { showBatchPick = false }) { Text("取消") } },
        )
    }
}

@Composable
private fun Header(
    detail: WorkDetail,
    onShelf: Boolean,
    progressName: String?,
    onOpenAuthor: (String) -> Unit,
    onTagClick: (String) -> Unit,
    onToggleShelf: () -> Unit,
    onContinue: () -> Unit,
    onReadFirst: () -> Unit,
) {
    val detailTitle = ChineseConverter.uiText(detail.title)
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
        Row {
            Cover(
                url = CopySource.coverUrl(detail.cover),
                modifier = Modifier.width(104.dp).height(140.dp),
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    detailTitle,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (detail.alias.isNotBlank()) {
                    Text(
                        "别名：${ChineseConverter.uiText(detail.alias)}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    ChineseConverter.uiText(detail.authors.joinToString(" / ")),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable(
                        enabled = detail.authors.size == 1,
                        onClick = { detail.authors.firstOrNull()?.let(onOpenAuthor) },
                    ),
                )
                Spacer(Modifier.height(4.dp))
                val meta = listOfNotNull(
                    detail.statusDisplay.ifBlank { null },
                    detail.regionDisplay.ifBlank { null },
                    if (detail.popular > 0) "热度 ${detail.popular}" else null,
                ).joinToString(" · ")
                if (meta.isNotBlank()) {
                    Text(meta, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            FilledTonalButton(onClick = onToggleShelf, contentPadding = PaddingValues(horizontal = 16.dp)) {
                Text(if (onShelf) "已在书架" else "加入书架", fontSize = 13.sp)
            }
            OutlinedButton(
                onClick = if (progressName != null) onContinue else onReadFirst,
                contentPadding = PaddingValues(horizontal = 16.dp),
            ) {
                Text(
                    text = if (progressName != null) "继续：${progressName.take(12)}" else "开始阅读",
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (detail.brief.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            var briefExpanded by remember { mutableStateOf(false) }
            Text(
                ChineseConverter.uiText(detail.brief),
                fontSize = 13.sp,
                lineHeight = 20.sp,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = if (briefExpanded) Int.MAX_VALUE else 5,
                overflow = TextOverflow.Ellipsis,
            )
            if (detail.brief.length > 120) {
                TextButton(
                    onClick = { briefExpanded = !briefExpanded },
                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp),
                ) {
                    Text(if (briefExpanded) "收起" else "展开全部", fontSize = 12.sp)
                }
            }
        }
        if (detail.themes.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                detail.themes.take(5).forEach { tag ->
                    Text(
                        ChineseConverter.uiText(tag),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
                            .clickable { onTagClick(tag) }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun ChapterRow(chapter: ChapterItem, isLatest: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            chapter.name,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (isLatest) {
            Text("最新", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(10.dp))
        }
        Text("›", fontSize = 16.sp, color = MaterialTheme.colorScheme.outline)
    }
}
