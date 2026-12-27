var browser = chrome;
(async()=>{
  const status=document.querySelector('#status'), main=document.querySelector('main'), modeEl=document.querySelector('#badge');
  const formatBytes=n=>n>0?(n<1048576?Math.ceil(n/1024)+' KiB':n<1073741824?(n/1048576).toFixed(1)+' MiB':(n/1073741824).toFixed(2)+' GiB'):'';
  const safeName=(title,ext)=>((title||'video').replace(/[<>:"/\\|?*\x00-\x1f]/g,'_').trim().slice(0,80)||'video')+'.'+ext.toLowerCase();
  const env=await browser.runtime.sendMessage({kind:'nodidm-env'}).catch(()=>({isAndroid:true}));
  const isAndroid=Boolean(env?.isAndroid);
  if(isAndroid){
    modeEl.textContent='Android';
  }else{
    const health=await browser.runtime.sendMessage({kind:'nodidm-pc-health'}).catch(()=>({online:false}));
    modeEl.textContent=health?.online?'PC Online':'PC Offline';
    if(!health?.online)modeEl.classList.add('off');
  }
  const [tab]=await browser.tabs.query({active:true,currentWindow:true});
  if(!tab||tab.incognito){status.textContent='Unavailable in private tabs.';return}
  const allowed=await browser.permissions.contains({origins:['https://*/*','http://*/*']});
  if(!allowed){
    status.textContent='Allow access to video sites, then reload.';
    const grant=document.createElement('button');grant.className='alt';grant.textContent='Allow site access';
    grant.onclick=async()=>{status.textContent=await browser.permissions.request({origins:['https://*/*','http://*/*']})?'Reload your video page.':'Access declined.'};
    main.append(grant);return;
  }
  const ns='http://www.w3.org/2000/svg';
  const makeIcon=paths=>{
    const s=document.createElementNS(ns,'svg');
    s.setAttribute('viewBox','0 0 24 24');s.setAttribute('aria-hidden','true');s.setAttribute('fill','none');
    for(const d of paths){
      const p=document.createElementNS(ns,'path');
      p.setAttribute('d',d);p.setAttribute('stroke','currentColor');p.setAttribute('stroke-width','2.1');
      p.setAttribute('stroke-linecap','round');p.setAttribute('stroke-linejoin','round');
      s.append(p);
    }
    return s;
  };
  const dlSvg=()=>makeIcon(['M12 4v10.5M7.5 10.5L12 15l4.5-4.5','M5 19h14']);
  const copySvg=()=>makeIcon(['M9 9h10v11H9z','M5 15H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1h10a1 1 0 0 1 1 1v1']);
  const reply=await browser.tabs.sendMessage(tab.id,{kind:'nodidm-list'},{frameId:0}).catch(()=>null);
  function addRow(label,meta,androidHref,pcPayload){
    const lead=document.createElement('div');lead.className='row-lead';
    const l=document.createElement('strong');l.textContent=label;
    lead.append(dlSvg(),l);
    if(isAndroid){
      const a=document.createElement('a');a.href=androidHref;
      a.onclick=()=>{status.textContent='If Nodi did not open, install Nodi Browser and allow external links.';};
      const r=document.createElement('span');r.textContent=meta;
      a.append(lead,r);main.append(a);
    }else{
      const b=document.createElement('button');
      const r=document.createElement('span');r.textContent=meta;
      b.append(lead,r);
      b.onclick=async()=>{
        b.disabled=true;r.textContent='Sending…';
        const res=await browser.runtime.sendMessage({kind:'nodidm-pc-download',...pcPayload,confirm:true,showDialog:true,pageUrl:tab.url||''}).catch(()=>null);
        b.disabled=false;r.textContent=res?.ok?'✓ Sent':meta;
        status.textContent=res?.ok?'Sent to NodiDM Desktop!':(res?.error||'NodiDM PC app is offline.');
      };
      main.append(b);
    }
  }
  function makeCopyBtn(text,url){
    const copy=document.createElement('button');copy.className='alt';
    const lbl=document.createElement('strong');lbl.textContent=text;
    copy.append(copySvg(),lbl);
    copy.onclick=async()=>{try{await navigator.clipboard.writeText(url);lbl.textContent='Copied'}catch{const t=document.createElement('textarea');t.value=url;t.readOnly=true;main.append(t);t.select()}};
    return copy;
  }
  if(reply?.yt?.error){status.textContent=reply.yt.error;return;}
  if(reply?.yt){
    status.textContent=reply.yt.title;
    for(const item of reply.yt.items){
      const meta=item.format+(item.bytes>0?' · '+formatBytes(item.bytes):'');
      const href='nodidm://download/v1?url='+encodeURIComponent(reply.yt.watchUrl)+'&track='+encodeURIComponent(item.id)+'&title='+encodeURIComponent(reply.yt.title.slice(0,55));
      addRow((item.id==='audio'?'Audio · ':'')+item.quality,meta,href,{
        url:reply.yt.watchUrl,filename:safeName(reply.yt.title,item.format),formatId:item.pcFormat||'',totalBytes:item.bytes||0,sizeEstimated:true
      });
    }
    main.append(makeCopyBtn('Copy video link',reply.yt.watchUrl));return;
  }
  const urls=reply?.urls||[];
  if(!urls.length&&/^https?:\/\/.+\.(mp4|webm|m4v|mkv|mp3|m4a)(?:[?#]|$)/i.test(tab.url||''))urls.push(tab.url);
  if(!isAndroid&&!urls.length&&/^https?:\/\//.test(tab.url||'')){
    status.textContent='Checking qualities via NodiDM PC…';
    const probed=await browser.runtime.sendMessage({kind:'nodidm-pc-probe',url:tab.url,pageUrl:tab.url}).catch(()=>null);
    if(probed?.ok&&Array.isArray(probed.data?.formats)&&probed.data.formats.length){
      const title=probed.data.title||tab.title||'Video';
      status.textContent=title;
      for(const f of probed.data.formats){
        const fmt=String(f.ext||(f.isAudio?'M4A':'MP4')).toUpperCase();
        const meta=fmt+(f.size>0?' · '+formatBytes(f.size):'');
        addRow((f.isAudio?'Audio · ':'')+(f.quality||f.label||'Best'),meta,'#',{
          url:tab.url,filename:safeName(title,fmt),formatId:f.id||'',totalBytes:f.size||0,sizeEstimated:true
        });
      }
      return;
    }
  }
  status.textContent=reply?.ytError?reply.ytError:urls.length?'Select a file to download in NodiDM.':!reply?'Reload the tab. The browser may restrict this page.':reply.videoCount?'Overlay restored for eligible videos.':'Start the main video, then try again.';
  for(const url of urls){
    const u=new URL(url);if(u.protocol!=='https:'||u.username||u.password)continue;
    const title=reply?.titles?.[urls.indexOf(url)]||'';
    const short=title||u.pathname.split('/').pop().slice(0,36)||u.hostname;
    addRow(short,[u.hostname,reply?.duration].filter(Boolean).join(' · '),'nodidm://download/v1?url='+encodeURIComponent(url)+'&title='+encodeURIComponent(title),{url,filename:title?safeName(title,u.pathname.match(/\.(mp4|webm|mkv|mov|m4a|mp3)$/i)?.[1]||'mp4'):'',formatId:'',totalBytes:0,sizeEstimated:false});
    main.append(makeCopyBtn('Copy link',url));
  }
})().catch(()=>{document.querySelector('#status').textContent='Unable to inspect this tab. Reload and try again.'});
