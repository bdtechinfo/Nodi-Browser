var browser = chrome;
const PC_ENDPOINTS = [17891,17892,17893].map(port=>'http://127.0.0.1:'+port);
let lastEndpoint=PC_ENDPOINTS[0];
const SEGMENT_OR_JUNK_RE = /(\.(ts|m4s|vtt|srt|key|png|jpg|jpeg|webp|gif)(\?|$|#)|[\/_-](seg|segment|frag|fragment|chunk|part|init|preview|teaser|thumb|thumbnail|poster|sprite|trailer|banner|promo)\d*(?=[\/_.?#-]|$)|googlevideo\.com\/videoplayback|doubleclick\.net|googlesyndication\.com|adservice\.|\/ads?\/)/i;
const pcProbeCache = new Map();
let osPromise = null;

function responseName(value) {
  const encoded = value.match(/filename\*\s*=\s*UTF-8'[^']*'([^;\r\n]+)/i);
  let name = value.match(/filename\s*=\s*(?:"([^"]+)"|([^;]+))/i);
  let result = name?.[1] || name?.[2] || '';
  if (encoded) try { result = decodeURIComponent(encoded[1].trim()); } catch {}
  return result.split(/[\\/]/).pop().trim().slice(0,180);
}

function getOs() {
  if (!osPromise) {
    osPromise = browser.runtime.getPlatformInfo
      ? browser.runtime.getPlatformInfo().then(i => i?.os || 'android').catch(() => 'android')
      : Promise.resolve(/Android/i.test(navigator.userAgent || '') ? 'android' : 'win');
  }
  return osPromise;
}

// Send metadata only to the originating document. Never collect request headers.
browser.webRequest.onHeadersReceived.addListener(d => {
  const page=d.documentUrl||d.initiator;
  if (d.tabId < 0 || !d.responseHeaders || d.incognito || !page || ![200,206].includes(d.statusCode)) return;
  if (PC_ENDPOINTS.some(base=>d.url.startsWith(base)) || SEGMENT_OR_JUNK_RE.test(d.url)) return;
  const header = name => d.responseHeaders.find(h => h.name.toLowerCase() === name)?.value || '';
  const type = header('content-type').split(';')[0].toLowerCase();
  let format = {'video/mp4':'MP4','video/webm':'WebM','video/x-matroska':'MKV','video/quicktime':'MOV',
    'video/ogg':'OGG','audio/mp4':'M4A','audio/mpeg':'MP3','application/dash+xml':'DASH',
    'application/vnd.apple.mpegurl':'HLS','application/x-mpegurl':'HLS','audio/mpegurl':'HLS',
    'audio/x-mpegurl':'HLS','application/mpegurl':'HLS'}[type];
  if (/\.m3u8(?:$|[?#&/])/i.test(d.url)) format = 'HLS';
  else if (/\.mpd(?:$|[?#&/])/i.test(d.url)) format = 'DASH';
  else if (!format && /\.mp4(?:$|[?#&])/i.test(d.url)) format = 'MP4';
  else if (!format && /\.webm(?:$|[?#&])/i.test(d.url)) format = 'WebM';
  else if (!format && /\.mkv(?:$|[?#&])/i.test(d.url)) format = 'MKV';
  if (!format) return;
  const size = d.statusCode === 206 ? header('content-range').match(/\/(\d+)$/)?.[1] : header('content-length');
  const bytes = ['HLS','DASH'].includes(format) || header('content-encoding') ? 0 : Number(size)||0;
  if (d.type !== 'media' && !['HLS','DASH','MP3','M4A'].includes(format) && bytes > 0 && bytes < 1048576) return;
  browser.tabs.sendMessage(d.tabId, {
    kind:'nodidm-media', page, originOnly:!d.documentUrl, documentId:d.documentId, url:d.url, format, bytes, filename:responseName(header('content-disposition'))
  }, {frameId:d.frameId}).catch(()=>{});
}, {urls:['https://*/*','http://*/*'], types:['media','xmlhttprequest','other']}, ['responseHeaders']);

async function callPc(path, method, payload, timeoutMs = 15000) {
  const endpoints=[lastEndpoint,...PC_ENDPOINTS.filter(x=>x!==lastEndpoint)];
  for(const base of endpoints){
    const health=await requestPc(base,'/api/health','GET',null,500);
    if(!health.ok)continue;
    lastEndpoint=base;
    // A lost POST response does not mean the transfer was rejected.
    return path==='/api/health'?health:requestPc(base,path,method,payload,timeoutMs);
  }
  return {ok:false,online:false,offline:true,error:'Start NodiDM on this PC and retry.'};
}
async function requestPc(base,path,method,payload,timeoutMs) {
  const ctrl = new AbortController();
  const timer = setTimeout(() => ctrl.abort(), timeoutMs);
  try {
    const opts = { method, signal: ctrl.signal, credentials:'omit', redirect:'error', headers:{'X-Nodi-Bridge':'1'} };
    if (payload) {
      opts.headers['Content-Type']='application/json';
      opts.body = JSON.stringify(payload);
    }
    const res = await fetch(base + path, opts);
    const data = await res.json().catch(() => null);
    if (!res.ok || res.headers.get('X-Nodi-Bridge') !== '1') return { ok: false, offline: false, error: data?.error || 'NodiDM bridge unavailable.' };
    if(path==='/api/health' && (data?.service!=='NodiDM'||data?.protocol!==1))return {ok:false,offline:true};
    return { ok: true, online: true, data };
  } catch {
    return { ok: false, online: false, offline: true, error: 'NodiDM PC app is offline. Start NodiDM on your computer.' };
  } finally {
    clearTimeout(timer);
  }
}

function handleMessage(msg, sender) {
  if (!msg?.kind || sender?.tab?.incognito) return;
  if (msg.kind === 'nodidm-env') {
    return getOs().then(os => ({ isAndroid: os === 'android', os }));
  }
  if (msg.kind === 'nodidm-pc-health') {
    return getOs().then(os => os === 'android' ? { ok: false, isAndroid: true } : callPc('/api/health', 'GET', null, 1800));
  }
  if (msg.kind === 'nodidm-pc-probe') {
    return (async () => {
      if ((await getOs()) === 'android') return { ok: false, isAndroid: true };
      const key = String(msg.url || '');
      const hit = pcProbeCache.get(key);
      if (hit && Date.now() - hit.at < 300000) return { ok: true, data: hit.data };
      const r = await callPc('/api/probe', 'POST', {
        url: key,
        pageUrl: String(msg.pageUrl || sender?.url || sender?.tab?.url || ''),
        referer: String(msg.referer || sender?.url || sender?.tab?.url || ''),
        headers: {}
      }, 18000);
      if (r.ok && r.data) {
        if (pcProbeCache.size >= 20) pcProbeCache.delete(pcProbeCache.keys().next().value);
        pcProbeCache.set(key, { at: Date.now(), data: r.data });
      }
      return r;
    })();
  }
  if (msg.kind === 'nodidm-pc-download') {
    return (async () => {
      if ((await getOs()) === 'android') return { ok: false, isAndroid: true };

      return callPc('/api/download', 'POST', {
        url: msg.url,
        filename: msg.filename || '',
        formatId: msg.formatId || '',
        pageUrl: String(msg.pageUrl || sender?.url || sender?.tab?.url || ''),
        referer: String(msg.referer || sender?.url || sender?.tab?.url || ''),
        totalBytes: Number(msg.totalBytes) || 0,
        sizeEstimated: Boolean(msg.sizeEstimated),
        headers: {},
        confirm: Boolean(msg.confirm),
        showDialog: msg.showDialog !== false
      }, 8000);
    })();
  }
}
browser.runtime.onMessage.addListener((msg,sender,reply)=>{
  const response=handleMessage(msg,sender);
  if(!response)return false;
  Promise.resolve(response).then(reply,()=>reply({ok:false,offline:true}));
  return true;
});

// Attach to the already playing, foreground tab after install without a reload.
browser.runtime.onInstalled.addListener(async()=>{
  try {
    const [tab]=await browser.tabs.query({active:true,lastFocusedWindow:true});
    if(tab && !tab.incognito && /^https?:/.test(tab.url||'')){
      await browser.scripting.executeScript({target:{tabId:tab.id,allFrames:true},files:['content.js']});
    }
  } catch { /* A restricted or closing tab can be ignored. */ }
});
