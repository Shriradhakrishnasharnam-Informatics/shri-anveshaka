/*
 * Shriradhakrishnasharnam Informatics — Shri Software Ecosystem
 * Copyright (C) 2026 B. R. Shriradhakrishnasharnam / Shriradhakrishnasharnam Informatics
 *
 * SPDX-License-Identifier: AGPL-3.0-or-later
 * See LICENSE for full AGPLv3 terms and NOTICE for trademark & commercial licensing.
 */

package `in`.shriradhakrishnasharnam.anveshaka.model

import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import java.util.UUID

enum class SearchEngine(val label: String, val templateUrl: String) {
    DUCKDUCKGO("DuckDuckGo", "https://duckduckgo.com/?q=%s"),
    STARTPAGE("Startpage", "https://www.startpage.com/sp/search?query=%s"),
    WIKIPEDIA("Wikipedia", "https://en.wikipedia.org/w/index.php?search=%s"),
    CUSTOM("Custom", "https://duckduckgo.com/?q=%s");

    fun buildUrl(query: String, customTemplate: String): String {
        val encoded = java.net.URLEncoder.encode(query.trim(), "UTF-8")
        val template = if (this == CUSTOM && customTemplate.contains("%s")) customTemplate else templateUrl
        return template.replace("%s", encoded)
    }
}

enum class DohMode(val label: String, val trrMode: Int, val uri: String) {
    OFF("Off (System DNS)", 0, ""),
    CLOUDFLARE("Cloudflare (Increased)", 2, "https://mozilla.cloudflare-dns.com/dns-query"),
    QUAD9("Quad9 (Strict)", 3, "https://dns.quad9.net/dns-query"),
    NEXTDNS("NextDNS (Custom)", 2, "https://dns.nextdns.io/")
}

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class DevToolsTab { ELEMENTS, CONSOLE, NETWORK, STORAGE, SOURCE }

enum class ViewportPreset(val label: String, val userAgent: String?, val desktopMode: Boolean) {
    MOBILE("Phone (390×844)", null, false),
    TABLET("Tablet (834×1194)", null, false),
    DESKTOP(
        "Desktop (1440×900)",
        "Mozilla/5.0 (X11; Linux x86_64; rv:136.0) Gecko/20100101 Firefox/136.0",
        true
    ),
    CUSTOM("Custom UA", null, false)
}

data class BrowserTab(
    val id: String = UUID.randomUUID().toString(),
    val session: GeckoSession,
    val title: String = "",
    val url: String = "",
    val progress: Int = 0,
    val isLoading: Boolean = false,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val isSecure: Boolean = false,
    val desktopMode: Boolean = false,
    val zoomPercent: Int = 100,
    val isHome: Boolean = true,
    val customUserAgent: String? = null
)

data class BookmarkItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val url: String,
    val createdAt: Long = System.currentTimeMillis()
)

data class DownloadItem(
    val id: String = UUID.randomUUID().toString(),
    val fileName: String,
    val url: String,
    val localPath: String,
    val status: String,
    val sizeBytes: Long = 0L,
    val timestamp: Long = System.currentTimeMillis()
)

data class ConsoleEntry(
    val id: String = UUID.randomUUID().toString(),
    val level: String,
    val text: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class NetworkEntry(
    val id: String = UUID.randomUUID().toString(),
    val kind: String,
    val method: String,
    val url: String,
    val status: Int,
    val durationMs: Int,
    val headers: Map<String, String> = emptyMap(),
    val bodyPreview: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

data class ElementSnapshot(
    val tag: String,
    val id: String,
    val classes: String,
    val outerHtml: String,
    val computedCss: Map<String, String>
)

data class StorageSnapshot(
    val cookies: String = "",
    val localStorage: Map<String, String> = emptyMap(),
    val sessionStorage: Map<String, String> = emptyMap(),
    val indexedDB: List<String> = emptyList()
)

data class InstalledExtensionInfo(
    val id: String,
    val name: String,
    val version: String,
    val description: String,
    val enabled: Boolean,
    val permissions: List<String>,
    val isBuiltIn: Boolean = false
)

enum class PermissionRisk { LOW, MEDIUM, HIGH }

data class ExtensionAuditReport(
    val sourceLabel: String,
    val name: String,
    val version: String,
    val manifestVersion: Int,
    val geckoId: String?,
    val permissions: List<String>,
    val highRiskPermissions: List<String>,
    val risk: PermissionRisk,
    val warnings: List<String>,
    val isGeckoCompatible: Boolean,
    val installUri: String? = null
)

data class RecommendedAddon(
    val id: String,
    val name: String,
    val summary: String,
    val xpiUrl: String,
    val amoUrl: String
)

enum class SitePermissionKind {
    CAMERA, MICROPHONE, LOCATION, NOTIFICATIONS, CLIPBOARD, AUTOPLAY
}

data class PendingPermissionRequest(
    val origin: String,
    val kind: SitePermissionKind,
    val onGrant: () -> Unit,
    val onDeny: () -> Unit
)
