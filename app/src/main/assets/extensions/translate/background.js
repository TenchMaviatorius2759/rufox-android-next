"use strict";

const APP = "rufox";
const MAX_TEXTS = 50;
const MAX_TEXT_LENGTH = 10000;
const TIMEOUT_MS = 30000;

let port = null;
let retryMs = 1000;
let nextId = 1;
const pending = new Map();

function connect() {
  port = browser.runtime.connectNative(APP);
  port.onMessage.addListener(onAppMessage);
  port.onDisconnect.addListener(() => {
    port = null;
    for (const resolve of pending.values()) {
      resolve({ ok: false, error: "disconnected" });
    }
    pending.clear();
    setTimeout(connect, retryMs);
    retryMs = Math.min(retryMs * 2, 60000);
  });
}

async function onAppMessage(message) {
  retryMs = 1000;
  if (!message) {
    return;
  }
  if (message.cmd === "toggle" || message.cmd === "translate" || message.cmd === "restore") {
    await sendToActiveTab(message);
  } else if (typeof message.id === "number" && pending.has(message.id)) {
    const resolve = pending.get(message.id);
    pending.delete(message.id);
    resolve(message);
  }
}

async function resolveTargetTab(targetUrl) {
  const activeTabs = await browser.tabs.query({ active: true });
  if (activeTabs && activeTabs.length > 0) {
    if (targetUrl) {
      const exact = activeTabs.find(t => t && t.url === targetUrl);
      if (exact) return exact;
    }
    const webActive = activeTabs.find(t => t && t.url && /^https?:\/\//i.test(t.url));
    if (webActive) return webActive;
    return activeTabs[0];
  }
  const allTabs = await browser.tabs.query({});
  if (targetUrl) {
    const matched = allTabs.find(t => t && t.url === targetUrl);
    if (matched) return matched;
  }
  return allTabs.find(t => t && t.url && /^https?:\/\//i.test(t.url)) || null;
}

async function sendToActiveTab(message) {
  const tab = await resolveTargetTab(message.targetUrl || "");
  if (!tab) {
    if (port) {
      port.postMessage({ cmd: "error", url: message.targetUrl || "", error: "no active tab" });
    }
    return;
  }
  try {
    await browser.tabs.executeScript(tab.id, { file: "/content.js", runAt: "document_idle" });
    await browser.tabs.sendMessage(tab.id, message);
  } catch (e) {
    if (port) {
      port.postMessage({ cmd: "error", url: tab.url || message.targetUrl || "", error: String(e) });
    }
  }
}

browser.runtime.onMessage.addListener((message, sender) => {
  if (message && message.cmd === "lang") {
    reportLanguage(message, sender);
    return undefined;
  }
  if (message && message.cmd === "status") {
    reportStatus(message, sender);
    return undefined;
  }
  if (!message || message.cmd !== "tr" || !Array.isArray(message.texts)) {
    return undefined;
  }
  if (!port) {
    return Promise.resolve({ ok: false, error: "app not connected" });
  }
  const id = nextId++;
  const format = message.format === "html" ? "html" : "plain";
  const texts = message.texts
    .slice(0, MAX_TEXTS)
    .map(t => String(t).slice(0, MAX_TEXT_LENGTH));
  return new Promise(resolve => {
    pending.set(id, resolve);
    port.postMessage({ cmd: "tr", id, format, texts });
    setTimeout(() => {
      if (pending.has(id)) {
        pending.delete(id);
        resolve({ ok: false, error: "timeout" });
      }
    }, TIMEOUT_MS);
  });
});

function reportLanguage(message, sender) {
  const url = sender.tab && sender.frameId === 0 ? sender.url : null;
  const lang = String(message.lang || "");
  if (!port || !url || url.length > 4096 || !/^[a-z]{2,3}$/.test(lang)) {
    return;
  }
  port.postMessage({ cmd: "lang", url, lang });
}

function reportStatus(message, sender) {
  const url = sender.tab && sender.frameId === 0 ? sender.url : null;
  const state = String(message.state || "");
  if (!port || !url || url.length > 4096) {
    return;
  }
  port.postMessage({
    cmd: "status",
    url,
    state,
    error: String(message.error || "").slice(0, 500),
  });
}

connect();
