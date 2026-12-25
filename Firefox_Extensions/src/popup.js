const statusLine = document.querySelector('#status');
const list = document.querySelector('#list');
const details = document.querySelector('#details');
const about = document.querySelector('#about');
document.querySelector('#version').textContent = browser.runtime.getManifest().version;
about.onclick = () => {
  details.hidden = !details.hidden;
  document.querySelector('main').hidden = !details.hidden;
  about.textContent = details.hidden ? 'About' : 'Back';
};
async function load() {
  const [tab] = await browser.tabs.query({active:true,currentWindow:true});
  const os = await browser.runtime.sendMessage({kind:'platform'});
  if(os==='win'){
    const connect=document.createElement('button');
    connect.textContent='Connect Windows NodiDM';
    connect.onclick=async()=>{
      const granted=await browser.permissions.request({permissions:['nativeMessaging']});
      const ready=granted && await browser.runtime.sendMessage({kind:'health'});
      statusLine.textContent=ready?'NodiDM connected. Choose a video.':'Install or run NodiDM and register the Firefox host.';
    };
    list.append(connect);
  }
  const page = await browser.tabs.sendMessage(tab.id,{kind:'videos'}).catch(()=>null);
  if (page?.protected) {
    statusLine.textContent = 'Protected playback is unavailable for download.';
    return;
  }
  const network = await browser.runtime.sendMessage({kind:'sources',tabId:tab.id});
  const urls = new Set([...(page?.urls || []),...network].filter(url=>os!=='win'||!/\.(m3u8|mpd)(?:\?|$)/i.test(url)));
  statusLine.textContent = urls.size ? 'Choose a video source' : 'Play a video to find its source.';
  for (const url of urls) {

    const item = document.createElement(os === 'android' ? 'a' : 'button');
    const parsed = new URL(url);
    item.textContent = '↓  ' + parsed.hostname + ' · ' + parsed.pathname.split('/').pop();
    if (os === 'android') {
      item.href = NodiMedia.handoff(url);
      item.onclick=()=>{statusLine.textContent='If Nodi did not open, install or run Nodi Browser and allow external links.';};
    }
    else item.onclick = async () => {
      if (os !== 'win') {statusLine.textContent = 'Platform unavailable'; return;}
      const allowed = await browser.permissions.request({permissions:['nativeMessaging']});
      if (!allowed) return;
      const ok = await browser.runtime.sendMessage({kind:'download',url});
      statusLine.textContent = ok ? 'Added to NodiDM' : 'Install or run NodiDM and register the Firefox host.';
    };
    list.append(item);
  }
}
load().catch(()=>{statusLine.textContent = 'Open a video page and try again.';});
