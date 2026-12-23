/*
 * Shriradhakrishnasharnam Informatics — Shri Software Ecosystem
 * Copyright (C) 2026 B. R. Shriradhakrishnasharnam / Shriradhakrishnasharnam Informatics
 *
 * SPDX-License-Identifier: AGPL-3.0-or-later
 * See LICENSE for full AGPLv3 terms and NOTICE for trademark & commercial licensing.
 */

package `in`.shriradhakrishnasharnam.anveshaka.engine

import android.app.Application
import android.net.Uri
import android.os.Environment
import android.webkit.URLUtil
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import `in`.shriradhakrishnasharnam.anveshaka.data.BookmarkRepository
import `in`.shriradhakrishnasharnam.anveshaka.data.BrowserPreferences
import `in`.shriradhakrishnasharnam.anveshaka.data.ExtensionAuditor
import `in`.shriradhakrishnasharnam.anveshaka.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.WebResponse
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class BrowserUiState(
    val tabs: List<BrowserTab> = emptyList(),
    val activeTabId: String? = null,
    val omniboxText: String = "",
    val bookmarks: List<BookmarkItem> = emptyList(),
    val downloads: List<DownloadItem> = emptyList(),
    val extensions: List<InstalledExtensionInfo> = emptyList(),
    val auditReport: ExtensionAuditReport? = null,
    val showTabDrawer: Boolean = false,
    val showDevTools: Boolean = false,
    val activeDevToolsTab: DevToolsTab = DevToolsTab.CONSOLE,
    val showExtensionsScreen: Boolean = false,
    val showBookmarksSheet: Boolean = false,
    val showDownloadsSheet: Boolean = false,
    val showPrivacyDialog: Boolean = false,
    val showFindBar: Boolean = false,
    val findQuery: String = "",
    val showPurgeConfirm: Boolean = false,
    val pendingPermission: PendingPermissionRequest? = null,
    val consoleLogs: List<ConsoleEntry> = emptyList(),
    val networkRequests: List<NetworkEntry> = emptyList(),
    val domTree: String = "",
    val pageSource: String = "",
    val selectedElement: ElementSnapshot? = null,
    val storageSnapshot: StorageSnapshot = StorageSnapshot(),
    val viewportPreset: ViewportPreset = ViewportPreset.MOBILE,
    val grayscaleMode: Boolean = false,
    val readerMode: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val languageTag: String = "en",
    val etpStrict: Boolean = true,
    val httpsOnly: Boolean = true,
    val dohMode: DohMode = DohMode.CLOUDFLARE,
    val webrtcHardening: Boolean = true,
    val defaultDesktopMode: Boolean = false,
    val remoteDebugging: Boolean = false,
    val searchEngine: SearchEngine = SearchEngine.DUCKDUCKGO,
    val customSearchUrl: String = "https://duckduckgo.com/?q=%s",
    val statusToast: String? = null
) {
    val activeTab: BrowserTab?
        get() = tabs.firstOrNull { it.id == activeTabId } ?: tabs.firstOrNull()
}

class BrowserViewModel(application: Application) : AndroidViewModel(application) {
    val prefs = BrowserPreferences(application)
    private val repo = BookmarkRepository(application)

    private val _state = MutableStateFlow(
        BrowserUiState(
            bookmarks = repo.loadBookmarks(),
            downloads = repo.loadDownloads(),
            grayscaleMode = prefs.grayscaleMode,
            themeMode = prefs.themeMode,
            languageTag = prefs.languageTag,
            etpStrict = prefs.etpStrict,
            httpsOnly = prefs.httpsOnly,
            dohMode = prefs.dohMode,
            webrtcHardening = prefs.webrtcHardening,
            defaultDesktopMode = prefs.defaultDesktopMode,
            remoteDebugging = prefs.remoteDebugging,
            searchEngine = prefs.searchEngine,
            customSearchUrl = prefs.customSearchUrl
        )
    )
    val state: StateFlow<BrowserUiState> = _state.asStateFlow()

    val engine: GeckoEngineManager = GeckoEngineManager(application, prefs) { msg ->
        handleDevToolsMessage(msg)
    }

    init {
        openNewTab(initialUrl = null)
        refreshExtensions()
    }

    fun openNewTab(initialUrl: String? = null, desktopMode: Boolean = prefs.defaultDesktopMode) {
        val session = engine.createSession(desktopMode = desktopMode)
        val tab = BrowserTab(
            session = session,
            url = initialUrl ?: "",
            isHome = initialUrl.isNullOrBlank(),
            desktopMode = desktopMode
        )
        attachSessionDelegates(tab.id, session)
        _state.update {
            it.copy(
                tabs = it.tabs + tab,
                activeTabId = tab.id,
                omniboxText = initialUrl ?: "",
                showTabDrawer = false
            )
        }
        if (!initialUrl.isNullOrBlank()) {
            session.loadUri(initialUrl)
        }
    }

    fun selectTab(tabId: String) {
        val tab = _state.value.tabs.firstOrNull { it.id == tabId } ?: return
        _state.update {
            it.copy(
                activeTabId = tab.id,
                omniboxText = tab.url,
                showTabDrawer = false
            )
        }
    }

    fun closeTab(tabId: String) {
        val currentTabs = _state.value.tabs
        val target = currentTabs.firstOrNull { it.id == tabId } ?: return
        target.session.close()
        val remaining = currentTabs.filterNot { it.id == tabId }
        if (remaining.isEmpty()) {
            _state.update { it.copy(tabs = emptyList(), activeTabId = null) }
            openNewTab(initialUrl = null)
        } else {
            val nextActive = if (_state.value.activeTabId == tabId) remaining.last() else _state.value.activeTab
            _state.update {
                it.copy(
                    tabs = remaining,
                    activeTabId = nextActive?.id,
                    omniboxText = nextActive?.url ?: ""
                )
            }
        }
    }

    fun navigate(rawInput: String) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return
        val url = when {
            trimmed.startsWith("http://") || trimmed.startsWith("https://") ||
                trimmed.startsWith("about:") || trimmed.startsWith("file://") -> trimmed
            !trimmed.contains(" ") && trimmed.contains(".") -> {
                if (prefs.httpsOnly) "https://$trimmed" else "http://$trimmed"
            }
            else -> prefs.searchEngine.buildUrl(trimmed, prefs.customSearchUrl)
        }

        val tab = _state.value.activeTab ?: run {
            openNewTab(url)
            return
        }
        updateTab(tab.id) { it.copy(url = url, isHome = false, isLoading = true) }
        _state.update { it.copy(omniboxText = url) }
        tab.session.loadUri(url)
    }

    fun goBack() {
        _state.value.activeTab?.session?.goBack()
    }

    fun goForward() {
        _state.value.activeTab?.session?.goForward()
    }

    fun reloadOrStop() {
        val tab = _state.value.activeTab ?: return
        if (tab.isLoading) tab.session.stop() else tab.session.reload()
    }

    fun toggleDesktopMode() {
        val tab = _state.value.activeTab ?: return
        val next = !tab.desktopMode
        tab.session.settings.userAgentMode =
            if (next) GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
            else GeckoSessionSettings.USER_AGENT_MODE_MOBILE
        tab.session.settings.viewportMode =
            if (next) GeckoSessionSettings.VIEWPORT_MODE_DESKTOP
            else GeckoSessionSettings.VIEWPORT_MODE_MOBILE
        updateTab(tab.id) { it.copy(desktopMode = next) }
        if (!tab.isHome) tab.session.reload()
    }

    fun setZoom(percent: Int) {
        val clamped = percent.coerceIn(50, 200)
        val tab = _state.value.activeTab ?: return
        updateTab(tab.id) { it.copy(zoomPercent = clamped) }
        engine.sendDevToolsCommand(JSONObject().put("cmd", "set_zoom").put("percent", clamped))
    }

    fun toggleGrayscale() {
        val next = !_state.value.grayscaleMode
        prefs.grayscaleMode = next
        _state.update { it.copy(grayscaleMode = next) }
        engine.sendDevToolsCommand(JSONObject().put("cmd", "set_grayscale").put("enabled", next))
    }

    fun toggleReaderMode() {
        val next = !_state.value.readerMode
        _state.update { it.copy(readerMode = next) }
        engine.sendDevToolsCommand(JSONObject().put("cmd", "set_reader").put("enabled", next))
    }

    fun findInPage(query: String, backwards: Boolean = false) {
        _state.update { it.copy(findQuery = query) }
        val session = _state.value.activeTab?.session ?: return
        if (query.isBlank()) {
            session.finder.clear()
        } else {
            val flags = if (backwards) GeckoSession.FINDER_FIND_BACKWARDS else 0
            session.finder.find(query, flags)
        }
    }

    fun clearFind() {
        _state.value.activeTab?.session?.finder?.clear()
        _state.update { it.copy(showFindBar = false, findQuery = "") }
    }

    fun requestSaveOfflinePage() {
        engine.sendDevToolsCommand(JSONObject().put("cmd", "dump_source_offline"))
    }

    private fun saveOfflineHtmlToDisk(title: String, html: String) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val dir = File(getApplication<Application>().filesDir, "offline_pages").apply { mkdirs() }
                val safeName = title.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "page" }.take(40)
                val file = File(dir, "${safeName}_${System.currentTimeMillis()}.html")
                file.writeText(html, Charsets.UTF_8)
                val dl = DownloadItem(
                    fileName = file.name,
                    url = _state.value.activeTab?.url ?: "",
                    localPath = file.absolutePath,
                    status = "Offline HTML",
                    sizeBytes = file.length()
                )
                val updated = listOf(dl) + _state.value.downloads
                repo.saveDownloads(updated)
                withContext(Dispatchers.Main) {
                    _state.update {
                        it.copy(
                            downloads = updated,
                            statusToast = "Saved offline: ${file.name}"
                        )
                    }
                }
            }.onFailure {
                withContext(Dispatchers.Main) {
                    _state.update { it.copy(statusToast = "Failed to save offline page.") }
                }
            }
        }
    }

    // Bookmarks & JSON Export/Import
    fun toggleBookmarkCurrentPage() {
        val tab = _state.value.activeTab ?: return
        if (tab.url.isBlank() || tab.isHome) return
        val existing = _state.value.bookmarks.firstOrNull { it.url == tab.url }
        val updated = if (existing != null) {
            _state.value.bookmarks.filterNot { it.id == existing.id }
        } else {
            listOf(BookmarkItem(title = tab.title.ifBlank { tab.url }, url = tab.url)) + _state.value.bookmarks
        }
        repo.saveBookmarks(updated)
        _state.update { it.copy(bookmarks = updated) }
    }

    fun deleteBookmark(id: String) {
        val updated = _state.value.bookmarks.filterNot { it.id == id }
        repo.saveBookmarks(updated)
        _state.update { it.copy(bookmarks = updated) }
    }

    fun exportBookmarksJson(): String = repo.toJson(_state.value.bookmarks)

    fun importBookmarksJson(raw: String): Int {
        return runCatching {
            val imported = repo.parseJson(raw)
            val existingUrls = _state.value.bookmarks.map { it.url }.toSet()
            val merged = imported.filterNot { it.url in existingUrls } + _state.value.bookmarks
            repo.saveBookmarks(merged)
            _state.update { it.copy(bookmarks = merged, statusToast = "Imported ${imported.size} bookmarks.") }
            imported.size
        }.getOrElse {
            _state.update { it.copy(statusToast = "Invalid bookmark JSON file.") }
            -1
        }
    }

    // Nuclear Session Purge
    fun executeSessionPurge() {
        _state.value.tabs.forEach { it.session.close() }
        prefs.clearSitePermissions()
        engine.purgeAllSiteData {
            viewModelScope.launch(Dispatchers.Main) {
                _state.update {
                    it.copy(
                        tabs = emptyList(),
                        activeTabId = null,
                        consoleLogs = emptyList(),
                        networkRequests = emptyList(),
                        domTree = "",
                        pageSource = "",
                        selectedElement = null,
                        storageSnapshot = StorageSnapshot(),
                        showPurgeConfirm = false,
                        showTabDrawer = false,
                        statusToast = "Session purged cleanly — all tabs and site data wiped."
                    )
                }
                openNewTab(initialUrl = null)
            }
        }
    }

    // DevTools Commands
    fun toggleDevTools() {
        val next = !_state.value.showDevTools
        _state.update { it.copy(showDevTools = next) }
        if (next) refreshDevToolsSnapshots()
    }

    fun setDevToolsTab(tab: DevToolsTab) {
        _state.update { it.copy(activeDevToolsTab = tab) }
        when (tab) {
            DevToolsTab.ELEMENTS, DevToolsTab.SOURCE -> engine.sendDevToolsCommand(JSONObject().put("cmd", "get_dom"))
            DevToolsTab.STORAGE -> engine.sendDevToolsCommand(JSONObject().put("cmd", "get_storage"))
            else -> Unit
        }
    }

    fun refreshDevToolsSnapshots() {
        engine.sendDevToolsCommand(JSONObject().put("cmd", "get_dom"))
        engine.sendDevToolsCommand(JSONObject().put("cmd", "get_storage"))
    }

    fun startElementPicker() {
        engine.sendDevToolsCommand(JSONObject().put("cmd", "start_picker"))
        _state.update { it.copy(statusToast = "Tap any element on the page to inspect.") }
    }

    fun evalJavaScript(code: String) {
        if (code.isBlank()) return
        val log = ConsoleEntry(level = "cmd", text = "> $code")
        _state.update { it.copy(consoleLogs = (it.consoleLogs + log).takeLast(200)) }
        engine.sendDevToolsCommand(JSONObject().put("cmd", "eval").put("code", code))
    }

    fun applyCss(css: String) {
        engine.sendDevToolsCommand(JSONObject().put("cmd", "apply_css").put("css", css))
    }

    fun updateStorage(store: String, key: String, value: String) {
        engine.sendDevToolsCommand(
            JSONObject()
                .put("cmd", "set_storage")
                .put("store", store)
                .put("key", key)
                .put("value", value)
        )
    }

    fun clearConsole() = _state.update { it.copy(consoleLogs = emptyList()) }
    fun clearNetwork() = _state.update { it.copy(networkRequests = emptyList()) }

    fun applyViewportPreset(preset: ViewportPreset, customUa: String? = null) {
        val tab = _state.value.activeTab ?: return
        val ua = if (preset == ViewportPreset.CUSTOM) customUa else preset.userAgent
        tab.session.settings.userAgentMode =
            if (preset.desktopMode) GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
            else GeckoSessionSettings.USER_AGENT_MODE_MOBILE
        tab.session.settings.userAgentOverride = ua
        updateTab(tab.id) { it.copy(desktopMode = preset.desktopMode, customUserAgent = ua) }
        _state.update { it.copy(viewportPreset = preset) }
        if (!tab.isHome) tab.session.reload()
    }

    private fun handleDevToolsMessage(msg: JSONObject) {
        val type = msg.optString("type")
        val payload = msg.optJSONObject("payload") ?: return
        viewModelScope.launch(Dispatchers.Main) {
            when (type) {
                "console" -> {
                    val entry = ConsoleEntry(
                        level = payload.optString("level", "log"),
                        text = payload.optString("text", "")
                    )
                    _state.update { it.copy(consoleLogs = (it.consoleLogs + entry).takeLast(250)) }
                }
                "network" -> {
                    val headersJson = payload.optJSONObject("headers")
                    val headersMap = buildMap {
                        headersJson?.keys()?.forEach { k -> put(k, headersJson.optString(k)) }
                    }
                    val entry = NetworkEntry(
                        kind = payload.optString("kind", "fetch"),
                        method = payload.optString("method", "GET"),
                        url = payload.optString("url", ""),
                        status = payload.optInt("status", 0),
                        durationMs = payload.optInt("durationMs", 0),
                        headers = headersMap,
                        bodyPreview = payload.optString("bodyPreview", "")
                    )
                    _state.update { it.copy(networkRequests = (listOf(entry) + it.networkRequests).take(120)) }
                }
                "dom_snapshot" -> {
                    _state.update {
                        it.copy(
                            domTree = payload.optString("tree", ""),
                            pageSource = payload.optString("source", "")
                        )
                    }
                }
                "element_selected" -> {
                    val csObj = payload.optJSONObject("computedCss")
                    val csMap = buildMap {
                        csObj?.keys()?.forEach { k -> put(k, csObj.optString(k)) }
                    }
                    _state.update {
                        it.copy(
                            selectedElement = ElementSnapshot(
                                tag = payload.optString("tag"),
                                id = payload.optString("id"),
                                classes = payload.optString("classes"),
                                outerHtml = payload.optString("outerHtml"),
                                computedCss = csMap
                            ),
                            showDevTools = true,
                            activeDevToolsTab = DevToolsTab.ELEMENTS
                        )
                    }
                }
                "storage_snapshot" -> {
                    val lsObj = payload.optJSONObject("localStorage")
                    val ssObj = payload.optJSONObject("sessionStorage")
                    val idbArr = payload.optJSONArray("indexedDB")
                    val ls = buildMap { lsObj?.keys()?.forEach { put(it, lsObj.optString(it)) } }
                    val ss = buildMap { ssObj?.keys()?.forEach { put(it, ssObj.optString(it)) } }
                    val idbs = buildList {
                        if (idbArr != null) {
                            for (i in 0 until idbArr.length()) add(idbArr.optString(i))
                        }
                    }
                    _state.update {
                        it.copy(
                            storageSnapshot = StorageSnapshot(
                                cookies = payload.optString("cookies"),
                                localStorage = ls,
                                sessionStorage = ss,
                                indexedDB = idbs
                            )
                        )
                    }
                }
                "offline_html" -> {
                    saveOfflineHtmlToDisk(
                        payload.optString("title", "page"),
                        payload.optString("html", "")
                    )
                }
            }
        }
    }

    // WebExtension Management
    fun refreshExtensions() {
        engine.listExtensions { list ->
            _state.update { it.copy(extensions = list) }
        }
    }

    fun installExtensionFromUrl(url: String) {
        val clean = url.trim()
        if (clean.isBlank()) return
        engine.installExtensionFromUri(
            uri = clean,
            onSuccess = { ext ->
                _state.update { it.copy(statusToast = "Installed: ${ext.name}", auditReport = null) }
                refreshExtensions()
            },
            onError = { err ->
                _state.update { it.copy(statusToast = "Install failed: ${err.message}") }
            }
        )
    }

    fun auditLocalExtensionUri(uri: Uri, displayName: String) {
        ExtensionAuditor.auditFromUri(getApplication(), uri, displayName)
            .onSuccess { report -> _state.update { it.copy(auditReport = report) } }
            .onFailure { err -> _state.update { it.copy(statusToast = "Audit failed: ${err.message}") } }
    }

    fun dismissAuditReport() = _state.update { it.copy(auditReport = null) }

    fun toggleExtensionEnabled(id: String, enabled: Boolean) {
        engine.setExtensionEnabled(id, enabled) { refreshExtensions() }
    }

    fun uninstallExtension(id: String) {
        engine.uninstallExtension(id) { refreshExtensions() }
    }

    // Privacy, Theme, Language
    fun updatePrivacy(
        etpStrict: Boolean = _state.value.etpStrict,
        httpsOnly: Boolean = _state.value.httpsOnly,
        dohMode: DohMode = _state.value.dohMode,
        webrtcHardening: Boolean = _state.value.webrtcHardening,
        defaultDesktopMode: Boolean = _state.value.defaultDesktopMode,
        remoteDebugging: Boolean = _state.value.remoteDebugging,
        searchEngine: SearchEngine = _state.value.searchEngine,
        customSearchUrl: String = _state.value.customSearchUrl
    ) {
        prefs.etpStrict = etpStrict
        prefs.httpsOnly = httpsOnly
        prefs.dohMode = dohMode
        prefs.webrtcHardening = webrtcHardening
        prefs.defaultDesktopMode = defaultDesktopMode
        prefs.remoteDebugging = remoteDebugging
        prefs.searchEngine = searchEngine
        prefs.customSearchUrl = customSearchUrl
        engine.applyPrivacySettings()
        _state.update {
            it.copy(
                etpStrict = etpStrict,
                httpsOnly = httpsOnly,
                dohMode = dohMode,
                webrtcHardening = webrtcHardening,
                defaultDesktopMode = defaultDesktopMode,
                remoteDebugging = remoteDebugging,
                searchEngine = searchEngine,
                customSearchUrl = customSearchUrl
            )
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.themeMode = mode
        _state.update { it.copy(themeMode = mode) }
    }

    fun setLanguage(tag: String) {
        prefs.languageTag = tag
        _state.update { it.copy(languageTag = tag) }
        val locales = LocaleListCompat.forLanguageTags(tag)
        AppCompatDelegate.setApplicationLocales(locales)
    }

    // UI sheet/dialog toggles
    fun setTabDrawerVisible(visible: Boolean) = _state.update { it.copy(showTabDrawer = visible) }
    fun setExtensionsVisible(visible: Boolean) {
        _state.update { it.copy(showExtensionsScreen = visible) }
        if (visible) refreshExtensions()
    }
    fun setBookmarksVisible(visible: Boolean) = _state.update { it.copy(showBookmarksSheet = visible) }
    fun setDownloadsVisible(visible: Boolean) = _state.update { it.copy(showDownloadsSheet = visible) }
    fun setPrivacyVisible(visible: Boolean) = _state.update { it.copy(showPrivacyDialog = visible) }
    fun setFindBarVisible(visible: Boolean) = _state.update { it.copy(showFindBar = visible) }
    fun setPurgeConfirmVisible(visible: Boolean) = _state.update { it.copy(showPurgeConfirm = visible) }
    fun consumeToast() = _state.update { it.copy(statusToast = null) }

    fun resolvePermission(remember: Boolean, granted: Boolean) {
        val req = _state.value.pendingPermission ?: return
        if (remember) prefs.setSitePermission(req.origin, req.kind.name, granted)
        if (granted) req.onGrant() else req.onDeny()
        _state.update { it.copy(pendingPermission = null) }
    }

    private fun updateTab(tabId: String, transform: (BrowserTab) -> BrowserTab) {
        _state.update { st ->
            st.copy(tabs = st.tabs.map { if (it.id == tabId) transform(it) else it })
        }
    }

    private fun downloadExternalFile(response: WebResponse) {
        viewModelScope.launch(Dispatchers.IO) {
            val fileName = URLUtil.guessFileName(response.uri, response.headers["content-disposition"], response.headers["content-type"])
            val dir = getApplication<Application>().getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                ?: File(getApplication<Application>().filesDir, "downloads").apply { mkdirs() }
            val outFile = File(dir, fileName)
            runCatching {
                val conn = URL(response.uri).openConnection() as HttpURLConnection
                conn.connectTimeout = 10000
                conn.readTimeout = 20000
                conn.inputStream.use { input ->
                    outFile.outputStream().use { output -> input.copyTo(output) }
                }
                val item = DownloadItem(
                    fileName = fileName,
                    url = response.uri,
                    localPath = outFile.absolutePath,
                    status = "Completed",
                    sizeBytes = outFile.length()
                )
                val updated = listOf(item) + _state.value.downloads
                repo.saveDownloads(updated)
                withContext(Dispatchers.Main) {
                    _state.update { it.copy(downloads = updated, statusToast = "Downloaded: $fileName") }
                }
            }.onFailure {
                val item = DownloadItem(
                    fileName = fileName,
                    url = response.uri,
                    localPath = "",
                    status = "Failed"
                )
                val updated = listOf(item) + _state.value.downloads
                repo.saveDownloads(updated)
                withContext(Dispatchers.Main) {
                    _state.update { it.copy(downloads = updated, statusToast = "Download failed: $fileName") }
                }
            }
        }
    }

    private fun attachSessionDelegates(tabId: String, session: GeckoSession) {
        session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onLocationChange(
                session: GeckoSession,
                url: String?,
                perms: List<GeckoSession.PermissionDelegate.ContentPermission>,
                hasUserGesture: Boolean
            ) {
                val safeUrl = url ?: ""
                updateTab(tabId) {
                    it.copy(
                        url = safeUrl,
                        isSecure = safeUrl.startsWith("https://"),
                        isHome = safeUrl.isBlank() || safeUrl == "about:blank"
                    )
                }
                if (_state.value.activeTabId == tabId) {
                    _state.update { it.copy(omniboxText = safeUrl) }
                }
            }

            override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
                updateTab(tabId) { it.copy(canGoBack = canGoBack) }
            }

            override fun onCanGoForward(session: GeckoSession, canGoForward: Boolean) {
                updateTab(tabId) { it.copy(canGoForward = canGoForward) }
            }

            override fun onLoadRequest(
                session: GeckoSession,
                request: GeckoSession.NavigationDelegate.LoadRequest
            ): GeckoResult<AllowOrDeny> {
                return GeckoResult.fromValue(AllowOrDeny.ALLOW)
            }
        }

        session.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onPageStart(session: GeckoSession, url: String) {
                updateTab(tabId) { it.copy(isLoading = true, progress = 10, url = url, isHome = false) }
            }

            override fun onProgressChange(session: GeckoSession, progress: Int) {
                updateTab(tabId) { it.copy(progress = progress, isLoading = progress < 100) }
            }

            override fun onPageStop(session: GeckoSession, success: Boolean) {
                updateTab(tabId) { it.copy(isLoading = false, progress = 100) }
                if (_state.value.grayscaleMode) {
                    engine.sendDevToolsCommand(JSONObject().put("cmd", "set_grayscale").put("enabled", true))
                }
                if (_state.value.readerMode) {
                    engine.sendDevToolsCommand(JSONObject().put("cmd", "set_reader").put("enabled", true))
                }
            }
        }

        session.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onTitleChange(session: GeckoSession, title: String?) {
                updateTab(tabId) { it.copy(title = title ?: "") }
            }

            override fun onExternalResponse(session: GeckoSession, response: WebResponse) {
                downloadExternalFile(response)
            }
        }

        session.permissionDelegate = object : GeckoSession.PermissionDelegate {
            override fun onContentPermissionRequest(
                session: GeckoSession,
                perm: GeckoSession.PermissionDelegate.ContentPermission
            ): GeckoResult<Int> {
                val origin = runCatching { Uri.parse(perm.uri).host ?: perm.uri }.getOrDefault(perm.uri)
                val kind = when (perm.permission) {
                    GeckoSession.PermissionDelegate.PERMISSION_GEOLOCATION -> SitePermissionKind.LOCATION
                    GeckoSession.PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION -> SitePermissionKind.NOTIFICATIONS
                    GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_AUDIBLE,
                    GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_INAUDIBLE -> SitePermissionKind.AUTOPLAY
                    else -> SitePermissionKind.CLIPBOARD
                }
                val saved = prefs.getSitePermission(origin, kind.name)
                if (saved != null) {
                    return GeckoResult.fromValue(
                        if (saved) GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW
                        else GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY
                    )
                }
                val result = GeckoResult<Int>()
                _state.update {
                    it.copy(
                        pendingPermission = PendingPermissionRequest(
                            origin = origin,
                            kind = kind,
                            onGrant = { result.complete(GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW) },
                            onDeny = { result.complete(GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY) }
                        )
                    )
                }
                return result
            }

            override fun onMediaPermissionRequest(
                session: GeckoSession,
                uri: String,
                video: Array<out GeckoSession.PermissionDelegate.MediaSource>?,
                audio: Array<out GeckoSession.PermissionDelegate.MediaSource>?,
                callback: GeckoSession.PermissionDelegate.MediaCallback
            ) {
                val origin = runCatching { Uri.parse(uri).host ?: uri }.getOrDefault(uri)
                val kind = if (!video.isNullOrEmpty()) SitePermissionKind.CAMERA else SitePermissionKind.MICROPHONE
                val v = video?.firstOrNull()
                val a = audio?.firstOrNull()
                val saved = prefs.getSitePermission(origin, kind.name)
                if (saved == true) {
                    callback.grant(v, a)
                    return
                } else if (saved == false) {
                    callback.reject()
                    return
                }
                _state.update {
                    it.copy(
                        pendingPermission = PendingPermissionRequest(
                            origin = origin,
                            kind = kind,
                            onGrant = { callback.grant(v, a) },
                            onDeny = { callback.reject() }
                        )
                    )
                }
            }
        }
    }

    override fun onCleared() {
        _state.value.tabs.forEach { it.session.close() }
        super.onCleared()
    }
}
