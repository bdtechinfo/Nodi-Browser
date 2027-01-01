((embedded=false) => {
  const send=(kind,value)=>{
    if(!embedded)return window.prompt(kind,value);
    const payload=kind==='nodi:protected'?'protected':kind==='nodi:playlist-options'?value:JSON.stringify([value]);
    embedded.send(payload);
  };
  if (window.__nodiPlayer) return;
  window.__nodiPlayer = true;
  const host = document.createElement('div');
  host.style.cssText = 'all:initial!important;position:fixed!important;z-index:2147483647!important;width:48px!important;height:48px!important;';
  const root = host.attachShadow({mode:'closed'});
  const button = document.createElement('button');
  button.setAttribute('aria-label','Download video');
  button.title = 'Download video';
  button.style.cssText = 'display:grid;place-items:center;width:48px;height:48px;padding:0;background:transparent;color:#a1e3cf;border:0;cursor:pointer;touch-action:manipulation;-webkit-tap-highlight-color:transparent';
  const style = document.createElement('style');
  style.textContent = 'svg{background:rgba(32,34,38,.86);border:1px solid #a1e3cf55;border-radius:11px;padding:7px;filter:drop-shadow(0 1px 1px #0005)}button:hover svg{background:#374741}button:focus-visible svg{outline:2px solid #a1e3cf}button:active svg{background:#394944}:host([data-still]) svg{animation:none!important;transition:none!important;transform:none!important}@media(prefers-reduced-motion:no-preference){svg{transition:transform .13s,background .15s;animation:fade .18s ease-out}button:active svg{transform:scale(.86);background:#10242a77}@keyframes fade{from{opacity:0;transform:translateY(3px)}}}';
  root.append(style);
  button.innerHTML = '<svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M12 3v12m-5-5 5 5 5-5M4 14v6h16v-6"/></svg>';
  root.append(button);
  let still=false, active, pending = false, mode='auto', idle;
  let stickyVideo=null, stickyOrigStyle='', stickyPlaceholder=null;
  const stickyDismissed=new WeakSet();
  const unpinHost=document.createElement('div');
  unpinHost.style.cssText='all:initial!important;position:fixed!important;top:14px!important;right:14px!important;z-index:2147483647!important;width:30px!important;height:30px!important;';
  const unpinRoot=unpinHost.attachShadow({mode:'closed'});
  const unpinBtn=document.createElement('button');
  unpinBtn.setAttribute('aria-label','Close floating video');
  unpinBtn.style.cssText='display:grid;place-items:center;width:30px;height:30px;padding:0;border:0;border-radius:15px;background:rgba(32,34,38,.86);color:#f2f4f6;font:16px/1 sans-serif;cursor:pointer;';
  unpinBtn.textContent='×';
  unpinRoot.append(unpinBtn);
  function unstick(){
    if(!stickyVideo)return;
    stickyVideo.style.cssText=stickyOrigStyle;
    if(stickyPlaceholder&&stickyPlaceholder.parentNode)stickyPlaceholder.remove();
    unpinHost.remove();
    stickyVideo=null;stickyOrigStyle='';stickyPlaceholder=null;
  }
  unpinBtn.addEventListener('click',e=>{
    e.stopPropagation();
    if(stickyVideo)stickyDismissed.add(stickyVideo);
    unstick();
  });
  function isRealVideo(v){
    if(!v||!v.isConnected)return false;
    const r=v.getBoundingClientRect();
    const w=r.width!==undefined?r.width:(r.right-r.left);
    const h=r.height!==undefined?r.height:(r.bottom-r.top);
    if(w>0&&h>0&&(w<140||h<90))return false;
    if(v.muted&&v.loop&&!v.controls&&Number.isFinite(v.duration)&&v.duration>0&&v.duration<8)return false;
    return true;
  }
  function queryVideos(root=document,out=[]){
    if(!root||!root.querySelectorAll)return out;
    for(const v of root.querySelectorAll('video'))out.push(v);
    for(const el of root.querySelectorAll('*'))if(el.shadowRoot)queryVideos(el.shadowRoot,out);
    return out;
  }
  function updateSticky(){
    if(embedded)return;
    if(document.fullscreenElement||!active||!active.isConnected||active.paused||active.ended||active.error||stickyDismissed.has(active)||!isRealVideo(active)){
      unstick();return;
    }
    if(stickyVideo&&stickyVideo!==active)unstick();
    if(stickyVideo===active){
      if(!stickyPlaceholder||!stickyPlaceholder.isConnected||stickyPlaceholder.getBoundingClientRect().top>=0)unstick();
      return;
    }
    const r=active.getBoundingClientRect();
    if(r.width>=100&&r.height>=60&&r.bottom<48&&active.parentNode){
      stickyPlaceholder=document.createElement('div');
      stickyPlaceholder.style.cssText='width:'+r.width+'px;height:'+r.height+'px;visibility:hidden;pointer-events:none;';
      active.parentNode.insertBefore(stickyPlaceholder,active);
      stickyOrigStyle=active.style.cssText;
      stickyVideo=active;
      active.style.cssText='position:fixed!important;top:8px!important;left:8px!important;right:8px!important;width:calc(100vw - 16px)!important;max-height:34vh!important;height:auto!important;z-index:2147483646!important;border-radius:12px!important;box-shadow:0 8px 24px rgba(0,0,0,.55)!important;background:#000!important;object-fit:contain!important;';
      document.documentElement.append(unpinHost);
    }
  }
  const motion = window.matchMedia('(prefers-reduced-motion: reduce)');
  function visibility(shown) {
    host.style.setProperty('transition',(motion.matches||still)?'none':'opacity 180ms ease,transform 180ms ease','important');
    host.style.setProperty('opacity',shown?'1':'0','important');
    host.style.setProperty('transform',shown?'none':'translateX(5px)','important');
    host.style.setProperty('pointer-events',shown?'auto':'none','important');
    button.tabIndex=shown?0:-1;
  }
  function wake() {
    clearTimeout(idle);
    visibility(mode!=='off');
    if(mode==='auto' && active && !active.paused){
      idle=setTimeout(()=>{if(active && !active.paused && !button.matches(':focus-visible'))visibility(false);},3000);
    }
  }
  window.__nodiMode = (value,reduce=false) => {
    still=reduce;
    host.toggleAttribute('data-still',still);
    mode=value;
    monitor();
    wake();
    position();
  };
  function onTouch(e) {
    if(!active||mode!=='auto')return;
    const r=active.getBoundingClientRect();
    if(e.clientX>=r.left&&e.clientX<=r.right&&e.clientY>=r.top&&e.clientY<=r.bottom)wake();
  }
  window.addEventListener('pointerdown',onTouch,{capture:true,passive:true});
  document.addEventListener('pause',e=>{if(e.target===active){wake();unstick();}},true);
  document.addEventListener('seeked',e=>{if(e.target===active)wake();},true);
  button.addEventListener('focus',wake);
  button.addEventListener('blur',wake);
  function position() {
    pending = false;
    updateSticky();
    if (mode==="off" || !active || !active.isConnected || active.ended || active.error || active.readyState === 0 && active.paused) {
      host.remove();
      return;
    }
    const r = active.getBoundingClientRect();
    const right = Math.min(r.right,innerWidth);
    const top = Math.max(0,r.top), bottom = Math.min(innerHeight,r.bottom);
    const style = getComputedStyle(active);
    if (right-Math.max(0,r.left)<80 || bottom-top<64 || style.visibility==='hidden' || style.opacity==='0') {
      host.remove();
      return;
    }
    const container = document.fullscreenElement || document.documentElement;
    if (host.parentNode !== container) {container.append(host);wake();}
    host.style.setProperty('left', right-58+'px','important');
    host.style.setProperty('top', (top+bottom)/2-24+'px','important');
  }
  function schedule(){
    if(active && !pending){pending=true;requestAnimationFrame(position);}
  }
  function activate(video){
    if(!isRealVideo(video))return;
    active=video;
    monitor();
    wake();
    position();
  }
  for (const event of ['play','playing','canplay','loadeddata']) document.addEventListener(event,e=>{
    const target=(e.composedPath&&e.composedPath()[0])||e.target;
    if(target instanceof HTMLVideoElement&&!target.paused&&!target.ended){
      if(event==='play'||event==='playing')stickyDismissed.delete(target);
      activate(target);
    }
  },true);
  for (const event of ['ended','emptied','error','resize','fullscreenchange','scroll'])
    window.addEventListener(event,schedule,true);
  // Fallback URLs can belong to other players. Present choices, never start a transfer here.
  const file = /\.(mp4|m4v|mkv|webm|mov|avi|3gp|flv|mpeg|mpg|ts|mts|m2ts|wmv|asf|ogv)(?:[?#]|$)/i;
  const manifest = /\.(m3u8|mpd)(?:[?#]|$)/i;
  const recent = new Map();
  let page = location.href;
  function resetPage(){
    if(page!==location.href){recent.clear();page=location.href}
  }
  function collect(entries){
    if(mode==='off')return;
    resetPage();
    for(const entry of entries){
      const url=entry.name;
      if(!/^https:\/\//i.test(url) || url.length>8192)continue;
      const mime=(entry.contentType||'').split(';')[0].trim().toLowerCase();
      let path='';
      try{path=new URL(url).pathname;}catch{continue;}
      const stream=mime.endsWith('mpegurl')||mime==='application/dash+xml'||manifest.test(path)||/(?:master|index|playlist|manifest|hls)(?:[-_.][\w-]+)*\.txt$/i.test(path)||/[?&](?:format|type|mime)=(?:m3u8|hls|mpd)\b/i.test(url);
      const video=/^video\/(mp4|webm|quicktime|x-matroska)$/.test(mime);
      if(!stream&&(!file.test(path)&&!video||/\.(ts|mts|m2ts|m4s)$/i.test(path)))continue;
      recent.delete(url); recent.set(url,stream);
      if(recent.size>32)recent.delete(recent.keys().next().value);
    }
  }
  if(window.PerformanceObserver){
    const observer=new PerformanceObserver(records=>collect(records.getEntries()));
    observer.observe({entryTypes:['resource']});
  }
  function request(){
    if (!active || !active.isConnected) return;
    if (active.mediaKeys) {send('nodi:protected','');return;}
    const current=active.currentSrc||'';
    if(/^https:\/\//i.test(current)){send('nodi:download-video',current);return;}
    const sources=[active.src,...Array.from(active.querySelectorAll('source[src]'),s=>s.src)];
    const direct=[...new Set(sources.filter(u=>/^https:\/\//i.test(u)&&u.length<=8192))];
    if(direct.length===1){send('nodi:download-video',direct[0]);return;}
    resetPage();
    const candidates=[...recent.keys()].reverse();
    const urls=[...new Set([...direct,...candidates.filter(u=>recent.get(u)),...candidates.filter(u=>!recent.get(u))])].slice(0,12);
    send('nodi:playlist-options',JSON.stringify(urls));
  }
  const origFetch=window.fetch;
  if(typeof origFetch==='function'){
    window.fetch=function(input,init){
      try{
        const raw=typeof input==='string'?input:(input&&typeof input.url==='string'?input.url:'');
        if(raw)collect([{name:new URL(raw,location.href).href,contentType:''}]);
      }catch{}
      return origFetch.apply(this,arguments);
    };
  }
  if(window.XMLHttpRequest&&window.XMLHttpRequest.prototype){
    const origOpen=window.XMLHttpRequest.prototype.open;
    window.XMLHttpRequest.prototype.open=function(method,url){
      try{if(url)collect([{name:new URL(String(url),location.href).href,contentType:''}]);}catch{}
      return origOpen.apply(this,arguments);
    };
  }
  collect(performance.getEntriesByType('resource'));
  if(embedded)embedded.rescan=request;
  else window.__nodiRescan=request;
  window.__nodiState=()=>{
    const v=active;
    if(!v || !v.isConnected)return null;
    return [v.currentTime,Number.isFinite(v.duration)?v.duration:0,v.paused,v.muted,v.loop,v.playbackRate];
  };
  window.__nodiControl=(action,rate)=>{
    const v=active;
    if(!v || !v.isConnected)return false;
    if(action===0){if(v.paused)v.play().catch(()=>{});else v.pause();}
    else if(action===1 || action===2){
      if(!Number.isFinite(v.duration))return false;
      v.currentTime=Math.min(v.duration,Math.max(0,v.currentTime+(action===1?-10:10)));
    }else if(action===3)v.muted=!v.muted;
    else if(action===4)v.loop=!v.loop;
    else if(action===5)v.playbackRate=rate;
    else if(action===6 && Number.isFinite(v.duration) && Number.isFinite(rate)){
      v.currentTime=Math.max(0,Math.min(rate,v.duration));
    }
    else return false;
    return true;
  };
  button.addEventListener('click',e=>{
    if(!e.isTrusted || !active)return;
    e.stopPropagation();
    request();
  });
  // Only deliberate, visible playback in the main frame contributes to local history.
  if(window===window.top && typeof HTMLVideoElement!=='undefined'){
    const watched=new WeakMap();
    document.addEventListener('playing',e=>{
      const v=e.target;
      if(!(v instanceof HTMLVideoElement)||!isRealVideo(v)||v.muted||v.mediaKeys||
        !navigator.userActivation?.hasBeenActive||document.hidden||v.closest('[data-ad],.ad-showing,.video-ads'))return;
      if(window.__nodiSeekOnPlay>0 && window.__nodiSeekOnPlay<v.duration-1){
        v.currentTime=window.__nodiSeekOnPlay;window.__nodiSeekOnPlay=0;
      }
      if(!watched.has(v))watched.set(v,{last:v.currentTime,total:0,next:5});
    },true);
    function track(e){
      const v=e.target, s=watched.get(v);
      if(!s||!Number.isFinite(v.duration)||v.duration<=0)return;
      const delta=v.currentTime-s.last;s.last=v.currentTime;
      if(document.hidden||v.seeking||v.muted||v.mediaKeys||!isRealVideo(v))return;
      if(delta>0&&delta<2)s.total+=delta;
      if(s.total>=s.next||e.type==='ended'&&v.duration<5&&s.total>=v.duration*.85){
        s.next=s.total+20;
        window.prompt('nodi:watch-progress',JSON.stringify([Math.floor(v.currentTime),Math.floor(v.duration)]));
      }
    }
    document.addEventListener('timeupdate',track,true);
    document.addEventListener('ended',track,true);
    document.addEventListener('emptied',e=>watched.delete(e.target),true);
  }
  let timer;
  function monitor(){
    clearTimeout(timer);
    if(document.hidden || !active || mode==='off' || active.paused || active.ended)return;
    timer=setTimeout(()=>{
      if(!active || !active.isConnected || active.ended || active.error){
        host.remove();
        clearTimeout(idle);
        active=null;
        resume();
        return;
      }
      schedule();
      if(!active.paused)monitor();
    },1200);
  }
  function resume(){
    if(document.hidden){clearTimeout(timer);return;}
    const list=queryVideos();
    const playing=list.find(v=>!v.paused&&!v.ended);
    if(playing) activate(playing);
    else if(active){schedule();monitor();}
  }
  document.addEventListener('visibilitychange',resume);
  window.addEventListener('pageshow',resume);
  for(const video of queryVideos()) if(!video.paused&&!video.ended) activate(video);
})(window !== window.top && typeof nodiFrameSession !== "undefined" ? nodiFrameSession : false);
