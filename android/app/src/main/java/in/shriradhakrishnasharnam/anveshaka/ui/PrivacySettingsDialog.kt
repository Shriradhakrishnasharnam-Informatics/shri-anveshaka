/*
 * Shriradhakrishnasharnam Informatics — Shri Software Ecosystem
 * Copyright (C) 2026 B. R. Shriradhakrishnasharnam / Shriradhakrishnasharnam Informatics
 *
 * SPDX-License-Identifier: AGPL-3.0-or-later
 * See LICENSE for full AGPLv3 terms and NOTICE for trademark & commercial licensing.
 */

package `in`.shriradhakrishnasharnam.anveshaka.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.shriradhakrishnasharnam.anveshaka.R
import `in`.shriradhakrishnasharnam.anveshaka.engine.BrowserUiState
import `in`.shriradhakrishnasharnam.anveshaka.model.DohMode
import `in`.shriradhakrishnasharnam.anveshaka.model.SearchEngine
import `in`.shriradhakrishnasharnam.anveshaka.model.ThemeMode

@Composable
fun PrivacySettingsDialog(
    state: BrowserUiState,
    onUpdatePrivacy: (
        etpStrict: Boolean,
        httpsOnly: Boolean,
        dohMode: DohMode,
        webrtcHardening: Boolean,
        defaultDesktopMode: Boolean,
        remoteDebugging: Boolean,
        searchEngine: SearchEngine,
        customSearchUrl: String
    ) -> Unit,
    onChangeTheme: (ThemeMode) -> Unit,
    onChangeLanguage: (String) -> Unit,
    onOpenSourceRepo: () -> Unit,
    onDismiss: () -> Unit
) {
    var customUrl by remember { mutableStateOf(state.customSearchUrl) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.privacy_title), fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ToggleRow(stringResource(R.string.etp_strict), state.etpStrict) {
                    onUpdatePrivacy(it, state.httpsOnly, state.dohMode, state.webrtcHardening, state.defaultDesktopMode, state.remoteDebugging, state.searchEngine, customUrl)
                }
                ToggleRow(stringResource(R.string.https_only), state.httpsOnly) {
                    onUpdatePrivacy(state.etpStrict, it, state.dohMode, state.webrtcHardening, state.defaultDesktopMode, state.remoteDebugging, state.searchEngine, customUrl)
                }
                ToggleRow(stringResource(R.string.webrtc_hardening), state.webrtcHardening) {
                    onUpdatePrivacy(state.etpStrict, state.httpsOnly, state.dohMode, it, state.defaultDesktopMode, state.remoteDebugging, state.searchEngine, customUrl)
                }
                ToggleRow(stringResource(R.string.action_desktop_default), state.defaultDesktopMode) {
                    onUpdatePrivacy(state.etpStrict, state.httpsOnly, state.dohMode, state.webrtcHardening, it, state.remoteDebugging, state.searchEngine, customUrl)
                }
                ToggleRow(stringResource(R.string.remote_debugging), state.remoteDebugging) {
                    onUpdatePrivacy(state.etpStrict, state.httpsOnly, state.dohMode, state.webrtcHardening, state.defaultDesktopMode, it, state.searchEngine, customUrl)
                }
                Text(stringResource(R.string.remote_debugging_desc), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

                HorizontalDivider()
                Text(stringResource(R.string.doh_label), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DohMode.entries.forEach { mode ->
                        FilterChip(
                            selected = state.dohMode == mode,
                            onClick = {
                                onUpdatePrivacy(state.etpStrict, state.httpsOnly, mode, state.webrtcHardening, state.defaultDesktopMode, state.remoteDebugging, state.searchEngine, customUrl)
                            },
                            label = { Text(mode.label.substringBefore(" "), fontSize = 11.sp) }
                        )
                    }
                }

                Text(stringResource(R.string.search_engine_label), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SearchEngine.entries.forEach { engine ->
                        FilterChip(
                            selected = state.searchEngine == engine,
                            onClick = {
                                onUpdatePrivacy(state.etpStrict, state.httpsOnly, state.dohMode, state.webrtcHardening, state.defaultDesktopMode, state.remoteDebugging, engine, customUrl)
                            },
                            label = { Text(engine.label, fontSize = 11.sp) }
                        )
                    }
                }
                if (state.searchEngine == SearchEngine.CUSTOM) {
                    OutlinedTextField(
                        value = customUrl,
                        onValueChange = {
                            customUrl = it
                            onUpdatePrivacy(state.etpStrict, state.httpsOnly, state.dohMode, state.webrtcHardening, state.defaultDesktopMode, state.remoteDebugging, state.searchEngine, it)
                        },
                        label = { Text(stringResource(R.string.custom_search_hint), fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                HorizontalDivider()
                Text(stringResource(R.string.action_language), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("hi" to "हिन्दी", "en" to "English", "sa" to "संस्कृतम्").forEach { (tag, label) ->
                        FilterChip(
                            selected = state.languageTag == tag,
                            onClick = { onChangeLanguage(tag) },
                            label = { Text(label, fontSize = 12.sp) }
                        )
                    }
                }

                Text(stringResource(R.string.action_theme), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = state.themeMode == ThemeMode.SYSTEM, onClick = { onChangeTheme(ThemeMode.SYSTEM) }, label = { Text(stringResource(R.string.theme_system), fontSize = 11.sp) })
                    FilterChip(selected = state.themeMode == ThemeMode.LIGHT, onClick = { onChangeTheme(ThemeMode.LIGHT) }, label = { Text(stringResource(R.string.theme_light), fontSize = 11.sp) })
                    FilterChip(selected = state.themeMode == ThemeMode.DARK, onClick = { onChangeTheme(ThemeMode.DARK) }, label = { Text(stringResource(R.string.theme_dark), fontSize = 11.sp) })
                }

                HorizontalDivider()
                Text(stringResource(R.string.attribution_tagline), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                TextButton(onClick = onOpenSourceRepo, contentPadding = PaddingValues(0.dp)) {
                    Text(stringResource(R.string.source_code_label), fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
        }
    )
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
