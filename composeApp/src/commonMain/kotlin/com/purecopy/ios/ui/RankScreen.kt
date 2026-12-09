package com.purecopy.ios.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.purecopy.ios.data.ContentType
import com.purecopy.ios.data.CopySource
import com.purecopy.ios.data.WorkSummary
import com.purecopy.ios.data.ChineseConverter
import kotlinx.coroutines.launch

@Composable
fun RankScreen(
    onOpenDetail: (ContentType, String) -> Unit,
    onOpenSearch: () -> Unit = {},
) {
    var type by remember { mutableStateOf(ContentType.MANGA) }
    var dateType by remember { mutableStateOf("week") }
    var audience by remember { mutableStateOf("male") }
    var items by remember { mutableStateOf<List<WorkSummary>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    suspend fun load() {
        loading = true
        error = null
        runCatching { CopySource.ranks(if (type == ContentType.MANGA) 1 else 2, dateType, audience) }
            .onSuccess { items = it }
            .onFailure { error = it.message ?: it.toString() }
        loading = false
    }

    LaunchedEffect(type, dateType, audience) { load() }

    Column(Modifier.fillMaxSize()) {
        TopBar("排行", actions = {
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
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf("day" to "日榜", "week" to "周榜", "month" to "月榜").forEach { (key, label) ->
                FilterChip(
                    selected = dateType == key,
                    onClick = { dateType = key },
                    label = { Text(label, fontSize = 12.sp) },
                    modifier = Modifier.padding(end = 8.dp),
                )
            }
            if (type == ContentType.MANGA) {
                Spacer(Modifier.weight(1f))
                listOf("male" to "男生", "female" to "女生").forEach { (key, label) ->
                    FilterChip(
                        selected = audience == key,
                        onClick = { audience = key },
                        label = { Text(label, fontSize = 12.sp) },
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }

        when {
            loading -> LoadingBox()
            error != null -> ErrorBox(error!!) { scope.launch { load() } }
            items.isEmpty() -> EmptyBox("榜单暂时为空，换个节点试试")
            else -> LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp, 4.dp, 12.dp, 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexed(items, key = { _, w -> w.pathWord }) { index, work ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onOpenDetail(work.contentType, work.pathWord) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = (index + 1).toString(),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (index < 3) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(26.dp),
                        )
                        Cover(
                            url = CopySource.coverUrl(work.cover),
                            modifier = Modifier.width(48.dp).aspectRatio(0.72f),
                            corner = 6,
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                ChineseConverter.uiText(work.title),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val sub = work.authors.firstOrNull().orEmpty()
                            if (sub.isNotBlank()) {
                                Text(
                                    sub,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
