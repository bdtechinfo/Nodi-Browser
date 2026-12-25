(() => {
  const api = browser.runtime;
  const platform = api.sendMessage({kind: 'platform'});
  const controls = new Map();
  const choices = new Map();
  let pending = false;
  const host = document.createElement('div');
  host.style.cssText = 'all:initial!important;position:fixed!important;inset:0!important;pointer-events:none!important;z-index:2147483647!important';
  const shadow = host.attachShadow({mode: 'closed'});
  const css = document.createElement('style');
  css.textContent = 'a{position:absolute;display:grid;place-items:center;width:48px;height:48px;pointer-events:auto;cursor:pointer;color:#a1e3cf;background:#202226eb;border-radius:14px;text-decoration:none;font:22px system-ui;box-shadow:0 2px 8px #0004}a:hover{background:#374741}a:focus-visible{outline:2px solid #a1e3cf}@media(prefers-reduced-motion:no-preference){a{transition:transform 100ms,background 150ms}a:active{transform:scale(.95)}}';
  shadow.append(css);
  function direct(video) {
    if (video.mediaKeys) return null;
    return NodiMedia.normalize(video.currentSrc || video.src);
  }
  function refresh() {
    pending = false;
    for (const [video, button] of controls) {
      if (!video.isConnected) {
        button.remove();
        controls.delete(video);
        choices.delete(video);
        continue;
      }
      const r = video.getBoundingClientRect();
      const right = Math.min(innerWidth, r.right);
      const top = Math.max(0, r.top);
      const visible = right - Math.max(0, r.left) >= 64 && Math.min(r.bottom, innerHeight) - top >= 64;
      const style = getComputedStyle(video);
      button.hidden = !visible || video.mediaKeys || style.visibility === 'hidden' || style.opacity === '0';
      button.style.display = button.hidden ? 'none' : 'grid';
      button.style.left = (right - 56) + 'px';
      button.style.top = (top + 8) + 'px';
    }
  }
  function schedule() {
    if (!pending) {
      pending = true;
      requestAnimationFrame(refresh);
    }
  }
  async function bind(video) {
    if (controls.has(video)) return;
    const button = document.createElement('a');
    button.textContent = '↓';
    button.tabIndex = 0;
    button.setAttribute('role','button');
    button.setAttribute('aria-label','Download with NodiDM');
    button.title = 'Download with NodiDM';
    controls.set(video,button);
    shadow.append(button);
    const os = await platform;
    let revision = 0;
    function update() {
      const revisionId = ++revision;
      choices.delete(video);
      const url = direct(video);
      if (!url && !video.mediaKeys && video.currentSrc.startsWith('blob:')) {
        api.sendMessage({kind:'sources'}).then(links => {
          if(revisionId !== revision || video.mediaKeys || !video.isConnected) return;
          const streams = links.filter(link => /\.(m3u8|mpd)(?:\?|$)/i.test(link));
          if (streams.length === 1 && document.querySelectorAll('video').length === 1) {
            choices.set(video, streams[0]);
            if (os === 'android') button.href = NodiMedia.handoff(streams[0]);
          }
        }).catch(()=>{});
      }
      if (os === 'android' && url) button.href = NodiMedia.handoff(url);
      else button.removeAttribute('href');
      schedule();
    }
    button.addEventListener('click', async event => {
      event.stopPropagation();
      const url = direct(video) || choices.get(video);
      if (event.isTrusted && !video.mediaKeys && os === 'android' && url && button.href === NodiMedia.handoff(url)) {
        const timer = setTimeout(() => {
          if (!document.hidden) window.alert('If Nodi did not open, install or open Nodi Browser and allow external links in Firefox.');
        }, 1800);
        window.addEventListener('pagehide',()=>clearTimeout(timer),{once:true});
        document.addEventListener('visibilitychange',()=>clearTimeout(timer),{once:true});
        return;
      }
      event.preventDefault();
      if (video.mediaKeys) return;
      if (!url) {
        button.title = 'Choose a source in the NodiDM toolbar';
        button.textContent = '…';
        return;
      }
      if (os === 'win') {
        if (/\.(m3u8|mpd)(?:\?|$)/i.test(url)) {
          window.alert('Windows NodiDM currently supports direct video files. Choose a file in the toolbar.');
          return;
        }
        const ok = await api.sendMessage({kind:'download',url}).catch(()=>false);
        button.textContent = ok ? '✓' : '!';
        if (!ok) window.alert('Install or run NodiDM and connect it in the Firefox toolbar.');
        button.title = ok ? 'Added to NodiDM' : 'Connect the Windows NodiDM host in the toolbar';
      }
    });
    button.addEventListener('keydown', event => {
      if (event.key === 'Enter' && !button.hasAttribute('href')) button.click();
    });
    for (const name of ['loadedmetadata','loadstart','emptied','encrypted','playing']) video.addEventListener(name,update);
    update();
  }
  function scan() {
    for (const video of document.querySelectorAll('video')) bind(video);
    if (controls.size && !host.isConnected) document.documentElement.append(host);
    schedule();
  }
  const observer = new MutationObserver(records => {
    let changed = false;
    for (const record of records) {
      for (const node of record.addedNodes) {
        if (node.nodeType !== 1 || node === host) continue;
        if (node.matches('video')) bind(node);
        for (const video of node.querySelectorAll('video')) bind(video);
        changed = true;
      }
      if (record.removedNodes.length && controls.size) changed = true;
    }
    if (controls.size && !host.isConnected) document.documentElement.append(host);
    if (changed && controls.size) schedule();
  });
  observer.observe(document.documentElement,{childList:true,subtree:true});
  window.addEventListener('scroll',schedule,true);
  window.addEventListener('resize',schedule);
  document.addEventListener('fullscreenchange',schedule);
  api.onMessage.addListener(message => {
    if (message.kind !== 'videos') return;
    const videos = [...document.querySelectorAll('video')];
    return Promise.resolve({protected:videos.some(v=>v.mediaKeys),urls:videos.map(direct).filter(Boolean)});
  });
  scan();
})();
