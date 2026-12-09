package com.purecopy.ios.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import com.purecopy.ios.data.ChineseConverter
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.purecopy.ios.data.ContentType
import com.purecopy.ios.data.CopySource
import com.purecopy.ios.data.ThemeTag
import com.purecopy.ios.data.WorkSummary
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryScreen(
    onOpenDetail: (ContentType, String) -> Unit,
    onOpenSearch: () -> Unit = {},
) {
    var type by remember { mutableStateOf(ContentType.MANGA) }
    var tags by remember { mutableStateOf<List<ThemeTag>>(emptyList()) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var ordering by remember { mutableStateOf("-popular") }
    var items by remember { mutableStateOf<List<WorkSummary>>(emptyList()) }
    var total by remember { mutableStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var moreLoading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableStateOf(0) }
    var showFilter by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(loading) {
        if (!loading) refreshing = false
    }

    suspend fun loadFirstPage() {
        val picked = selected.toList()
        val merged = LinkedHashMap<String, WorkSummary>()
        if (picked.isEmpty()) {
            val page = CopySource.byTheme(type, "", ordering, 0, 30)
            page.items.forEach { merged[it.contentType.name + it.pathWord] = it }
            total = page.total
        } else {
            // 多选：逐个标签取首页再合并去重（接口一次只支持一个题材）
            picked.forEach { tag ->
                runCatching { CopySource.byTheme(type, tag, ordering, 0, 30) }
                    .getOrNull()
                    ?.items
                    ?.forEach { merged[it.contentType.name + it.pathWord] = it }
            }
            total = merged.size
        }
        items = merged.values.toList()
    }

    LaunchedEffect(type) {
        loading = true
        error = null
        tags = runCatching { CopySource.themes(type) }.getOrDefault(emptyList())
        selected = emptySet()
        runCatching { loadFirstPage() }.onFailure { error = it.message ?: it.toString() }
        loading = false
    }

    LaunchedEffect(selected, ordering, reloadKey) {
        if (tags.isEmpty()) return@LaunchedEffect
        loading = true
        error = null
        runCatching { loadFirstPage() }.onFailure { error = it.message ?: it.toString() }
        loading = false
    }

    val canPage = selected.size <= 1 && items.size < total

    Column(Modifier.fillMaxSize()) {
        TopBar("分类", actions = {
            IconButton(onClick = onOpenSearch) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = "搜索",
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        })
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            FilterChip(selected = type == ContentType.MANGA, onClick = { type = ContentType.MANGA }, label = { Text("漫画") })
            Spacer(Modifier.width(8.dp))
            FilterChip(selected = type == ContentType.NOVEL, onClick = { type = ContentType.NOVEL }, label = { Text("小说") })
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { ordering = "-popular" }) {
                Text("热门", fontSize = 12.sp, color = if (ordering == "-popular") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = { ordering = "-datetime_updated" }) {
                Text("最新", fontSize = 12.sp, color = if (ordering == "-datetime_updated") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(onClick = { showFilter = true }, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)) {
                Text(if (selected.isEmpty()) "筛选" else "筛选 · ${selected.size}", fontSize = 12.sp)
            }
            if (selected.isNotEmpty()) {
                TextButton(onClick = { selected = emptySet() }) { Text("清空", fontSize = 12.sp) }
            }
            Spacer(Modifier.weight(1f))
            Text(
                when {
                    tags.isEmpty() -> ""
                    selected.isEmpty() -> "全部题材"
                    else -> "已选 ${selected.size} 个标签 · 合并显示"
                },
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = {
                refreshing = true
                reloadKey++
            },
            modifier = Modifier.fillMaxSize(),
        ) {
        when {
            loading -> LoadingBox()
            error != null -> ErrorBox(error!!) { reloadKey++ }
            items.isEmpty() -> EmptyBox("这个题材下暂无作品")
            else -> LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp, 8.dp, 12.dp, 24.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(items, key = { it.contentType.name + it.pathWord }) { item ->
                    WorkCard(item) { onOpenDetail(item.contentType, item.pathWord) }
                }
                if (canPage) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        TextButton(
                            onClick = {
                                if (moreLoading) return@TextButton
                                moreLoading = true
                                scope.launch {
                                    runCatching {
                                        CopySource.byTheme(type, selected.firstOrNull().orEmpty(), ordering, items.size, 30)
                                    }.onSuccess {
                                        items = items + it.items
                                        total = it.total
                                    }
                                    moreLoading = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(if (moreLoading) "加载中…" else "加载更多（${items.size}/${total}）", fontSize = 13.sp)
                        }
                    }
                }
            }
        }
        }
    }

    if (showFilter) {
        var draft by remember { mutableStateOf(selected) }
        AlertDialog(
            onDismissRequest = { showFilter = false },
            title = { Text("筛选题材", fontSize = 17.sp) },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    var tagQuery by remember { mutableStateOf("") }
                    OutlinedTextField(
                        value = tagQuery,
                        onValueChange = { tagQuery = it },
                        singleLine = true,
                        label = { Text("搜索标签", fontSize = 12.sp) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FilterChip(
                            selected = draft.isEmpty(),
                            onClick = { draft = emptySet() },
                            label = { Text("全部", fontSize = 12.sp) },
                        )
                        Spacer(Modifier.weight(1f))
                        Text("${draft.size} 个已选", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.width(1.dp))
                    val querySimplified = ChineseConverter.toSimplified(tagQuery.trim(), true)
                        tags.filter { tag ->
                            tagQuery.isBlank() ||
                                tag.name.contains(tagQuery, ignoreCase = true) ||
                                tag.pathWord.contains(tagQuery, ignoreCase = true) ||
                                ChineseConverter.toSimplified(tag.name, true).contains(querySimplified, ignoreCase = true)
                        }.forEach { tag ->
                        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = draft.contains(tag.pathWord),
                                onCheckedChange = { on ->
                                    draft = if (on) draft + tag.pathWord else draft - tag.pathWord
                                },
                            )
                            Text(
                                "${tag.name}",
                                fontSize = 14.sp,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                tag.count.toString(),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.outline,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    selected = draft
                    showFilter = false
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showFilter = false }) { Text("取消") }
            },
        )
    }
}
