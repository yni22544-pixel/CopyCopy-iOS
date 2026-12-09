package com.purecopy.ios.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.purecopy.ios.data.Auth
import com.purecopy.ios.data.WebDav
import com.purecopy.ios.data.WebDavConfig
import com.purecopy.ios.data.Store
import kotlinx.coroutines.launch

/**
 * 备份与账号：WebDAV 云备份 + 拷贝账号 Token 引导。
 */
@Composable
fun BackupScreen(onBack: () -> Unit) {
    val saved = remember { WebDav.load() }
    var url by remember { mutableStateOf(saved.url) }
    var user by remember { mutableStateOf(saved.user) }
    var password by remember { mutableStateOf(saved.password) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var messageOk by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()

    fun persist() = WebDav.save(WebDavConfig(url = url, user = user, password = password))

    Column(Modifier.fillMaxSize()) {
        TopBar("备份与账号", onBack = onBack)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionCard("WebDAV 备份", "书架 · 历史 · 阅读偏好 · 节点") {
                Text(
                    "坚果云、Alist、Nextcloud、群晖都能用。地址填到具体文件，例如 " +
                        "https://dav.jianguoyun.com/dav/copycopy/backup.json（目录要先在网盘里建好）。",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 18.sp,
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it.trim() },
                    label = { Text("WebDAV 文件地址") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = user,
                    onValueChange = { user = it.trim() },
                    label = { Text("账号 / 邮箱") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("密码 / 应用密码") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            persist()
                            scope.launch {
                                busy = true
                                message = null
                                runCatching { WebDav.upload() }
                                    .onSuccess { message = it; messageOk = true }
                                    .onFailure { message = it.message ?: it.toString(); messageOk = false }
                                busy = false
                            }
                        },
                        enabled = !busy,
                        modifier = Modifier.weight(1f),
                    ) {
                        if (busy) {
                            CircularProgressIndicator(Modifier.height(16.dp).width(16.dp), strokeWidth = 2.dp)
                        } else {
                            Text("备份到云端")
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            persist()
                            scope.launch {
                                busy = true
                                message = null
                                runCatching { WebDav.restore() }
                                    .onSuccess { message = it; messageOk = true }
                                    .onFailure { message = it.message ?: it.toString(); messageOk = false }
                                busy = false
                            }
                        },
                        enabled = !busy,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("从云端恢复")
                    }
                }
                message?.let {
                    Text(
                        it,
                        fontSize = 12.sp,
                        color = if (messageOk) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.error,
                    )
                }
                Text(
                    "恢复会覆盖本机书架、历史和阅读设置。密码只存在本机，不会进备份文件。",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            SectionCard("导出到剪贴板", "JSON（方便自己存一份）") {
                var exportMessage by remember { mutableStateOf<String?>(null) }
                val clipboard = LocalClipboardManager.current
                Text(
                    "把书架和历史导出成 JSON 文本，可以自己粘贴备份。",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                    onClick = {
                        val payload = buildString {
                            append("{\"shelf\":")
                            append(Store.get("shelf_v1") ?: "[]")
                            append(",\"history\":")
                            append(Store.get("history_v1") ?: "[]")
                            append("}")
                        }
                        exportMessage = "已生成 ${payload.length} 字符，已复制到剪贴板"
                        clipboard.setText(AnnotatedString(payload))
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("生成并复制 JSON")
                }
                exportMessage?.let {
                    Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                "建议：换机或重装前先点「备份到云端」，新机登录同一个 WebDAV 再点「从云端恢复」。",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    subtitle: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        if (subtitle.isNotBlank()) {
            Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        content()
    }
}
