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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.purecopy.ios.data.Auth
import com.purecopy.ios.data.ContentType
import com.purecopy.ios.data.CopyAuthApi
import com.purecopy.ios.data.Library
import kotlinx.coroutines.launch

/** 全 App 唯一的登录入口：账号密码或 Token，登录后可一键同步云端收藏。 */
@Composable
fun AccountScreen(onBack: () -> Unit, onSynced: () -> Unit = {}) {
    val scope = rememberCoroutineScope()
    var byPassword by remember { mutableStateOf(true) }
    var username by remember { mutableStateOf(Auth.username) }
    var password by remember { mutableStateOf("") }
    var token by remember { mutableStateOf(Auth.token) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var ok by remember { mutableStateOf(true) }
    var signedIn by remember { mutableStateOf(Auth.signedIn) }

    fun done(msg: String, success: Boolean) {
        message = msg
        ok = success
        busy = false
        signedIn = Auth.signedIn
    }

    Column(Modifier.fillMaxSize()) {
        TopBar("登录 · 拷贝账号", onBack = onBack)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (signedIn) "已登录：${Auth.displayName}" else "游客模式（未登录）",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        if (signedIn) "收藏同步、章节目录都会带账号身份" else "登录后漫画目录、收藏同步才完整",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(
                    Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(
                            if (signedIn) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                        ),
                )
            }

            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SelectChip("账号密码", byPassword) { byPassword = true }
                SelectChip("Token", !byPassword) { byPassword = false }
            }
            Spacer(Modifier.height(14.dp))

            if (byPassword) {
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it.trim() },
                    label = { Text("拷贝账号（用户名 / 手机号）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("密码") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        if (username.isBlank() || password.isBlank()) {
                            done("账号和密码都要填", false)
                            return@Button
                        }
                        busy = true
                        scope.launch {
                            runCatching { CopyAuthApi.login(username, password) }
                                .onSuccess {
                                    Auth.saveProfile(it)
                                    done("登录成功，欢迎 ${Auth.displayName}", true)
                                }
                                .onFailure { done("登录失败：${it.message}", false) }
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (busy) "登录中…" else "登录") }
                Spacer(Modifier.height(8.dp))
                Text(
                    "验证码登录暂未开放（拷贝接口需要短信 SDK 签名）。密码登录走 App 接口，失败会自动换网页通道。",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it.trim() },
                    label = { Text("粘贴 Token") },
                    singleLine = false,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Token 获取：网页版登录后，开发者工具 Network 里任一请求的 Authorization 头，Token 后面那串。",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        if (token.isBlank()) {
                            done("Token 不能为空", false)
                            return@Button
                        }
                        busy = true
                        scope.launch {
                            runCatching { CopyAuthApi.verify(token) }
                                .onSuccess {
                                    Auth.saveProfile(it.copy(token = token.trim()))
                                    done("Token 校验通过", true)
                                }
                                .onFailure { done("Token 无效：${it.message}", false) }
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (busy) "校验中…" else "校验并登录") }
            }

            message?.let {
                Spacer(Modifier.height(8.dp))
                Text(
                    it,
                    fontSize = 12.sp,
                    color = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                )
            }

            if (signedIn) {
                Spacer(Modifier.height(20.dp))
                Text("云端收藏", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "把拷贝账号里的收藏（漫画 + 小说）并到本地书架，已存在的保留本地进度。",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        busy = true
                        scope.launch {
                            runCatching {
                                var added = 0
                                ContentType.entries.forEach { type ->
                                    val list = CopyAuthApi.remoteCollections(type, Auth.token)
                                    added += Library.mergeRemote(type, list)
                                }
                                added
                            }.onSuccess {
                                onSynced()
                                done("同步完成，新增 $it 本", true)
                            }.onFailure { done("同步失败：${it.message}", false) }
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (busy) "同步中…" else "同步云端收藏到书架") }
            }

            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (signedIn) {
                    TextButton(onClick = {
                        Auth.clear()
                        token = ""
                        password = ""
                        done("已退出登录（游客模式）", true)
                    }) { Text("退出登录") }
                }
            }
            Spacer(Modifier.height(30.dp))
        }
    }
}
