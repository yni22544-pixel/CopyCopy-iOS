package com.purecopy.ios.ui

import androidx.compose.foundation.background
import coil3.compose.AsyncImage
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.purecopy.ios.data.Auth
import com.purecopy.ios.data.BuildInfo
import com.purecopy.ios.data.ContentType
import com.purecopy.ios.data.CopySource
import com.purecopy.ios.data.HistoryEntry
import com.purecopy.ios.data.Library
import com.purecopy.ios.data.ReaderSettings
import com.purecopy.ios.data.Net
import com.purecopy.ios.data.ProxyConfig
import com.purecopy.ios.data.ThemeMode
import com.purecopy.ios.data.ChineseConverter
import com.purecopy.ios.data.Stats

@Composable
fun ProfileScreen(
    onOpenDownloads: () -> Unit,
    onOpenCache: () -> Unit,
    onOpenReaderSettings: () -> Unit,
    onOpenNetworkSettings: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenAccount: () -> Unit,
    onOpenDetail: (ContentType, String) -> Unit,
) {
    val signedIn = Auth.token.isNotBlank()
    var history by remember { mutableStateOf(Library.history()) }
    val proxy = remember { ProxyConfig.load() }

    Column(Modifier.fillMaxSize()) {
        TopBar("我的 · CopyCopy")
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (Auth.avatar.isNotBlank()) {
                    AsyncImage(
                        model = Auth.avatar,
                        contentDescription = null,
                        modifier = Modifier.size(46.dp).clip(CircleShape),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Box(
                        Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            (if (signedIn) Auth.displayName else "游").take(1),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (signedIn) Auth.displayName else "游客模式（本地书架）",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        if (signedIn) "收藏与目录已带账号身份，可同步云端收藏"
                        else "登录后可同步云端收藏、访问受限目录",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = onOpenAccount) { Text(if (signedIn) "管理" else "登录") }
            }

            val stats = remember { Stats.summary() }
            Text(
                text = stats?.let { "已阅读 $it" } ?: "还没有阅读记录",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 10.dp, start = 2.dp),
            )

            Spacer(Modifier.height(18.dp))
            EntryRow("阅读偏好", "翻页方式 · 字号行距 · 主题", onOpenReaderSettings)
            EntryRow(
                "网络工具箱",
                "${Net.currentHostLabel()} · ${if (proxy.usable) "${if (proxy.socks) "SOCKS" else "HTTP"} ${proxy.host}:${proxy.port}" else "直连 / 系统代理"}",
                onOpenNetworkSettings,
            )
            EntryRow("备份与账号", "WebDAV 云备份 · 导出 JSON", onOpenBackup)
            EntryRow("离线下载", "管理已下载的漫画章节与轻小说分卷", onOpenDownloads)
            EntryRow("存储管理", "下载内容 / 图片缓存，分开清理", onOpenCache)

            Text(
                "当前版本 ${BuildInfo.VERSION}",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 12.dp, start = 2.dp),
            )

            Spacer(Modifier.height(22.dp))
            Text("外观", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Row {
                listOf(
                    ThemeMode.SYSTEM to "跟随系统",
                    ThemeMode.LIGHT to "浅色",
                    ThemeMode.DARK to "深色",
                ).forEach { (key, label) ->
                    FilterChip(
                        selected = ThemeMode.current == key,
                        onClick = { ThemeMode.save(key) },
                        label = { Text(label, fontSize = 12.sp) },
                        modifier = Modifier.padding(end = 8.dp),
                    )
                }
            }
            Text(
                "切换后立即生效",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )

            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("繁体自动转简体", fontSize = 13.sp)
                    Text(
                        if (ReaderSettings.prefs.t2sGlobal) "开：书名、简介、目录显示简体" else "关：保留原字形（繁体）",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = ReaderSettings.prefs.t2sGlobal,
                    onCheckedChange = { v -> ReaderSettings.update { it.copy(t2sGlobal = v) } },
                )
            }

            Spacer(Modifier.height(22.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("最近浏览", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                if (history.isNotEmpty()) {
                    TextButton(onClick = {
                        Library.clearHistory()
                        history = emptyList()
                    }) { Text("清空", fontSize = 12.sp) }
                }
            }
            if (history.isEmpty()) {
                Text(
                    "还没有浏览记录",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 10.dp),
                )
            } else {
                history.forEach { h ->
                    HistoryRow(h) { onOpenDetail(h.type, h.pathWord) }
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                }
            }
            Spacer(Modifier.height(30.dp))
        }
    }
}

@Composable
private fun EntryRow(title: String, subtitle: String, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
    ) {
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        Text(
            subtitle,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun HistoryRow(h: HistoryEntry, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(34.dp).aspectRatio(0.72f)) {
            Cover(url = CopySource.coverUrl(h.cover), modifier = Modifier.fillMaxSize(), corner = 4)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(ChineseConverter.uiText(h.title), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                if (h.type == ContentType.MANGA) "漫画" else "小说",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
