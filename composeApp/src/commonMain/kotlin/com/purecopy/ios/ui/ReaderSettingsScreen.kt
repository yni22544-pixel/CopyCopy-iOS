package com.purecopy.ios.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.purecopy.ios.data.MangaReadMode
import com.purecopy.ios.data.NovelPageMode
import com.purecopy.ios.data.NovelTheme
import com.purecopy.ios.data.ReaderPrefs
import com.purecopy.ios.data.ReaderSettings

@Composable
fun ReaderSettingsScreen(onBack: () -> Unit) {
    var mangaExpanded by remember { mutableStateOf(false) }
    var layoutExpanded by remember { mutableStateOf(false) }

    var fontSizeText by remember { mutableStateOf(ReaderSettings.prefs.fontSizeSp.toInt().toString()) }
    var lineHeightText by remember { mutableStateOf(trimNumber(ReaderSettings.prefs.lineHeightMultiplier)) }
    var paragraphText by remember { mutableStateOf(ReaderSettings.prefs.paragraphSpacingDp.toInt().toString()) }
    var paddingText by remember { mutableStateOf(ReaderSettings.prefs.horizontalPaddingDp.toInt().toString()) }
    var savedHint by remember { mutableStateOf<String?>(null) }

    val prefs = ReaderSettings.prefs

    Column(Modifier.fillMaxSize()) {
        TopBar("阅读偏好", onBack = onBack)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FormCard(
                title = "漫画阅读",
                summary = "${prefs.mangaMode.label} · 常亮${if (prefs.mangaKeepScreenOn) "开" else "关"}" +
                    " · 自动接话${if (prefs.autoNextChapter) "开" else "关"}",
                expanded = mangaExpanded,
                onToggle = { mangaExpanded = !mangaExpanded },
            ) {
                Text("翻页方式", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MangaReadMode.entries.forEach { mode ->
                        SelectChip(
                            label = mode.label,
                            selected = prefs.mangaMode == mode,
                            onClick = { ReaderSettings.update { it.copy(mangaMode = mode) } },
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("阅读时保持屏幕常亮", fontSize = 13.sp, modifier = Modifier.weight(1f))
                    SimpleSwitch(prefs.mangaKeepScreenOn) { v ->
                        ReaderSettings.update { it.copy(mangaKeepScreenOn = v) }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("读到末尾自动接下一话", fontSize = 13.sp, modifier = Modifier.weight(1f))
                    SimpleSwitch(prefs.autoNextChapter) { v ->
                        ReaderSettings.update { it.copy(autoNextChapter = v) }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("点击左右区域翻页", fontSize = 13.sp, modifier = Modifier.weight(1f))
                    SimpleSwitch(prefs.tapToTurnPage) { v ->
                        ReaderSettings.update { it.copy(tapToTurnPage = v) }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("读到卷末自动接下一卷", fontSize = 13.sp, modifier = Modifier.weight(1f))
                    SimpleSwitch(prefs.novelAutoNextVolume) { v ->
                        ReaderSettings.update { it.copy(novelAutoNextVolume = v) }
                    }
                }
            }

            FormCard(
                title = "小说排版",
                summary = "${prefs.fontSizeSp.toInt()} 号字 · 行距 ${trimNumber(prefs.lineHeightMultiplier)} · " +
                    "段距 ${prefs.paragraphSpacingDp.toInt()} · 边距 ${prefs.horizontalPaddingDp.toInt()}",
                expanded = layoutExpanded,
                onToggle = { layoutExpanded = !layoutExpanded },
            ) {
                NumberField("文字大小（12–30）", fontSizeText) { fontSizeText = it }
                NumberField("行间距（1.2–2.5）", lineHeightText) { lineHeightText = it }
                NumberField("段间距（0–40）", paragraphText) { paragraphText = it }
                NumberField("页边距（8–40）", paddingText) { paddingText = it }
                Button(
                    onClick = {
                        val size = fontSizeText.toIntOrNull()?.coerceIn(12, 30)
                        val line = lineHeightText.toFloatOrNull()?.coerceIn(1.2f, 2.5f)
                        val para = paragraphText.toIntOrNull()?.coerceIn(0, 40)
                        val pad = paddingText.toIntOrNull()?.coerceIn(8, 40)
                        if (size == null || line == null || para == null || pad == null) {
                            savedHint = "请按范围填写数字"
                            return@Button
                        }
                        ReaderSettings.update {
                            it.copy(
                                fontSizeSp = size.toFloat(),
                                lineHeightMultiplier = line,
                                paragraphSpacingDp = para.toFloat(),
                                horizontalPaddingDp = pad.toFloat(),
                            )
                        }
                        savedHint = "已应用"
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("应用排版") }
                savedHint?.let { Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary) }
            }

            Text("小说主题", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NovelTheme.entries.forEach { theme ->
                    val selected = prefs.novelTheme == theme
                    Box(
                        Modifier
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                                shape = RoundedCornerShape(8.dp),
                            )
                            .background(Color(theme.background), RoundedCornerShape(8.dp))
                            .clickable { ReaderSettings.update { it.copy(novelTheme = theme) } }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (selected) {
                                Text(
                                    "✓ ",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Text(
                                theme.label,
                                fontSize = 12.sp,
                                color = Color(theme.text),
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            )
                        }
                    }
                }
            }

            Text("小说字体", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("sans" to "默认", "serif" to "宋体", "mono" to "等宽").forEach { (key, label) ->
                    SelectChip(
                        label = label,
                        selected = prefs.novelFont == key,
                        onClick = { ReaderSettings.update { it.copy(novelFont = key) } },
                    )
                }
            }

            Text("小说翻页方式", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NovelPageMode.entries.forEach { mode ->
                    SelectChip(
                        label = mode.label,
                        selected = prefs.novelPageMode == mode,
                        onClick = { ReaderSettings.update { it.copy(novelPageMode = mode) } },
                    )
                }
            }

            SwitchRow("书名与简介自动繁简转换", prefs.t2sGlobal) { v ->
                ReaderSettings.update { it.copy(t2sGlobal = v) }
            }
            SwitchRow("小说正文自动繁转简", prefs.t2sNovel) { v ->
                ReaderSettings.update { it.copy(t2sNovel = v) }
            }
            SwitchRow("首页显示「继续阅读」卡片", prefs.showContinueCard) { v ->
                ReaderSettings.update { it.copy(showContinueCard = v) }
            }
            SwitchRow("读过的书自动加入默认书架", prefs.autoAddShelf) { v ->
                ReaderSettings.update { it.copy(autoAddShelf = v) }
            }
            val defaults = remember { ReaderPrefs() }
            OutlinedButton(
                onClick = {
                    ReaderSettings.update { ReaderPrefs() }
                    fontSizeText = defaults.fontSizeSp.toInt().toString()
                    lineHeightText = trimNumber(defaults.lineHeightMultiplier)
                    paragraphText = defaults.paragraphSpacingDp.toInt().toString()
                    paddingText = defaults.horizontalPaddingDp.toInt().toString()
                    savedHint = "已恢复默认设置"
                },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            ) { Text("恢复默认设置") }
        }
    }
}

@Composable
private fun NumberField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { input -> onChange(input.filter { it.isDigit() || it == '.' }.take(6)) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

private fun trimNumber(value: Float): String {
    val scaled = (value * 10f).toInt()
    return "${scaled / 10}.${scaled % 10}"
}
