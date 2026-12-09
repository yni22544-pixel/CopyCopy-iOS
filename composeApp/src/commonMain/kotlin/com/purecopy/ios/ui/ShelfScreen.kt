package com.purecopy.ios.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.purecopy.ios.data.ChineseConverter
import com.purecopy.ios.data.ContentType
import com.purecopy.ios.data.CopySource
import com.purecopy.ios.data.Library
import com.purecopy.ios.data.ReaderSettings
import com.purecopy.ios.data.DEFAULT_SHELF
import com.purecopy.ios.data.ShelfEntry
import com.purecopy.ios.data.ShelfSort
import kotlinx.coroutines.launch

@Composable
fun ShelfScreen(
    onOpen: (ContentType, String) -> Unit,
    onOpenChapters: (ContentType, String) -> Unit,
) {
    val prefs = ReaderSettings.prefs
    var shelfKey by remember { mutableStateOf(prefs.shelfKey.ifBlank { DEFAULT_SHELF }) }
    var shelves by remember { mutableStateOf(Library.shelves()) }
    var entries by remember { mutableStateOf(Library.entries(shelfKey, prefs.shelfSort, prefs.shelfDesc)) }
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var shelvesExpanded by remember { mutableStateOf(false) }
    var showFilter by remember { mutableStateOf(false) }
    var showManage by remember { mutableStateOf(false) }
    var renameKey by remember { mutableStateOf<String?>(null) }
    var renameText by remember { mutableStateOf("") }
    var createOpen by remember { mutableStateOf(false) }
    var createText by remember { mutableStateOf("") }
    var removeKey by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }
    var updated by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    val scope = rememberCoroutineScope()

    fun reload() {
        shelves = Library.shelves()
        if (shelfKey !in shelves.map { it.first }) shelfKey = DEFAULT_SHELF
        entries = Library.entries(shelfKey, prefs.shelfSort, prefs.shelfDesc)
    }

    val visible = entries.filter {
        query.isBlank() || it.title.contains(query, ignoreCase = true) ||
            it.lastUnitName.contains(query, ignoreCase = true)
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 8.dp, top = 18.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("书架", fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            IconButton(onClick = { searching = !searching; if (!searching) query = "" }) {
                Icon(
                    if (searching) Icons.Filled.Close else Icons.Filled.Search,
                    contentDescription = "搜索",
                )
            }
            TextButton(onClick = { showFilter = true }) {
                Text("筛选", fontSize = 13.sp)
            }
        }

        if (searching) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                placeholder = { Text("在书架里搜书名 / 章节名", fontSize = 13.sp) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }

        Row(
            Modifier
                .fillMaxWidth()
                .clickable { shelvesExpanded = !shelvesExpanded }
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("书架：", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                Library.shelfName(shelfKey),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Text(
                if (shelvesExpanded) "收起 ▴" else "展开 ▾",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        if (shelvesExpanded) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(shelves, key = { it.first }) { pair ->
                        val active = pair.first == shelfKey
                        Text(
                            Library.shelfName(pair.first) + " " + pair.second,
                            fontSize = 13.sp,
                            color = if (active) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(
                                    if (active) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant,
                                )
                                .clickable {
                                    shelfKey = pair.first
                                    ReaderSettings.update { it.copy(shelfKey = pair.first) }
                                    entries = Library.entries(pair.first, prefs.shelfSort, prefs.shelfDesc)
                                    shelvesExpanded = false
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    TextButton(onClick = { showManage = true }) { Text("管理书架", fontSize = 13.sp) }
                    Spacer(Modifier.weight(1f))
                    TextButton(
                        onClick = {
                            if (checking) return@TextButton
                            checking = true
                            scope.launch {
                                val fresh = entries.mapNotNull { entry ->
                                    runCatching { CopySource.detail(entry.type, entry.pathWord).lastChapterName }
                                        .getOrNull()?.let { latest -> entry.key to latest }
                                }.toMap()
                                updated = fresh
                                checking = false
                            }
                        },
                    ) {
                        Text(if (checking) "检查中…" else "检查更新", fontSize = 13.sp)
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            if (visible.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().padding(top = 80.dp)) {
                        EmptyBox(if (query.isNotBlank()) "没有匹配的书" else "这个书架还是空的")
                    }
                }
            }
            items(visible, key = { it.key }) { entry ->
                val latest = updated[entry.key]
                ShelfRow(
                    entry = entry,
                    hasUpdate = latest != null && latest.isNotBlank() &&
                        entry.lastUnitName.isNotBlank() && latest != entry.lastUnitName,
                    sortLabel = when (prefs.shelfSort) {
                        ShelfSort.RECENT -> "最近打开 " + formatDay(entry.lastReadAt)
                        ShelfSort.ADDED -> "加入时间 " + formatDay(entry.addedAt)
                        ShelfSort.TITLE -> null
                    },
                    onClick = { onOpen(entry.type, entry.pathWord) },
                    onRemove = {
                        Library.remove(entry.type, entry.pathWord)
                        reload()
                    },
                    onContinue = { onOpenChapters(entry.type, entry.pathWord) },
                )
            }
        }
    }

    if (showFilter) {
        AlertDialog(
            onDismissRequest = { showFilter = false },
            title = { Text("筛选与排序", fontSize = 17.sp) },
            text = {
                Column {
                    SortOption("最近阅读", "按最近打开时间", prefs.shelfSort == ShelfSort.RECENT, prefs.shelfDesc) {
                        ReaderSettings.update {
                            if (it.shelfSort == ShelfSort.RECENT) it.copy(shelfDesc = !it.shelfDesc)
                            else it.copy(shelfSort = ShelfSort.RECENT, shelfDesc = true)
                        }
                        reload()
                        showFilter = false
                    }
                    SortOption("加入时间", "按收藏时间", prefs.shelfSort == ShelfSort.ADDED, prefs.shelfDesc) {
                        ReaderSettings.update {
                            if (it.shelfSort == ShelfSort.ADDED) it.copy(shelfDesc = !it.shelfDesc)
                            else it.copy(shelfSort = ShelfSort.ADDED, shelfDesc = true)
                        }
                        reload()
                        showFilter = false
                    }
                    SortOption("书名", "按书名排序", prefs.shelfSort == ShelfSort.TITLE, prefs.shelfDesc) {
                        ReaderSettings.update {
                            if (it.shelfSort == ShelfSort.TITLE) it.copy(shelfDesc = !it.shelfDesc)
                            else it.copy(shelfSort = ShelfSort.TITLE, shelfDesc = false)
                        }
                        reload()
                        showFilter = false
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showFilter = false }) { Text("关闭") } },
        )
    }

    if (showManage) {
        ManageShelvesDialog(
            shelves = shelves,
            onRename = { key ->
                renameKey = key
                renameText = Library.shelfName(key)
            },
            onCreate = {
                createText = ""
                createOpen = true
            },
            onDelete = { key -> removeKey = key },
            onDismiss = { showManage = false; reload() },
        )
    }

    if (renameKey != null) {
        AlertDialog(
            onDismissRequest = { renameKey = null },
            title = { Text("重命名书架", fontSize = 17.sp) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    label = { Text("名称", fontSize = 13.sp) },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val key = renameKey ?: return@TextButton
                    Library.renameShelf(key, renameText.trim())
                    renameKey = null
                    reload()
                }) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { renameKey = null }) { Text("取消") } },
        )
    }

    if (createOpen) {
        AlertDialog(
            onDismissRequest = { createOpen = false },
            title = { Text("新建书架", fontSize = 17.sp) },
            text = {
                OutlinedTextField(
                    value = createText,
                    onValueChange = { createText = it },
                    singleLine = true,
                    label = { Text("书架名称", fontSize = 13.sp) },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    Library.createShelf(createText.trim())
                    createOpen = false
                    reload()
                }) { Text("创建") }
            },
            dismissButton = { TextButton(onClick = { createOpen = false }) { Text("取消") } },
        )
    }

    val removing = removeKey
    if (removing != null) {
        AlertDialog(
            onDismissRequest = { removeKey = null },
            title = { Text("删除书架？", fontSize = 17.sp) },
            text = {
                Text(
                    "书架「" + Library.shelfName(removing) + "」里的书会移回默认书架，不会丢失。",
                    fontSize = 13.sp,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    Library.removeShelf(removing)
                    removeKey = null
                    reload()
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { removeKey = null }) { Text("取消") } },
        )
    }
}

@Composable
private fun SortOption(
    label: String,
    hint: String,
    active: Boolean,
    desc: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, fontSize = 14.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
            Text(hint, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (active) {
            Text(
                if (desc) "倒序 ↓" else "正序 ↑",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun ManageShelvesDialog(
    shelves: List<Pair<String, Int>>,
    onRename: (String) -> Unit,
    onCreate: () -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("管理书架", fontSize = 17.sp) },
        text = {
            Column {
                shelves.forEach { pair ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                Library.shelfName(pair.first),
                                fontSize = 14.sp,
                                fontWeight = if (pair.first == DEFAULT_SHELF) FontWeight.SemiBold
                                else FontWeight.Normal,
                            )
                            Text(
                                pair.second.toString() + " 本" +
                                    if (pair.first == DEFAULT_SHELF) " · 默认" else "",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = { onRename(pair.first) }) { Text("重命名", fontSize = 12.sp) }
                        if (pair.first != DEFAULT_SHELF) {
                            TextButton(onClick = { onDelete(pair.first) }) {
                                Text("删除", fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = onCreate) { Text("+ 新建书架", fontSize = 13.sp) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("完成") } },
    )
}

@Composable
private fun ShelfRow(
    entry: ShelfEntry,
    hasUpdate: Boolean,
    sortLabel: String?,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    onContinue: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onContinue)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = entry.cover,
            contentDescription = entry.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(56.dp, 76.dp).clip(RoundedCornerShape(6.dp)),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    ChineseConverter.uiText(entry.title),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (hasUpdate) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "有新章节",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.primary)
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                }
            }
            if (entry.author.isNotBlank()) {
                Text(
                    ChineseConverter.uiText(entry.author),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(3.dp))
            Text(
                if (entry.lastUnitName.isBlank()) "未开始阅读"
                else ChineseConverter.uiText(entry.lastUnitName) + " · " + entry.progress,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (entry.type == ContentType.MANGA) "漫画" else "小说",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.outline,
                )
                if (sortLabel != null) {
                    Spacer(Modifier.width(8.dp))
                    Text(sortLabel, fontSize = 11.sp, color = MaterialTheme.colorScheme.outline)
                }
            }
        }
        TextButton(onClick = onClick) { Text("详情", fontSize = 11.sp) }
        TextButton(onClick = onRemove) { Text("移除", fontSize = 11.sp) }
    }
}

private fun formatDay(epochMillis: Long): String {
    if (epochMillis <= 0L) return "—"
    val days = epochMillis / 86_400_000L
    val date = daysToDate(days)
    val month = if (date.second < 10) "0" + date.second else date.second.toString()
    val day = if (date.third < 10) "0" + date.third else date.third.toString()
    return date.first.toString() + "." + month + "." + day
}

/** 简单公历换算（1970 起的天数 → 年月日），避免依赖平台日期 API。 */
private fun daysToDate(days: Long): Triple<Int, Int, Int> {
    var remaining = days
    var year = 1970
    while (true) {
        val leap = (year % 4 == 0 && year % 100 != 0) || year % 400 == 0
        val yearDays = if (leap) 366 else 365
        if (remaining < yearDays) break
        remaining -= yearDays
        year++
    }
    val leap = (year % 4 == 0 && year % 100 != 0) || year % 400 == 0
    val months = intArrayOf(31, if (leap) 29 else 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
    var month = 1
    for (size in months) {
        if (remaining < size) break
        remaining -= size
        month++
    }
    return Triple(year, month, (remaining + 1).toInt())
}
