package com.purecopy.ios.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.purecopy.ios.data.ChapterItem
import com.purecopy.ios.data.ContentType
import com.purecopy.ios.data.DetailCache
import com.purecopy.ios.data.CopySource
import com.purecopy.ios.data.Downloads
import com.purecopy.ios.data.Library
import com.purecopy.ios.data.MangaChapter
import com.purecopy.ios.data.MangaPage
import com.purecopy.ios.data.MangaReadMode
import com.purecopy.ios.data.ReaderSettings
import com.purecopy.ios.data.WorkDetail
import com.purecopy.ios.data.decodeImageBitmap
import com.purecopy.ios.data.setKeepScreenOn
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.abs
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

private val readerBg = Color(0xFF0E0E10)
private val overlayBg = Color(0xE6161618)

@Composable
fun MangaReaderScreen(
    pathWord: String,
    chapterId: String,
    chapterName: String,
    group: String,
    startPage: Int = 0,
    onBack: () -> Unit,
) {
    val prefs = ReaderSettings.prefs
    var currentId by remember { mutableStateOf(chapterId) }
    var chapter by remember { mutableStateOf<MangaChapter?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var hint by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableStateOf(0) }
    var work by remember { mutableStateOf<WorkDetail?>(DetailCache.detail(ContentType.MANGA, pathWord)) }
    var cacheTick by remember { mutableStateOf(0) }
    var caching by remember { mutableStateOf(false) }
    var showUi by remember { mutableStateOf(true) }
    var showSettings by remember { mutableStateOf(false) }
    var autoAdvanced by remember { mutableStateOf(false) }
    var currentPageIndex by remember { mutableStateOf(startPage) }
    var jumpPage by remember { mutableStateOf(startPage) }
    var showCatalog by remember { mutableStateOf(false) }
    var catalog by remember { mutableStateOf<List<ChapterItem>>(emptyList()) }
    var catalogLoading by remember { mutableStateOf(false) }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = startPage.coerceAtLeast(0))
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState(pageCount = { chapter?.pages?.size ?: 0 })
    val coilContext = LocalPlatformContext.current
    val clock = TimeSource.Monotonic
    var lastSaveAt by remember { mutableStateOf(clock.markNow()) }
    var zoom by remember { mutableStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    fun persistPage(page: Int, total: Int, chId: String, chName: String) {
        Library.saveProgress(
            type = ContentType.MANGA,
            pathWord = pathWord,
            group = group,
            chapterId = chId,
            chapterName = chName,
            title = work?.title.orEmpty(),
            cover = work?.cover.orEmpty(),
            pageIndex = page,
            pageTotal = total,
        )
        lastSaveAt = clock.markNow()
    }

    LaunchedEffect(Unit) {
        runCatching { CopySource.detail(ContentType.MANGA, pathWord) }.onSuccess { work = it }
    }

    val latestPage = rememberUpdatedState(currentPageIndex)

    // 详情异步回来以后补写一次，避免书架上只有「第x话」没有书名/封面
    LaunchedEffect(work) {
        val ch = chapter ?: return@LaunchedEffect
        if (ch.pages.isNotEmpty() && !work?.title.isNullOrBlank()) {
            Library.saveProgress(
                type = ContentType.MANGA,
                pathWord = pathWord,
                group = group,
                chapterId = ch.chapterId,
                chapterName = ch.chapterName.ifBlank { chapterName },
                title = work?.title.orEmpty(),
                cover = work?.cover.orEmpty(),
                pageIndex = latestPage.value.coerceIn(0, ch.pages.lastIndex),
                pageTotal = ch.pages.size,
            )
        }
    }

    LaunchedEffect(prefs.mangaKeepScreenOn) { setKeepScreenOn(prefs.mangaKeepScreenOn) }
    DisposableEffect(Unit) { onDispose { setKeepScreenOn(false) } }
    DisposableEffect(currentId) {
        onDispose {
            val ch = chapter
            if (ch != null && ch.pages.isNotEmpty()) {
                Library.saveProgress(
                    type = ContentType.MANGA,
                    pathWord = pathWord,
                    group = group,
                    chapterId = ch.chapterId,
                    chapterName = ch.chapterName.ifBlank { chapterName },
                    title = work?.title.orEmpty(),
                    cover = work?.cover.orEmpty(),
                    pageIndex = latestPage.value.coerceIn(0, ch.pages.lastIndex),
                    pageTotal = ch.pages.size,
                )
            }
        }
    }

    LaunchedEffect(currentId, reloadKey) {
        loading = true
        error = null
        autoAdvanced = false
        val cachedCount = Downloads.cachedPageCount(pathWord, currentId)
        if (cachedCount > 0) {
            val target = jumpPage.coerceIn(0, maxOf(0, cachedCount - 1))
            currentPageIndex = target
            chapter = MangaChapter(
                chapterId = currentId,
                chapterName = chapterName,
                pages = (0 until cachedCount).map { MangaPage(it, "local:$it") },
            )
            persistPage(target, cachedCount, currentId, chapterName)
        } else {
            runCatching { CopySource.mangaChapter(pathWord, currentId) }
                .onSuccess { c ->
                    val target = jumpPage.coerceIn(0, maxOf(0, c.pages.lastIndex))
                    // 先定位页码再换章节，避免列表先按旧章节的位置渲染
                    currentPageIndex = target
                    chapter = c
                    persistPage(
                        target,
                        c.pages.size,
                        c.chapterId,
                        c.chapterName.ifBlank { chapterName },
                    )
                }
                .onFailure { error = it.message ?: it.toString() }
        }
        jumpPage = 0
        loading = false
    }

    LaunchedEffect(currentId) {
        zoom = 1f
        panOffset = Offset.Zero
    }

    LaunchedEffect(hint) {
        if (hint != null) {
            delay(1600)
            hint = null
        }
    }

    LaunchedEffect(showCatalog) {
        if (!showCatalog || catalog.isNotEmpty() || catalogLoading) return@LaunchedEffect
        catalogLoading = true
        runCatching { CopySource.chapters(ContentType.MANGA, pathWord, group) }
            .onSuccess { catalog = it }
            .onFailure { hint = "目录加载失败：${it.message ?: ""}" }
        catalogLoading = false
    }

    val c = chapter
    val title = c?.chapterName?.ifBlank { chapterName } ?: chapterName
    val paged = prefs.mangaMode != MangaReadMode.WEBTOON

    fun goPrev() {
        val ch = chapter ?: return
        when {
            ch.prevId != null -> currentId = ch.prevId!!
            else -> hint = "已经是第一话了"
        }
    }

    fun goNext() {
        val ch = chapter ?: return
        when {
            ch.nextId != null -> currentId = ch.nextId!!
            else -> hint = "已经是最后一话了"
        }
    }

    Box(Modifier.fillMaxSize().background(readerBg)) {
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(c?.chapterId, paged) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        val center = Offset(size.width / 2f, size.height / 2f)
                        do {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.count { it.pressed }
                            if (pressed >= 2) {
                                val z = event.calculateZoom()
                                val p = event.calculatePan()
                                if (z != 1f || p != Offset.Zero) {
                                    val next = (zoom * z).coerceIn(1f, 4f)
                                    val ratio = if (zoom > 0f) next / zoom else 1f
                                    // 以双指中心为锚点缩放：保持手指下的画面不漂移
                                    val centroid = event.calculateCentroid(useCurrent = true)
                                    val raw = panOffset + (centroid - center - panOffset) * (1f - ratio) + p
                                    val maxX = size.width * (next - 1f) / 2f
                                    val maxY = size.height * (next - 1f) / 2f
                                    panOffset = Offset(
                                        raw.x.coerceIn(-maxX, maxX),
                                        raw.y.coerceIn(-maxY, maxY),
                                    )
                                    zoom = next
                                    if (zoom <= 1.01f) {
                                        panOffset = Offset.Zero
                                    }
                                    event.changes.forEach { it.consume() }
                                }
                            } else if (pressed == 1 && zoom > 1.01f) {
                                // 放大后单指自由拖动：横竖都能拖，不再按方向分流
                                val change = event.changes.first()
                                val d = change.positionChange()
                                val maxX = size.width * (zoom - 1f) / 2f
                                val maxY = size.height * (zoom - 1f) / 2f
                                panOffset = Offset(
                                    (panOffset.x + d.x).coerceIn(-maxX, maxX),
                                    (panOffset.y + d.y).coerceIn(-maxY, maxY),
                                )
                                change.consume()
                            }
                        } while (event.changes.any { it.pressed })
                    }
                },
        ) {
        when {
            loading -> CircularProgressIndicator(
                color = Color.White,
                modifier = Modifier.align(Alignment.Center),
            )

            error != null -> Column(
                Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("加载失败", color = Color.White)
                Text(error!!, color = Color(0xFFBDBDBD), fontSize = 12.sp)
                TextButton(onClick = { reloadKey++ }) { Text("重试", color = Color.White) }
            }

            c != null && c.pages.isNotEmpty() -> {
                if (paged) {
                    HorizontalPager(
                        state = pager,
                        reverseLayout = prefs.mangaMode == MangaReadMode.RIGHT_TO_LEFT,
                        userScrollEnabled = zoom <= 1.01f,
                        beyondViewportPageCount = 0,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = zoom
                                scaleY = zoom
                                translationX = panOffset.x
                                translationY = panOffset.y
                            }
                            .pointerInput(c.chapterId) {
                                detectTapGestures(
                                    onDoubleTap = {
                                        if (zoom > 1.01f) {
                                            zoom = 1f
                                        } else {
                                            zoom = 2f
                                        }
                                        panOffset = Offset.Zero
                                    },
                                    onTap = { tapOffset ->
                                        when {
                                            zoom > 1.01f -> showUi = !showUi
                                            !prefs.tapToTurnPage -> showUi = !showUi
                                            else -> {
                                                val w = size.width.toFloat()
                                                when {
                                                    tapOffset.x < w / 3f -> {
                                                        if (pager.currentPage > 0) {
                                                            scope.launch { pager.animateScrollToPage(pager.currentPage - 1) }
                                                        } else goPrev()
                                                    }

                                                    tapOffset.x > w * 2f / 3f -> {
                                                        if (pager.currentPage < c.pages.lastIndex) {
                                                            scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                                                        } else goNext()
                                                    }

                                                    else -> showUi = !showUi
                                                }
                                            }
                                        }
                                    },
                                )
                            },
                    ) { index ->
                        PageImage(
                            pathWord = pathWord,
                            chapterId = c.chapterId,
                            page = c.pages.getOrNull(index),
                            index = index,
                            fit = true,
                            cacheTick = cacheTick,
                        )
                    }

                    LaunchedEffect(c.chapterId) {
                        pager.scrollToPage(currentPageIndex.coerceIn(0, c.pages.lastIndex))
                    }

                    LaunchedEffect(pager.currentPage, c.chapterId) {
                        val page = pager.currentPage
                        if (page != currentPageIndex) {
                            currentPageIndex = page
                            if (lastSaveAt.elapsedNow() > 600.milliseconds) {
                                persistPage(page, c.pages.size, c.chapterId, title)
                            }
                        }
                        if (
                            prefs.autoNextChapter &&
                            !autoAdvanced &&
                            page >= c.pages.lastIndex &&
                            c.nextId != null
                        ) {
                            autoAdvanced = true
                            hint = "自动进入下一话"
                            goNext()
                        }
                    }

                    // 预加载后面两页，翻页更快
                    val nextUrls = remember { mutableStateMapOf<String, List<String>>() }
                    LaunchedEffect(pager.currentPage, c.chapterId) {
                        val loader = runCatching { SingletonImageLoader.get(coilContext) }.getOrNull()
                            ?: return@LaunchedEffect
                        val upcoming = (pager.currentPage + 1..pager.currentPage + 2)
                            .mapNotNull { c.pages.getOrNull(it) }
                        upcoming.forEach { p ->
                            val url = p.url
                            if (url.isNotBlank() && !url.startsWith("local:")) {
                                runCatching {
                                    loader.enqueue(ImageRequest.Builder(coilContext).data(url).build())
                                }
                            }
                        }
                    }

                    // 跨话预加载：快到本话结尾时，提前拉下一话前两页
                    LaunchedEffect(pager.currentPage, c.chapterId) {
                        val next = c.nextId ?: return@LaunchedEffect
                        if (pager.currentPage < c.pages.lastIndex - 1) return@LaunchedEffect
                        if (nextUrls.containsKey(c.chapterId)) return@LaunchedEffect
                        val loader = runCatching { SingletonImageLoader.get(coilContext) }.getOrNull()
                            ?: return@LaunchedEffect
                        runCatching { CopySource.mangaChapter(pathWord, next) }.onSuccess { nc ->
                            val urls = nc.pages.take(2).map { it.url }.filter { it.isNotBlank() }
                            nextUrls[c.chapterId] = urls
                            urls.forEach { u ->
                                runCatching {
                                    loader.enqueue(ImageRequest.Builder(coilContext).data(u).build())
                                }
                            }
                        }
                    }
                } else {
                    LaunchedEffect(c.chapterId) {
                        listState.scrollToItem(currentPageIndex.coerceIn(0, c.pages.lastIndex))
                        // 条漫首屏先把前 6 页塞进缓存，滚动时不至于一屏空白
                        runCatching {
                            val loader = SingletonImageLoader.get(coilContext)
                            c.pages.take(6).forEach { p ->
                                if (p.url.isNotBlank() && !p.url.startsWith("local:")) {
                                    loader.enqueue(
                                        ImageRequest.Builder(coilContext).data(p.url).build(),
                                    )
                                }
                            }
                        }
                    }
                    LaunchedEffect(listState, c.chapterId) {
                        snapshotFlow { listState.firstVisibleItemIndex }
                            .distinctUntilChanged()
                            .collect { index ->
                                if (index in c.pages.indices && index != currentPageIndex) {
                                    currentPageIndex = index
                                    if (lastSaveAt.elapsedNow() > 600.milliseconds) {
                                        persistPage(index, c.pages.size, c.chapterId, title)
                                    }
                                }
                                // 往下滑时提前缓存后 3 页
                                runCatching {
                                    val loader = SingletonImageLoader.get(coilContext)
                                    (index + 1..index + 3).mapNotNull { c.pages.getOrNull(it) }.forEach { p ->
                                        if (p.url.isNotBlank() && !p.url.startsWith("local:")) {
                                            loader.enqueue(
                                                ImageRequest.Builder(coilContext).data(p.url).build(),
                                            )
                                        }
                                    }
                                }
                                if (
                                    prefs.autoNextChapter &&
                                    !autoAdvanced &&
                                    index >= c.pages.lastIndex &&
                                    c.nextId != null
                                ) {
                                    autoAdvanced = true
                                    hint = "自动进入下一话"
                                    goNext()
                                }
                            }
                    }
                    LazyColumn(
                        state = listState,
                        userScrollEnabled = zoom <= 1.01f,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = zoom
                                scaleY = zoom
                                translationX = panOffset.x
                                translationY = panOffset.y
                            }
                            .pointerInput(c.chapterId) {
                                detectTapGestures(
                                    onDoubleTap = {
                                        if (zoom > 1.01f) {
                                            zoom = 1f
                                        } else {
                                            zoom = 2f
                                        }
                                        panOffset = Offset.Zero
                                    },
                                    onTap = { showUi = !showUi },
                                )
                            },
                    ) {
                        itemsIndexed(c.pages, key = { _, p -> p.index }) { index, p ->
                            PageImage(
                                pathWord = pathWord,
                                chapterId = c.chapterId,
                                page = p,
                                index = index,
                                fit = false,
                                cacheTick = cacheTick,
                            )
                        }
                        item {
                            Column(
                                Modifier.fillMaxWidth().padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    "第 ${c.pages.size} 页 / 共 ${c.pages.size} 页",
                                    color = Color(0xFF8A8A8A),
                                    fontSize = 12.sp,
                                )
                                Spacer(Modifier.height(14.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    TextButton(
                                        onClick = { goPrev() },
                                        enabled = c.prevId != null,
                                    ) { Text("上一话", color = if (c.prevId != null) Color.White else Color(0xFF555555)) }
                                    TextButton(
                                        onClick = { goNext() },
                                        enabled = c.nextId != null,
                                    ) { Text("下一话", color = if (c.nextId != null) Color.White else Color(0xFF555555)) }
                                }
                            }
                        }
                    }
                }
            }

            else -> Text(
                "本章没有可显示的图片",
                color = Color(0xFFBDBDBD),
                modifier = Modifier.align(Alignment.Center),
            )
        }
        }

        if (showUi) {
            TopOverlay(
                title = title,
                pageText = if (c != null && c.pages.isNotEmpty()) {
                    "${currentPageIndex.coerceIn(0, c.pages.lastIndex) + 1}/${c.pages.size}"
                } else "",
                cacheLabel = when {
                    caching -> "下载中…"
                    else -> "下载"
                },
                onBack = onBack,
                onRefresh = {
                    reloadKey++
                    hint = "已刷新本话"
                },
                onSettings = { showSettings = true },
                onCatalog = { showCatalog = true },
                onCache = {
                    if (caching || c == null) return@TopOverlay
                    caching = true
                    Downloads.scope.launch {
                        runCatching {
                            Downloads.downloadManga(
                                title = work?.title.orEmpty(),
                                cover = work?.cover.orEmpty(),
                                author = work?.authors?.joinToString(" / ").orEmpty(),
                                pathWord = pathWord,
                                chapterId = currentId,
                                chapterName = title,
                            )
                        }
                        cacheTick++
                        caching = false
                        hint = "本话已下载"
                    }
                },
                modifier = Modifier.align(Alignment.TopCenter),
            )

            BottomOverlay(
                modeLabel = prefs.mangaMode.label,
                chapterLabel = if (c?.isLong == true) "条漫" else "翻页",
                onPrev = { goPrev() },
                onNext = { goNext() },
                prevEnabled = c?.prevId != null,
                nextEnabled = c?.nextId != null,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }

        if (showCatalog) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0x99000000))
                    .clickable { showCatalog = false },
            ) {
                Column(
                    Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .widthIn(max = 320.dp)
                        .background(Color(0xF0141416))
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                        .pointerInput(Unit) { detectTapGestures { } }
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("目录（${catalog.size}）", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        TextButton(onClick = { showCatalog = false }) { Text("关闭", color = Color(0xFF9AD0FF), fontSize = 13.sp) }
                    }
                    when {
                        catalogLoading -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp)
                        }

                        catalog.isEmpty() -> Text(
                            "目录为空",
                            color = Color(0xFF9E9E9E),
                            fontSize = 13.sp,
                            modifier = Modifier.padding(24.dp),
                        )

                        else -> LazyColumn(Modifier.fillMaxSize()) {
                            items(catalog, key = { it.id }) { ch ->
                                val active = ch.id == currentId
                                Text(
                                    text = ch.name,
                                    color = if (active) Color(0xFF7FB8FF) else Color(0xFFE0E0E0),
                                    fontSize = 14.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            showCatalog = false
                                            if (!active) currentId = ch.id
                                        }
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        hint?.let {
            Text(
                text = it,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                    .padding(bottom = 66.dp)
                    .background(Color(0xCC000000))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }

        if (showSettings) {
            ReaderSettingsOverlay(
                mode = prefs.mangaMode,
                keepScreenOn = prefs.mangaKeepScreenOn,
                autoNext = prefs.autoNextChapter,
                tapTurn = prefs.tapToTurnPage,
                onMode = { m -> ReaderSettings.update { it.copy(mangaMode = m) } },
                onKeepScreenOn = { v -> ReaderSettings.update { it.copy(mangaKeepScreenOn = v) } },
                onAutoNext = { v -> ReaderSettings.update { it.copy(autoNextChapter = v) } },
                onTapTurn = { v -> ReaderSettings.update { it.copy(tapToTurnPage = v) } },
                onDismiss = { showSettings = false },
            )
        }
    }
}

@Composable
private fun PageImage(
    pathWord: String,
    chapterId: String,
    page: MangaPage?,
    index: Int,
    fit: Boolean,
    cacheTick: Int,
) {
    if (page == null) return
    if (page.url.startsWith("local:")) {
        var bitmap by remember(page.url, cacheTick) { mutableStateOf<ImageBitmap?>(null) }
        LaunchedEffect(page.url, cacheTick) {
            bitmap = Downloads.readPage(pathWord, chapterId, index)?.let { decodeImageBitmap(it) }
        }
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = "第 ${index + 1} 页",
                contentScale = if (fit) ContentScale.Fit else ContentScale.FillWidth,
                modifier = if (fit) Modifier.fillMaxSize() else Modifier.fillMaxWidth(),
            )
        } else {
            Box(Modifier.fillMaxWidth().height(240.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp)
            }
        }
    } else {
        AsyncImage(
            model = page.url,
            contentDescription = "第 ${index + 1} 页",
            contentScale = if (fit) ContentScale.Fit else ContentScale.FillWidth,
            modifier = if (fit) Modifier.fillMaxSize() else Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun TopOverlay(
    title: String,
    pageText: String,
    cacheLabel: String,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onSettings: () -> Unit,
    onCache: () -> Unit,
    onCatalog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(modifier)
            .background(overlayBg)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
            .height(48.dp)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = onBack) { Text("‹ 返回", color = Color.White, fontSize = 15.sp) }
        Text(
            text = title,
            color = Color.White,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(pageText, color = Color(0xFFBDBDBD), fontSize = 12.sp)
        TextButton(onClick = onCatalog) { Text("目录", color = Color.White, fontSize = 13.sp) }
        TextButton(onClick = onCache) { Text(cacheLabel, color = Color.White, fontSize = 13.sp) }
        TextButton(onClick = onSettings) { Text("设置", color = Color.White, fontSize = 13.sp) }
        IconButton(onClick = onRefresh) {
            Icon(Icons.Filled.Refresh, contentDescription = "刷新", tint = Color.White)
        }
    }
}

@Composable
private fun BottomOverlay(
    modeLabel: String,
    chapterLabel: String,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    prevEnabled: Boolean,
    nextEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .then(modifier),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(52.dp)
                .background(overlayBg)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onPrev, enabled = prevEnabled) {
                Text("上一话", color = if (prevEnabled) Color.White else Color(0xFF555555), fontSize = 13.sp)
            }
            Spacer(Modifier.weight(1f))
            Text("$modeLabel · $chapterLabel", color = Color(0xFF8A8A8A), fontSize = 11.sp)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onNext, enabled = nextEnabled) {
                Text("下一话", color = if (nextEnabled) Color.White else Color(0xFF555555), fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun ReaderSettingsOverlay(
    mode: MangaReadMode,
    keepScreenOn: Boolean,
    autoNext: Boolean,
    tapTurn: Boolean,
    onMode: (MangaReadMode) -> Unit,
    onKeepScreenOn: (Boolean) -> Unit,
    onAutoNext: (Boolean) -> Unit,
    onTapTurn: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    Box(Modifier.fillMaxSize().background(Color(0x99000000)).clickable { onDismiss() }) {
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                .padding(20.dp)
                .clickable(enabled = false) {},
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("阅读设置", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Text("翻页方式", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MangaReadMode.entries.forEach { m ->
                    SelectChip(label = m.label, selected = m == mode, onClick = { onMode(m) })
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("读到末尾自动接下一话", fontSize = 14.sp, modifier = Modifier.weight(1f))
                SimpleSwitch(checked = autoNext, onCheckedChange = onAutoNext)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("点击左右区域翻页", fontSize = 14.sp, modifier = Modifier.weight(1f))
                SimpleSwitch(checked = tapTurn, onCheckedChange = onTapTurn)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("阅读时保持常亮", fontSize = 14.sp, modifier = Modifier.weight(1f))
                SimpleSwitch(checked = keepScreenOn, onCheckedChange = onKeepScreenOn)
            }
            BrightnessSlider()
            TextButton(onClick = onDismiss) { Text("完成") }
        }
    }
}

@Composable
internal fun SelectChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .background(
                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
            )
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(
            label,
            fontSize = 13.sp,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun SimpleSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    androidx.compose.material3.Switch(checked = checked, onCheckedChange = onCheckedChange)
}


