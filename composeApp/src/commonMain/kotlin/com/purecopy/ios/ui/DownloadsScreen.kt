package com.purecopy.ios.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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
import com.purecopy.ios.data.ChineseConverter
import com.purecopy.ios.data.DownloadEntry
import com.purecopy.ios.data.Downloads
import com.purecopy.ios.data.formatDate
import kotlinx.coroutines.launch

private enum class DlSort(val label: String) { RECENT("最近更新"), NAME("名称"), SIZE("占用"), COUNT("章节数") }

private data class WorkGroup(
    val key: String,
    val title: String,
    val author: String = "",
    val cover: String,
    val kind: String,
    val pathWord: String,
    val children: List<DownloadEntry>,
) {
    val count: Int get() = children.size
    val bytes: Long get() = children.sumOf { it.bytes }
    val updatedAt: Long get() = children.maxOfOrNull { it.updatedAt } ?: 0L
    val failed: Int get() = children.count { it.state == "failed" }
    val done: Int get() = children.count { it.state == "done" }
}

@Composable
fun DownloadsScreen(onBack: () -> Unit, onOpen: (DownloadEntry) -> Unit) {
    Downloads.loadIfNeeded()
    val entries by Downloads.entries.collectAsState()
    var confirmClear by remember { mutableStateOf(false) }
    var batchMode by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var confirmDeleteGroup by remember { mutableStateOf<WorkGroup?>(null) }
    var confirmDeleteSelected by remember { mutableStateOf(false) }
    var searchOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf(0) }
    var sort by remember { mutableStateOf(DlSort.RECENT) }
    var showFilter by remember { mutableStateOf(false) }
    var desc by remember { mutableStateOf(true) }
    var expanded by remember { mutableStateOf<Set<String>>(emptySet()) }
    val scope = rememberCoroutineScope()

    val filtered = entries.filter { e ->
        val typeOk = when (typeFilter) {
            1 -> e.kind == "MANGA"
            2 -> e.kind == "NOVEL"
            else -> true
        }
        val q = query.trim()
        typeOk && (q.isEmpty() || e.title.contains(q, true) || e.unitName.contains(q, true))
    }
    val groups = filtered
        .groupBy { it.kind + ":" + it.pathWord }
        .map { (key, list) ->
            val first = list.first()
            WorkGroup(
                key = key,
                title = ChineseConverter.uiText(first.title),
                author = ChineseConverter.uiText(first.author),
                cover = first.cover,
                kind = first.kind,
                pathWord = first.pathWord,
                children = list.sortedBy { it.unitName },
            )
        }
        .let { gs ->
            when (sort) {
                DlSort.RECENT -> gs.sortedBy { it.updatedAt }
                DlSort.NAME -> gs.sortedBy { it.title }
                DlSort.SIZE -> gs.sortedBy { it.bytes }
                DlSort.COUNT -> gs.sortedBy { it.count }
            }.let { if (desc) it.reversed() else it }
        }

    Column(Modifier.fillMaxSize()) {
        TopBar("离线下载", onBack = onBack, actions = {
            if (entries.isNotEmpty() && !batchMode) {
                TextButton(onClick = { confirmClear = true }) {
                    Text("全部删除", fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                }
            }
            if (entries.isNotEmpty()) {
                TextButton(onClick = {
                    batchMode = !batchMode
                    selected = emptySet()
                }) {
                    Text(if (batchMode) "完成" else "管理", fontSize = 12.sp)
                }
            }
            IconButton(onClick = { searchOpen = !searchOpen; if (!searchOpen) query = "" }) {
                Icon(
                    if (searchOpen) Icons.Filled.Close else Icons.Filled.Search,
                    contentDescription = "搜索下载",
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        })

        if (searchOpen) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                singleLine = true,
                placeholder = { Text("搜索书名 / 章节", fontSize = 13.sp) },
                textStyle = MaterialTheme.typography.bodyMedium,
            )
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf("全部" to 0, "漫画" to 1, "小说" to 2).forEach { (label, value) ->
                FilterChip(
                    selected = typeFilter == value,
                    onClick = { typeFilter = value },
                    label = { Text(label, fontSize = 12.sp) },
                )
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { showFilter = true }) { Text("筛选", fontSize = 12.sp) }
        }

        val failedTotal = filtered.count { it.state == "failed" }
        if (failedTotal > 0) {
            TextButton(
                onClick = {
                    val failed = filtered.filter { it.state == "failed" }
                    scope.launch { failed.forEach { Downloads.retry(it) } }
                },
                modifier = Modifier.padding(horizontal = 8.dp),
            ) {
                Text("失败重下（$failedTotal）", fontSize = 12.sp)
            }
        }

        if (entries.isEmpty()) {
            EmptyBox("还没有下载内容。\n在阅读页点「下载」按钮，或在详情页批量下载。")
            return@Column
        }

        LazyColumn(Modifier.fillMaxSize()) {
            groups.forEach { group ->
                item(key = "g-" + group.key) {
                    val open = group.key in expanded
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (batchMode) {
                                    selected = if (group.key in selected) selected - group.key else selected + group.key
                                } else {
                                    expanded = if (open) expanded - group.key else expanded + group.key
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (batchMode) {
                            Checkbox(checked = group.key in selected, onCheckedChange = null)
                        }
                        Text(if (open) "▾" else "▸", fontSize = 13.sp, color = MaterialTheme.colorScheme.outline)
                        Spacer(Modifier.width(6.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                group.title,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (group.author.isNotBlank()) {
                                Text(
                                    group.author,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                Text(
                                    (if (group.updatedAt > 0L) "最近更新 " + formatDate(group.updatedAt) + " · " else "") + formatSize(group.bytes) + " · " + group.count + " 话" +
                                        if (group.failed > 0) " · 失败 " + group.failed else "",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (!batchMode) {
                            TextButton(onClick = { confirmDeleteGroup = group }) {
                                Text("删除", fontSize = 11.sp, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
                if (group.key in expanded) {
                    items(group.children, key = { it.id }) { entry ->
                        DownloadRow(entry = entry, onOpen = { onOpen(entry) }, onRetry = {
                            scope.launch { Downloads.retry(entry) }
                        }, onDelete = { Downloads.remove(entry.id) })
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
        if (batchMode) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = {
                    selected = if (selected.size == groups.size) emptySet() else groups.map { it.key }.toSet()
                }) {
                    Text(if (selected.size == groups.size) "取消全选" else "全选", fontSize = 13.sp)
                }
                Spacer(Modifier.weight(1f))
                Text("已选 ${selected.size} 部", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(10.dp))
                TextButton(
                    onClick = { if (selected.isNotEmpty()) confirmDeleteSelected = true },
                ) {
                    Text("删除所选", fontSize = 13.sp, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    if (showFilter) {
        AlertDialog(
            onDismissRequest = { showFilter = false },
            title = { Text("筛选与排序", fontSize = 16.sp) },
            text = {
                Column {
                    Text("排序", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    DlSort.entries.forEach { mode ->
                        val active = sort == mode
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (active) desc = !desc else {
                                        sort = mode
                                        desc = mode == DlSort.RECENT
                                    }
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                mode.label,
                                fontSize = 14.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                modifier = Modifier.weight(1f),
                            )
                            if (active) {
                                Text(
                                    if (desc) "倒序 ↓" else "正序 ↑",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showFilter = false }) { Text("关闭") } },
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("清空全部下载？", fontSize = 16.sp) },
            text = { Text("共 ${entries.size} 项 · ${formatSize(Downloads.totalBytes())}", fontSize = 13.sp) },
            confirmButton = {
                TextButton(onClick = {
                    Downloads.removeAll()
                    confirmClear = false
                }) { Text("清空") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("取消") } },
        )
    }

    confirmDeleteGroup?.let { group ->
        AlertDialog(
            onDismissRequest = { confirmDeleteGroup = null },
            title = { Text("删除整部下载？", fontSize = 16.sp) },
            text = {
                Text(
                    "${group.title}\n共 ${group.count} 话 · ${formatSize(group.bytes)}",
                    fontSize = 13.sp,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    group.children.forEach { Downloads.remove(it.id) }
                    confirmDeleteGroup = null
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteGroup = null }) { Text("取消") } },
        )
    }

    if (confirmDeleteSelected) {
        val chosen = groups.filter { it.key in selected }
        val total = chosen.sumOf { it.children.size }
        AlertDialog(
            onDismissRequest = { confirmDeleteSelected = false },
            title = { Text("删除所选下载？", fontSize = 16.sp) },
            text = { Text("${chosen.size} 部 · $total 话 · ${formatSize(chosen.sumOf { it.bytes })}", fontSize = 13.sp) },
            confirmButton = {
                TextButton(onClick = {
                    chosen.forEach { g -> g.children.forEach { Downloads.remove(it.id) } }
                    selected = emptySet()
                    confirmDeleteSelected = false
                    batchMode = false
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteSelected = false }) { Text("取消") } },
        )
    }
}

@Composable
private fun DownloadRow(
    entry: DownloadEntry,
    onOpen: () -> Unit,
    onRetry: () -> Unit,
    onDelete: () -> Unit,
) {
    val pct = if (entry.total > 0) (entry.done * 100 / entry.total).coerceIn(0, 100) else 0
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(horizontal = 28.dp, vertical = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(entry.unitName, fontSize = 13.sp)
                val stateText = when (entry.state) {
                    "done" -> "已下载 · ${formatSize(entry.bytes)}"
                    "running" -> "下载中 $pct%（${entry.done}/${entry.total}）"
                    "failed" -> "下载失败：${entry.error}"
                    else -> entry.state
                }
                Text(
                    stateText,
                    fontSize = 11.sp,
                    color = if (entry.state == "failed") MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (entry.state == "failed") {
                TextButton(onClick = onRetry) { Text("重试", fontSize = 11.sp) }
            }
            TextButton(onClick = onDelete) { Text("删除", fontSize = 11.sp) }
        }
        Spacer(Modifier.height(4.dp))
    }
}

internal fun formatSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    fun round1(v: Double): String {
        val n = kotlin.math.round(v * 10.0).toLong()
        return "${n / 10}.${n % 10}"
    }
    fun round2(v: Double): String {
        val n = kotlin.math.round(v * 100.0).toLong()
        return "${n / 100}.${(n % 100).toString().padStart(2, '0')}"
    }
    return when {
        gb >= 1 -> round2(gb) + " GB"
        mb >= 1 -> round1(mb) + " MB"
        kb >= 1 -> kotlin.math.round(kb).toLong().toString() + " KB"
        else -> "$bytes B"
    }
}
