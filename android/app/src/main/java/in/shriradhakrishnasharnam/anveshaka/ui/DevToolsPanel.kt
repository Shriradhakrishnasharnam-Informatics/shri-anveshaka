/*
 * Shriradhakrishnasharnam Informatics — Shri Software Ecosystem
 * Copyright (C) 2026 B. R. Shriradhakrishnasharnam / Shriradhakrishnasharnam Informatics
 *
 * SPDX-License-Identifier: AGPL-3.0-or-later
 * See LICENSE for full AGPLv3 terms and NOTICE for trademark & commercial licensing.
 */

package `in`.shriradhakrishnasharnam.anveshaka.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.shriradhakrishnasharnam.anveshaka.R
import `in`.shriradhakrishnasharnam.anveshaka.engine.BrowserUiState
import `in`.shriradhakrishnasharnam.anveshaka.model.DevToolsTab
import `in`.shriradhakrishnasharnam.anveshaka.model.ViewportPreset

@Composable
fun DevToolsPanel(
    state: BrowserUiState,
    modifier: Modifier = Modifier,
    onSelectTab: (DevToolsTab) -> Unit,
    onStartPicker: () -> Unit,
    onRefresh: () -> Unit,
    onApplyCss: (String) -> Unit,
    onEvalJs: (String) -> Unit,
    onClearConsole: () -> Unit,
    onClearNetwork: () -> Unit,
    onUpdateStorage: (store: String, key: String, value: String) -> Unit,
    onApplyViewport: (ViewportPreset, String?) -> Unit,
    onClose: () -> Unit
) {
    Surface(
        modifier = modifier,
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.DeveloperMode, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.devtools_title),
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onRefresh, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.dt_refresh), modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onClose, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_close), modifier = Modifier.size(18.dp))
                }
            }

            // Tab selector
            ScrollableTabRow(
                selectedTabIndex = state.activeDevToolsTab.ordinal,
                edgePadding = 4.dp
            ) {
                val tabs = listOf(
                    DevToolsTab.ELEMENTS to R.string.dt_elements,
                    DevToolsTab.CONSOLE to R.string.dt_console,
                    DevToolsTab.NETWORK to R.string.dt_network,
                    DevToolsTab.STORAGE to R.string.dt_storage,
                    DevToolsTab.SOURCE to R.string.dt_source
                )
                tabs.forEach { (tab, labelRes) ->
                    Tab(
                        selected = state.activeDevToolsTab == tab,
                        onClick = { onSelectTab(tab) },
                        text = { Text(stringResource(labelRes), fontSize = 12.sp) }
                    )
                }
            }

            // Active panel content
            Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(8.dp)) {
                when (state.activeDevToolsTab) {
                    DevToolsTab.ELEMENTS -> ElementsTab(state, onStartPicker, onApplyCss, onRefresh)
                    DevToolsTab.CONSOLE -> ConsoleTab(state, onEvalJs, onClearConsole)
                    DevToolsTab.NETWORK -> NetworkTab(state, onClearNetwork)
                    DevToolsTab.STORAGE -> StorageTab(state, onUpdateStorage, onRefresh)
                    DevToolsTab.SOURCE -> SourceAndUaTab(state, onApplyViewport, onRefresh)
                }
            }
        }
    }
}

@Composable
private fun ElementsTab(
    state: BrowserUiState,
    onStartPicker: () -> Unit,
    onApplyCss: (String) -> Unit,
    onRefresh: () -> Unit
) {
    var cssInput by remember { mutableStateOf("outline: 2px solid #D84315;") }
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onStartPicker, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                Icon(Icons.Rounded.AdsClick, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.dt_inspect_picker), fontSize = 12.sp)
            }
            OutlinedButton(onClick = onRefresh, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                Text(stringResource(R.string.dt_refresh), fontSize = 12.sp)
            }
        }

        Spacer(Modifier.height(8.dp))
        state.selectedElement?.let { el ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(8.dp)) {
                    Text(
                        text = "<${el.tag}${if (el.id.isNotBlank()) " #${el.id}" else ""}${if (el.classes.isNotBlank()) " .${el.classes.take(30)}" else ""}>",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(4.dp))
                    el.computedCss.entries.take(8).forEach { (k, v) ->
                        Text("$k: $v", fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = cssInput,
                            onValueChange = { cssInput = it },
                            label = { Text(stringResource(R.string.dt_css_editor), fontSize = 11.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                        )
                        Button(onClick = { onApplyCss(cssInput) }) {
                            Text(stringResource(R.string.dt_apply_css), fontSize = 11.sp)
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        Text(
            text = state.domTree.ifBlank { "DOM snapshot empty — tap Refresh." },
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            lineHeight = 15.sp,
            modifier = Modifier.horizontalScroll(rememberScrollState())
        )
    }
}

@Composable
private fun ConsoleTab(
    state: BrowserUiState,
    onEvalJs: (String) -> Unit,
    onClear: () -> Unit
) {
    var jsCode by remember { mutableStateOf("") }
    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(modifier = Modifier.weight(1f)) {
            if (state.consoleLogs.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.dt_no_logs),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(state.consoleLogs, key = { it.id }) { log ->
                    val color = when (log.level) {
                        "error" -> MaterialTheme.colorScheme.error
                        "warn" -> Color(0xFFB45309)
                        "cmd" -> MaterialTheme.colorScheme.primary
                        "result" -> Color(0xFF1B5E20)
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                    Text(
                        text = "[${log.level.uppercase()}] ${log.text}",
                        color = color,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(
                value = jsCode,
                onValueChange = { jsCode = it },
                placeholder = { Text(stringResource(R.string.dt_eval_hint), fontSize = 12.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f),
                textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = 12.sp)
            )
            Button(onClick = { onEvalJs(jsCode); jsCode = "" }) {
                Text(stringResource(R.string.dt_run), fontSize = 12.sp)
            }
            IconButton(onClick = onClear) {
                Icon(Icons.Rounded.DeleteSweep, contentDescription = stringResource(R.string.dt_clear))
            }
        }
    }
}

@Composable
private fun NetworkTab(
    state: BrowserUiState,
    onClear: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Fetch / XHR (${state.networkRequests.size})", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            TextButton(onClick = onClear) { Text(stringResource(R.string.dt_clear), fontSize = 12.sp) }
        }
        if (state.networkRequests.isEmpty()) {
            Text(stringResource(R.string.dt_no_requests), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(state.networkRequests, key = { it.id }) { req ->
                    var expanded by remember { mutableStateOf(false) }
                    Card(
                        onClick = { expanded = !expanded },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Text(
                                text = "${req.method}  ${req.status}  (${req.durationMs} ms)  [${req.kind.uppercase()}]",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = if (req.status in 200..299) Color(0xFF2E7D32) else MaterialTheme.colorScheme.error
                            )
                            Text(req.url, fontSize = 11.sp, fontFamily = FontFamily.Monospace, maxLines = if (expanded) 4 else 1)
                            if (expanded && req.bodyPreview.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(req.bodyPreview, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StorageTab(
    state: BrowserUiState,
    onUpdateStorage: (String, String, String) -> Unit,
    onRefresh: () -> Unit
) {
    var storeType by remember { mutableStateOf("local") }
    var key by remember { mutableStateOf("") }
    var value by remember { mutableStateOf("") }
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf("local", "session", "cookie").forEach { t ->
                FilterChip(selected = storeType == t, onClick = { storeType = t }, label = { Text(t, fontSize = 11.sp) })
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onRefresh) { Icon(Icons.Rounded.Refresh, contentDescription = null) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(value = key, onValueChange = { key = it }, label = { Text("Key", fontSize = 11.sp) }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = value, onValueChange = { value = it }, label = { Text("Value", fontSize = 11.sp) }, singleLine = true, modifier = Modifier.weight(1f))
            Button(onClick = { if (key.isNotBlank()) onUpdateStorage(storeType, key, value) }, modifier = Modifier.align(Alignment.CenterVertically)) {
                Text("Set", fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("Cookies", fontWeight = FontWeight.Bold, fontSize = 12.sp)
        Text(state.storageSnapshot.cookies.ifBlank { "(none)" }, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
        Spacer(Modifier.height(8.dp))
        Text("localStorage (${state.storageSnapshot.localStorage.size})", fontWeight = FontWeight.Bold, fontSize = 12.sp)
        state.storageSnapshot.localStorage.forEach { (k, v) ->
            Text("$k = $v", fontFamily = FontFamily.Monospace, fontSize = 11.sp)
        }
        Spacer(Modifier.height(8.dp))
        Text("sessionStorage (${state.storageSnapshot.sessionStorage.size})", fontWeight = FontWeight.Bold, fontSize = 12.sp)
        state.storageSnapshot.sessionStorage.forEach { (k, v) ->
            Text("$k = $v", fontFamily = FontFamily.Monospace, fontSize = 11.sp)
        }
        Spacer(Modifier.height(8.dp))
        Text("IndexedDB (${state.storageSnapshot.indexedDB.size})", fontWeight = FontWeight.Bold, fontSize = 12.sp)
        state.storageSnapshot.indexedDB.forEach { db ->
            Text("• $db", fontFamily = FontFamily.Monospace, fontSize = 11.sp)
        }
    }
}

@Composable
private fun SourceAndUaTab(
    state: BrowserUiState,
    onApplyViewport: (ViewportPreset, String?) -> Unit,
    onRefresh: () -> Unit
) {
    var customUa by remember { mutableStateOf(state.activeTab?.customUserAgent ?: "") }
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text(stringResource(R.string.dt_viewport_presets), fontWeight = FontWeight.Bold, fontSize = 12.sp)
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ViewportPreset.entries.forEach { preset ->
                FilterChip(
                    selected = state.viewportPreset == preset,
                    onClick = { onApplyViewport(preset, if (preset == ViewportPreset.CUSTOM) customUa else null) },
                    label = { Text(preset.label, fontSize = 11.sp) }
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = customUa,
                onValueChange = { customUa = it },
                label = { Text("Custom User-Agent", fontSize = 11.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(onClick = { onApplyViewport(ViewportPreset.CUSTOM, customUa) }) {
                Text("Apply", fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text("HTML Source Preview", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            TextButton(onClick = onRefresh) { Text(stringResource(R.string.dt_refresh), fontSize = 11.sp) }
        }
        Text(
            text = state.pageSource.ifBlank { "Source empty — tap Refresh." },
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            lineHeight = 14.sp,
            modifier = Modifier.horizontalScroll(rememberScrollState())
        )
    }
}
