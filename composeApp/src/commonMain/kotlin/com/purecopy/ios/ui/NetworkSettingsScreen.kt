package com.purecopy.ios.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.time.TimeSource
import com.purecopy.ios.data.Auth
import com.purecopy.ios.data.HostsConfig
import com.purecopy.ios.data.Net
import com.purecopy.ios.data.NodeSwitcher
import com.purecopy.ios.data.ProxyConfig
import com.purecopy.ios.data.UaPresets

@Composable
fun NetworkSettingsScreen(onBack: () -> Unit) {
    val initial = remember { ProxyConfig.load() }
    var enabled by remember { mutableStateOf(initial.enabled) }
    var host by remember { mutableStateOf(initial.host) }
    var port by remember { mutableStateOf(if (initial.port > 0) initial.port.toString() else "") }
    var socks by remember { mutableStateOf(initial.socks) }
    var message by remember { mutableStateOf<String?>(null) }

    var proxyExpanded by remember { mutableStateOf(false) }
    var nodeExpanded by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    var currentNode by remember { mutableStateOf(NodeSwitcher.currentLabel()) }
    var nodeInput by remember { mutableStateOf(NodeSwitcher.preferred()) }
    var nodeMessage by remember { mutableStateOf<String?>(null) }
    var testingNode by remember { mutableStateOf(false) }

    var sourceExpanded by remember { mutableStateOf(false) }
    var cdnInput by remember { mutableStateOf(NodeSwitcher.cdnPreferred()) }
    var region by remember { mutableStateOf(NodeSwitcher.regionCode()) }
    var uaKey by remember { mutableStateOf(HostsConfig.load().ua) }
    var uaCustom by remember { mutableStateOf(HostsConfig.load().uaCustom) }
    var timeoutSec by remember { mutableStateOf(HostsConfig.load().timeoutSec) }
    var preferHot by remember { mutableStateOf(NodeSwitcher.preferHot()) }
    var sourceMessage by remember { mutableStateOf<String?>(null) }

    val proxySummary = if (initial.enabled && initial.port > 0) {
        "${if (initial.socks) "SOCKS5" else "HTTP"} ${initial.host}:${initial.port}"
    } else {
        "未启用 · 直连 / 系统代理"
    }

    Column(Modifier.fillMaxSize()) {
        TopBar("网络工具箱", onBack = onBack)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FormCard("网络代理", proxySummary, proxyExpanded, { proxyExpanded = !proxyExpanded }) {
                Text(
                    "手机连不上接口时，可以让请求走电脑上的 Clash。填电脑的局域网 IP（不是 127.0.0.1），" +
                        "并在 Clash Verge 里打开「允许局域网连接」。",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 18.sp,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("启用代理", modifier = Modifier.weight(1f), fontSize = 14.sp)
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
                OutlinedTextField(
                    value = host,
                    onValueChange = { host = it },
                    label = { Text("地址，例如 192.168.1.5") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = port,
                    onValueChange = { input -> port = input.filter { it.isDigit() }.take(5) },
                    label = { Text("端口，例如 7897") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("SOCKS5 代理", modifier = Modifier.weight(1f), fontSize = 14.sp)
                    Switch(checked = socks, onCheckedChange = { socks = it })
                }
                Button(
                    onClick = {
                        val config = ProxyConfig(
                            enabled = enabled,
                            host = host.trim(),
                            port = port.toIntOrNull() ?: 0,
                            socks = socks,
                        )
                        ProxyConfig.save(config)
                        Net.applyProxy()
                        message = if (config.usable) {
                            "已保存，之后的请求走 ${config.host}:${config.port}"
                        } else {
                            "已保存（代理未启用或参数不完整）"
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("保存代理") }
                message?.let { Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary) }
            }

            FormCard(
                title = "接口节点",
                summary = "当前：$currentNode",
                expanded = nodeExpanded,
                onToggle = { nodeExpanded = !nodeExpanded },
            ) {
                Text(
                    "接口被限制时换一个节点试试。「自动」会按内置顺序轮询。",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 18.sp,
                )
                OutlinedTextField(
                    value = nodeInput,
                    onValueChange = { nodeInput = it.trim() },
                    label = { Text("节点域名，留空=自动") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                NodeRow("自动（按顺序轮询）", selected = nodeInput.isBlank()) { nodeInput = "" }
                NodeSwitcher.apiPresets.forEach { preset ->
                    NodeRow(preset, selected = nodeInput == preset) { nodeInput = preset }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = {
                            HostsConfig.save(HostsConfig.load().copy(apiHost = nodeInput))
                            currentNode = NodeSwitcher.currentLabel()
                            nodeMessage = if (nodeInput.isBlank()) "已切换为自动轮询" else "已指定节点 $nodeInput"
                        },
                        modifier = Modifier.weight(1f),
                    ) { Text("应用节点") }
                    Button(
                        onClick = {
                            if (testingNode) return@Button
                            testingNode = true
                            nodeMessage = "测试中…"
                            scope.launch {
                                val target = nodeInput.ifBlank { NodeSwitcher.apiPresets.first() }
                                val started = TimeSource.Monotonic.markNow()
                                val result = runCatching {
                                    Net.request(
                                        "https://$target/api/v3/books",
                                        mapOf("limit" to "1", "platform" to "3"),
                                    )
                                }
                                val elapsed = started.elapsedNow().inWholeMilliseconds
                                nodeMessage = result.fold(
                                    onSuccess = { "节点可用 · $elapsed ms" },
                                    onFailure = { "不可用：${it.message ?: "未知错误"}" },
                                )
                                testingNode = false
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) { Text(if (testingNode) "测试中" else "测试节点") }
                }
                nodeMessage?.let { Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary) }
            }

            FormCard(
                title = "图源与伪装",
                summary = "数据源：${if (preferHot) "拷贝镜像" else "拷贝官方"} · CDN：${NodeSwitcher.cdnLabel()} · 地区：${NodeSwitcher.regionLabel()} · UA：${UaPresets.label(uaKey)}",
                expanded = sourceExpanded,
                onToggle = { sourceExpanded = !sourceExpanded },
            ) {
                Text("数据源", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SelectChip("拷贝官方", !preferHot) { preferHot = false }
                    SelectChip("拷贝镜像（hotmangas）", preferHot) { preferHot = true }
                }
                Text(
                    "官方接口章节受限（210/目录空）时切镜像；镜像接口更全但速度看线路。切换后重新进详情页生效。",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "接口通但图片裂/加载慢时换一个图床 CDN；地区参数只作用在接口请求上；UA 一般保持自动（拷贝 App）。",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 18.sp,
                )
                OutlinedTextField(
                    value = cdnInput,
                    onValueChange = { cdnInput = it.trim() },
                    label = { Text("图床 CDN 域名，留空=自动") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = cdnInput.isBlank(),
                        onClick = { cdnInput = "" },
                        label = { Text("自动", fontSize = 12.sp) },
                    )
                    NodeSwitcher.cdnPresets.forEach { preset ->
                        FilterChip(
                            selected = cdnInput == preset,
                            onClick = { cdnInput = preset },
                            label = { Text(preset, fontSize = 12.sp) },
                        )
                    }
                }
                Text("地区参数", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("" to "自动", "CN" to "中国大陆", "HK" to "香港", "TW" to "台湾").forEach { (key, label) ->
                        FilterChip(
                            selected = region == key,
                            onClick = { region = key },
                            label = { Text(label, fontSize = 12.sp) },
                        )
                    }
                }
                Text("UA 伪装", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    UaPresets.keys.forEach { key ->
                        FilterChip(
                            selected = uaKey == key,
                            onClick = { uaKey = key },
                            label = { Text(UaPresets.label(key), fontSize = 12.sp) },
                        )
                    }
                }
                OutlinedTextField(
                    value = uaCustom,
                    onValueChange = { uaCustom = it },
                    label = { Text("自定义 UA（留空用上面的预设）", fontSize = 12.sp) },
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("请求超时", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(10, 15, 25, 40, 60).forEach { sec ->
                        FilterChip(
                            selected = timeoutSec == sec,
                            onClick = { timeoutSec = sec },
                            label = { Text("${sec}s", fontSize = 12.sp) },
                        )
                    }
                }
                Button(
                    onClick = {
                        HostsConfig.save(
                            HostsConfig(
                                apiHost = HostsConfig.load().apiHost,
                                cdnHost = cdnInput,
                                region = region,
                                ua = uaKey,
                                uaCustom = uaCustom.trim(),
                                timeoutSec = timeoutSec,
                                preferHot = preferHot,
                            ),
                        )
                        NodeSwitcher.setPreferHot(preferHot)
                        Net.applySourceSettings()
                        sourceMessage = "已保存图源设置"
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("保存图源设置") }
                sourceMessage?.let {
                    Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                }
            }

        }
    }
}

@Composable
private fun NodeRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(
                    if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                ),
        )
        Text(
            text = label,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f).padding(start = 8.dp),
        )
        if (selected) {
            Text("已选", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
        }
    }
}
