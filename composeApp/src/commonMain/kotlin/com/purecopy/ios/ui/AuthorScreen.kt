package com.purecopy.ios.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.purecopy.ios.data.ContentType
import com.purecopy.ios.data.CopySource
import com.purecopy.ios.data.WorkSummary

/** 作者页：按作者名搜索并过滤同名作者的作品。 */
@Composable
fun AuthorScreen(
    author: String,
    onBack: () -> Unit,
    onOpenDetail: (ContentType, String) -> Unit,
) {
    var type by remember { mutableStateOf(ContentType.MANGA) }
    var items by remember { mutableStateOf<List<WorkSummary>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(author, type) {
        loading = true
        error = null
        runCatching { CopySource.search(type, author, 0, 60) }
            .onSuccess { paged ->
                items = paged.items.filter { it.authors.any { a -> a == author } }
            }
            .onFailure {
                items = emptyList()
                error = it.message ?: it.toString()
            }
        loading = false
    }

    Column(Modifier.fillMaxSize()) {
        TopBar(author, onBack = onBack)
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            FilterChip(
                selected = type == ContentType.MANGA,
                onClick = { type = ContentType.MANGA },
                label = { Text("漫画", fontSize = 13.sp) },
            )
            FilterChip(
                selected = type == ContentType.NOVEL,
                onClick = { type = ContentType.NOVEL },
                modifier = Modifier.padding(start = 8.dp),
                label = { Text("小说", fontSize = 13.sp) },
            )
        }
        when {
            loading -> LoadingBox()
            error != null -> ErrorBox(error!!)
            items.isEmpty() -> EmptyBox("暂时没找到「$author」的作品")
            else -> LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(items, key = { it.contentType.name + it.pathWord }) { item ->
                    WorkCard(item) { onOpenDetail(item.contentType, item.pathWord) }
                }
            }
        }
    }
}
