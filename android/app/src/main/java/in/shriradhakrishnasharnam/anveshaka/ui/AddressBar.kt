/*
 * Shriradhakrishnasharnam Informatics — Shri Software Ecosystem
 * Copyright (C) 2026 B. R. Shriradhakrishnasharnam / Shriradhakrishnasharnam Informatics
 *
 * SPDX-License-Identifier: AGPL-3.0-or-later
 * See LICENSE for full AGPLv3 terms and NOTICE for trademark & commercial licensing.
 */

package `in`.shriradhakrishnasharnam.anveshaka.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.shriradhakrishnasharnam.anveshaka.R
import `in`.shriradhakrishnasharnam.anveshaka.model.BrowserTab

@Composable
fun AddressToolbar(
    activeTab: BrowserTab?,
    tabCount: Int,
    omniboxText: String,
    isBookmarked: Boolean,
    devToolsOpen: Boolean,
    isTablet: Boolean,
    onOmniboxChange: (String) -> Unit,
    onSubmit: (String) -> Unit,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onReloadOrStop: () -> Unit,
    onToggleTabs: () -> Unit,
    onToggleDevTools: () -> Unit,
    onPurge: () -> Unit,
    onOpenMenu: () -> Unit,
    menuContent: @Composable ColumnScope.() -> Unit,
    showMenu: Boolean,
    onDismissMenu: () -> Unit
) {
    Surface(
        tonalElevation = 3.dp,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            if (activeTab?.isLoading == true && activeTab.progress in 1..99) {
                LinearProgressIndicator(
                    progress = { activeTab.progress / 100f },
                    modifier = Modifier.fillMaxWidth().height(2.5.dp),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (isTablet) {
                    IconButton(onClick = onBack, enabled = activeTab?.canGoBack == true) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                    IconButton(onClick = onForward, enabled = activeTab?.canGoForward == true) {
                        Icon(Icons.Rounded.ArrowForward, contentDescription = stringResource(R.string.action_forward))
                    }
                    IconButton(onClick = onReloadOrStop) {
                        Icon(
                            if (activeTab?.isLoading == true) Icons.Rounded.Close else Icons.Rounded.Refresh,
                            contentDescription = stringResource(
                                if (activeTab?.isLoading == true) R.string.action_stop else R.string.action_reload
                            )
                        )
                    }
                }

                // Smart Omnibox
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), RoundedCornerShape(22.dp))
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = when {
                            activeTab?.isHome == true -> Icons.Rounded.Search
                            activeTab?.isSecure == true -> Icons.Rounded.Lock
                            else -> Icons.Rounded.Public
                        },
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = if (activeTab?.isSecure == true) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (omniboxText.isEmpty()) {
                            Text(
                                text = stringResource(R.string.omnibox_hint),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                fontSize = 14.sp,
                                maxLines = 1
                            )
                        }
                        BasicTextField(
                            value = omniboxText,
                            onValueChange = onOmniboxChange,
                            singleLine = true,
                            textStyle = TextStyle(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 14.sp
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                            keyboardActions = KeyboardActions(onGo = { onSubmit(omniboxText) }),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (!isTablet && activeTab?.isHome == false) {
                        IconButton(onClick = onReloadOrStop, modifier = Modifier.size(28.dp)) {
                            Icon(
                                if (activeTab.isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.action_reload),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    if (isBookmarked) {
                        Icon(
                            Icons.Rounded.Bookmark,
                            contentDescription = stringResource(R.string.action_bookmarked),
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                // 1-Tap On-Device DevTools Button
                IconButton(onClick = onToggleDevTools) {
                    Icon(
                        Icons.Rounded.Code,
                        contentDescription = stringResource(R.string.action_devtools),
                        tint = if (devToolsOpen) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface
                    )
                }

                // 1-Tap Nuclear Session Purge Button
                IconButton(onClick = onPurge) {
                    Icon(
                        Icons.Rounded.LocalFireDepartment,
                        contentDescription = stringResource(R.string.action_purge),
                        tint = MaterialTheme.colorScheme.secondary
                    )
                }

                // Tab count button (phone layout primarily; also opens tab drawer on tablet)
                if (!isTablet) {
                    IconButton(onClick = onToggleTabs) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .border(1.8.dp, MaterialTheme.colorScheme.onSurface, RoundedCornerShape(6.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tabCount.coerceAtMost(99).toString(),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Box {
                    IconButton(onClick = onOpenMenu) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.action_menu))
                    }
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = onDismissMenu,
                        content = menuContent
                    )
                }
            }
        }
    }
}
