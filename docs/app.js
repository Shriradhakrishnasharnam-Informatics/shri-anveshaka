/*
 * Shriradhakrishnasharnam Informatics — Shri Software Ecosystem
 * Copyright (C) 2026 B. R. Shriradhakrishnasharnam / Shriradhakrishnasharnam Informatics
 *
 * SPDX-License-Identifier: AGPL-3.0-or-later
 * See LICENSE for full AGPLv3 terms and NOTICE for trademark & commercial licensing.
 */

(function () {
  "use strict";

  const DB_NAME = "shri_anveshaka_toolkit";
  const DB_VERSION = 1;
  const STORE_SNIPPETS = "snippets";
  const PINNED_CHROMIUM = "159.0.8154.112";
  const RELEASES_API = "https://api.github.com/repos/Shriradhakrishnasharnam-Informatics/shri-anveshaka/releases/latest";

  let currentLang = localStorage.getItem("shri_anveshaka_lang") || "en";
  let currentTheme = localStorage.getItem("shri_anveshaka_theme") || "light";
  let dbPromise = null;

  const $ = (id) => document.getElementById(id);
  const t = (key) => (window.SHRI_I18N[currentLang] && window.SHRI_I18N[currentLang][key]) || window.SHRI_I18N.en[key] || key;

  function showToast(msg) {
    const el = $("toast");
    el.textContent = msg;
    el.classList.add("show");
    clearTimeout(showToast._timer);
    showToast._timer = setTimeout(() => el.classList.remove("show"), 2600);
  }

  function escapeHtml(str) {
    return String(str)
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;");
  }

  // IndexedDB helpers
  function openDb() {
    if (dbPromise) return dbPromise;
    dbPromise = new Promise((resolve, reject) => {
      const req = indexedDB.open(DB_NAME, DB_VERSION);
      req.onupgradeneeded = () => {
        const db = req.result;
        if (!db.objectStoreNames.contains(STORE_SNIPPETS)) {
          db.createObjectStore(STORE_SNIPPETS, { keyPath: "id" });
        }
      };
      req.onsuccess = () => resolve(req.result);
      req.onerror = () => reject(req.error);
    });
    return dbPromise;
  }

  async function dbGetAll() {
    const db = await openDb();
    return new Promise((resolve, reject) => {
      const tx = db.transaction(STORE_SNIPPETS, "readonly");
      const req = tx.objectStore(STORE_SNIPPETS).getAll();
      req.onsuccess = () => resolve(req.result || []);
      req.onerror = () => reject(req.error);
    });
  }

  async function dbPut(item) {
    const db = await openDb();
    return new Promise((resolve, reject) => {
      const tx = db.transaction(STORE_SNIPPETS, "readwrite");
      tx.objectStore(STORE_SNIPPETS).put(item);
      tx.oncomplete = () => resolve();
      tx.onerror = () => reject(tx.error);
    });
  }

  async function dbDelete(id) {
    const db = await openDb();
    return new Promise((resolve, reject) => {
      const tx = db.transaction(STORE_SNIPPETS, "readwrite");
      tx.objectStore(STORE_SNIPPETS).delete(id);
      tx.oncomplete = () => resolve();
      tx.onerror = () => reject(tx.error);
    });
  }

  // Localization & Theme (with native Classical Sanskrit Devanagari date/weekday)
  const SA_DAYS = ["रविवासरः", "सोमवासरः", "मङ्गलवासरः", "बुधवासरः", "गुरुवासरः", "शुक्रवासरः", "शनिवासरः"];
  const SA_MONTHS = ["जनवरी", "फरवरी", "मार्च", "अप्रैल", "मई", "जून", "जुलाई", "अगस्त", "सितम्बर", "अक्तूबर", "नवम्बर", "दिसम्बर"];
  const toDevanagariDigits = (val) => String(val).replace(/\d/g, (d) => "०१२३४५६७८९"[Number(d)]);

  function updateLocalizedDate() {
    const now = new Date();
    if (currentLang === "sa") {
      $("localizedDate").textContent = `${SA_DAYS[now.getDay()]}, ${toDevanagariDigits(now.getDate())} ${SA_MONTHS[now.getMonth()]} ${toDevanagariDigits(now.getFullYear())}`;
      return;
    }
    const loc = t("locale");
    try {
      $("localizedDate").textContent = new Intl.DateTimeFormat(loc, {
        weekday: "long",
        day: "numeric",
        month: "long",
        year: "numeric"
      }).format(now);
    } catch (_) {
      $("localizedDate").textContent = now.toDateString();
    }
  }

  function applyLanguage(lang) {
    currentLang = window.SHRI_I18N[lang] ? lang : "en";
    localStorage.setItem("shri_anveshaka_lang", currentLang);
    document.documentElement.lang = currentLang;

    document.querySelectorAll("[data-i18n]").forEach((el) => {
      el.textContent = t(el.getAttribute("data-i18n"));
    });
    document.querySelectorAll("[data-i18n-placeholder]").forEach((el) => {
      el.placeholder = t(el.getAttribute("data-i18n-placeholder"));
    });
    document.querySelectorAll("[data-lang]").forEach((btn) => {
      btn.classList.toggle("active", btn.getAttribute("data-lang") === currentLang);
    });
    updateLocalizedDate();
    renderSnippets();
    runPrivacyCheck();
    if (lastReleaseState === "offline") {
      $("releaseStatusBox").textContent = t("releaseOffline");
    }
  }

  function applyTheme(theme) {
    currentTheme = ["light", "dark", "grayscale"].includes(theme) ? theme : "light";
    localStorage.setItem("shri_anveshaka_theme", currentTheme);
    document.documentElement.setAttribute("data-theme", currentTheme);
    document.querySelectorAll("[data-theme-btn]").forEach((btn) => {
      btn.classList.toggle("active", btn.getAttribute("data-theme-btn") === currentTheme);
    });
  }

  // Live GitHub Releases Status Card
  let lastReleaseState = "loading";
  async function loadLatestRelease() {
    const box = $("releaseStatusBox");
    const apkLink = $("latestApkLink");
    try {
      const resp = await fetch(RELEASES_API, { headers: { Accept: "application/vnd.github+json" } });
      if (!resp.ok) throw new Error(`HTTP ${resp.status}`);
      const data = await resp.json();
      const assets = Array.isArray(data.assets) ? data.assets : [];
      const apkAsset = assets.find((a) => a.name && a.name.endsWith(".apk"));
      const sumAsset = assets.find((a) => a.name === "SHA256SUMS.txt");
      lastReleaseState = "ok";
      box.className = "status-box status-ok";
      const lines = [
        `Tag: ${escapeHtml(data.tag_name || "unknown")}`,
        `Published: ${escapeHtml(data.published_at ? new Date(data.published_at).toLocaleString(t("locale")) : "—")}`,
        apkAsset ? `APK: ${escapeHtml(apkAsset.name)} (${Math.round((apkAsset.size || 0) / (1024 * 1024))} MB)` : `APK: see release page`
      ];
      let html = lines.join("\n");
      if (apkAsset && apkAsset.browser_download_url) {
        apkLink.href = apkAsset.browser_download_url;
        html += `\n<a href="${escapeHtml(apkAsset.browser_download_url)}" target="_blank" rel="noopener">${escapeHtml(apkAsset.name)}</a>`;
      }
      if (sumAsset && sumAsset.browser_download_url) {
        html += `  |  <a href="${escapeHtml(sumAsset.browser_download_url)}" target="_blank" rel="noopener">${escapeHtml(t("releaseChecksumLink"))}</a>`;
      }
      box.innerHTML = html;
    } catch (_) {
      lastReleaseState = "offline";
      box.className = "status-box";
      box.textContent = t("releaseOffline");
    }
  }

  // Tabs
  document.querySelectorAll(".nav-tab").forEach((btn) => {
    btn.addEventListener("click", () => {
      const target = btn.getAttribute("data-tab");
      document.querySelectorAll(".nav-tab").forEach((b) => b.classList.toggle("active", b === btn));
      document.querySelectorAll(".panel").forEach((p) => p.classList.toggle("active", p.id === `panel-${target}`));
    });
  });

  document.querySelectorAll("[data-lang]").forEach((btn) => {
    btn.addEventListener("click", () => applyLanguage(btn.getAttribute("data-lang")));
  });

  document.querySelectorAll("[data-theme-btn]").forEach((btn) => {
    btn.addEventListener("click", () => applyTheme(btn.getAttribute("data-theme-btn")));
  });

  // Local SHA-256 APK Verifier
  let lastComputedHash = "";
  function compareHash() {
    const box = $("hashResultBox");
    const expected = $("expectedHashInput").value.trim().toLowerCase().split(/\s+/)[0];
    if (!lastComputedHash) {
      box.className = "status-box";
      box.textContent = t("hashPending");
      return;
    }
    if (!expected) {
      box.className = "status-box";
      box.textContent = `${t("computedHashLabel")}: ${lastComputedHash}`;
      return;
    }
    if (lastComputedHash === expected) {
      box.className = "status-box status-ok";
      box.textContent = `${t("hashMatch")}\n${lastComputedHash}`;
    } else {
      box.className = "status-box status-err";
      box.textContent = `${t("hashMismatch")}\nComputed: ${lastComputedHash}\nExpected: ${expected}`;
    }
  }

  $("apkFileInput").addEventListener("change", async (e) => {
    const file = e.target.files && e.target.files[0];
    if (!file) return;
    $("hashResultBox").className = "status-box";
    $("hashResultBox").textContent = "Computing SHA-256…";
    try {
      const buf = await file.arrayBuffer();
      const digest = await crypto.subtle.digest("SHA-256", buf);
      lastComputedHash = Array.from(new Uint8Array(digest))
        .map((b) => b.toString(16).padStart(2, "0"))
        .join("");
      compareHash();
    } catch (err) {
      $("hashResultBox").className = "status-box status-err";
      $("hashResultBox").textContent = String(err);
    }
  });
  $("expectedHashInput").addEventListener("input", compareHash);

  // Playground + Sandboxed Console
  function runPlayground() {
    const html = $("pgHtml").value;
    const css = $("pgCss").value;
    const js = $("pgJs").value;
    const consoleBridge = `
      <script>
        (function(){
          const send = (level, args) => {
            parent.postMessage({ __shriPg: true, level, text: args.map(a => {
              try { return typeof a === "object" ? JSON.stringify(a) : String(a); } catch(_) { return String(a); }
            }).join(" ") }, "*");
          };
          ["log","info","warn","error"].forEach(l => {
            const orig = console[l];
            console[l] = function(...args){ send(l, args); orig && orig.apply(console, args); };
          });
          window.addEventListener("error", e => send("error", [e.message]));
        })();
      <\/script>
    `;
    const safeJs = js.replace(/<\/script>/gi, "<\\/script>");
    $("pgPreview").srcdoc = `<!DOCTYPE html><html><head><meta charset="utf-8"><style>${css}</style>${consoleBridge}</head><body>${html}<script>${safeJs}<\/script></body></html>`;
  }

  window.addEventListener("message", (ev) => {
    if (ev.data && ev.data.__shriPg) {
      const div = document.createElement("div");
      div.className = `log-${ev.data.level}`;
      div.textContent = `[${ev.data.level.toUpperCase()}] ${ev.data.text}`;
      $("pgConsole").appendChild(div);
      $("pgConsole").scrollTop = $("pgConsole").scrollHeight;
    }
  });

  $("pgRunBtn").addEventListener("click", runPlayground);
  $("pgClearBtn").addEventListener("click", () => { $("pgConsole").innerHTML = ""; });

  async function renderSnippets() {
    const list = $("snippetList");
    try {
      const items = await dbGetAll();
      if (!items.length) {
        list.innerHTML = `<div class="status-box">${escapeHtml(t("pgEmptySnippets"))}</div>`;
        return;
      }
      list.innerHTML = "";
      items.sort((a, b) => b.updatedAt - a.updatedAt).forEach((item) => {
        const row = document.createElement("div");
        row.className = "snippet-item";
        row.innerHTML = `
          <div><strong>${escapeHtml(item.name)}</strong><br><small>${new Date(item.updatedAt).toLocaleString(t("locale"))}</small></div>
          <div style="display:flex;gap:6px">
            <button class="btn" type="button" data-load="${item.id}">${escapeHtml(t("pgLoad"))}</button>
            <button class="btn" type="button" data-del="${item.id}">${escapeHtml(t("pgDelete"))}</button>
          </div>`;
        row.querySelector(`[data-load="${item.id}"]`).addEventListener("click", () => {
          $("pgHtml").value = item.html;
          $("pgCss").value = item.css;
          $("pgJs").value = item.js;
          $("snippetNameInput").value = item.name;
          runPlayground();
        });
        row.querySelector(`[data-del="${item.id}"]`).addEventListener("click", async () => {
          await dbDelete(item.id);
          showToast(t("toastDeleted"));
          renderSnippets();
        });
        list.appendChild(row);
      });
    } catch (_) {}
  }

  $("pgSaveBtn").addEventListener("click", async () => {
    const name = $("snippetNameInput").value.trim() || "Untitled Snippet";
    await dbPut({
      id: `snip_${Date.now()}`,
      name,
      html: $("pgHtml").value,
      css: $("pgCss").value,
      js: $("pgJs").value,
      updatedAt: Date.now()
    });
    showToast(t("toastSaved"));
    renderSnippets();
  });

  // Export / Import JSON Backup
  $("btnExportBackup").addEventListener("click", async () => {
    const snippets = await dbGetAll();
    const payload = {
      app: "shri-anveshaka-pwa",
      engine: "chromium-desktop-android",
      exportedAt: new Date().toISOString(),
      lang: currentLang,
      theme: currentTheme,
      snippets
    };
    const blob = new Blob([JSON.stringify(payload, null, 2)], { type: "application/json" });
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = "shri-anveshaka-backup.json";
    a.click();
    URL.revokeObjectURL(url);
    showToast(t("toastExported"));
  });

  $("btnImportBackup").addEventListener("click", () => $("importFileInput").click());
  $("importFileInput").addEventListener("change", async (e) => {
    const file = e.target.files && e.target.files[0];
    if (!file) return;
    try {
      const data = JSON.parse(await file.text());
      if (Array.isArray(data.snippets)) {
        for (const s of data.snippets) {
          if (s && s.id) await dbPut(s);
        }
      }
      if (data.lang) applyLanguage(data.lang);
      if (data.theme) applyTheme(data.theme);
      renderSnippets();
      showToast(t("toastImported"));
    } catch (_) {
      showToast(t("toastImportErr"));
    }
    e.target.value = "";
  });

  // Offline Chrome / Edge Store ID -> Direct .crx URL Resolver
  function resolveCrxUrl() {
    const raw = $("crxInput").value.trim();
    const out = $("crxOutput");
    if (!raw) {
      out.className = "status-box";
      out.textContent = "Paste a Chrome Web Store URL, Edge Add-ons URL, or 32-character ID ([a-p]{32}).";
      return;
    }
    const idMatch = raw.match(/\b([a-p]{32})\b/);
    if (!idMatch) {
      out.className = "status-box status-err";
      out.textContent = "No valid 32-character extension ID ([a-p]{32}) found in input.";
      return;
    }
    const id = idMatch[1];
    const isEdge = /microsoftedge\.microsoft\.com|edge\.microsoft\.com/i.test(raw);
    const chromeUrl = `https://clients2.google.com/service/update2/crx?response=redirect&prodversion=${PINNED_CHROMIUM}&acceptformat=crx2,crx3&x=id%3D${id}%26uc`;
    const edgeUrl = `https://edge.microsoft.com/extensionwebstorebase/v1/crx?response=redirect&x=id%3D${id}%26installsource%3Dondemand%26uc`;
    out.className = "status-box status-ok";
    out.innerHTML =
      `<strong>Extension ID:</strong> <code>${escapeHtml(id)}</code>\n` +
      `<strong>Detected Store:</strong> ${isEdge ? "Microsoft Edge Add-ons" : "Chrome Web Store"}\n\n` +
      `<strong>${isEdge ? "Primary (Edge .crx)" : "Primary (Chrome .crx)"}:</strong>\n` +
      `<a href="${escapeHtml(isEdge ? edgeUrl : chromeUrl)}" target="_blank" rel="noopener">${escapeHtml(isEdge ? edgeUrl : chromeUrl)}</a>\n\n` +
      `<strong>Alternate Mirror:</strong>\n` +
      `<a href="${escapeHtml(isEdge ? chromeUrl : edgeUrl)}" target="_blank" rel="noopener">${escapeHtml(isEdge ? chromeUrl : edgeUrl)}</a>`;
  }

  $("crxResolveBtn").addEventListener("click", resolveCrxUrl);
  $("crxSampleChromeBtn").addEventListener("click", () => {
    $("crxInput").value = "cjpalhdlnbpafiamejdnhcphjbkeiagm";
    resolveCrxUrl();
  });
  $("crxSampleEdgeBtn").addEventListener("click", () => {
    $("crxInput").value = "https://microsoftedge.microsoft.com/addons/detail/ublock-origin/odfafepnkmbhccpbejgmiehpchacaeak";
    resolveCrxUrl();
  });

  // Cross-Store WebExtension manifest.json Validator
  const HIGH_RISK_PERMS = new Set([
    "<all_urls>", "webRequestBlocking", "debugger", "nativeMessaging",
    "proxy", "cookies", "browsingData", "management", "privacy"
  ]);

  function validateManifest() {
    const reportBox = $("valReport");
    const raw = $("valInput").value.trim();
    if (!raw) {
      reportBox.className = "status-box";
      reportBox.textContent = "Paste or upload manifest.json to inspect.";
      return;
    }
    let obj;
    try {
      obj = JSON.parse(raw);
    } catch (err) {
      reportBox.className = "status-box status-err";
      reportBox.textContent = `${t("valCompatFail")}: Invalid JSON — ${err.message}`;
      return;
    }

    const mv = obj.manifest_version;
    const perms = []
      .concat(Array.isArray(obj.permissions) ? obj.permissions : [])
      .concat(Array.isArray(obj.host_permissions) ? obj.host_permissions : [])
      .concat(Array.isArray(obj.optional_permissions) ? obj.optional_permissions : []);
    const uniquePerms = [...new Set(perms)];
    const highRisk = uniquePerms.filter(
      (p) => HIGH_RISK_PERMS.has(p) || p === "*://*/*" || /^https?:\/\/\*\/\*/.test(p)
    );
    const warnings = [];
    const errors = [];

    if (![2, 3].includes(mv)) errors.push(`Invalid manifest_version: ${mv} (expected 2 or 3).`);
    if (!obj.name || !obj.version) errors.push("Missing required fields: name and/or version.");
    if (mv === 2) {
      warnings.push("Manifest V2 is deprecated on Chrome Web Store; works sideloaded via .crx/.zip/unpacked on Shri Anveshaka.");
    }
    if (mv === 3 && obj.background?.scripts && !obj.background?.service_worker) {
      warnings.push("MV3 defines background.scripts without background.service_worker required by Chrome & Edge stores.");
    }
    if (obj.chrome_url_overrides) {
      warnings.push("Overrides default Chrome pages (newtab/history/bookmarks) — verify expected UX on mobile.");
    }
    if (highRisk.length) {
      warnings.push(`Sensitive permissions detected: ${highRisk.join(", ")}`);
    }

    const status = errors.length ? t("valCompatFail") : warnings.length ? t("valCompatWarn") : t("valCompatOk");
    const risk = highRisk.length ? t("valRiskHigh") : uniquePerms.length > 3 ? t("valRiskMed") : t("valRiskLow");

    reportBox.className = `status-box ${errors.length ? "status-err" : warnings.length ? "status-warn" : "status-ok"}`;
    reportBox.innerHTML =
      `<strong>${escapeHtml(t("valResult"))}: ${escapeHtml(status)}</strong>\n` +
      `Name: ${escapeHtml(obj.name || "—")} | Version: ${escapeHtml(obj.version || "—")} | MV${escapeHtml(mv || "?")} | Risk: <strong>${escapeHtml(risk)}</strong>\n` +
      `Chrome Web Store: ${mv === 3 && !errors.length ? "Ready" : "Check warnings"} | Edge Add-ons: ${mv === 3 && !errors.length ? "Ready" : "Check warnings"}\n` +
      `Permissions (${uniquePerms.length}): <code>${escapeHtml(uniquePerms.join(", ") || "none")}</code>` +
      (errors.length ? `\n\nErrors:\n- ${errors.map(escapeHtml).join("\n- ")}` : "") +
      (warnings.length ? `\n\nWarnings:\n- ${warnings.map(escapeHtml).join("\n- ")}` : "");
  }

  $("valRunBtn").addEventListener("click", validateManifest);
  $("valSampleBtn").addEventListener("click", () => {
    $("valInput").value = JSON.stringify({
      manifest_version: 3,
      name: "Shri DevTools Helper",
      version: "1.2.0",
      description: "Cross-store MV3 extension for Chrome Web Store, Edge Add-ons, and Chromium Desktop-Android.",
      background: {
        service_worker: "sw.js"
      },
      action: {
        default_title: "Inspect"
      },
      permissions: ["storage", "activeTab"],
      host_permissions: ["https://example.org/*"]
    }, null, 2);
    validateManifest();
  });
  $("valFileInput").addEventListener("change", async (e) => {
    const f = e.target.files && e.target.files[0];
    if (!f) return;
    $("valInput").value = await f.text();
    validateManifest();
  });

  // Utilities: URL Parser
  $("btnUrlParse").addEventListener("click", () => {
    try {
      const u = new URL($("urlInput").value.trim());
      const params = Array.from(u.searchParams.entries()).map(([k, v]) => `  ${k} = ${v}`).join("\n");
      $("urlOutput").className = "status-box status-ok";
      $("urlOutput").textContent = `origin:   ${u.origin}\nprotocol: ${u.protocol}\nhost:     ${u.host}\npath:     ${u.pathname}\nhash:     ${u.hash}\nparams:\n${params || "  (none)"}`;
    } catch (e) {
      $("urlOutput").className = "status-box status-err";
      $("urlOutput").textContent = e.message;
    }
  });
  $("btnUrlEnc").addEventListener("click", () => {
    $("urlOutput").className = "status-box";
    $("urlOutput").textContent = encodeURIComponent($("urlInput").value);
  });
  $("btnUrlDec").addEventListener("click", () => {
    try {
      $("urlOutput").className = "status-box";
      $("urlOutput").textContent = decodeURIComponent($("urlInput").value);
    } catch (e) {
      $("urlOutput").className = "status-box status-err";
      $("urlOutput").textContent = e.message;
    }
  });

  // Utilities: Base64 / JWT
  function b64DecodeUtf8(str) {
    const normalized = str.replace(/-/g, "+").replace(/_/g, "/");
    const pad = normalized.length % 4 ? "=".repeat(4 - (normalized.length % 4)) : "";
    const bin = atob(normalized + pad);
    const bytes = Uint8Array.from(bin, (c) => c.charCodeAt(0));
    return new TextDecoder().decode(bytes);
  }
  function b64EncodeUtf8(str) {
    const bytes = new TextEncoder().encode(str);
    let bin = "";
    bytes.forEach((b) => { bin += String.fromCharCode(b); });
    return btoa(bin);
  }

  $("btnB64Enc").addEventListener("click", () => {
    $("b64Output").className = "status-box";
    $("b64Output").textContent = b64EncodeUtf8($("b64Input").value);
  });
  $("btnB64Dec").addEventListener("click", () => {
    try {
      $("b64Output").className = "status-box";
      $("b64Output").textContent = b64DecodeUtf8($("b64Input").value.trim());
    } catch (e) {
      $("b64Output").className = "status-box status-err";
      $("b64Output").textContent = e.message;
    }
  });
  $("btnJwtDec").addEventListener("click", () => {
    try {
      const parts = $("b64Input").value.trim().split(".");
      if (parts.length < 2) throw new Error("Expected header.payload.signature");
      const header = JSON.parse(b64DecodeUtf8(parts[0]));
      const payload = JSON.parse(b64DecodeUtf8(parts[1]));
      const expNote = payload.exp ? `\nexp (UTC): ${new Date(payload.exp * 1000).toISOString()}` : "";
      $("b64Output").className = "status-box status-ok";
      $("b64Output").textContent = `HEADER:\n${JSON.stringify(header, null, 2)}\n\nPAYLOAD:\n${JSON.stringify(payload, null, 2)}${expNote}`;
    } catch (e) {
      $("b64Output").className = "status-box status-err";
      $("b64Output").textContent = e.message;
    }
  });

  // Utilities: Live Regex Tester
  function runRegex() {
    const pat = $("rxPattern").value;
    const flags = $("rxFlags").value;
    const text = $("rxText").value;
    const out = $("rxOutput");
    try {
      const rx = new RegExp(pat, flags);
      const matches = [];
      let highlighted = "";
      let last = 0;
      if (flags.includes("g")) {
        let m;
        while ((m = rx.exec(text)) !== null) {
          matches.push(m[0]);
          highlighted += escapeHtml(text.slice(last, m.index)) + `<mark class="mark-hit">${escapeHtml(m[0])}</mark>`;
          last = m.index + m[0].length;
          if (m[0].length === 0) rx.lastIndex++;
        }
        highlighted += escapeHtml(text.slice(last));
      } else {
        const m = rx.exec(text);
        if (m) {
          matches.push(m[0]);
          highlighted = escapeHtml(text.slice(0, m.index)) + `<mark class="mark-hit">${escapeHtml(m[0])}</mark>` + escapeHtml(text.slice(m.index + m[0].length));
        } else {
          highlighted = escapeHtml(text);
        }
      }
      out.className = "status-box status-ok";
      out.innerHTML = `Matches (${matches.length}): ${escapeHtml(matches.join(", ") || "none")}\n\n${highlighted}`;
    } catch (e) {
      out.className = "status-box status-err";
      out.textContent = e.message;
    }
  }
  ["rxPattern", "rxFlags", "rxText"].forEach((id) => $(id).addEventListener("input", runRegex));

  // Utilities: Browser Privacy Self-Check
  async function runPrivacyCheck() {
    const out = $("privacyOutput");
    let quota = "Unavailable";
    try {
      if (navigator.storage && navigator.storage.estimate) {
        const est = await navigator.storage.estimate();
        quota = `${Math.round((est.usage || 0) / 1024)} KB used / ${Math.round((est.quota || 0) / (1024 * 1024))} MB quota`;
      }
    } catch (_) {}
    const apis = [
      ["ServiceWorker", "serviceWorker" in navigator],
      ["IndexedDB", "indexedDB" in window],
      ["WebCrypto", Boolean(window.crypto && crypto.subtle)],
      ["WebRTC", "RTCPeerConnection" in window],
      ["Clipboard", "clipboard" in navigator],
      ["Notifications", "Notification" in window]
    ].map(([k, v]) => `${k}: ${v ? "Yes" : "No"}`).join(" | ");

    out.className = "status-box";
    out.textContent =
      `User-Agent: ${navigator.userAgent}\n` +
      `Viewport:   ${window.innerWidth} × ${window.innerHeight} (DPR ${window.devicePixelRatio || 1})\n` +
      `Languages:  ${(navigator.languages || [navigator.language]).join(", ")}\n` +
      `DNT / GPC:  ${navigator.doNotTrack || "unset"} / ${navigator.globalPrivacyControl === true ? "enabled" : "unset"}\n` +
      `Cookies:    ${navigator.cookieEnabled ? "Enabled" : "Blocked"}\n` +
      `Storage:    ${quota}\n` +
      `Web APIs:   ${apis}`;
  }
  $("btnPrivacyRefresh").addEventListener("click", runPrivacyCheck);

  // Register Service Worker
  if ("serviceWorker" in navigator) {
    window.addEventListener("load", () => {
      navigator.serviceWorker.register("./sw.js").catch(() => {});
    });
  }

  // Initialize
  applyTheme(currentTheme);
  applyLanguage(currentLang);
  loadLatestRelease();
  runPlayground();
  runRegex();
  validateManifest();
})();
