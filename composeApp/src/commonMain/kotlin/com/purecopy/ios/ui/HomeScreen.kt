package com.purecopy.ios.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items as lazyItems
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.purecopy.ios.data.ContentType
import com.purecopy.ios.data.CopySource
import com.purecopy.ios.data.WorkSummary
import com.purecopy.ios.data.ChineseConverter
import com.purecopy.ios.data.Library
import com.purecopy.ios.data.ReaderSettings
import com.purecopy.ios.data.ShelfEntry
import com.purecopy.ios.data.ShelfSort
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 首页分区：标题 + 排序规则（同 SectionScreen 的参数）。 */
data class HomeSection(
    val title: String,
    val ordering: String,
    val theme: String = "",
    val items: List<WorkSummary> = emptyList(),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenDetail: (ContentType, String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSection: (ContentType, String, String, String) -> Unit = { _, _, _, _ -> },
) {
    var type by remember { mutableStateOf(ContentType.MANGA) }
    var sections by remember { mutableStateOf<List<HomeSection>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var refreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    suspend fun loadFirst() {
        loading = true
        error = null
        runCatching {
            val defs = listOf(
                HomeSection("热门推荐", "-popular"),
                HomeSection("最近更新", "-datetime_updated"),
                HomeSection("新上架", "-datetime_created"),
            )
            defs.map { def ->
                val paged = CopySource.byTheme(type, def.theme, def.ordering, 0, 8)
                def.copy(items = paged.items)
            }
        }.onSuccess { sections = it }
            .onFailure { error = it.message ?: it.toString() }
        loading = false
    }

    LaunchedEffect(type) { loadFirst() }

    Column(Modifier.fillMaxSize()) {
        TopBar("CopyCopy", actions = {
            IconButton(onClick = onOpenSearch) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = "搜索",
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        })
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilterChip(selected = type == ContentType.MANGA, onClick = { type = ContentType.MANGA }, label = { Text("漫画") })
            Spacer(Modifier.width(8.dp))
            FilterChip(selected = type == ContentType.NOVEL, onClick = { type = ContentType.NOVEL }, label = { Text("小说") })
            Spacer(Modifier.weight(1f))
            TextButton(
                onClick = {
                    onOpenSection(
                        type,
                        if (type == ContentType.MANGA) "全部漫画" else "全部小说",
                        "-popular",
                        "",
                    )
                },
            ) { Text("全部", fontSize = 13.sp) }
        }

        val prefs = ReaderSettings.prefs
        val continueEntry = if (prefs.showContinueCard) {
            Library.all(ShelfSort.RECENT).firstOrNull { it.lastReadAt > 0L }
        } else {
            null
        }
        continueEntry?.let { entry ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { onOpenDetail(entry.type, entry.pathWord) }
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Cover(entry.cover, Modifier.width(42.dp).height(56.dp), corner = 8)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("继续阅读", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                    Text(
                        ChineseConverter.uiText(entry.title),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        continueLabel(entry),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = { ReaderSettings.update { it.copy(showContinueCard = false) } },
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "关闭继续阅读",
                        tint = MaterialTheme.colorScheme.outline,
                    )
                }
            }
        }

        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = {
                refreshing = true
                scope.launch {
                    loadFirst()
                    refreshing = false
                }
            },
            modifier = Modifier.fillMaxSize(),
        ) {
            when {
                loading -> LoadingBox()
                error != null -> ErrorBox(error!!) { scope.launch { loadFirst() } }
                sections.all { it.items.isEmpty() } -> EmptyBox("暂时没有内容")
                else -> LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
                        top = 8.dp,
                        bottom = 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    item {
                        val top = sections.firstOrNull()?.items.orEmpty()
                        if (top.isNotEmpty()) {
                            HomeCarousel(top.take(5)) { onOpenDetail(it.contentType, it.pathWord) }
                        }
                    }
                    sections.forEach { section ->
                        if (section.items.isNotEmpty()) {
                            item(key = "sec-" + section.title) {
                                SectionRow(
                                    section = section,
                                    onMore = { onOpenSection(type, section.title, section.ordering, section.theme) },
                                    onOpen = { onOpenDetail(it.contentType, it.pathWord) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionRow(
    section: HomeSection,
    onMore: () -> Unit,
    onOpen: (WorkSummary) -> Unit,
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(section.title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            TextButton(onClick = onMore) { Text("更多 ›", fontSize = 12.sp) }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            lazyItems(section.items, key = { it.contentType.name + it.pathWord }) { work ->
                Box(Modifier.width(96.dp)) {
                    WorkCard(work) { onOpen(work) }
                }
            }
        }
    }
}

@Composable
fun WorkCard(summary: WorkSummary, onClick: () -> Unit) {
    Column(Modifier.clickable(onClick = onClick)) {
        Cover(
            url = CopySource.coverUrl(summary.cover),
            modifier = Modifier.fillMaxWidth().aspectRatio(0.72f),
        )
        Spacer(Modifier.height(5.dp))
        Text(
            text = ChineseConverter.uiText(summary.title),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 17.sp,
        )
        val sub = summary.authors.firstOrNull() ?: summary.statusDisplay
        if (sub.isNotBlank()) {
            Text(
                text = sub,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun continueLabel(entry: ShelfEntry): String {
    val pct = if (entry.pageTotal > 0) {
        ((entry.pageIndex + 1) * 100 / entry.pageTotal).coerceIn(0, 100)
    } else {
        0
    }
    val where = entry.chapterName?.takeIf { it.isNotBlank() }
        ?: if (entry.type == ContentType.NOVEL) "小说" else "漫画"
    return if (pct > 0) "$where · 已读 $pct%" else where
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeCarousel(items: List<WorkSummary>, onOpen: (WorkSummary) -> Unit) {
    if (items.isEmpty()) return
    val pager = rememberPagerState(pageCount = { items.size })
    LaunchedEffect(items.size) {
        if (items.size < 2) return@LaunchedEffect
        while (true) {
            delay(4500)
            pager.animateScrollToPage((pager.currentPage + 1) % items.size)
        }
    }
    Column {
        HorizontalPager(state = pager, pageSpacing = 10.dp) { page ->
            val item = items[page]
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onOpen(item) },
            ) {
                AsyncImage(
                    model = CopySource.coverUrl(item.cover),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                0.55f to androidx.compose.ui.graphics.Color.Transparent,
                                1f to androidx.compose.ui.graphics.Color(0xCC000000),
                            ),
                        ),
                )
                Text(
                    ChineseConverter.uiText(item.title),
                    color = androidx.compose.ui.graphics.Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.BottomStart).padding(start = 14.dp, end = 14.dp, bottom = 26.dp),
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 6.dp),
            horizontalArrangement = Arrangement.Center,
        ) {
            repeat(items.size) { i ->
                Box(
                    Modifier
                        .padding(horizontal = 3.dp)
                        .width(if (i == pager.currentPage) 14.dp else 6.dp)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(
                            if (i == pager.currentPage) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
                        ),
                )
            }
        }
    }
}
