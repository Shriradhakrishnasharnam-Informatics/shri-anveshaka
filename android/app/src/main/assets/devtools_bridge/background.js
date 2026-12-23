/*
 * Shriradhakrishnasharnam Informatics — Shri Software Ecosystem
 * Copyright (C) 2026 B. R. Shriradhakrishnasharnam / Shriradhakrishnasharnam Informatics
 *
 * SPDX-License-Identifier: AGPL-3.0-or-later
 * See LICENSE for full AGPLv3 terms and NOTICE for trademark & commercial licensing.
 */

const NATIVE_APP = "shri_devtools";
let nativePort = null;
const tabPorts = new Set();

function connectNative() {
  try {
    nativePort = browser.runtime.connectNative(NATIVE_APP);
    nativePort.onMessage.addListener((msg) => {
      // Broadcast DevTools commands from Android UI to active tab content script
      browser.tabs.query({ active: true }).then((tabs) => {
        for (const tab of tabs) {
          browser.tabs.sendMessage(tab.id, msg).catch(() => {});
        }
      });
    });
    nativePort.onDisconnect.addListener(() => {
      nativePort = null;
    });
  } catch (e) {
    // Reconnect on next message
  }
}

connectNative();

browser.runtime.onMessage.addListener((msg, sender) => {
  if (!nativePort) {
    connectNative();
  }
  if (nativePort) {
    try {
      nativePort.postMessage({
        ...msg,
        tabUrl: sender && sender.url ? sender.url : ""
      });
    } catch (e) {
      nativePort = null;
    }
  }
  return false;
});
