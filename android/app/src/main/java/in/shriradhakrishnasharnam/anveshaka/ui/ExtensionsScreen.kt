/*
 * Shriradhakrishnasharnam Informatics — Shri Software Ecosystem
 * Copyright (C) 2026 B. R. Shriradhakrishnasharnam / Shriradhakrishnasharnam Informatics
 *
 * SPDX-License-Identifier: AGPL-3.0-or-later
 * See LICENSE for full AGPLv3 terms and NOTICE for trademark & commercial licensing.
 */

package `in`.shriradhakrishnasharnam.anveshaka.ui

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
import `in`.shriradhakrishnasharnam.anveshaka.data.ExtensionAuditor
import `in`.shriradhakrishnasharnam.anveshaka.engine.BrowserUiState
import `in`.shriradhakrishnasharnam.anveshaka.model.PermissionRisk

@Composable
fun ExtensionsScreen(
    state: BrowserUiState,
    onInstallUrl: (String) -> Unit,
    onPickLocalPackage: () -> Unit,
    onToggleEnabled: (String, Boolean) -> Unit,
    onUninstall: (String) -> Unit,
    onDismissAudit: () -> Unit,
    onOpenInBrowser: (String) -> Unit,
    onClose: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var xpiUrl by remember { mutableStateOf("") }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Extension, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.ext_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_close)) }
            }

            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text(stringResource(R.string.ext_installed)) })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text(stringResource(R.string.ext_guide_tab)) })
            }

            if (selectedTab == 0) {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        OutlinedTextField(
                            value = xpiUrl,
                            onValueChange = { xpiUrl = it },
                            label = { Text(stringResource(R.string.ext_install_url)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { onInstallUrl(xpiUrl); xpiUrl = "" }, enabled = xpiUrl.isNotBlank()) {
                                Text(stringResource(R.string.action_install))
                            }
                            OutlinedButton(onClick = onPickLocalPackage) {
                                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.ext_pick_local), fontSize = 12.sp)
                            }
                        }
                    }

                    state.auditReport?.let { report ->
                        item {
                            val badgeColor = when (report.risk) {
                                PermissionRisk.HIGH -> MaterialTheme.colorScheme.error
                                PermissionRisk.MEDIUM -> Color(0xFFB45309)
                                PermissionRisk.LOW -> Color(0xFF2E7D32)
                            }
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(stringResource(R.string.ext_audit_title), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Text("${report.name} v${report.version} (MV${report.manifestVersion})", fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = when (report.risk) {
                                            PermissionRisk.HIGH -> stringResource(R.string.ext_risk_high)
                                            PermissionRisk.MEDIUM -> stringResource(R.string.ext_risk_medium)
                                            PermissionRisk.LOW -> stringResource(R.string.ext_risk_low)
                                        },
                                        color = badgeColor,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                    Text(
                                        text = "${stringResource(R.string.ext_permissions)}: ${report.permissions.joinToString(", ").ifBlank { "(none)" }}",
                                        fontSize = 12.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                    report.warnings.forEach { w ->
                                        Text("• $w", fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (report.isGeckoCompatible && report.installUri != null) {
                                            Button(onClick = { onInstallUrl(report.installUri) }) {
                                                Text(stringResource(R.string.action_install))
                                            }
                                        }
                                        TextButton(onClick = onDismissAudit) { Text(stringResource(R.string.action_close)) }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Text(stringResource(R.string.ext_recommended), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    items(ExtensionAuditor.RECOMMENDED_ADDONS, key = { it.id }) { addon ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(addon.name, fontWeight = FontWeight.SemiBold)
                                    Text(addon.summary, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Button(onClick = { onInstallUrl(addon.xpiUrl) }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                                        Text(stringResource(R.string.action_install), fontSize = 12.sp)
                                    }
                                    TextButton(onClick = { onOpenInBrowser(addon.amoUrl); onClose() }) {
                                        Text("AMO", fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        HorizontalDivider()
                        Spacer(Modifier.height(4.dp))
                        Text("${stringResource(R.string.ext_installed)} (${state.extensions.size})", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    if (state.extensions.isEmpty()) {
                        item { Text(stringResource(R.string.ext_empty), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    } else {
                        items(state.extensions, key = { it.id }) { ext ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${ext.name} (${ext.version})", fontWeight = FontWeight.SemiBold)
                                            if (ext.description.isNotBlank()) {
                                                Text(ext.description, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        Switch(
                                            checked = ext.enabled,
                                            enabled = !ext.isBuiltIn,
                                            onCheckedChange = { onToggleEnabled(ext.id, it) }
                                        )
                                    }
                                    if (ext.permissions.isNotEmpty()) {
                                        Text(
                                            text = "${stringResource(R.string.ext_permissions)}: ${ext.permissions.joinToString(", ")}",
                                            fontSize = 11.sp,
                                            fontFamily = FontFamily.Monospace
                                        )
                                    }
                                    if (!ext.isBuiltIn) {
                                        TextButton(onClick = { onUninstall(ext.id) }) {
                                            Text(stringResource(R.string.action_remove), color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Compatibility & Sideload Guide
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Cross-Browser WebExtension Compatibility (MV2 & MV3)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Shri Anveshaka runs on Mozilla GeckoView, which natively supports Firefox/AMO WebExtensions (.xpi) as well as cross-browser Chrome/Edge Manifest V2 and V3 extensions that follow standard WebExtension APIs.",
                        fontSize = 14.sp
                    )
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("1. Background Scripts (MV3)", fontWeight = FontWeight.Bold)
                            Text("Chrome uses background.service_worker, while GeckoView/Firefox prefers background.scripts (event pages). Include both in manifest.json for universal compatibility.", fontSize = 13.sp)
                            Text("2. Gecko Extension ID", fontWeight = FontWeight.Bold)
                            Text("Add browser_specific_settings.gecko.id in manifest.json before signing or sideloading.", fontSize = 13.sp)
                            Text("3. Permission Transparency", fontWeight = FontWeight.Bold)
                            Text("Use the local package auditor above to inspect .xpi archives or manifest.json files before installation. Sensitive permissions (<all_urls>, webRequestBlocking, cookies, debugger) are highlighted automatically.", fontSize = 13.sp)
                            Text("4. Companion Web Validator", fontWeight = FontWeight.Bold)
                            Text("Visit the Shri Anveshaka Web Companion PWA to paste and validate any Chrome, Edge, or Firefox manifest.json offline.", fontSize = 13.sp)
                        }
                    }
                    OutlinedButton(onClick = onPickLocalPackage) {
                        Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.ext_pick_local))
                    }
                }
            }
        }
    }
}
