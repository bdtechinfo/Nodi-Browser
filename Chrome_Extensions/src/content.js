var browser = chrome;
﻿(function startNodiDM() {
  if(!document.documentElement){
    const ready=new MutationObserver(()=>{if(document.documentElement){ready.disconnect();startNodiDM()}});
    ready.observe(document,{childList:true});return;
  }
  if (browser.extension?.inIncognitoContext || globalThis.__nodidm025) return;
  globalThis.__nodidm025 = true;
  for(const old of document.querySelectorAll('html > div[data-nodidm-overlay], [data-nodidm-overlay]')){
    if(old.dataset.nodidmOverlay!=='0.54')old.remove();
  }
  const direct = /^video\//.test(document.contentType);
  const MAJOR_RE = /^https?:\/\/(www\.|m\.|web\.|player\.|mobile\.|clips\.)?(facebook\.com|fb\.watch|tiktok\.com|vimeo\.com|dailymotion\.com|twitch\.tv|twitter\.com|x\.com)\//i;
  const hints = new Map(), visible = new Set(), encrypted = new WeakSet();
  const touched = new WeakMap(), seenPlaying = new WeakSet(), pcProbed = new Map();
  let page = location.href, active, current, fallback, frame, dismissed = false, lastMain;
  let isAndroid = /Android/i.test(navigator.userAgent), envChecked = false, probeSeq = 0, selection = 0, revision = 0;

  async function ensureEnv(){
    if(envChecked)return isAndroid;
    envChecked=true;
    try{
      const r=await browser.runtime.sendMessage({kind:'nodidm-env'});
      if(r&&typeof r.isAndroid==='boolean')isAndroid=r.isAndroid;
    }catch{/* Keep the platform inferred from the browser. */}
    return isAndroid;
  }
  let environment;

  const host = document.createElement('div');
  host.dataset.nodidmOverlay='0.54';
  host.style.cssText='all:initial;position:fixed!important;z-index:2147483646!important;pointer-events:none!important;display:block!important;width:max-content!important;height:auto!important;margin:0!important;padding:0!important;inset:auto!important';
  const root = host.attachShadow({mode:'closed'});
  const element=(tag,parent,label='')=>{const n=document.createElement(tag);n.textContent=label;parent.append(n);return n};
  element('style',root,`
    *{box-sizing:border-box;font:500 13px/1.35 system-ui,-apple-system,sans-serif;color:inherit}
    [hidden]{display:none!important}
    section{color:#15352f;pointer-events:auto}
    button,a{min-height:32px;min-width:32px;display:inline-flex;align-items:center;justify-content:center;gap:5px;text-decoration:none;font-weight:650;background:transparent;border:0;cursor:pointer;padding:0 10px;touch-action:manipulation;border-radius:9px;transition:background .16s ease,color .16s ease,transform .14s ease,box-shadow .16s ease,opacity .14s ease}
    button:focus-visible,a:focus-visible,select:focus-visible{outline:2px solid #ffbf42;outline-offset:-2px}
    button:active,a:active{transform:scale(.97);opacity:.82}
    #badge{padding:0;position:relative;width:40px;height:40px;background:transparent}
    #badge svg{width:28px;height:28px;border-radius:50%;border:1.5px solid rgba(128,247,213,.88);box-shadow:0 3px 10px rgba(0,0,0,.55);display:block;padding:4px;color:#80F7D5;background:linear-gradient(145deg,rgba(26,56,67,.94),rgba(13,29,36,.96));transition:transform .16s ease,box-shadow .16s ease,background .16s ease,color .16s ease}
    #badge:hover svg{transform:scale(1.08);color:#fff;background:linear-gradient(145deg,#1d7a64,#0e4e40);box-shadow:0 5px 14px rgba(0,0,0,.68)}
    aside{width:min(344px,94vw);max-height:min(82vh,400px);overflow:auto;overscroll-behavior:contain;background:#fff;border:1px solid rgba(15,76,65,.12);border-radius:14px;box-shadow:0 8px 28px rgba(0,0,0,.22);padding:8px 11px 6px}
    header{display:flex;align-items:center;justify-content:space-between;gap:6px;margin-bottom:4px}
    header strong{display:inline-flex;align-items:center;gap:6px;font-size:13.5px;font-weight:750;letter-spacing:-.01em}
    header strong svg{width:18px;height:18px;border-radius:5px;background:linear-gradient(135deg,#2A4856,#112028);border:1px solid rgba(128,247,213,.4);padding:1.5px;flex-shrink:0}
    header button{min-width:26px;min-height:26px;padding:0;font-size:17px;border-radius:7px;color:#526e67}
    header button:hover{background:#eef6f3;color:#102e29}
    p,small{display:block;margin:0 2px 6px}
    p{font-size:12.5px;font-weight:650;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;color:#102e29}
    #meta{display:flex;flex-wrap:nowrap;overflow-x:auto;scrollbar-width:none;gap:4px;margin:0 2px 7px}
    #meta::-webkit-scrollbar{display:none}
    .chip{display:inline-flex;align-items:center;gap:3px;font-size:11px;font-weight:650;padding:2px 7px;border-radius:6px;background:#eef6f3;color:#0e3b32;white-space:nowrap;flex-shrink:0}
    .chip.fmt{background:#d7f3ea;color:#005a4a}
    small{font-size:11.5px;color:#4a6760;overflow-wrap:anywhere}
    select,textarea{width:100%;background:#eef6f3;color:#102e29;padding:6px 8px;font-size:12px;border:0;border-radius:8px;margin-bottom:6px}
    footer{display:flex;align-items:center;gap:6px;margin-top:2px}
    #dl{background:#006957;color:#fff;flex:1;min-height:34px;font-size:12.5px;white-space:nowrap;box-shadow:0 2px 6px rgba(0,105,87,.28)}
    #dl:hover{background:#005647;transform:translateY(-1px);box-shadow:0 4px 10px rgba(0,105,87,.35)}
    #copy{background:#eef6f3;color:#103931;min-height:34px;font-size:12px;padding:0 10px;white-space:nowrap}
    #copy:hover{background:#dceee8;transform:translateY(-1px)}
    #dl svg,#copy svg{width:14px;height:14px;flex-shrink:0}
    #qlist{display:flex;flex-direction:column;gap:4px;margin-bottom:6px}
    .qrow{justify-content:space-between;flex-wrap:nowrap;background:#f2f8f6;color:#0e332c;padding:0 10px;border-radius:9px;min-height:34px;gap:7px;width:100%;font-size:12px;border:1px solid transparent;white-space:nowrap}
    .qrow svg{width:14px;height:14px;flex-shrink:0;color:#006957}
    .qrow span{font-weight:700;text-align:left;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;min-width:0;flex:1}
    .qrow em{font-style:normal;font-size:11px;font-weight:600;opacity:.86;text-align:right;white-space:nowrap;flex-shrink:0}
    .qrow:hover{background:#dff2eb;border-color:rgba(0,105,87,.22);transform:translateX(1px)}
    #hide{min-height:26px;width:100%;margin-top:4px;font-size:11px;font-weight:600;color:#5a756e;border-radius:7px}
    #hide:hover{background:#f2f7f5;color:#15352f}
    @media(prefers-color-scheme:dark){
      section{color:#ebfffb}
      aside{background:#122422;border-color:rgba(161,227,207,.16);box-shadow:0 8px 28px rgba(0,0,0,.5)}
      p{color:#ebfffb}
      header button{color:#9ebdb5}
      header button:hover{background:#1d3834;color:#fff}
      .chip{background:#1b3430;color:#c9eee4}
      .chip.fmt{background:#17473e;color:#7ef0cb}
      small{color:#9ebdb5}
      select,textarea{background:#1b3430;color:#ebfffb}
      #dl{background:#66e0b7;color:#072a22;box-shadow:0 2px 6px rgba(0,0,0,.3)}
      #dl:hover{background:#7ef0cb}
      #copy{background:#1d3834;color:#d6f5ec}
      #copy:hover{background:#274a45}
      .qrow{background:#1a322e;color:#e7fff9}
      .qrow svg{color:#7ef0cb}
      .qrow:hover{background:#24453f;border-color:rgba(126,240,203,.25)}
      #hide{color:#8eb0a7}
      #hide:hover{background:#1b3430;color:#d6f5ec}
    }
  `);
  const box=element('section',root);
  const badge=element('button',box);
  badge.id='badge';badge.setAttribute('aria-label','NodiDM download options');
  badge.setAttribute('aria-expanded','false');
  // Standalone video documents can block extension image URLs.
  const ns='http://www.w3.org/2000/svg';
  const makeSvg=(vb,d,fill='currentColor')=>{
    const s=document.createElementNS(ns,'svg');
    s.setAttribute('viewBox',vb);s.setAttribute('aria-hidden','true');
    const p=document.createElementNS(ns,'path');
    p.setAttribute('d',d);p.setAttribute('fill',fill);
    s.append(p);return s;
  };
  // Brand Logo (N + Arrow) for NodiDM header vs Action Icon (Download Arrow + Tray) for floating trigger & download buttons
  const brandLogo=makeSvg('0 0 128 128','M24 94V38 C24 30 37 27 42 35 L68 74','none');
  const mark=brandLogo.firstChild;
  mark.setAttribute('stroke','#65E4C1');mark.setAttribute('stroke-width','14');mark.setAttribute('stroke-linecap','round');
  const arrow=document.createElementNS(ns,'path');
  arrow.setAttribute('d','M83 30H97V70H109L90 98 71 70H83Z');arrow.setAttribute('fill','#EFF8FC');
  brandLogo.append(arrow);

  const makeDlSvg=()=>{
    const s=document.createElementNS(ns,'svg');
    s.setAttribute('viewBox','0 0 24 24');s.setAttribute('aria-hidden','true');s.setAttribute('fill','none');
    for(const d of ['M12 4v10.5M7.5 10.5L12 15l4.5-4.5','M5 19h14']){
      const p=document.createElementNS(ns,'path');
      p.setAttribute('d',d);p.setAttribute('stroke','currentColor');p.setAttribute('stroke-width','2.2');
      p.setAttribute('stroke-linecap','round');p.setAttribute('stroke-linejoin','round');
      s.append(p);
    }
    return s;
  };
  badge.append(makeDlSvg());
  if(direct)host.style.setProperty('pointer-events','auto','important');
  const detail=element('aside',box);detail.hidden=true;
  const row=element('header',detail);
  const brand=element('strong',row);
  brand.append(brandLogo,'NodiDM');
  const close=element('button',row,'×');close.setAttribute('aria-label','Close details');
  const info=element('p',detail);
  const metaBar=element('div',detail);metaBar.id='meta';metaBar.hidden=true;
  const qlist=element('div',detail);qlist.id='qlist';qlist.hidden=true;
  const choices=element('select',detail);choices.setAttribute('aria-label','Available media');
  const message=element('small',detail);message.setAttribute('role','status');
  const actions=element('footer',detail);
  const link=element('a',actions);link.id='dl';
  const dlIcon=makeDlSvg();
  const dlText=document.createElement('span');dlText.textContent='Download';
  link.append(dlIcon,dlText);
  const copy=element('button',actions);copy.id='copy';
  copy.append(makeSvg('0 0 24 24','M16 1H4a2 2 0 0 0-2 2v14h2V3h12V1zm3 4H8a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h11a2 2 0 0 0 2-2V7a2 2 0 0 0-2-2zm0 16H8V7h11v14z'),'Copy');
  const manual=element('textarea',detail);manual.readOnly=true;manual.hidden=true;
  const hide=element('button',detail,'Hide on this page');hide.id='hide';
  function renderMetaChips({format,res,dur,size,checking}){
    metaBar.replaceChildren();
    const pills=[];
    if(format)pills.push({text:format,cls:'chip fmt'});
    if(res)pills.push({text:res,cls:'chip'});
    if(dur)pills.push({text:dur,cls:'chip'});
    if(size)pills.push({text:size,cls:'chip'});
    else if(checking)pills.push({text:'Checking size…',cls:'chip'});
    metaBar.hidden=!pills.length;
    for(const item of pills){
      const sp=document.createElement('span');
      sp.className=item.cls;sp.textContent=item.text;
      metaBar.append(sp);
    }
  }
  const valid=s=>{try{const u=new URL(s);return u.protocol==="https:"&&!u.username&&!u.password&&s.length<=8192}catch{return false}};
  const fmtSize=n=>n>0?(n<1048576?Math.ceil(n/1024)+' KiB':n<1073741824?(n/1048576).toFixed(1)+' MiB':(n/1073741824).toFixed(2)+' GiB'):'Size unknown';
  const safeFile=(title,ext)=>((title||'video').replace(/[<>:"/\\|?*\x00-\x1f]/g,'_').trim().slice(0,80)||'video')+'.'+(/^(hls|dash|mpd|m3u8)$/i.test(ext)?'mp4':ext.toLowerCase());

  function parseYtId(href){
    try{
      const u=new URL(href),h=u.hostname.toLowerCase();
      let id='';
      if(h==='youtu.be')id=u.pathname.split('/').filter(Boolean)[0]||'';
      else if(h==='youtube.com'||h.endsWith('.youtube.com')||h==='youtube-nocookie.com'||h.endsWith('.youtube-nocookie.com')){
        const seg=u.pathname.split('/').filter(Boolean);
        if(seg[0]==='watch')id=u.searchParams.get('v')||'';
        else if(['shorts','embed','live','v'].includes(seg[0]))id=seg[1]||'';
      }
      return /^[A-Za-z0-9_-]{11}$/.test(id)?id:'';
    }catch{return ''}
  }

  function inspectYouTube(){
    const id=parseYtId(location.href);
    if(!id)return null;
    const watchUrl='https://www.youtube.com/watch?v='+id;
    if(document.querySelector('#movie_player.ad-showing'))return null;
    if(isAndroid)return null;
    return {id,watchUrl,title:document.title||'Video',fallback:true,
      items:[{quality:'Best available',format:'MP4',pcFormat:'bestvideo+bestaudio/best',trackParam:false}]};

  }

  async function sendToPc(payload){
    message.textContent='Sending to NodiDM Desktop…';
    try{
      const r=await browser.runtime.sendMessage({kind:'nodidm-pc-download',pageUrl:location.href,referer:location.href,confirm:true,showDialog:true,...payload});
      if(r?.ok){
        message.textContent='✓ Sent to NodiDM Desktop!';
      }else{
        message.textContent=r?.error||'NodiDM Desktop is offline. Open NodiDM on PC.';
      }
    }catch{
      message.textContent='Could not contact NodiDM Desktop.';
    }
  }

  function bindAction(anchor,targetUrl,pcPayload){
    anchor.onclick=e=>{
      if(!e.isTrusted||!valid(targetUrl)){e.preventDefault();return}
      if(!isAndroid){
        e.preventDefault();
        sendToPc(pcPayload);
        return;
      }
      clearTimeout(fallback);
      fallback=setTimeout(()=>{if(!document.hidden&&!detail.hidden){message.textContent='App not opened? Check Open links in apps or copy the link.';position()}},1800);
    };
  }

  const hlsParsed = new Map();
  async function parseHlsMaster(m3u8Url){
    if(hlsParsed.has(m3u8Url))return hlsParsed.get(m3u8Url);
    try{
      const res=await fetch(m3u8Url,{credentials:'omit',signal:AbortSignal.timeout(8000)});
      if(!res.ok||!res.body||Number(res.headers.get("content-length"))>1048576)return null;
      const reader=res.body.getReader(),decoder=new TextDecoder();
      let text="",size=0;
      for(;;){
        const {done,value}=await reader.read();
        if(done)break;
        size+=value.byteLength;
        if(size>1048576){await reader.cancel();return null}
        text+=decoder.decode(value,{stream:true});
      }
      text+=decoder.decode();
      if(!/#EXT-X-STREAM-INF/i.test(text))return null;
      const lines=text.split(/\r?\n/), items=[], seen=new Set();
      if(isAndroid && /^#EXT-X-SESSION-KEY:/im.test(text))return null;
      const separateAudio=new Set();
      if(isAndroid)for(const line of lines){
        if(/^#EXT-X-MEDIA:/i.test(line)&&/[: ,]TYPE=AUDIO(?:,|$)/i.test(line)&&/[, ]URI="/i.test(line)){
          const group=line.match(/GROUP-ID="([^"]+)"/i)?.[1];
          if(group)separateAudio.add(group);
        }
      }
      const dur=Number(active?.duration)>0&&isFinite(active.duration)?active.duration:0;
      for(let i=0;i<lines.length;i++){
        const l=lines[i].trim();
        if(!l.startsWith('#EXT-X-STREAM-INF:'))continue;
        let next='';
        while(i+1<lines.length&&!lines[i+1].startsWith("#EXT-X-STREAM-INF:")){
          const line=lines[++i].trim();if(line&&!line.startsWith("#")){next=line;break}
        }
        if(!next)continue;
        if(separateAudio.has(l.match(/[, ]AUDIO="([^"]+)"/i)?.[1]))continue;
        const child=new URL(next,res.url||m3u8Url);
        if(isAndroid && !/\.m3u8$/i.test(child.pathname))continue;
        const abs=child.href;
        if(!valid(abs)||seen.has(abs))continue;
        seen.add(abs);
        const bw=Number(l.match(/BANDWIDTH=(\d+)/i)?.[1])||0;
        const resM=l.match(/RESOLUTION=(\d+)x(\d+)/i);
        const h=resM?Number(resM[2]):0;
        const tier=h>=2160?' 4K':h>=1440?' 2K':h>=720?' HD':'';
        const kbps=bw>0?Math.round(bw/1000)+' kbps':'';
        const bytes=bw>0&&dur>0?Math.round(bw*dur/8):0;
        items.push({id:h?h+'p':'hls',h,bw,url:abs,quality:(h?h+'p'+tier:(kbps||'HLS Stream')),format:kbps?('HLS · '+kbps):'HLS',bytes,trackParam:false});
      }
      items.sort((a,b)=>(b.h-a.h)||(b.bw-a.bw));
      if(items.length){if(hlsParsed.size>=8)hlsParsed.delete(hlsParsed.keys().next().value);hlsParsed.set(m3u8Url,items);return items}
    }catch{/* Cross-origin or network error; fall back to direct playlist link. */}
    return null;
  }

  function durationText(value=active?.duration){
    if(!Number.isFinite(value)||value<=0)return '';
    const seconds=Math.round(value);
    const time=[Math.floor(seconds/60)%60,seconds%60].map(n=>String(n).padStart(2,'0')).join(':');
    return seconds>=3600?Math.floor(seconds/3600)+':'+time:time;
  }
  function directRows(urls){
    const sources=Array.from(active?.querySelectorAll('source[src]')||[]);
    return urls.map(url=>{
      const source=sources.find(s=>s.src===url);
      const label=[source?.dataset.quality,source?.getAttribute('label'),source?.getAttribute('res'),new URL(url).pathname].join(' ');
      const height=url===active?.currentSrc&&active.videoHeight||Number(label.match(/(?:^|[^\d])(\d{3,4})p(?:\b|_)/i)?.[1])||Number(source?.dataset.height)||Number(label.match(/\d{3,5}x(\d{2,4})/i)?.[1])||0;
      const format=hints.get(url)?.format||new URL(url).pathname.match(/\.([a-z0-9]{2,5})$/i)?.[1].toUpperCase()||'Media';
      return {url,format,duration:source||url===active?.currentSrc?active?.duration:0,quality:height?height+'p':mediaTitle(url),bytes:hints.get(url)?.bytes||0,trackParam:false};
    });
  }
  function renderQualityRows(targetUrl,title,items){
    qlist.replaceChildren();
    qlist.hidden=false;
    for(const item of items){
      const rowUrl=item.url||targetUrl;
      const rowLink=document.createElement('a');
      rowLink.className='qrow';
      const isAud=item.id==='audio'||item.format==='M4A';
      rowLink.href=isAndroid
        ? ('nodidm://download/v1?url='+encodeURIComponent(rowUrl)+(item.trackParam===false?'':'&track='+encodeURIComponent(item.id))+'&title='+encodeURIComponent((title||'video').slice(0,120)))
        : '#nodidm-pc';
      rowLink.append(makeDlSvg());
      element('span',rowLink,(isAud?'Audio · ':'')+item.quality);
      const meta=element('em',rowLink);
      const updateMeta=bytes=>{
        meta.textContent=[item.format,(bytes&&(item.estimated||item.format.startsWith('HLS'))?'≈ ':'')+fmtSize(bytes),durationText(item.duration)].filter(Boolean).join(' · ');
        if(rowLink.isConnected)position();
      };
      updateMeta(item.bytes);
      if(item.url&&!item.bytes&&!item.format.startsWith('HLS')&&!isAndroid){
        browser.runtime.sendMessage({kind:'nodidm-pc-probe',url:rowUrl,pageUrl:location.href,referer:location.href}).then(result=>{
          if(!rowLink.isConnected||detail.hidden)return;
          if(result?.offline)message.textContent='Open NodiDM on your computer.';
          if(result?.ok)updateMeta(Number(result.data?.formats?.[0]?.size)||0);
        }).catch(()=>{});
      }else if(!item.bytes&&isAndroid&&valid(rowUrl)&&new URL(rowUrl).origin===location.origin){
        readLength(rowUrl).then(updateMeta);
      }
      bindAction(rowLink,rowUrl,{
        url:rowUrl,
        filename:safeFile(item.url?mediaTitle(rowUrl):title,isAud?'m4a':item.format.split(' ')[0]),
        formatId:item.pcFormat||'',
        totalBytes:item.bytes||0,
        sizeEstimated:!!item.estimated||item.format.startsWith('HLS')
      });
      qlist.append(rowLink);
    }
  }

  async function maybeProbeOnPc(targetUrl){
    const seq=++probeSeq;
    if(pcProbed.get(targetUrl)?.expires>Date.now())return pcProbed.get(targetUrl);
    message.textContent='Loading available qualities from NodiDM PC…';
    try{
      const r=await browser.runtime.sendMessage({kind:'nodidm-pc-probe',url:targetUrl,pageUrl:location.href,referer:location.href});
      if(seq!==probeSeq)return null;
      if(r?.ok&&Array.isArray(r.data?.formats)&&r.data.formats.length){
        const entry={expires:Date.now()+300000,
          title:String(r.data.title||document.title||'video').trim(),
          items:r.data.formats.map(f=>({
            id:String(f.id||''),
            pcFormat:String(f.id||''),
            quality:String(f.quality||f.label||(f.height?f.height+'p':'Best')),
            format:String(f.ext||(f.isAudio?'M4A':'MP4')).toUpperCase(),
            bytes:Number(f.size)||0,estimated:!!f.estimated,duration:Number(r.data.duration)||undefined,
            trackParam:false
          }))
        };
        if(pcProbed.size>=12)pcProbed.delete(pcProbed.keys().next().value);
        pcProbed.set(targetUrl,entry);
        return entry;
      }
      if(r?.offline)message.textContent='NodiDM PC app is offline. Start NodiDM on your computer.';
    }catch{/* Ignore */}
    return null;
  }

  function currentCopyUrl(){
    const yt=inspectYouTube();
    if(yt?.watchUrl)return yt.watchUrl;
    if(valid(choices.value))return choices.value;
    return !isAndroid&&MAJOR_RE.test(location.href)?location.href:'';
  }

  // Direct media documents may start their request before the content script exists.
  const lengths=new Map();
  function readLength(url){
    if(lengths.has(url))return lengths.get(url);
    const pending=fetch(url,{method:'HEAD',credentials:'omit',referrerPolicy:'no-referrer',
      redirect:'error',signal:AbortSignal.timeout(5500)}).then(r=>{
      if(r.status!==200||!/^video\//i.test(r.headers.get('content-type')||'')||
         !/^(identity)?$/i.test(r.headers.get('content-encoding')||''))return 0;
      const n=Number(r.headers.get('content-length'));
      return Number.isSafeInteger(n)&&n>0?n:0;
    }).catch(()=>0);
    if(lengths.size>=8)lengths.delete(lengths.keys().next().value);
    lengths.set(url,pending);
    pending.then(n=>{if(!n&&lengths.get(url)===pending)lengths.delete(url)});
    return pending;
  }
  function mediaTitle(url){
    const suffix=/(?:\.(?:mp4|mov|m4v|mkv|webm|ogg|mp3|m4a|m3u8|mpd))+$/i;
    const clean=s=>String(s||'').replace(/\s+/g,' ').trim().replace(suffix,'');
    const pageTitle=clean(
      active?.getAttribute('aria-label')||
      active?.title||
      document.querySelector('meta[property="og:title"]')?.content||
      document.querySelector('meta[name="twitter:title"]')?.content||
      document.querySelector('h1')?.textContent||
      document.title
    );
    let name=clean(hints.get(url)?.filename);
    if(!name && valid(url)){
      const file=new URL(url).pathname.split('/').pop();
      try{if(/\.(mp4|mov|m4v|mkv|webm|ogg|mp3|m4a|m3u8|mpd)$/i.test(file))name=clean(decodeURIComponent(file))}catch{}
    }
    const looksGeneric=!name||name.length<4||/^(master|index|playlist|stream|manifest|file|media|video|videoplayback|download|clip|output|source|hd|sd|\d+p?|[0-9a-f_-]{12,}|[a-z0-9_-]*\d{5,}[a-z0-9_-]*)$/i.test(name);
    const chosen=(looksGeneric&&pageTitle)?pageTitle:(name||pageTitle||'Video');
    return Array.from(chosen).slice(0,100).join('')||'Video';
  }
  function select(){
    const serial=++selection;
    probeSeq++;
    const stillOpen=()=>serial===selection&&!detail.hidden;
    manual.value='';manual.hidden=true;metaBar.hidden=true;
    const yt=inspectYouTube();
    if(yt){
      choices.hidden=true;link.hidden=true;
      qlist.replaceChildren();
      if(yt.error){
        qlist.hidden=true;actions.hidden=true;
        info.textContent='YouTube';
        message.textContent=yt.error;
        return;
      }
      info.textContent=yt.title;
      actions.hidden=false;
      renderQualityRows(yt.watchUrl,yt.title,yt.items);
      message.textContent=isAndroid?'Choose a quality. Nodi Browser saves supported streams as TS or ZIP.':'Click any quality to download in NodiDM PC.';
      if(!isAndroid&&yt.fallback){
        maybeProbeOnPc(yt.watchUrl).then(probed=>{
          if(probed&&stillOpen()){
            info.textContent=probed.title;
            renderQualityRows(yt.watchUrl,probed.title,probed.items);
            message.textContent='Click any quality to download in NodiDM PC.';
            position();
          }
        });
      }
      return;
    }
    qlist.hidden=true;qlist.replaceChildren();link.hidden=false;
    choices.hidden=choices.options.length<2;
    const url=choices.value;
    const ok=valid(url), hint=hints.get(url);
    if(!isAndroid && (!ok || /\.(m3u8|mpd)(?:$|[?#])/i.test(url) || ['HLS','DASH'].includes(hint?.format)) && (ok || MAJOR_RE.test(location.href))){
      const probeTarget=ok?url:location.href;
      const cached=pcProbed.get(probeTarget);
      if(cached?.expires>Date.now()){
        choices.hidden=choices.options.length<2;link.hidden=true;actions.hidden=false;
        info.textContent=cached.title;
        renderQualityRows(probeTarget,cached.title,cached.items);
        message.textContent='Click any quality to download in NodiDM PC.';
        return;
      }
      info.textContent=(ok?mediaTitle(url):(document.title||'Video')).trim();
      link.hidden=!ok;actions.hidden=!ok;
      if(ok){
        link.href='#nodidm-pc';
        bindAction(link,url,{url,filename:safeFile(mediaTitle(url),hint?.format||'mp4'),formatId:'',totalBytes:hint?.bytes||0,sizeEstimated:false});
      }
      maybeProbeOnPc(probeTarget).then(probed=>{
        if(!stillOpen())return;
        if(probed){
          choices.hidden=choices.options.length<2;link.hidden=true;actions.hidden=false;
          info.textContent=probed.title;
          renderQualityRows(probeTarget,probed.title,probed.items);
          message.textContent='Click any quality to download in NodiDM PC.';
          position();
        }else if(/\.(m3u8|mpd)(?:$|[?#])/i.test(url)||['HLS','DASH'].includes(hint?.format)){
          actions.hidden=true;
          message.textContent='Stream engine unavailable on PC. Install yt-dlp in NodiDM or open in Nodi Browser for Android.';
          position();
        }
      });
      return;
    }
    const urls=Array.from(choices.options,o=>o.value).slice(0,12);
    if(ok&&urls.length&&urls.every(u=>/^(mp4|webm|mkv|mov|ogg|m4a|mp3)$/i.test(hints.get(u)?.format)||/\.(mp4|m4v|webm|mkv|mov|avi|3gp|ogv|ogg|flv|mpg|mpeg|mp3|m4a)(?:$|[?#])/i.test(u))){
      choices.hidden=true;
      link.hidden=true;
      actions.hidden=false;
      info.textContent=mediaTitle(url);
      renderQualityRows(url,info.textContent,directRows(urls));
      message.textContent=isAndroid?'Tap a file to send to Nodi Browser.':'Click a file to send to NodiDM PC.';
      return;
    }
    let format=hint?.format||(ok?new URL(url).pathname.match(/\.(mp4|webm|mp3|m4a|m3u8|mpd|mkv)$/i)?.[1]?.toUpperCase():'Browser stream')||'MP4';
    const vw=active?.videoWidth||0, vh=active?.videoHeight||0;
    const resText=(vh&&(!ok||active.currentSrc===url||active.currentSrc?.startsWith('blob:')))?(vw?`${vw}×${vh} (${vh}p)`:`${vh}p`):'';
    const cleanTitle=mediaTitle(url);
    const outFmt=/^(hls|dash|mpd|m3u8|media)$/i.test(format)?'MP4':format.toUpperCase();
    info.textContent=cleanTitle;
    info.title=cleanTitle;
    dlText.textContent='Download '+outFmt;
    renderMetaChips({
      format:format===outFmt?outFmt:`${format} → ${outFmt}`,
      res:resText,
      dur:durationText(),
      size:hint?.bytes?fmtSize(hint.bytes):'',
      checking:!isAndroid&&ok&&!hint?.bytes
    });
    actions.hidden=!ok;
    if(ok){
      link.href=isAndroid?('nodidm://download/v1?url='+encodeURIComponent(url)+'&title='+encodeURIComponent(cleanTitle)):'#nodidm-pc';
      const applyDetails=(bytes,detectedFmt,detectedHeight,detectedDur)=>{
        if(!stillOpen()||choices.value!==url)return;
        const fmt=(detectedFmt||format||'MP4').toUpperCase();
        const targetExt=/^(HLS|DASH|MPD|M3U8|MEDIA)$/i.test(fmt)?'MP4':fmt;
        const filename=safeFile(cleanTitle,targetExt);
        const h=detectedHeight||vh;
        const res=h?(vw&&h===vh?`${vw}×${vh} (${h}p)`:`${h}p`):'';
        info.textContent=cleanTitle;
        info.title=filename;
        dlText.textContent='Download '+targetExt;
        renderMetaChips({
          format:fmt===targetExt?targetExt:`${fmt} → ${targetExt}`,
          res,
          dur:durationText(detectedDur||active?.duration),
          size:bytes>0?fmtSize(bytes):'Size unknown'
        });
        bindAction(link,url,{url,filename,formatId:'',totalBytes:bytes||0,sizeEstimated:false});
        position();
      };
      bindAction(link,url,{url,filename:safeFile(cleanTitle,outFmt),formatId:'',totalBytes:hint?.bytes||0,sizeEstimated:false});
      if(!isAndroid&&!hint?.bytes){
        browser.runtime.sendMessage({kind:'nodidm-pc-probe',url,pageUrl:location.href,referer:location.href}).then(result=>{
          if(!stillOpen()||choices.value!==url)return;
          if(result?.ok&&Array.isArray(result.data?.formats)&&result.data.formats.length>1){
            const items=result.data.formats.map(f=>({
              id:String(f.id||''),pcFormat:String(f.id||''),
              quality:String(f.quality||f.label||(f.height?f.height+'p':'Best')),
              format:String(f.ext||(f.isAudio?'M4A':'MP4')).toUpperCase(),
              bytes:Number(f.size)||0,estimated:!!f.estimated,duration:Number(result.data.duration)||undefined,trackParam:false
            }));
            metaBar.hidden=true;
            link.hidden=true;
            renderQualityRows(url,result.data.title||cleanTitle,items);
            message.textContent='Click any quality to download in NodiDM PC.';
            position();
            return;
          }
          const f=result?.ok?result.data?.formats?.[0]:null;
          applyDetails(Number(f?.size)||0,f?.ext||format,Number(f?.height)||vh,Number(result?.data?.duration)||0);
        }).catch(()=>applyDetails(0,format,vh,0));
      }else if(active.currentSrc===url&&/^(mp4|webm|mkv|mov|m4v|ogg)$/i.test(format)){
        applyDetails(hint?.bytes||0,format,vh,0);
        if(!hint?.bytes&&new URL(url).origin===location.origin)readLength(url).then(b=>applyDetails(b,format,vh,0));
      }
      if(format==='HLS'||/\.m3u8(?:$|[?#&/])/i.test(url)){
        parseHlsMaster(url).then(hlsItems=>{
          if(hlsItems&&hlsItems.length&&stillOpen()){
            info.textContent=cleanTitle;
            metaBar.hidden=true;
            renderQualityRows(url,cleanTitle,hlsItems);
            link.hidden=true;
            message.textContent=isAndroid?'Tap any quality to download in NodiDM.':'Click any quality to download in NodiDM PC.';
            position();
          }
        });
      }
    }else link.removeAttribute('href');
    message.textContent=ok?(isAndroid?new URL(url).hostname:'Click Download to send to NodiDM PC.'):'No direct file or supported playlist is available for this video.';
  }
  async function expand(open){
    clearTimeout(fallback);
    const id=++selection;
    if(open)await (environment??=ensureEnv());
    if(id!==selection||!active)return;
    probeSeq++;
    detail.hidden=!open;badge.hidden=open;
    badge.setAttribute('aria-expanded',String(open));
    if(open)select();
    else{manual.value='';manual.hidden=true}
    if(host.isConnected)position();
  }
  function clear(){
    selection++;probeSeq++;clearTimeout(fallback);
    host.remove();detail.hidden=true;badge.hidden=false;badge.setAttribute('aria-expanded','false');
    current=null;active=null;
    choices.replaceChildren();qlist.replaceChildren();link.removeAttribute('href');
  }
  badge.onclick=()=>expand(true);
  close.onclick=()=>expand(false);
  hide.onclick=()=>{dismissed=true;clear()};
  choices.onchange=select;
  const outside=e=>{
    if(!detail.hidden&&!e.composedPath().includes(host))expand(false);
    if(!e.isTrusted||e.composedPath().includes(host))return;
    for(const v of visible){
      const r=v.getBoundingClientRect();
      if(e.clientX>=r.left&&e.clientX<=r.right&&e.clientY>=r.top&&e.clientY<=r.bottom){touched.set(v,performance.now());schedule()}
    }
  };
  for(const event of ['pointerdown'])window.addEventListener(event,outside,{capture:true,passive:true});
  document.addEventListener('keydown',e=>{if(e.key==='Escape'&&!detail.hidden)expand(false)});
  copy.onclick=async e=>{
    const target=currentCopyUrl();
    if(!e.isTrusted||!valid(target))return;
    try{await navigator.clipboard.writeText(target);message.textContent='Copied. Paste in NodiDM.'}
    catch{manual.hidden=false;manual.value=target;manual.select();message.textContent='Select and copy this link manually.'}
  };
  function position(){
    if(!active)return;
    const r=active.getBoundingClientRect(), view=window.visualViewport;
    const x=view?.offsetLeft||0,y=view?.offsetTop||0;
    const right=Math.min(x+(view?.width||innerWidth),r.right);
    const bottom=y+(view?.height||innerHeight);
    host.style.setProperty('left',Math.max(x+3,right-host.offsetWidth-6)+'px','important');
    host.style.setProperty('top',Math.max(y+3,Math.min(bottom-host.offsetHeight-5,r.top+5))+'px','important');
  }
  function choose(){
    const full=document.fullscreenElement;
    const candidates=[];
    for(const v of visible){
      if(!v.isConnected){visible.delete(v);continue}
      if(full&&full!==v&&!full.contains(v))continue;
      const r=v.getBoundingClientRect();
      const width=Math.min(r.right,innerWidth)-Math.max(0,r.left);
      const height=Math.min(r.bottom,innerHeight)-Math.max(0,r.top);
      const area=width*height;
      if(width<Math.min(128,innerWidth*.6)||height<72||area<r.width*r.height*.35)continue;
      const css=getComputedStyle(v);
      if(css.visibility!=='visible'||+css.opacity===0||v.closest('[hidden],[aria-hidden="true"]'))continue;
      const primary=!!v.closest('#movie_player,.html5-video-player:not(.ytp-inline-preview-ui),[data-main-player],.video-js,.plyr')||direct||!!full;
      const preview=v.closest('.ytp-inline-preview-ui,ytd-moving-thumbnail-renderer,ytm-thumbnail-cover,ytm-rich-item-renderer,ytm-video-with-context-renderer,ytm-video-preview,ytm-moving-thumbnail-renderer,ytd-video-preview,ytd-thumbnail,ytm-shorts-lockup-view-model,ytm-compact-video-renderer,[class*="thumbnail" i],[class*="preview" i],[class*="carousel" i],[class*="slideshow" i],[data-preview],[data-thumbnail]');
      if (preview && !full && !v.closest("#movie_player:not(.ytp-inline-preview-ui),[data-main-player]"))continue;
      const intent=touched.has(v)&&performance.now()-touched.get(v)<12000;
      const playing=!v.paused&&!v.ended;
      if(!primary&&!intent&&!v.controls&&(v.muted||v.defaultMuted||!v.volume)&&(v.loop||v.duration<=30))continue;
      if(!primary&&!intent&&!v.controls&&v.muted&&r.width<innerWidth*.53)continue;
      if (v.mediaKeys || encrypted.has(v) || (v.ended && !direct) || (!playing && !seenPlaying.has(v) && !v.controls && !direct && !(primary && v.readyState>=1))) continue;
      if (!v.currentSrc && !v.src && !v.srcObject && !v.querySelector("source[src]")) continue;
      if (playing) seenPlaying.add(v);
      const priority=(primary?6:0)+(intent?4:0)+(playing ? (v.muted ? 3 : 8) : 0)+(v.controls?1:0)+(v===lastMain?1:0);
      candidates.push({v,area,priority,playing});
    }
    candidates.sort((a,b)=>b.priority-a.priority||b.area-a.area);
    const biggest=Math.max(0,...candidates.map(c=>c.area));
    const best=candidates.find(c=>c.area>=biggest*.50);
    if(!best)return null;
    return best.v;
  }
  function update(){
    frame=0;
    if(page!==location.href){
      page=location.href;hints.clear();clear();dismissed=false;lastMain=null;
    }
    if(dismissed||document.hidden){clear();return}
    const best=choose();
    if(!best){clear();return}
    const src=best.currentSrc||best.src;
    if(!src&&!best.srcObject&&!best.querySelector('source[src]')){clear();return}
    if (current?.src===src && best===active && current.revision===revision &&
        current.height===best.videoHeight && current.duration===best.duration && document.fullscreenElement===current.full && host.isConnected) {
      position();return;
    }
    const urls=valid(src)?[src]:[];
    if(valid(best.src)&&!urls.includes(best.src))urls.push(best.src);
    if(!best.srcObject)for(const s of best.querySelectorAll('source[src]')){
      if(valid(s.src)&&!urls.includes(s.src))urls.push(s.src);
    }
    if(hints.size){
      const others=new Set(Array.from(document.querySelectorAll('video'),v=>v.currentSrc||v.src));
      const detected=[...hints].filter(([url,h])=>!others.has(url)&&valid(url)&&(['HLS','DASH','MP4','WEBM','MKV'].includes(h.format.toUpperCase())||/\.(m3u8|mpd|mp4|webm|mkv)(?:$|\?)/i.test(url)));
      detected.sort((a,b)=>{
        const score=([u,h])=>(/master|index|playlist/i.test(u)?400:0)+(['HLS','DASH'].includes(h.format)?200:100)+Math.min(99,Math.floor((h.bytes||0)/1048576));
        return score(b)-score(a);
      });
      for(const [u] of detected){if(!urls.includes(u))urls.push(u)}
    }
    if(best!==active||current?.src!==src){clear();active=best}
    lastMain=best;
    const ytId=parseYtId(location.href);
    const key=JSON.stringify([ytId,urls.map(u=>[u,hints.get(u)?.format,hints.get(u)?.filename,hints.get(u)?.bytes]),best.videoHeight,best.duration,isAndroid]);
    if(current)Object.assign(current,{revision,height:best.videoHeight,duration:best.duration,full:document.fullscreenElement});
    if(key!==current?.key){
      current={src,key,revision,height:best.videoHeight,duration:best.duration,full:document.fullscreenElement};
      const old=choices.value;
      choices.replaceChildren();
      for(const url of urls){
        const u=new URL(url);
        const opt=element('option',choices,(hints.get(url)?.format||'Media')+' · '+u.hostname+' · '+u.pathname.split('/').pop().slice(0,42));
        opt.value=url;
      }
      if(urls.includes(old))choices.value=old;
      choices.hidden=urls.length<2||!!ytId;
      if(!detail.hidden)select();
    }
    const full=document.fullscreenElement;
    const parent=full&&full!==best?full:direct&&document.body?document.body:document.documentElement;
    if(host.parentNode!==parent)parent.append(host);
    position();
  }
  function schedule(){
    if(!frame&&!document.hidden)frame=requestAnimationFrame(update);
  }
  const resize=new ResizeObserver(schedule);
  // Track CSS changes only along the visible players' ancestor chains.
  const appearance=new MutationObserver(schedule);
  function observePlayers(){
    appearance.disconnect();
    const observed=new Set();
    for(const v of visible){
      for(let el=v;el&&!observed.has(el);el=el.parentElement){
        observed.add(el);
        appearance.observe(el,{attributes:true,attributeFilter:['style','class','hidden','aria-hidden']});
      }
    }
  }
  for(const name of ['transitionend','animationend']){
    document.addEventListener(name,e=>{
      if(visible.size && e.target instanceof Element && [...visible].some(v=>e.target.contains(v)))schedule();
    },true);
  }
  const io=new IntersectionObserver(entries=>{
    for(const e of entries){
      if(e.isIntersecting&&e.target.isConnected)visible.add(e.target);
      else visible.delete(e.target);
    }
    observePlayers();schedule();
  },{threshold:[0,.48,1]});
  function scan(node,add){
    if (node.nodeType !== 1 || node === host) return;
    if (node.matches("source")) { revision++;schedule(); return; }
    if (!node.childElementCount && !node.matches("video")) return;
    const list=node.matches('video')?[node]:node.querySelectorAll('video');
    for(const v of list){
      revision++;
      if(add){io.observe(v);resize.observe(v)}
      else{io.unobserve(v);resize.unobserve(v);if(visible.delete(v))observePlayers();if(v===lastMain)lastMain=null;schedule()}
    }
  }
  // Firefox may construct a media document without a childList notification.
  // Reconcile once at load, then rely on media events and observers.
  function reconcile(){
    for(const video of document.querySelectorAll('video')){
      io.observe(video);resize.observe(video);
    }
    schedule();
  }
  reconcile();
  if(document.readyState!=='complete')window.addEventListener('load',reconcile,{once:true});
  new MutationObserver(records=>{
    for(const r of records){
      if(r.type==='attributes'){if(r.target.matches('video,source')){revision++;schedule()}continue}
      for(const n of r.removedNodes){
        if(n===host&&active&&!host.isConnected&&!dismissed)schedule();
        scan(n,false);
      }
      for(const n of r.addedNodes)scan(n,true);
    }
  }).observe(document,{subtree:true,childList:true,attributes:true,attributeFilter:['src','controls']});
  for(const name of ['play','playing','pause','ended','volumechange','resize','loadedmetadata','loadeddata','canplay','emptied','encrypted']){
    document.addEventListener(name,e=>{
      if(e.target.tagName!=='VIDEO')return;
      if(e.target.isConnected){io.observe(e.target);resize.observe(e.target)}
      revision++;
      if(name==='encrypted')encrypted.add(e.target);
      if(name==='emptied'){encrypted.delete(e.target);seenPlaying.delete(e.target);if(active===e.target)clear()}
      schedule();
    },true);
  }
  window.addEventListener('pageshow',e=>{if(e.persisted)reconcile()});
  for(const name of ['resize','popstate','hashchange'])window.addEventListener(name,schedule);
  document.addEventListener('fullscreenchange',schedule);
  for(const name of ['resize','scroll'])window.visualViewport?.addEventListener(name,schedule,{passive:true});
  window.addEventListener('scroll',()=>{if(visible.size&&!dismissed)schedule()},{passive:true,capture:true});
  document.addEventListener('visibilitychange',()=>{
    if(document.hidden){cancelAnimationFrame(frame);frame=0;clear()}
    else schedule();
  });
  browser.runtime.onMessage.addListener((m,sender,reply)=>{
    if(m.kind==='nodidm-list'){
      dismissed=false;cancelAnimationFrame(frame);update();
      const yt=inspectYouTube();
      reply({
        duration:durationText(),
        titles:host.isConnected ? Array.from(choices.options,o=>mediaTitle(o.value)):[],
        urls:host.isConnected ? Array.from(choices.options,o=>o.value):[],
        yt:yt&&!yt.error?{watchUrl:yt.watchUrl,title:yt.title,items:yt.items,fallback:!!yt.fallback}:null,
        ytError:yt?.error||'',
        videoCount:document.querySelectorAll('video').length,
        active:!!active
      });
      return true;
    }
    if(m.kind!=='nodidm-media'||!valid(m.url)||(m.originOnly?m.page!==location.origin:m.page.split('#')[0]!==location.href.split('#')[0]))return;
    if(page!==location.href){cancelAnimationFrame(frame);update()}
    const old=hints.get(m.url);
    if(old&&!m.bytes)m.bytes=old.bytes;
    if(old&&old.format===m.format&&old.bytes===m.bytes&&old.filename===m.filename)return;
    if(!old&&hints.size>=12)hints.delete(hints.keys().next().value);
    hints.set(m.url,m);revision++;schedule();
  });
})();
