package com.purecopy.ios.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.purecopy.ios.data.ContentType
import com.purecopy.ios.data.CopySource
import com.purecopy.ios.data.WorkSummary
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/** 首页分区「更多」：三列网格 + 触底加载。 */
@Composable
fun SectionScreen(
    type: ContentType,
    title: String,
    ordering: String,
    theme: String,
    onBack: () -> Unit,
    onOpenDetail: (ContentType, String) -> Unit,
) {
    var items by remember { mutableStateOf<List<WorkSummary>>(emptyList()) }
    var total by remember { mutableStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var loadingMore by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()

    suspend fun loadFirst() {
        loading = true
        error = null
        runCatching { CopySource.byTheme(type, theme, ordering, 0, 30) }
            .onSuccess { items = it.items; total = it.total }
            .onFailure { error = it.message ?: it.toString() }
        loading = false
    }

    LaunchedEffect(type, ordering, theme) { loadFirst() }

    LaunchedEffect(gridState) {
        snapshotFlow {
            val last = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            last to gridState.layoutInfo.totalItemsCount
        }.distinctUntilChanged().collect { (last, count) ->
            if (count > 0 && last >= count - 4 && items.size < total && !loadingMore && !loading) {
                loadingMore = true
                runCatching { CopySource.byTheme(type, theme, ordering, items.size, 30) }
                    .onSuccess { items = items + it.items; total = it.total }
                loadingMore = false
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 12.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("‹ 返回", fontSize = 15.sp) }
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text("${items.size}/${if (total > 0) total else items.size}", fontSize = 12.sp)
        }
        when {
            loading -> LoadingBox()
            error != null -> ErrorBox(error!!) { scope.launch { loadFirst() } }
            items.isEmpty() -> EmptyBox("这个分区暂时没有内容")
            else -> LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(3),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(items, key = { it.contentType.name + it.pathWord }) { item ->
                    WorkCard(item) { onOpenDetail(item.contentType, item.pathWord) }
                }
                if (items.size < total) {
                    item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                        Text(
                            if (loadingMore) "加载中…" else "上拉加载更多",
                            fontSize = 13.sp,
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.width(0.dp))
    }
}
