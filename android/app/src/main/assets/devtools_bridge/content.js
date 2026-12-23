/*
 * Shriradhakrishnasharnam Informatics — Shri Software Ecosystem
 * Copyright (C) 2026 B. R. Shriradhakrishnasharnam / Shriradhakrishnasharnam Informatics
 *
 * SPDX-License-Identifier: AGPL-3.0-or-later
 * See LICENSE for full AGPLv3 terms and NOTICE for trademark & commercial licensing.
 */

(function () {
  if (window.__shriDevToolsInjected) return;
  window.__shriDevToolsInjected = true;

  const send = (type, payload) => {
    try {
      browser.runtime.sendMessage({ type, payload, ts: Date.now() }).catch(() => {});
    } catch (_) {}
  };

  const safeString = (val) => {
    try {
      if (val === undefined) return "undefined";
      if (val === null) return "null";
      if (typeof val === "string") return val;
      if (val instanceof Error) return val.stack || val.message || String(val);
      if (typeof val === "object") return JSON.stringify(val, null, 2);
      return String(val);
    } catch (_) {
      return String(val);
    }
  };

  // Inject page-context hooks for console, fetch, XHR, and JS eval
  const pageHook = `
    (function () {
      if (window.__shriPageHooked) return;
      window.__shriPageHooked = true;
      const emit = (type, payload) => {
        window.postMessage({ __shriDT: true, type, payload }, "*");
      };
      const fmt = (a) => {
        try {
          if (a === undefined) return "undefined";
          if (a === null) return "null";
          if (typeof a === "string") return a;
          if (a instanceof Error) return a.stack || a.message;
          return typeof a === "object" ? JSON.stringify(a) : String(a);
        } catch (_) { return String(a); }
      };

      ["log", "info", "warn", "error", "debug"].forEach((level) => {
        const orig = console[level];
        console[level] = function (...args) {
          emit("console", { level, text: args.map(fmt).join(" ") });
          return orig && orig.apply(console, args);
        };
      });

      window.addEventListener("error", (ev) => {
        emit("console", { level: "error", text: (ev.message || "Script error") + (ev.lineno ? " (L" + ev.lineno + ")" : "") });
      });
      window.addEventListener("unhandledrejection", (ev) => {
        emit("console", { level: "error", text: "Unhandled Promise: " + fmt(ev.reason) });
      });

      // Hook fetch()
      const origFetch = window.fetch;
      if (origFetch) {
        window.fetch = async function (...args) {
          const req = args[0];
          const init = args[1] || {};
          const url = typeof req === "string" ? req : (req && req.url) || "";
          const method = (init.method || (req && req.method) || "GET").toUpperCase();
          const start = performance.now();
          try {
            const resp = await origFetch.apply(this, args);
            const dur = Math.round(performance.now() - start);
            const headers = {};
            resp.headers.forEach((v, k) => { headers[k] = v; });
            let preview = "";
            try {
              const ct = resp.headers.get("content-type") || "";
              if (ct.includes("json") || ct.includes("text") || ct.includes("xml")) {
                preview = (await resp.clone().text()).slice(0, 1200);
              }
            } catch (_) {}
            emit("network", { kind: "fetch", method, url, status: resp.status, durationMs: dur, headers, bodyPreview: preview });
            return resp;
          } catch (err) {
            emit("network", { kind: "fetch", method, url, status: 0, durationMs: Math.round(performance.now() - start), headers: {}, bodyPreview: String(err) });
            throw err;
          }
        };
      }

      // Hook XMLHttpRequest
      const origOpen = XMLHttpRequest.prototype.open;
      const origSend = XMLHttpRequest.prototype.send;
      XMLHttpRequest.prototype.open = function (method, url) {
        this.__shriMeta = { method: String(method || "GET").toUpperCase(), url: String(url || ""), start: 0 };
        return origOpen.apply(this, arguments);
      };
      XMLHttpRequest.prototype.send = function () {
        if (this.__shriMeta) {
          this.__shriMeta.start = performance.now();
          this.addEventListener("loadend", () => {
            const dur = Math.round(performance.now() - this.__shriMeta.start);
            emit("network", {
              kind: "xhr",
              method: this.__shriMeta.method,
              url: this.__shriMeta.url,
              status: this.status,
              durationMs: dur,
              headers: { "content-type": this.getResponseHeader("content-type") || "" },
              bodyPreview: (typeof this.responseText === "string" ? this.responseText : "").slice(0, 1200)
            });
          });
        }
        return origSend.apply(this, arguments);
      };

      window.addEventListener("message", (ev) => {
        if (ev.data && ev.data.__shriEvalCmd) {
          try {
            const res = (0, eval)(ev.data.code);
            emit("console", { level: "result", text: fmt(res) });
          } catch (err) {
            emit("console", { level: "error", text: fmt(err) });
          }
        }
      });
    })();
  `;

  try {
    const s = document.createElement("script");
    s.textContent = pageHook;
    (document.documentElement || document.head || document).appendChild(s);
    s.remove();
  } catch (_) {}

  window.addEventListener("message", (ev) => {
    if (ev.data && ev.data.__shriDT) {
      send(ev.data.type, ev.data.payload);
    }
  });

  // Tap-to-inspect element picker state
  let pickerActive = false;
  let lastSelectedEl = null;
  let overlay = null;

  const ensureOverlay = () => {
    if (!overlay) {
      overlay = document.createElement("div");
      overlay.style.cssText = "position:fixed;pointer-events:none;border:2px solid #D84315;background:rgba(255,143,0,0.18);z-index:2147483646;display:none;";
      (document.body || document.documentElement).appendChild(overlay);
    }
    return overlay;
  };

  const describeElement = (el) => {
    if (!el || el.nodeType !== 1) return null;
    const cs = window.getComputedStyle(el);
    return {
      tag: el.tagName.toLowerCase(),
      id: el.id || "",
      classes: el.className && typeof el.className === "string" ? el.className : "",
      outerHtml: (el.outerHTML || "").slice(0, 2000),
      computedCss: {
        display: cs.display,
        position: cs.position,
        color: cs.color,
        backgroundColor: cs.backgroundColor,
        fontSize: cs.fontSize,
        fontFamily: cs.fontFamily,
        padding: cs.padding,
        margin: cs.margin,
        width: cs.width,
        height: cs.height
      }
    };
  };

  const onInspectClick = (ev) => {
    if (!pickerActive) return;
    ev.preventDefault();
    ev.stopPropagation();
    const el = ev.target;
    lastSelectedEl = el;
    const ov = ensureOverlay();
    const rect = el.getBoundingClientRect();
    ov.style.display = "block";
    ov.style.left = rect.left + "px";
    ov.style.top = rect.top + "px";
    ov.style.width = rect.width + "px";
    ov.style.height = rect.height + "px";
    pickerActive = false;
    document.removeEventListener("click", onInspectClick, true);
    send("element_selected", describeElement(el));
    setTimeout(() => { if (ov) ov.style.display = "none"; }, 2200);
  };

  const readDomTree = () => {
    const lines = [];
    const walk = (node, depth) => {
      if (depth > 4 || lines.length > 140 || !node) return;
      if (node.nodeType === 1) {
        const tag = node.tagName.toLowerCase();
        if (["script", "style", "svg"].includes(tag)) {
          lines.push("  ".repeat(depth) + "<" + tag + " …></" + tag + ">");
          return;
        }
        const idPart = node.id ? ` id="${node.id}"` : "";
        const clsPart = node.className && typeof node.className === "string"
          ? ` class="${node.className.trim().slice(0, 40)}"` : "";
        lines.push("  ".repeat(depth) + `<${tag}${idPart}${clsPart}>`);
        for (const child of node.children) walk(child, depth + 1);
      }
    };
    walk(document.documentElement, 0);
    return lines.join("\n");
  };

  const readStorage = async () => {
    const ls = {};
    const ss = {};
    try {
      for (let i = 0; i < localStorage.length; i++) {
        const k = localStorage.key(i);
        ls[k] = localStorage.getItem(k);
      }
    } catch (_) {}
    try {
      for (let i = 0; i < sessionStorage.length; i++) {
        const k = sessionStorage.key(i);
        ss[k] = sessionStorage.getItem(k);
      }
    } catch (_) {}
    let idbNames = [];
    try {
      if (indexedDB.databases) {
        const dbs = await indexedDB.databases();
        idbNames = dbs.map((d) => `${d.name} (v${d.version})`);
      }
    } catch (_) {}
    return {
      cookies: document.cookie || "",
      localStorage: ls,
      sessionStorage: ss,
      indexedDB: idbNames
    };
  };

  const ensureStyleTag = (id, css) => {
    let el = document.getElementById(id);
    if (!css) {
      if (el) el.remove();
      return;
    }
    if (!el) {
      el = document.createElement("style");
      el.id = id;
      (document.head || document.documentElement).appendChild(el);
    }
    el.textContent = css;
  };

  browser.runtime.onMessage.addListener((msg) => {
    if (!msg || !msg.cmd) return;
    switch (msg.cmd) {
      case "eval":
        window.postMessage({ __shriEvalCmd: true, code: msg.code || "" }, "*");
        break;
      case "start_picker":
        pickerActive = true;
        document.addEventListener("click", onInspectClick, true);
        send("console", { level: "info", text: "Inspect picker active — tap any element on the page." });
        break;
      case "get_dom":
        send("dom_snapshot", {
          tree: readDomTree(),
          source: (document.documentElement ? document.documentElement.outerHTML : "").slice(0, 18000),
          title: document.title || "",
          url: location.href
        });
        break;
      case "apply_css":
        if (lastSelectedEl && msg.css) {
          lastSelectedEl.style.cssText += ";" + msg.css;
          send("element_selected", describeElement(lastSelectedEl));
        } else if (msg.css) {
          ensureStyleTag("__shri_custom_css", msg.css);
        }
        break;
      case "get_storage":
        readStorage().then((data) => send("storage_snapshot", data));
        break;
      case "set_storage":
        try {
          if (msg.store === "local") localStorage.setItem(msg.key, msg.value);
          if (msg.store === "session") sessionStorage.setItem(msg.key, msg.value);
          if (msg.store === "cookie") document.cookie = `${msg.key}=${msg.value}; path=/`;
        } catch (e) {
          send("console", { level: "error", text: safeString(e) });
        }
        readStorage().then((data) => send("storage_snapshot", data));
        break;
      case "set_grayscale":
        ensureStyleTag(
          "__shri_grayscale",
          msg.enabled ? "html { filter: grayscale(100%) contrast(1.12) !important; }" : ""
        );
        break;
      case "set_reader":
        ensureStyleTag(
          "__shri_reader",
          msg.enabled
            ? "body { max-width: 72ch !important; margin: 24px auto !important; padding: 0 20px !important; font-family: 'Noto Serif Devanagari', Georgia, serif !important; font-size: 1.15rem !important; line-height: 1.75 !important; } nav, aside, header, footer, iframe, [class*='ad'], [id*='ad'] { opacity: 0.2 !important; }"
            : ""
        );
        break;
      case "set_zoom":
        if (document.documentElement) {
          document.documentElement.style.zoom = `${msg.percent || 100}%`;
        }
        break;
      case "dump_source_offline":
        send("offline_html", {
          title: document.title || "page",
          url: location.href,
          html: "<!DOCTYPE html>\n" + (document.documentElement ? document.documentElement.outerHTML : "")
        });
        break;
    }
  });
})();
