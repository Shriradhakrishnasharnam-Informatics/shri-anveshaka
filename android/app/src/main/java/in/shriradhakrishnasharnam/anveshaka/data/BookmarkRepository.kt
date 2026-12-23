/*
 * Shriradhakrishnasharnam Informatics — Shri Software Ecosystem
 * Copyright (C) 2026 B. R. Shriradhakrishnasharnam / Shriradhakrishnasharnam Informatics
 *
 * SPDX-License-Identifier: AGPL-3.0-or-later
 * See LICENSE for full AGPLv3 terms and NOTICE for trademark & commercial licensing.
 */

package `in`.shriradhakrishnasharnam.anveshaka.data

import android.content.Context
import `in`.shriradhakrishnasharnam.anveshaka.model.BookmarkItem
import `in`.shriradhakrishnasharnam.anveshaka.model.DownloadItem
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class BookmarkRepository(private val context: Context) {
    private val bookmarksFile: File get() = File(context.filesDir, "bookmarks.json")
    private val downloadsFile: File get() = File(context.filesDir, "downloads.json")

    fun loadBookmarks(): List<BookmarkItem> {
        if (!bookmarksFile.exists()) {
            return listOf(
                BookmarkItem(
                    title = "Shriradhakrishnasharnam Informatics",
                    url = "https://shriradhakrishnasharnam-informatics.github.io/"
                ),
                BookmarkItem(
                    title = "Shri Anveshaka Portal",
                    url = "https://shriradhakrishnasharnam-informatics.github.io/shri-anveshaka/"
                ),
                BookmarkItem(
                    title = "Mozilla Add-ons (Android)",
                    url = "https://addons.mozilla.org/android/"
                )
            )
        }
        return runCatching {
            val arr = JSONArray(bookmarksFile.readText())
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val url = obj.optString("url").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                BookmarkItem(
                    id = obj.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                    title = obj.optString("title").ifBlank { url },
                    url = url,
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveBookmarks(items: List<BookmarkItem>) {
        bookmarksFile.writeText(toJson(items))
    }

    fun toJson(items: List<BookmarkItem>): String {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject()
                    .put("id", item.id)
                    .put("title", item.title)
                    .put("url", item.url)
                    .put("createdAt", item.createdAt)
            )
        }
        return arr.toString(2)
    }

    fun parseJson(raw: String): List<BookmarkItem> {
        val arr = JSONArray(raw.trim())
        return (0 until arr.length()).mapNotNull { i ->
            val obj = arr.optJSONObject(i) ?: return@mapNotNull null
            val url = obj.optString("url").takeIf { it.startsWith("http://") || it.startsWith("https://") }
                ?: return@mapNotNull null
            BookmarkItem(
                title = obj.optString("title").ifBlank { url },
                url = url,
                createdAt = obj.optLong("createdAt", System.currentTimeMillis())
            )
        }
    }

    fun loadDownloads(): List<DownloadItem> {
        if (!downloadsFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(downloadsFile.readText())
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                DownloadItem(
                    id = obj.optString("id"),
                    fileName = obj.optString("fileName"),
                    url = obj.optString("url"),
                    localPath = obj.optString("localPath"),
                    status = obj.optString("status"),
                    sizeBytes = obj.optLong("sizeBytes", 0L),
                    timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveDownloads(items: List<DownloadItem>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject()
                    .put("id", item.id)
                    .put("fileName", item.fileName)
                    .put("url", item.url)
                    .put("localPath", item.localPath)
                    .put("status", item.status)
                    .put("sizeBytes", item.sizeBytes)
                    .put("timestamp", item.timestamp)
            )
        }
        downloadsFile.writeText(arr.toString(2))
    }
}
