const {chromium}=require('playwright-core');
const path=require('path');
const fs=require('fs');
const assert=require('node:assert/strict');
(async()=>{
 const browser=await chromium.launch({executablePath:process.env.NODI_CHROME,headless:true});
 try{
  const page=await browser.newPage({viewport:{width:340,height:330}});
  await page.addInitScript(()=>{
   window.browser={runtime:{getManifest:()=>({version:'0.30'}),sendMessage:async m=>m.kind==='platform'?'android':[]},tabs:{query:async()=>[{id:1}],sendMessage:async()=>({urls:['https://example.org/river.mp4','https://example.org/video.m3u8']})}};
  });
  await page.goto('file:///'+path.resolve(__dirname,'src/popup.html').replaceAll('\\','/'));
  await page.waitForSelector('#list a');
  await page.screenshot({path:'docs/screens/firefox.png'});
  await page.locator('#about').click();
  assert.equal(await page.locator('#version').textContent(),'0.30');
  await page.screenshot({path:'docs/screens/firefox-about.png'});
  for(const file of ['Project/out/bench/old.js','Firefox_Extensions/src/content.js'].filter(file=>fs.existsSync(file))){
   const test=await browser.newPage();
   await test.setContent('<video src="https://example.org/video.mp4" preload="none"></video><div id="feed"></div>');
   await test.evaluate(()=>{
    window.browser={runtime:{sendMessage:async()=> 'android',onMessage:{addListener(){}}}};
    window.scans=0;
    const orig=document.querySelectorAll.bind(document);
    document.querySelectorAll=(selector)=>{if(selector==='video')window.scans++;return orig(selector);};
   });
   await test.addScriptTag({content:fs.readFileSync('Firefox_Extensions/src/media.js','utf8')+'\n'+fs.readFileSync(file,'utf8')});
   const scans=await test.evaluate(async()=>{
    for(let i=0;i<500;i++){
     const node=document.createElement('span');
     document.querySelector('#feed').append(node);
     await Promise.resolve();
     node.remove();
    }
    return window.scans;
   });
   console.log(file,'full video scans',scans);
   if(file.endsWith('content.js'))assert.equal(scans,1);
   await test.close();
  }
 }finally{await browser.close();}
})().catch(err=>{console.error(err);process.exitCode=1;});
