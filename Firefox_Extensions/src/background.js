const sources = new Map();
const platform = browser.runtime.getPlatformInfo().then(info => info.os);
browser.tabs.onRemoved.addListener(id => sources.delete(id));
browser.webRequest.onBeforeRequest.addListener(({tabId, type, url}) => {
  if (type === 'main_frame') sources.delete(tabId);
  if (tabId < 0 || type === 'main_frame') return;
  const value = NodiMedia.normalize(url);
  if (!value || /\.ts(?:\?|$)/i.test(value)) return;
  const list = sources.get(tabId) || new Set();
  list.delete(value);
  list.add(value);
  if (list.size > 24) list.delete(list.values().next().value);
  sources.set(tabId, list);
}, {urls: ['https://*/*']});

browser.runtime.onMessage.addListener(async (message, sender) => {
  const os = await platform;
  if (message.kind === 'platform') return os;
  if (message.kind === 'sources') {
    const id = sender.tab ? sender.tab.id : message.tabId;
    return [...(sources.get(id) || [])].reverse();
  }
  if (message.kind === 'health' && os === 'win') {
    try {
      const reply = await browser.runtime.sendNativeMessage('io.nodi.dm', {version:1,action:'health'});
      return reply?.ok === true;
    } catch { return false; }
  }
  if (message.kind === 'download' && os === 'win') {
    const url = NodiMedia.normalize(message.url);
    if (!url) return false;
    try {
      const result = await browser.runtime.sendNativeMessage('io.nodi.dm', {
        version: 1, action: 'download', requestId: crypto.randomUUID(), url
      });
      return result?.ok === true;
    } catch { return false; }
  }
});
