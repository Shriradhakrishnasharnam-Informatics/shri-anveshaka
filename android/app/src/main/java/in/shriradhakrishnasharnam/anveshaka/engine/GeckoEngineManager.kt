/*
 * Shriradhakrishnasharnam Informatics — Shri Software Ecosystem
 * Copyright (C) 2026 B. R. Shriradhakrishnasharnam / Shriradhakrishnasharnam Informatics
 *
 * SPDX-License-Identifier: AGPL-3.0-or-later
 * See LICENSE for full AGPLv3 terms and NOTICE for trademark & commercial licensing.
 */

package `in`.shriradhakrishnasharnam.anveshaka.engine

import android.content.Context
import `in`.shriradhakrishnasharnam.anveshaka.data.BrowserPreferences
import `in`.shriradhakrishnasharnam.anveshaka.model.DohMode
import `in`.shriradhakrishnasharnam.anveshaka.model.InstalledExtensionInfo
import org.json.JSONObject
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.StorageController
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebExtensionController

class GeckoEngineManager(
    context: Context,
    private val prefs: BrowserPreferences,
    private val onDevToolsMessage: (JSONObject) -> Unit
) {
    val runtime: GeckoRuntime
    private var devToolsPort: WebExtension.Port? = null
    private val loadedExtensions = mutableMapOf<String, WebExtension>()

    init {
        val cbSettings = ContentBlocking.Settings.Builder()
            .antiTracking(
                if (prefs.etpStrict) ContentBlocking.AntiTracking.STRICT
                else ContentBlocking.AntiTracking.DEFAULT
            )
            .enhancedTrackingProtectionLevel(
                if (prefs.etpStrict) ContentBlocking.EtpLevel.STRICT
                else ContentBlocking.EtpLevel.DEFAULT
            )
            .cookieBehavior(
                if (prefs.webrtcHardening) ContentBlocking.CookieBehavior.ACCEPT_NON_TRACKERS
                else ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY
            )
            .safeBrowsing(ContentBlocking.SafeBrowsing.NONE) // Zero external telemetry beacons
            .build()

        val settings = GeckoRuntimeSettings.Builder()
            .javaScriptEnabled(true)
            .consoleOutput(false)
            .remoteDebuggingEnabled(prefs.remoteDebugging)
            .automaticFontSizeAdjustment(true)
            .contentBlocking(cbSettings)
            .allowInsecureConnections(
                if (prefs.httpsOnly) GeckoRuntimeSettings.HTTPS_ONLY
                else GeckoRuntimeSettings.ALLOW_ALL
            )
            .trustedRecursiveResolverMode(prefs.dohMode.trrMode)
            .apply {
                if (prefs.dohMode != DohMode.OFF && prefs.dohMode.uri.isNotBlank()) {
                    trustedRecursiveResolverUri(prefs.dohMode.uri)
                }
            }
            .build()

        runtime = GeckoRuntime.create(context.applicationContext, settings)
        installBuiltInDevToolsBridge()
    }

    private fun installBuiltInDevToolsBridge() {
        val messageDelegate = object : WebExtension.MessageDelegate {
            override fun onConnect(port: WebExtension.Port) {
                devToolsPort = port
                port.setDelegate(object : WebExtension.PortDelegate {
                    override fun onPortMessage(message: Any, port: WebExtension.Port) {
                        val json = when (message) {
                            is JSONObject -> message
                            is String -> runCatching { JSONObject(message) }.getOrNull()
                            else -> null
                        }
                        if (json != null) {
                            onDevToolsMessage(json)
                        }
                    }

                    override fun onDisconnect(port: WebExtension.Port) {
                        if (devToolsPort == port) devToolsPort = null
                    }
                })
            }
        }

        runtime.webExtensionController
            .ensureBuiltIn(
                "resource://android/assets/devtools_bridge/",
                DEVTOOLS_EXTENSION_ID
            )
            .accept { ext ->
                ext?.setMessageDelegate(messageDelegate, NATIVE_APP_NAME)
                if (ext != null) {
                    loadedExtensions[ext.id] = ext
                }
            }
    }

    fun sendDevToolsCommand(command: JSONObject) {
        runCatching {
            devToolsPort?.postMessage(command)
        }
    }

    fun createSession(desktopMode: Boolean, customUserAgent: String? = null): GeckoSession {
        val builder = GeckoSessionSettings.Builder()
            .useTrackingProtection(true)
            .userAgentMode(
                if (desktopMode) GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
                else GeckoSessionSettings.USER_AGENT_MODE_MOBILE
            )
            .viewportMode(
                if (desktopMode) GeckoSessionSettings.VIEWPORT_MODE_DESKTOP
                else GeckoSessionSettings.VIEWPORT_MODE_MOBILE
            )
        if (!customUserAgent.isNullOrBlank()) {
            builder.userAgentOverride(customUserAgent)
        }

        return GeckoSession(builder.build()).also { it.open(runtime) }
    }

    fun applyPrivacySettings() {
        runtime.settings.contentBlocking.setEnhancedTrackingProtectionLevel(
            if (prefs.etpStrict) ContentBlocking.EtpLevel.STRICT
            else ContentBlocking.EtpLevel.DEFAULT
        )
        runtime.settings.contentBlocking.setAntiTracking(
            if (prefs.etpStrict) ContentBlocking.AntiTracking.STRICT
            else ContentBlocking.AntiTracking.DEFAULT
        )
        runtime.settings.contentBlocking.setCookieBehavior(
            if (prefs.webrtcHardening) ContentBlocking.CookieBehavior.ACCEPT_NON_TRACKERS
            else ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY
        )
        runtime.settings.setAllowInsecureConnections(
            if (prefs.httpsOnly) GeckoRuntimeSettings.HTTPS_ONLY
            else GeckoRuntimeSettings.ALLOW_ALL
        )
        runtime.settings.setTrustedRecursiveResolverMode(prefs.dohMode.trrMode)
        if (prefs.dohMode != DohMode.OFF && prefs.dohMode.uri.isNotBlank()) {
            runtime.settings.setTrustedRecursiveResolverUri(prefs.dohMode.uri)
        }
        runtime.settings.setRemoteDebuggingEnabled(prefs.remoteDebugging)
    }

    fun setRemoteDebugging(enabled: Boolean) {
        prefs.remoteDebugging = enabled
        runtime.settings.setRemoteDebuggingEnabled(enabled)
    }

    fun purgeAllSiteData(onComplete: () -> Unit) {
        runtime.storageController
            .clearData(StorageController.ClearFlags.ALL)
            .then(
                {
                    onComplete()
                    GeckoResult.fromValue(null)
                },
                {
                    onComplete()
                    GeckoResult.fromValue(null)
                }
            )
    }

    fun listExtensions(onResult: (List<InstalledExtensionInfo>) -> Unit) {
        runtime.webExtensionController.list().accept(
            { list ->
                val result = (list ?: emptyList()).map { ext ->
                    loadedExtensions[ext.id] = ext
                    InstalledExtensionInfo(
                        id = ext.id,
                        name = ext.metaData.name ?: ext.id,
                        version = ext.metaData.version,
                        description = ext.metaData.description ?: "",
                        enabled = ext.metaData.enabled,
                        permissions = (ext.metaData.requiredPermissions.toList() + ext.metaData.requiredOrigins.toList()).distinct(),
                        isBuiltIn = ext.id == DEVTOOLS_EXTENSION_ID
                    )
                }
                onResult(result)
            },
            { onResult(emptyList()) }
        )
    }

    fun installExtensionFromUri(
        uri: String,
        onSuccess: (InstalledExtensionInfo) -> Unit,
        onError: (Throwable) -> Unit
    ) {
        runtime.webExtensionController.install(uri).accept(
            { ext ->
                if (ext != null) {
                    loadedExtensions[ext.id] = ext
                    onSuccess(
                        InstalledExtensionInfo(
                            id = ext.id,
                            name = ext.metaData.name ?: ext.id,
                            version = ext.metaData.version,
                            description = ext.metaData.description ?: "",
                            enabled = ext.metaData.enabled,
                            permissions = (ext.metaData.requiredPermissions.toList() + ext.metaData.requiredOrigins.toList()).distinct(),
                            isBuiltIn = false
                        )
                    )
                } else {
                    onError(IllegalStateException("WebExtension install returned null."))
                }
            },
            { err -> onError(err ?: IllegalStateException("Extension installation failed.")) }
        )
    }

    fun setExtensionEnabled(id: String, enabled: Boolean, onDone: () -> Unit) {
        val ext = loadedExtensions[id] ?: run { onDone(); return }
        val result = if (enabled) {
            runtime.webExtensionController.enable(ext, WebExtensionController.EnableSource.USER)
        } else {
            runtime.webExtensionController.disable(ext, WebExtensionController.EnableSource.USER)
        }
        result.accept(
            { updated ->
                if (updated != null) loadedExtensions[id] = updated
                onDone()
            },
            { onDone() }
        )
    }

    fun uninstallExtension(id: String, onDone: () -> Unit) {
        if (id == DEVTOOLS_EXTENSION_ID) {
            onDone()
            return
        }
        val ext = loadedExtensions[id] ?: run { onDone(); return }
        runtime.webExtensionController.uninstall(ext).accept(
            {
                loadedExtensions.remove(id)
                onDone()
            },
            { onDone() }
        )
    }

    companion object {
        const val DEVTOOLS_EXTENSION_ID = "devtools-bridge@anveshaka.shriradhakrishnasharnam.in"
        const val NATIVE_APP_NAME = "shri_devtools"
    }
}
