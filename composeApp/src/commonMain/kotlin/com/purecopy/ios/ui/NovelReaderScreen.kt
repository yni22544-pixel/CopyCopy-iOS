package com.purecopy.ios.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import kotlinx.coroutines.flow.distinctUntilChanged
import com.purecopy.ios.data.ChineseConverter
import com.purecopy.ios.data.ContentType
import com.purecopy.ios.data.DetailCache
import com.purecopy.ios.data.CopySource
import com.purecopy.ios.data.Downloads
import com.purecopy.ios.data.Library
import com.purecopy.ios.data.NovelBlock
import com.purecopy.ios.data.NovelPageMode
import com.purecopy.ios.data.NovelTheme
import com.purecopy.ios.data.NovelVolume
import com.purecopy.ios.data.ReaderSettings
import com.purecopy.ios.data.WorkDetail
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun NovelReaderScreen(
    pathWord: String,
    volumeId: String,
    volumeName: String,
    onBack: () -> Unit,
) {
    val prefs = ReaderSettings.prefs
    var currentId by remember { mutableStateOf(volumeId) }
    var volume by remember { mutableStateOf<NovelVolume?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableStateOf(0) }
    var work by remember { mutableStateOf<WorkDetail?>(DetailCache.detail(ContentType.NOVEL, pathWord)) }
    var cacheTick by remember { mutableStateOf(0) }
    var caching by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf<String?>(null) }
    var showUi by remember { mutableStateOf(true) }
    var showSettings by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var autoAdvancedFrom by remember { mutableStateOf<String?>(null) }

    // 卷末自动接下一卷
    LaunchedEffect(currentId) {
        snapshotFlow {
            val info = listState.layoutInfo
            val total = info.totalItemsCount
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            total > 0 && last >= total - 1
        }.distinctUntilChanged().collect { atEnd ->
            if (!atEnd || !prefs.novelAutoNextVolume) return@collect
            val next = volume?.nextId ?: return@collect
            if (autoAdvancedFrom == currentId) return@collect
            autoAdvancedFrom = currentId
            listState.scrollToItem(0)
            hint = "自动进入下一卷"
            currentId = next
        }
    }

    LaunchedEffect(Unit) {
        runCatching { CopySource.detail(ContentType.NOVEL, pathWord) }.onSuccess { work = it }
    }

    // 详情异步回来以后补写一次，避免书架上只有卷名没有书名/封面
    LaunchedEffect(work) {
        val v = volume ?: return@LaunchedEffect
        if (!work?.title.isNullOrBlank()) {
            Library.saveProgress(
                type = ContentType.NOVEL,
                pathWord = pathWord,
                group = "volumes",
                chapterId = v.volumeId,
                chapterName = v.volumeName.ifBlank { volumeName },
                title = work?.title.orEmpty(),
                cover = work?.cover.orEmpty(),
            )
        }
    }

    LaunchedEffect(currentId, reloadKey) {
        loading = true
        error = null
        val cached = Downloads.readNovel(pathWord, currentId)
        if (cached != null) {
            volume = NovelVolume(
                volumeId = currentId,
                volumeName = volumeName,
                blocks = Downloads.parseNovelText(cached),
            )
        } else {
            runCatching { CopySource.novelVolume(pathWord, currentId) }
                .onSuccess { v ->
                    volume = v
                    if (!v.isLocked) {
                        Library.saveProgress(
                            type = ContentType.NOVEL,
                            pathWord = pathWord,
                            group = "volumes",
                            chapterId = v.volumeId,
                            chapterName = v.volumeName.ifBlank { volumeName },
                            title = work?.title.orEmpty(),
                            cover = work?.cover.orEmpty(),
                        )
                    }
                }
                .onFailure { error = it.message ?: it.toString() }
        }
        loading = false
    }

    LaunchedEffect(hint) {
        if (hint != null) {
            delay(1600)
            hint = null
        }
    }

    val v = volume
    val theme = prefs.novelTheme
    val bg = Color(theme.background)
    val fg = Color(theme.text)
    val title = v?.volumeName?.ifBlank { volumeName } ?: volumeName
    val cachedNow = remember(currentId, cacheTick) {
        Downloads.readNovel(pathWord, currentId) != null
    }

    val bodyStyle = TextStyle(
        color = fg,
        fontSize = prefs.fontSizeSp.sp,
        lineHeight = (prefs.fontSizeSp * prefs.lineHeightMultiplier).sp,
        fontFamily = novelFontFamily(prefs.novelFont),
    )
    val headingStyle = bodyStyle.copy(
        fontSize = (prefs.fontSizeSp + 4f).sp,
        fontWeight = FontWeight.Bold,
        lineHeight = ((prefs.fontSizeSp + 4f) * 1.4f).sp,
    )

    Box(Modifier.fillMaxSize().background(bg)) {
        when {
            loading -> LoadingBox()

            error != null -> ErrorBox(error!!) { reloadKey++ }

            v == null -> EmptyBox("没有内容")

            v.isLocked -> EmptyBox("这一卷需要登录/购买才能阅读")

            else -> {
                val blocks = remember(v, prefs.t2sNovel) {
                    if (!prefs.t2sNovel) {
                        v.blocks
                    } else {
                        v.blocks.map { b ->
                            if (b.type == "text" || b.type == "heading" || b.type == "caption") {
                                b.copy(text = ChineseConverter.toSimplified(b.text, prefs.t2sNovel))
                            } else b
                        }
                    }
                }
                val hPad = prefs.horizontalPaddingDp.dp
                val spacing = prefs.paragraphSpacingDp.dp

                // 卷内位置记忆：回到上次读到的段落
                val savedIndex = remember(v.volumeId, pathWord) {
                    Library.find(ContentType.NOVEL, pathWord)
                        ?.takeIf { it.chapterId == v.volumeId }
                        ?.pageIndex ?: 0
                }
                var restored by remember(v.volumeId) { mutableStateOf(false) }
                LaunchedEffect(v.volumeId, blocks.size) {
                    if (!restored) {
                        if (savedIndex > 0 && blocks.isNotEmpty()) {
                            listState.scrollToItem(savedIndex.coerceAtMost(blocks.lastIndex))
                        }
                        restored = true
                    }
                }
                if (prefs.novelPageMode == NovelPageMode.SCROLL) {
                    LaunchedEffect(v.volumeId, blocks.size) {
                        snapshotFlow { listState.firstVisibleItemIndex }
                            .distinctUntilChanged()
                            .collect { idx ->
                                if (!restored) return@collect
                                delay(600)
                                Library.saveProgress(
                                    type = ContentType.NOVEL,
                                    pathWord = pathWord,
                                    group = "volumes",
                                    chapterId = v.volumeId,
                                    chapterName = title,
                                    title = work?.title.orEmpty(),
                                    cover = work?.cover.orEmpty(),
                                    pageIndex = idx,
                                    pageTotal = blocks.size,
                                )
                            }
                    }
                }

                if (prefs.novelPageMode == NovelPageMode.SCROLL) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) { detectTapGestures { showUi = !showUi } },
                    ) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            state = listState,
                            contentPadding = PaddingValues(
                                start = hPad,
                                end = hPad,
                                top = 74.dp,
                                bottom = 40.dp,
                            ),
                        ) {
                            itemsIndexed(blocks) { _, block ->
                                NovelBlockView(block, bodyStyle, headingStyle, fg, spacing)
                            }
                            item {
                                Row(
                                    Modifier.fillMaxWidth().padding(top = 18.dp),
                                    horizontalArrangement = Arrangement.Center,
                                ) {
                                    TextButton(
                                        onClick = { v.prevId?.let { currentId = it } },
                                        enabled = v.prevId != null,
                                    ) { Text("上一卷", color = fg) }
                                    TextButton(
                                        onClick = { v.nextId?.let { currentId = it } },
                                        enabled = v.nextId != null,
                                    ) { Text("下一卷", color = fg) }
                                }
                            }
                        }
                    }
                } else {
                    SlideReader(
                        blocks = blocks,
                        style = bodyStyle,
                        headingStyle = headingStyle,
                        fg = fg,
                        hPad = hPad,
                        startPage = savedIndex,
                        onTap = { showUi = !showUi },
                        onSave = {
                            Library.saveProgress(
                                type = ContentType.NOVEL,
                                pathWord = pathWord,
                                group = "volumes",
                                chapterId = v.volumeId,
                                chapterName = title,
                                title = work?.title.orEmpty(),
                                cover = work?.cover.orEmpty(),
                            )
                        },
                        onPage = { idx, total ->
                            Library.saveProgress(
                                type = ContentType.NOVEL,
                                pathWord = pathWord,
                                group = "volumes",
                                chapterId = v.volumeId,
                                chapterName = title,
                                title = work?.title.orEmpty(),
                                cover = work?.cover.orEmpty(),
                                pageIndex = idx,
                                pageTotal = total,
                            )
                        },
                    )
                }
            }
        }

        if (v != null && !v.isLocked && showUi) {
            ReaderTopBar(
                title = title,
                onBack = onBack,
                fg = fg,
                bg = bg,
                trailing = {
                    TextButton(onClick = {
                        if (caching) return@TextButton
                        caching = true
                        Downloads.scope.launch {
                            runCatching {
                                Downloads.downloadNovel(
                                    title = work?.title.orEmpty(),
                                    cover = work?.cover.orEmpty(),
                                    author = work?.authors?.joinToString(" / ").orEmpty(),
                                    pathWord = pathWord,
                                    volumeId = currentId,
                                    volumeName = title,
                                )
                            }
                            cacheTick++
                            caching = false
                            hint = "本卷已下载，可离线阅读"
                        }
                    }) {
                        Text(
                            text = when {
                                cachedNow -> "已下载"
                                caching -> "下载中…"
                                else -> "下载本卷"
                            },
                            fontSize = 12.sp,
                            color = fg,
                        )
                    }
                    TextButton(onClick = { showSettings = true }) {
                        Text("设置", fontSize = 12.sp, color = fg)
                    }
                },
            )
        }

        if (showSettings) {
            NovelSettingsOverlay(bg = bg, fg = fg, onDismiss = { showSettings = false })
        }

        hint?.let {
            Text(
                text = it,
                fontSize = 12.sp,
                color = bg,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                    .padding(bottom = 44.dp)
                    .background(fg.copy(alpha = 0.85f))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun ReaderTopBar(
    title: String,
    onBack: () -> Unit,
    fg: Color,
    bg: Color,
    trailing: @Composable () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(bg)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
            .height(46.dp)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = onBack) { Text("‹ 返回", color = fg, fontSize = 15.sp) }
        Text(title, color = fg, fontSize = 13.sp, maxLines = 1, modifier = Modifier.weight(1f))
        trailing()
    }
}

@Composable
private fun SlideReader(
    blocks: List<NovelBlock>,
    style: TextStyle,
    headingStyle: TextStyle,
    fg: Color,
    hPad: Dp,
    startPage: Int = 0,
    onTap: () -> Unit,
    onSave: () -> Unit,
    onPage: (Int, Int) -> Unit = { _, _ -> },
) {
    var pages by remember { mutableStateOf<List<List<NovelBlock>>>(emptyList()) }
    var restored by remember { mutableStateOf(false) }
    val pagerState = rememberPagerState(pageCount = { pages.size.coerceAtLeast(1) })
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val widthPx = with(density) { (maxWidth - hPad * 2).toPx() }.toInt().coerceAtLeast(280)
        val heightPx = with(density) { (maxHeight - 110.dp).toPx() }.toInt().coerceAtLeast(280)

        LaunchedEffect(blocks, widthPx, heightPx, style) {
            pages = paginateBlocks(
                blocks = blocks,
                style = style,
                headingStyle = headingStyle,
                widthPx = widthPx,
                heightPx = heightPx,
                measure = { text, st ->
                    measurer.measure(
                        text = text,
                        style = st,
                        constraints = Constraints(maxWidth = widthPx),
                    ).size.height.toFloat()
                },
                lineHeightPx = with(density) { style.lineHeight.toPx() },
                spacingPx = with(density) { 10.dp.toPx() },
                headingPadPx = with(density) { 24.dp.toPx() },
                imagePx = with(density) { 140.dp.toPx() },
            )
        }

        if (pages.isEmpty()) {
            LoadingBox()
        } else {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) { detectTapGestures { onTap() } },
            ) { index ->
                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(start = hPad, end = hPad, top = 62.dp, bottom = 46.dp),
                ) {
                    pages.getOrNull(index)?.forEach { block ->
                        NovelBlockView(block, style, headingStyle, fg, 10.dp)
                    }
                }
            }
            LaunchedEffect(pages.size) {
                if (pages.isNotEmpty() && !restored) {
                    restored = true
                    val target = startPage.coerceIn(0, pages.lastIndex)
                    if (target > 0) pagerState.scrollToPage(target)
                }
            }
            LaunchedEffect(pagerState.currentPage, pages.size) {
                if (pages.isNotEmpty()) {
                    onPage(pagerState.currentPage, pages.size)
                    onSave()
                }
            }
            Text(
                "${pagerState.currentPage + 1}/${pages.size}",
                color = fg.copy(alpha = 0.45f),
                fontSize = 11.sp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 18.dp),
            )
        }
    }
}

private fun paginateBlocks(
    blocks: List<NovelBlock>,
    style: TextStyle,
    headingStyle: TextStyle,
    widthPx: Int,
    heightPx: Int,
    measure: (String, TextStyle) -> Float,
    lineHeightPx: Float,
    spacingPx: Float = 0f,
    headingPadPx: Float = 0f,
    imagePx: Float = 220f,
): List<List<NovelBlock>> {
    if (widthPx <= 0 || heightPx <= 0) return listOf(blocks)
    val pages = mutableListOf<MutableList<NovelBlock>>()
    var current = mutableListOf<NovelBlock>()
    var remain = heightPx.toFloat()

    fun flush() {
        if (current.isNotEmpty()) {
            pages.add(current)
            current = mutableListOf()
        }
        remain = heightPx.toFloat()
    }

    /** 量出「在 maxHeight 内最多能放几个字」，确保整段文字都能排进页里，不丢字也不溢出。 */
    fun fit(head: String, st: TextStyle, maxHeight: Float): Int {
        if (maxHeight <= 0f) return 0
        if (measure(head, st) <= maxHeight) return head.length
        var lo = 1
        var hi = head.length
        var best = 0
        while (lo <= hi) {
            val mid = (lo + hi) / 2
            if (measure(head.take(mid), st) <= maxHeight) {
                best = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return best
    }

    blocks.forEach { block ->
        when (block.type) {
            "image" -> {
                if (remain < imagePx && current.isNotEmpty()) flush()
                current.add(block)
                remain -= imagePx
            }

            "heading" -> {
                var text = block.text
                while (text.isNotEmpty()) {
                    val n = fit(text, headingStyle, remain - headingPadPx)
                    if (n >= text.length) {
                        current.add(block.copy(text = text))
                        remain -= measure(text, headingStyle) + headingPadPx
                        text = ""
                    } else if (n > 0) {
                        current.add(block.copy(text = text.take(n)))
                        text = text.drop(n)
                        flush()
                    } else {
                        if (current.isEmpty()) {
                            // 一行都放不下：至少取一个字，避免死循环
                            val force = text.take(1)
                            current.add(block.copy(text = force))
                            text = text.drop(1)
                        }
                        flush()
                    }
                }
            }

            else -> {
                var text = block.text
                if (text.isBlank()) {
                    current.add(block)
                    remain -= lineHeightPx
                    return@forEach
                }
                while (text.isNotEmpty()) {
                    val n = fit(text, style, remain)
                    if (n >= text.length) {
                        current.add(block.copy(text = text))
                        remain -= measure(text, style) + spacingPx
                        text = ""
                    } else if (n > 0) {
                        current.add(block.copy(text = text.take(n)))
                        text = text.drop(n)
                        flush()
                    } else {
                        if (current.isEmpty()) {
                            val force = text.take(1)
                            current.add(block.copy(text = force))
                            text = text.drop(1)
                        }
                        flush()
                    }
                }
            }
        }
    }
    if (current.isNotEmpty()) pages.add(current)
    return if (pages.isEmpty()) listOf(blocks) else pages
}

@Composable
private fun NovelBlockView(
    block: NovelBlock,
    bodyStyle: TextStyle,
    headingStyle: TextStyle,
    fg: Color,
    spacing: Dp,
) {
    when (block.type) {
        "heading" -> Text(
            text = block.text,
            style = headingStyle,
            modifier = Modifier.padding(top = 14.dp, bottom = 10.dp),
        )

        "image" -> AsyncImage(
            model = block.text,
            contentDescription = null,
            contentScale = ContentScale.FillWidth,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 120.dp)
                .padding(vertical = 10.dp),
        )

        "caption" -> Text(
            text = block.text,
            style = bodyStyle.copy(color = fg.copy(alpha = 0.7f), fontSize = (bodyStyle.fontSize.value - 4f).sp),
            modifier = Modifier.padding(bottom = 8.dp),
        )

        else -> Text(
            text = block.text,
            style = bodyStyle,
            modifier = Modifier.padding(bottom = spacing),
        )
    }
}

@Composable
private fun NovelSettingsOverlay(bg: Color, fg: Color, onDismiss: () -> Unit) {
    val prefs = ReaderSettings.prefs
    Box(Modifier.fillMaxSize().background(Color(0x99000000)).clickable { onDismiss() }) {
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(bg)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                .padding(20.dp)
                .clickable(enabled = false) {},
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("阅读设置", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = fg)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NovelTheme.entries.forEach { t ->
                    val selected = t == prefs.novelTheme
                    Box(
                        Modifier
                            .background(Color(t.background), RoundedCornerShape(8.dp))
                            .clickable { ReaderSettings.update { it.copy(novelTheme = t) } }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                    ) {
                        Text(
                            t.label,
                            fontSize = 11.sp,
                            color = Color(t.text),
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        )
                    }
                }
            }

            LabelWithValue("字号", "${prefs.fontSizeSp.toInt()}", fg)
            Slider(
                value = prefs.fontSizeSp,
                onValueChange = { v -> ReaderSettings.update { it.copy(fontSizeSp = v) } },
                valueRange = 14f..26f,
            )

            LabelWithValue("行距", formatOneDecimal(prefs.lineHeightMultiplier), fg)
            Slider(
                value = prefs.lineHeightMultiplier,
                onValueChange = { v -> ReaderSettings.update { it.copy(lineHeightMultiplier = v) } },
                valueRange = 1.2f..2.2f,
            )

            LabelWithValue("段距", "${prefs.paragraphSpacingDp.toInt()}", fg)
            Slider(
                value = prefs.paragraphSpacingDp,
                onValueChange = { v -> ReaderSettings.update { it.copy(paragraphSpacingDp = v) } },
                valueRange = 4f..28f,
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("字体", fontSize = 13.sp, color = fg, modifier = Modifier.weight(1f))
                listOf("sans" to "默认", "serif" to "宋体", "mono" to "等宽").forEach { (key, label) ->
                    SelectChip(
                        label = label,
                        selected = prefs.novelFont == key,
                        onClick = { ReaderSettings.update { it.copy(novelFont = key) } },
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("繁体转简体", fontSize = 13.sp, color = fg, modifier = Modifier.weight(1f))
                Switch(
                    checked = prefs.t2sNovel,
                    onCheckedChange = { v -> ReaderSettings.update { it.copy(t2sNovel = v) } },
                )
            }
            BrightnessSlider()
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NovelPageMode.entries.forEach { m ->
                    val selected = m == prefs.novelPageMode
                    Box(
                        Modifier
                            .background(if (selected) fg else fg.copy(alpha = 0.12f), RoundedCornerShape(20.dp))
                            .clickable { ReaderSettings.update { it.copy(novelPageMode = m) } }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                    ) {
                        Text(m.label, fontSize = 12.sp, color = if (selected) bg else fg)
                    }
                }
            }
            TextButton(onClick = onDismiss) { Text("完成", color = fg) }
        }
    }
}

@Composable
private fun LabelWithValue(label: String, value: String, fg: Color) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = 12.sp, color = fg.copy(alpha = 0.6f))
        Text(value, fontSize = 12.sp, color = fg.copy(alpha = 0.6f))
    }
}

private fun formatOneDecimal(v: Float): String {
    val scaled = (v * 10f).toInt()
    return "${scaled / 10}.${scaled % 10}"
}

private fun novelFontFamily(key: String): FontFamily = when (key) {
    "serif" -> FontFamily.Serif
    "mono" -> FontFamily.Monospace
    else -> FontFamily.Default
}
