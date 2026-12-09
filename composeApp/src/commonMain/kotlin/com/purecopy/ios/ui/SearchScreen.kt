package com.purecopy.ios.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items as listItems
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.purecopy.ios.data.ContentType
import com.purecopy.ios.data.CopySource
import com.purecopy.ios.data.SearchHistory
import com.purecopy.ios.data.ThemeTag
import com.purecopy.ios.data.WorkSummary
import kotlinx.coroutines.launch

@Composable
fun SearchScreen(
    onOpenDetail: (ContentType, String) -> Unit,
    onBack: () -> Unit,
    initialQuery: String = "",
) {
    var keyword by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(ContentType.MANGA) }
    var items by remember { mutableStateOf<List<WorkSummary>>(emptyList()) }
    var total by remember { mutableStateOf(0) }
    var loading by remember { mutableStateOf(false) }
    var moreLoading by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var history by remember { mutableStateOf(SearchHistory.all()) }
    var tags by remember { mutableStateOf<List<ThemeTag>>(emptyList()) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(type) {
        runCatching { CopySource.themes(type) }.onSuccess { tags = it.take(10) }
    }

    fun submit(raw: String? = null) {
        val q = (raw ?: keyword).trim()
        if (q.isEmpty() || loading) return
        keyword = q
        SearchHistory.add(q)
        history = SearchHistory.all()
        scope.launch {
            loading = true
            moreLoading = false
            error = null
            searched = true
            runCatching { CopySource.search(type, q, 0, 30) }
                .onSuccess {
                    items = it.items
                    total = it.total
                }
                .onFailure {
                    items = emptyList()
                    total = 0
                    error = it.message ?: it.toString()
                }
            loading = false
        }
    }

    LaunchedEffect(Unit) {
        if (initialQuery.isNotBlank()) submit(initialQuery)
    }

    fun loadMore() {
        val q = keyword.trim()
        if (q.isEmpty() || moreLoading || items.size >= total) return
        scope.launch {
            moreLoading = true
            runCatching { CopySource.search(type, q, items.size, 30) }
                .onSuccess {
                    items = items + it.items
                    total = it.total
                }
            moreLoading = false
        }
    }

    Column(Modifier.fillMaxSize()) {
        TopBar("搜索", onBack = onBack)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = keyword,
                onValueChange = { keyword = it },
                modifier = Modifier.weight(1f),
                singleLine = true,
                placeholder = { Text(if (type == ContentType.MANGA) "搜索漫画" else "搜索小说", fontSize = 14.sp) },
                textStyle = MaterialTheme.typography.bodyMedium,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { submit() }),
            )
            Spacer(Modifier.width(8.dp))
            Button(onClick = { submit() }, enabled = !loading) {
                Text(if (loading) "…" else "搜索", fontSize = 14.sp)
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
            FilterChip(selected = type == ContentType.MANGA, onClick = {
                if (type != ContentType.MANGA) {
                    type = ContentType.MANGA
                    if (searched) submit()
                }
            }, label = { Text("漫画") })
            Spacer(Modifier.width(8.dp))
            FilterChip(selected = type == ContentType.NOVEL, onClick = {
                if (type != ContentType.NOVEL) {
                    type = ContentType.NOVEL
                    if (searched) submit()
                }
            }, label = { Text("小说") })
        }

        if (!searched) {
            if (history.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("搜索历史", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = {
                        SearchHistory.clear()
                        history = emptyList()
                    }) {
                        Text("清空", fontSize = 12.sp)
                    }
                }
                LazyRow(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listItems(history) { h ->
                        AssistChip(onClick = { submit(h) }, label = { Text(h, fontSize = 12.sp, maxLines = 1) })
                    }
                }
            }
            if (tags.isNotEmpty()) {
                Text(
                    "热门标签",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 12.dp, top = 14.dp, bottom = 4.dp),
                )
                LazyRow(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listItems(tags) { t ->
                        AssistChip(
                            onClick = { submit(t.name) },
                            label = { Text("#${t.name}", fontSize = 12.sp, maxLines = 1) },
                        )
                    }
                }
            }
            EmptyBox("输入关键词开始搜索")
        } else {
            when {
                loading -> LoadingBox("搜索中…")
                error != null -> ErrorBox(error!!) { submit() }
                items.isEmpty() -> EmptyBox("没找到「$keyword」")
                else -> LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        start = 12.dp, end = 12.dp, top = 8.dp, bottom = 24.dp,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(items, key = { it.contentType.name + it.pathWord }) { item ->
                        WorkCard(item) { onOpenDetail(item.contentType, item.pathWord) }
                    }
                    if (items.size < total) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            TextButton(onClick = { loadMore() }, modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    if (moreLoading) "加载中…" else "加载更多（${items.size}/$total）",
                                    fontSize = 13.sp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
