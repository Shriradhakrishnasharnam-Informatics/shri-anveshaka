/*
 * Shriradhakrishnasharnam Informatics — Shri Software Ecosystem
 * Copyright (C) 2026 B. R. Shriradhakrishnasharnam / Shriradhakrishnasharnam Informatics
 *
 * SPDX-License-Identifier: AGPL-3.0-or-later
 * See LICENSE for full AGPLv3 terms and NOTICE for trademark & commercial licensing.
 */

package `in`.shriradhakrishnasharnam.anveshaka

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import `in`.shriradhakrishnasharnam.anveshaka.engine.BrowserViewModel
import `in`.shriradhakrishnasharnam.anveshaka.ui.BrowserShell
import `in`.shriradhakrishnasharnam.anveshaka.ui.theme.ShriAnveshakaTheme

class MainActivity : AppCompatActivity() {

    private val viewModel: BrowserViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            val state by viewModel.state.collectAsState()

            val exportLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument("application/json")
            ) { uri: Uri? ->
                if (uri != null) {
                    runCatching {
                        contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(viewModel.exportBookmarksJson().toByteArray(Charsets.UTF_8))
                        }
                    }
                }
            }

            val importLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri: Uri? ->
                if (uri != null) {
                    runCatching {
                        contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    }.getOrNull()?.let { raw ->
                        viewModel.importBookmarksJson(raw)
                    }
                }
            }

            val extensionPicker = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri: Uri? ->
                if (uri != null) {
                    val name = queryDisplayName(uri) ?: "extension.xpi"
                    viewModel.auditLocalExtensionUri(uri, name)
                }
            }

            BackHandler(enabled = state.activeTab?.canGoBack == true || state.showExtensionsScreen || state.showTabDrawer || state.showDevTools) {
                when {
                    state.showExtensionsScreen -> viewModel.setExtensionsVisible(false)
                    state.showTabDrawer -> viewModel.setTabDrawerVisible(false)
                    state.showDevTools -> viewModel.toggleDevTools()
                    else -> viewModel.goBack()
                }
            }

            ShriAnveshakaTheme(themeMode = state.themeMode, grayscale = state.grayscaleMode) {
                BrowserShell(
                    viewModel = viewModel,
                    state = state,
                    onExportBookmarks = { exportLauncher.launch("shri_anveshaka_bookmarks.json") },
                    onImportBookmarks = { importLauncher.launch(arrayOf("application/json", "text/plain")) },
                    onPickLocalExtension = { extensionPicker.launch(arrayOf("*/*")) }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            val data = intent.dataString
            if (!data.isNullOrBlank() && (data.startsWith("http://") || data.startsWith("https://"))) {
                viewModel.openNewTab(data)
            }
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return cursor.getString(idx)
            }
        }
        return uri.lastPathSegment
    }
}
