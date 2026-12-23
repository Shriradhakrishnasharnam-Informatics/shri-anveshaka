/*
 * Shriradhakrishnasharnam Informatics — Shri Software Ecosystem
 * Copyright (C) 2026 B. R. Shriradhakrishnasharnam / Shriradhakrishnasharnam Informatics
 *
 * SPDX-License-Identifier: AGPL-3.0-or-later
 * See LICENSE for full AGPLv3 terms and NOTICE for trademark & commercial licensing.
 */

package `in`.shriradhakrishnasharnam.anveshaka.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import `in`.shriradhakrishnasharnam.anveshaka.R
import `in`.shriradhakrishnasharnam.anveshaka.model.PendingPermissionRequest
import `in`.shriradhakrishnasharnam.anveshaka.model.SitePermissionKind

@Composable
fun SitePermissionDialog(
    request: PendingPermissionRequest,
    onResolve: (remember: Boolean, granted: Boolean) -> Unit
) {
    var remember by remember(request) { mutableStateOf(true) }
    val kindLabel = when (request.kind) {
        SitePermissionKind.CAMERA -> stringResource(R.string.perm_camera)
        SitePermissionKind.MICROPHONE -> stringResource(R.string.perm_mic)
        SitePermissionKind.LOCATION -> stringResource(R.string.perm_location)
        SitePermissionKind.NOTIFICATIONS -> stringResource(R.string.perm_notifications)
        SitePermissionKind.CLIPBOARD -> stringResource(R.string.perm_clipboard)
        SitePermissionKind.AUTOPLAY -> stringResource(R.string.perm_autoplay)
    }

    AlertDialog(
        onDismissRequest = { onResolve(false, false) },
        icon = { Icon(Icons.Rounded.Security, contentDescription = null) },
        title = { Text(stringResource(R.string.perm_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(request.origin, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.perm_prompt_body, kindLabel))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = remember, onCheckedChange = { remember = it })
                    Text(stringResource(R.string.perm_remember))
                }
            }
        },
        confirmButton = {
            Button(onClick = { onResolve(remember, true) }) {
                Text(stringResource(R.string.action_allow))
            }
        },
        dismissButton = {
            OutlinedButton(onClick = { onResolve(remember, false) }) {
                Text(stringResource(R.string.action_deny))
            }
        }
    )
}
