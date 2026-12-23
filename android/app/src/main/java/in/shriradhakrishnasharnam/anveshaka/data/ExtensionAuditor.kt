/*
 * Shriradhakrishnasharnam Informatics — Shri Software Ecosystem
 * Copyright (C) 2026 B. R. Shriradhakrishnasharnam / Shriradhakrishnasharnam Informatics
 *
 * SPDX-License-Identifier: AGPL-3.0-or-later
 * See LICENSE for full AGPLv3 terms and NOTICE for trademark & commercial licensing.
 */

package `in`.shriradhakrishnasharnam.anveshaka.data

import android.content.Context
import android.net.Uri
import `in`.shriradhakrishnasharnam.anveshaka.model.ExtensionAuditReport
import `in`.shriradhakrishnasharnam.anveshaka.model.PermissionRisk
import `in`.shriradhakrishnasharnam.anveshaka.model.RecommendedAddon
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.zip.ZipInputStream

object ExtensionAuditor {

    private val HIGH_RISK = setOf(
        "<all_urls>", "webRequestBlocking", "debugger", "nativeMessaging",
        "proxy", "cookies", "browsingData", "management", "privacy"
    )
    private val MEDIUM_RISK = setOf(
        "tabs", "history", "bookmarks", "downloads", "webRequest",
        "clipboardRead", "clipboardWrite", "geolocation", "storage", "scripting"
    )

    val RECOMMENDED_ADDONS = listOf(
        RecommendedAddon(
            id = "uBlock0@raymondhill.net",
            name = "uBlock Origin",
            summary = "Efficient wide-spectrum content blocker for ads, trackers, and malware.",
            xpiUrl = "https://addons.mozilla.org/firefox/downloads/latest/ublock-origin/latest.xpi",
            amoUrl = "https://addons.mozilla.org/android/addon/ublock-origin/"
        ),
        RecommendedAddon(
            id = "{73a6fe31-595d-460b-a920-fcc0f8843232}",
            name = "NoScript Security Suite",
            summary = "Allow active JavaScript and WebGL only on trusted origins.",
            xpiUrl = "https://addons.mozilla.org/firefox/downloads/latest/noscript/latest.xpi",
            amoUrl = "https://addons.mozilla.org/android/addon/noscript/"
        ),
        RecommendedAddon(
            id = "addon@darkreader.org",
            name = "Dark Reader",
            summary = "Eye-friendly dark theme for every website with contrast controls.",
            xpiUrl = "https://addons.mozilla.org/firefox/downloads/latest/darkreader/latest.xpi",
            amoUrl = "https://addons.mozilla.org/android/addon/darkreader/"
        )
    )

    fun auditFromUri(context: Context, uri: Uri, displayName: String): Result<ExtensionAuditReport> {
        return runCatching {
            val manifestText = if (displayName.endsWith(".xpi", ignoreCase = true) ||
                displayName.endsWith(".zip", ignoreCase = true)
            ) {
                extractManifestFromZip(context, uri)
            } else {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).readText()
                } ?: error("Unable to open selected file.")
            }
            auditManifestJson(manifestText, displayName, uri.toString())
        }
    }

    private fun extractManifestFromZip(context: Context, uri: Uri): String {
        context.contentResolver.openInputStream(uri)?.use { raw ->
            ZipInputStream(raw).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory && entry.name.equals("manifest.json", ignoreCase = true)) {
                        return zis.bufferedReader(Charsets.UTF_8).readText()
                    }
                    entry = zis.nextEntry
                }
            }
        }
        error("manifest.json not found inside package archive.")
    }

    fun auditManifestJson(jsonText: String, sourceLabel: String, installUri: String? = null): ExtensionAuditReport {
        val root = JSONObject(jsonText)
        val name = root.optString("name", "Unnamed Extension")
        val version = root.optString("version", "0.0.0")
        val mv = root.optInt("manifest_version", 2)

        val permissions = mutableListOf<String>()
        listOf("permissions", "host_permissions", "optional_permissions").forEach { key ->
            val arr = root.optJSONArray(key) ?: return@forEach
            for (i in 0 until arr.length()) {
                val p = arr.optString(i)
                if (p.isNotBlank() && p !in permissions) permissions.add(p)
            }
        }

        val highRisk = permissions.filter { p ->
            HIGH_RISK.contains(p) || p == "*://*/*" || p.startsWith("http://*/*") || p.startsWith("https://*/*")
        }
        val medRisk = permissions.filter { MEDIUM_RISK.contains(it) }
        val risk = when {
            highRisk.isNotEmpty() -> PermissionRisk.HIGH
            medRisk.isNotEmpty() -> PermissionRisk.MEDIUM
            else -> PermissionRisk.LOW
        }

        val geckoObj = root.optJSONObject("browser_specific_settings")?.optJSONObject("gecko")
            ?: root.optJSONObject("applications")?.optJSONObject("gecko")
        val geckoId = geckoObj?.optString("id")?.takeIf { it.isNotBlank() }

        val warnings = mutableListOf<String>()
        var compatible = true
        if (mv !in listOf(2, 3)) {
            warnings.add("Unsupported manifest_version: $mv (expected 2 or 3).")
            compatible = false
        }
        val bg = root.optJSONObject("background")
        if (mv == 3 && bg != null && bg.has("service_worker") && !bg.has("scripts")) {
            warnings.add("MV3 uses background.service_worker without background.scripts fallback for Firefox/GeckoView.")
        }
        if (geckoId == null) {
            warnings.add("Missing browser_specific_settings.gecko.id — required for signed GeckoView/AMO installs.")
        }
        if (permissions.contains("chrome.sidePanel") || root.has("side_panel")) {
            warnings.add("Chrome side_panel API is not natively supported on GeckoView; use popup/sidebar_action.")
        }
        if (highRisk.isNotEmpty()) {
            warnings.add("Requests sensitive host/blocking permissions: ${highRisk.joinToString(", ")}")
        }

        return ExtensionAuditReport(
            sourceLabel = sourceLabel,
            name = name,
            version = version,
            manifestVersion = mv,
            geckoId = geckoId,
            permissions = permissions,
            highRiskPermissions = highRisk,
            risk = risk,
            warnings = warnings,
            isGeckoCompatible = compatible,
            installUri = installUri
        )
    }
}
