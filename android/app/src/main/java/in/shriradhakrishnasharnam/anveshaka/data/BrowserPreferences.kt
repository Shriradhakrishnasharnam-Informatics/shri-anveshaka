/*
 * Shriradhakrishnasharnam Informatics — Shri Software Ecosystem
 * Copyright (C) 2026 B. R. Shriradhakrishnasharnam / Shriradhakrishnasharnam Informatics
 *
 * SPDX-License-Identifier: AGPL-3.0-or-later
 * See LICENSE for full AGPLv3 terms and NOTICE for trademark & commercial licensing.
 */

package `in`.shriradhakrishnasharnam.anveshaka.data

import android.content.Context
import android.content.SharedPreferences
import `in`.shriradhakrishnasharnam.anveshaka.model.DohMode
import `in`.shriradhakrishnasharnam.anveshaka.model.SearchEngine
import `in`.shriradhakrishnasharnam.anveshaka.model.ThemeMode

class BrowserPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("shri_anveshaka_prefs", Context.MODE_PRIVATE)

    var searchEngine: SearchEngine
        get() = runCatching {
            SearchEngine.valueOf(prefs.getString("search_engine", SearchEngine.DUCKDUCKGO.name)!!)
        }.getOrDefault(SearchEngine.DUCKDUCKGO)
        set(value) = prefs.edit().putString("search_engine", value.name).apply()

    var customSearchUrl: String
        get() = prefs.getString("custom_search_url", "https://duckduckgo.com/?q=%s") ?: "https://duckduckgo.com/?q=%s"
        set(value) = prefs.edit().putString("custom_search_url", value.trim()).apply()

    var etpStrict: Boolean
        get() = prefs.getBoolean("etp_strict", true)
        set(value) = prefs.edit().putBoolean("etp_strict", value).apply()

    var httpsOnly: Boolean
        get() = prefs.getBoolean("https_only", true)
        set(value) = prefs.edit().putBoolean("https_only", value).apply()

    var dohMode: DohMode
        get() = runCatching {
            DohMode.valueOf(prefs.getString("doh_mode", DohMode.CLOUDFLARE.name)!!)
        }.getOrDefault(DohMode.CLOUDFLARE)
        set(value) = prefs.edit().putString("doh_mode", value.name).apply()

    var webrtcHardening: Boolean
        get() = prefs.getBoolean("webrtc_hardening", true)
        set(value) = prefs.edit().putBoolean("webrtc_hardening", value).apply()

    var defaultDesktopMode: Boolean
        get() = prefs.getBoolean("default_desktop_mode", false)
        set(value) = prefs.edit().putBoolean("default_desktop_mode", value).apply()

    var remoteDebugging: Boolean
        get() = prefs.getBoolean("remote_debugging", false)
        set(value) = prefs.edit().putBoolean("remote_debugging", value).apply()

    var grayscaleMode: Boolean
        get() = prefs.getBoolean("grayscale_mode", false)
        set(value) = prefs.edit().putBoolean("grayscale_mode", value).apply()

    var themeMode: ThemeMode
        get() = runCatching {
            ThemeMode.valueOf(prefs.getString("theme_mode", ThemeMode.SYSTEM.name)!!)
        }.getOrDefault(ThemeMode.SYSTEM)
        set(value) = prefs.edit().putString("theme_mode", value.name).apply()

    var languageTag: String
        get() = prefs.getString("language_tag", "en") ?: "en"
        set(value) = prefs.edit().putString("language_tag", value).apply()

    fun getSitePermission(origin: String, kind: String): Boolean? {
        val key = "perm_${origin}_${kind}"
        return if (prefs.contains(key)) prefs.getBoolean(key, false) else null
    }

    fun setSitePermission(origin: String, kind: String, granted: Boolean) {
        prefs.edit().putBoolean("perm_${origin}_${kind}", granted).apply()
    }

    fun clearSitePermissions() {
        val editor = prefs.edit()
        prefs.all.keys.filter { it.startsWith("perm_") }.forEach { editor.remove(it) }
        editor.apply()
    }
}
