/*
 * Shriradhakrishnasharnam Informatics — Shri Software Ecosystem
 * Copyright (C) 2026 B. R. Shriradhakrishnasharnam / Shriradhakrishnasharnam Informatics
 *
 * SPDX-License-Identifier: AGPL-3.0-or-later
 * See LICENSE for full AGPLv3 terms and NOTICE for trademark & commercial licensing.
 */

package `in`.shriradhakrishnasharnam.anveshaka.ui

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import `in`.shriradhakrishnasharnam.anveshaka.R
import `in`.shriradhakrishnasharnam.anveshaka.engine.BrowserUiState
import `in`.shriradhakrishnasharnam.anveshaka.engine.BrowserViewModel
import `in`.shriradhakrishnasharnam.anveshaka.ui.theme.ShriGold
import `in`.shriradhakrishnasharnam.anveshaka.ui.theme.ShriMaroon
import `in`.shriradhakrishnasharnam.anveshaka.ui.theme.ShriSaffron
import `in`.shriradhakrishnasharnam.anveshaka.ui.theme.ShriVermilion
import org.mozilla.geckoview.GeckoView

private const val SOURCE_REPO_URL = "https://github.com/Shriradhakrishnasharnam-Informatics/shri-anveshaka"

@Composable
fun BrowserShell(
    viewModel: BrowserViewModel,
    state: BrowserUiState,
    onExportBookmarks: () -> Unit,
    onImportBookmarks: () -> Unit,
    onPickLocalExtension: () -> Unit
) {
    val configuration = LocalConfiguration.current
    val isTablet = configuration.screenWidthDp >= 600
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showMenu by remember { mutableStateOf(false) }

    val activeTab = state.activeTab
    val isBookmarked = activeTab != null && !activeTab.isHome && state.bookmarks.any { it.url == activeTab.url }

    LaunchedEffect(state.statusToast) {
        state.statusToast?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeToast()
        }
    }

    val menuContent: @Composable ColumnScope.() -> Unit = {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.action_new_tab)) },
            leadingIcon = { Icon(Icons.Rounded.Add, null) },
            onClick = { showMenu = false; viewModel.openNewTab() }
        )
        DropdownMenuItem(
            text = { Text(stringResource(if (isBookmarked) R.string.action_bookmarked else R.string.action_add_bookmark)) },
            leadingIcon = { Icon(if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, null) },
            onClick = { showMenu = false; viewModel.toggleBookmarkCurrentPage() }
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.action_bookmarks)) },
            leadingIcon = { Icon(Icons.Rounded.Bookmarks, null) },
            onClick = { showMenu = false; viewModel.setBookmarksVisible(true) }
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.action_downloads)) },
            leadingIcon = { Icon(Icons.Rounded.Download, null) },
            onClick = { showMenu = false; viewModel.setDownloadsVisible(true) }
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.action_save_offline)) },
            leadingIcon = { Icon(Icons.Rounded.OfflinePin, null) },
            onClick = { showMenu = false; viewModel.requestSaveOfflinePage() }
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.action_find_in_page)) },
            leadingIcon = { Icon(Icons.Rounded.FindInPage, null) },
            onClick = { showMenu = false; viewModel.setFindBarVisible(true) }
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.action_desktop_mode)) },
            leadingIcon = { Icon(Icons.Rounded.DesktopWindows, null) },
            trailingIcon = { Switch(checked = activeTab?.desktopMode == true, onCheckedChange = null) },
            onClick = { showMenu = false; viewModel.toggleDesktopMode() }
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.action_reader_mode)) },
            leadingIcon = { Icon(Icons.Rounded.MenuBook, null) },
            trailingIcon = { Switch(checked = state.readerMode, onCheckedChange = null) },
            onClick = { showMenu = false; viewModel.toggleReaderMode() }
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.action_grayscale)) },
            leadingIcon = { Icon(Icons.Rounded.Contrast, null) },
            trailingIcon = { Switch(checked = state.grayscaleMode, onCheckedChange = null) },
            onClick = { showMenu = false; viewModel.toggleGrayscale() }
        )
        // Page zoom row
        if (activeTab != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("${stringResource(R.string.action_zoom)}: ${activeTab.zoomPercent}%", fontSize = 13.sp)
                Row {
                    IconButton(onClick = { viewModel.setZoom(activeTab.zoomPercent - 15) }, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.ZoomOut, null, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { viewModel.setZoom(activeTab.zoomPercent + 15) }, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.ZoomIn, null, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
        HorizontalDivider()
        DropdownMenuItem(
            text = { Text(stringResource(R.string.action_extensions)) },
            leadingIcon = { Icon(Icons.Rounded.Extension, null) },
            onClick = { showMenu = false; viewModel.setExtensionsVisible(true) }
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.action_privacy)) },
            leadingIcon = { Icon(Icons.Rounded.Shield, null) },
            onClick = { showMenu = false; viewModel.setPrivacyVisible(true) }
        )
        if (!activeTab?.url.isNullOrBlank()) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_share)) },
                leadingIcon = { Icon(Icons.Rounded.Share, null) },
                onClick = {
                    showMenu = false
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, activeTab?.url)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, activeTab?.title))
                }
            )
        }
    }

    // Track editable omnibox text synced with active tab URL
    var inputText by remember(state.activeTabId, state.omniboxText) { mutableStateOf(state.omniboxText) }
    val liveToolbar: @Composable () -> Unit = {
        AddressToolbar(
            activeTab = activeTab,
            tabCount = state.tabs.size,
            omniboxText = inputText,
            isBookmarked = isBookmarked,
            devToolsOpen = state.showDevTools,
            isTablet = isTablet,
            onOmniboxChange = { inputText = it },
            onSubmit = { viewModel.navigate(it) },
            onBack = viewModel::goBack,
            onForward = viewModel::goForward,
            onReloadOrStop = viewModel::reloadOrStop,
            onToggleTabs = { viewModel.setTabDrawerVisible(true) },
            onToggleDevTools = viewModel::toggleDevTools,
            onPurge = { viewModel.setPurgeConfirmVisible(true) },
            onOpenMenu = { showMenu = true },
            menuContent = menuContent,
            showMenu = showMenu,
            onDismissMenu = { showMenu = false }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        modifier = Modifier.fillMaxSize().systemBarsPadding()
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (isTablet) {
                TabletTabStrip(
                    tabs = state.tabs,
                    activeTabId = state.activeTabId,
                    onSelectTab = viewModel::selectTab,
                    onCloseTab = viewModel::closeTab,
                    onNewTab = { viewModel.openNewTab() }
                )
                liveToolbar()
            }

            // Optional Find-in-Page bar
            if (state.showFindBar) {
                FindBar(
                    query = state.findQuery,
                    onQueryChange = { viewModel.findInPage(it) },
                    onPrev = { viewModel.findInPage(state.findQuery, backwards = true) },
                    onNext = { viewModel.findInPage(state.findQuery, backwards = false) },
                    onClose = viewModel::clearFind
                )
            }

            // Main content area: adaptive split for DevTools (side drawer on tablet, bottom panel on phone)
            if (isTablet) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        BrowserViewport(state, viewModel)
                    }
                    if (state.showDevTools) {
                        DevToolsPanel(
                            state = state,
                            modifier = Modifier.width(380.dp).fillMaxHeight(),
                            onSelectTab = viewModel::setDevToolsTab,
                            onStartPicker = viewModel::startElementPicker,
                            onRefresh = viewModel::refreshDevToolsSnapshots,
                            onApplyCss = viewModel::applyCss,
                            onEvalJs = viewModel::evalJavaScript,
                            onClearConsole = viewModel::clearConsole,
                            onClearNetwork = viewModel::clearNetwork,
                            onUpdateStorage = viewModel::updateStorage,
                            onApplyViewport = viewModel::applyViewportPreset,
                            onClose = viewModel::toggleDevTools
                        )
                    }
                }
            } else {
                Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        BrowserViewport(state, viewModel)
                    }
                    if (state.showDevTools) {
                        DevToolsPanel(
                            state = state,
                            modifier = Modifier.fillMaxWidth().height(300.dp),
                            onSelectTab = viewModel::setDevToolsTab,
                            onStartPicker = viewModel::startElementPicker,
                            onRefresh = viewModel::refreshDevToolsSnapshots,
                            onApplyCss = viewModel::applyCss,
                            onEvalJs = viewModel::evalJavaScript,
                            onClearConsole = viewModel::clearConsole,
                            onClearNetwork = viewModel::clearNetwork,
                            onUpdateStorage = viewModel::updateStorage,
                            onApplyViewport = viewModel::applyViewportPreset,
                            onClose = viewModel::toggleDevTools
                        )
                    }
                }
                // Thumb-friendly bottom toolbar on phones
                liveToolbar()
            }
        }
    }

    // Overlays / Dialogs
    if (state.showTabDrawer) {
        TabGridDialog(
            tabs = state.tabs,
            activeTabId = state.activeTabId,
            onSelectTab = viewModel::selectTab,
            onCloseTab = viewModel::closeTab,
            onNewTab = { viewModel.openNewTab() },
            onPurgeAll = { viewModel.setPurgeConfirmVisible(true) },
            onDismiss = { viewModel.setTabDrawerVisible(false) }
        )
    }

    if (state.showExtensionsScreen) {
        ExtensionsScreen(
            state = state,
            onInstallUrl = viewModel::installExtensionFromUrl,
            onPickLocalPackage = onPickLocalExtension,
            onToggleEnabled = viewModel::toggleExtensionEnabled,
            onUninstall = viewModel::uninstallExtension,
            onDismissAudit = viewModel::dismissAuditReport,
            onOpenInBrowser = { viewModel.navigate(it) },
            onClose = { viewModel.setExtensionsVisible(false) }
        )
    }

    if (state.showBookmarksSheet) {
        BookmarksDialog(
            bookmarks = state.bookmarks,
            onOpenUrl = { viewModel.navigate(it) },
            onDelete = viewModel::deleteBookmark,
            onExportJson = onExportBookmarks,
            onImportJson = onImportBookmarks,
            onDismiss = { viewModel.setBookmarksVisible(false) }
        )
    }

    if (state.showDownloadsSheet) {
        DownloadsDialog(
            downloads = state.downloads,
            onDismiss = { viewModel.setDownloadsVisible(false) }
        )
    }

    if (state.showPrivacyDialog) {
        PrivacySettingsDialog(
            state = state,
            onUpdatePrivacy = viewModel::updatePrivacy,
            onChangeTheme = viewModel::setThemeMode,
            onChangeLanguage = viewModel::setLanguage,
            onOpenSourceRepo = {
                viewModel.setPrivacyVisible(false)
                viewModel.navigate(SOURCE_REPO_URL)
            },
            onDismiss = { viewModel.setPrivacyVisible(false) }
        )
    }

    if (state.showPurgeConfirm) {
        AlertDialog(
            onDismissRequest = { viewModel.setPurgeConfirmVisible(false) },
            icon = { Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = MaterialTheme.colorScheme.secondary) },
            title = { Text(stringResource(R.string.purge_title)) },
            text = { Text(stringResource(R.string.purge_message)) },
            confirmButton = {
                Button(onClick = viewModel::executeSessionPurge) {
                    Text(stringResource(R.string.purge_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.setPurgeConfirmVisible(false) }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    state.pendingPermission?.let { req ->
        SitePermissionDialog(request = req, onResolve = viewModel::resolvePermission)
    }
}

@Composable
private fun BrowserViewport(state: BrowserUiState, viewModel: BrowserViewModel) {
    val activeTab = state.activeTab
    if (activeTab == null || activeTab.isHome) {
        HomeScreen(state = state, viewModel = viewModel)
    } else {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx -> GeckoView(ctx) },
            update = { geckoView ->
                if (geckoView.session !== activeTab.session) {
                    geckoView.releaseSession()
                    geckoView.setSession(activeTab.session)
                }
            }
        )
    }
}

@Composable
private fun HomeScreen(state: BrowserUiState, viewModel: BrowserViewModel) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Branded Saffron-Vermilion Devanagari "श्री" Emblem
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Brush.linearGradient(listOf(ShriSaffron, ShriVermilion, ShriMaroon)))
                .border(3.dp, ShriGold, RoundedCornerShape(22.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "श्री",
                color = Color(0xFFFFF8E1),
                fontSize = 36.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = stringResource(R.string.home_subtitle),
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.home_zero_telemetry),
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))

        // Instant Trilingual Switcher
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("hi" to "हिन्दी", "en" to "English", "sa" to "संस्कृतम्").forEach { (tag, label) ->
                FilterChip(
                    selected = state.languageTag == tag,
                    onClick = { viewModel.setLanguage(tag) },
                    label = { Text(label) }
                )
            }
        }
        Spacer(Modifier.height(20.dp))

        // Quick-access Bookmarks
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            state.bookmarks.take(3).forEach { bm ->
                OutlinedCard(
                    modifier = Modifier.widthIn(min = 96.dp, max = 148.dp).clickable { viewModel.navigate(bm.url) }
                ) {
                    Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Rounded.Public, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(4.dp))
                        Text(bm.title, fontSize = 11.sp, maxLines = 1, textAlign = TextAlign.Center)
                    }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AssistChip(
                onClick = { viewModel.setExtensionsVisible(true) },
                leadingIcon = { Icon(Icons.Rounded.Extension, null, modifier = Modifier.size(16.dp)) },
                label = { Text(stringResource(R.string.action_extensions)) }
            )
            AssistChip(
                onClick = { viewModel.setPrivacyVisible(true) },
                leadingIcon = { Icon(Icons.Rounded.Shield, null, modifier = Modifier.size(16.dp)) },
                label = { Text(stringResource(R.string.action_privacy)) }
            )
        }
        Spacer(Modifier.height(28.dp))
        Text(
            text = stringResource(R.string.attribution_tagline),
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Text(
            text = stringResource(R.string.source_code_label),
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.clickable { viewModel.navigate(SOURCE_REPO_URL) }.padding(top = 2.dp)
        )
    }
}

@Composable
private fun FindBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit
) {
    Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text(stringResource(R.string.find_hint), fontSize = 12.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onPrev) { Icon(Icons.Rounded.KeyboardArrowUp, null) }
            IconButton(onClick = onNext) { Icon(Icons.Rounded.KeyboardArrowDown, null) }
            IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, null) }
        }
    }
}
