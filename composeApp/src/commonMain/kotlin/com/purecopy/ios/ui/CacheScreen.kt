package com.purecopy.ios.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.purecopy.ios.data.Downloads
import com.purecopy.ios.data.Library

/** 缓存管理：只清应用自己的图片/接口缓存，下载内容在「离线下载」里管理。 */
@Composable
fun CacheScreen(onBack: () -> Unit, onChanged: () -> Unit = {}) {
    DisposableEffect(Unit) { Downloads.loadIfNeeded(); onDispose { } }
    val entries by Downloads.entries.collectAsState()
    var shelfCount by remember { mutableStateOf(Library.all().size) }
    var historyCount by remember { mutableStateOf(Library.history().size) }
    var hint by remember { mutableStateOf<String?>(null) }
    val ctx = coil3.compose.LocalPlatformContext.current

    val cachedCount = entries.count { it.state == "done" }
    val failedCount = entries.count { it.state == "failed" }
    val totalBytes = Downloads.totalBytes()

    fun refresh() {
        shelfCount = Library.all().size
        historyCount = Library.history().size
    }

    Column(Modifier.fillMaxSize()) {
        TopBar("缓存管理", onBack = onBack)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            StatCard(
                title = "应用缓存",
                lines = listOf(
                    "图片缓存：Coil 内存 + 磁盘",
                    "清空后图片会重新下载，不影响书架与下载内容",
                ),
                primary = "清空图片缓存",
                onPrimary = {
                    runCatching {
                        val loader = coil3.SingletonImageLoader.get(ctx)
                        loader.memoryCache?.clear()
                        loader.diskCache?.clear()
                    }
                    hint = "已清空图片缓存"
                },
                secondary = null,
                onSecondary = {},
            )

            StatCard(
                title = "设置与偏好",
                lines = listOf(
                    "账号：${if (com.purecopy.ios.data.Auth.signedIn) "已登录" else "游客"}",
                    "存储：本地 KV（NSUserDefaults / SharedPreferences）",
                ),
                primary = "重置阅读偏好",
                onPrimary = {
                    com.purecopy.ios.data.ReaderSettings.reset()
                    hint = "阅读偏好已重置"
                },
                secondary = null,
                onSecondary = {},
            )

            hint?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(30.dp))
        }
    }
}

@Composable
private fun StatCard(
    title: String,
    lines: List<String>,
    primary: String,
    onPrimary: () -> Unit,
    secondary: String?,
    onSecondary: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .padding(14.dp),
    ) {
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        lines.forEach {
            Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = onPrimary) { Text(primary) }
            if (secondary != null) {
                OutlinedButton(onClick = onSecondary) { Text(secondary) }
            }
        }
    }
}
