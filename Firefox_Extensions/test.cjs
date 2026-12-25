const assert = require('node:assert/strict');
const fs = require('node:fs');
const {JSDOM} = require('jsdom');
const read = name => fs.readFileSync(__dirname+'/src/'+name,'utf8');
const dom = new JSDOM('<video src="https://example.org/clip.mp4?a=1&amp;b=2"></video>', {
  url:'https://example.org/',runScripts:'outside-only',pretendToBeVisual:true
});
const w = dom.window;
let shadow;
const attach = w.Element.prototype.attachShadow;
w.Element.prototype.attachShadow = function(options){return shadow=attach.call(this,options);};
w.browser = {runtime:{sendMessage:async m=>m.kind==='platform'?'android':[],onMessage:{addListener(){}}}};
const video = w.document.querySelector('video');
video.getBoundingClientRect=()=>({right:320,left:0,top:80,bottom:240});
w.eval(read('media.js')+'\nwindow.media=NodiMedia;');
const media = w.media;
for(const url of ['http://example.org/movie.mp4','https://127.0.0.1/a.mp4','https://user@example.org/a.mp4','https://example.org/init.mp4','https://example.org/a.m4s','file:///movie.mp4'])assert.equal(media.normalize(url),null);
assert.equal(media.normalize('https://example.org/stream.m3u8#play'),'https://example.org/stream.m3u8');
w.eval(read('media.js')+'\n'+read('content.js'));
(async()=>{
  await new Promise(resolve=>w.requestAnimationFrame(resolve));
  const button=shadow.querySelector('a');
  assert.equal(button.style.display,'grid');
  assert.equal(new URL(button.href).searchParams.get('url'),video.src);
  Object.defineProperty(video,'mediaKeys',{value:{}});
  video.dispatchEvent(new w.Event('encrypted'));
  await new Promise(resolve=>w.requestAnimationFrame(resolve));
  assert.equal(button.style.display,'none');
  assert.equal(button.hasAttribute('href'),false);
  video.remove();
  await new Promise(resolve=>w.requestAnimationFrame(resolve));
  assert.equal(shadow.querySelector('a'),null);
  console.log('URL validation, overlay position, Android handoff, protected video and removal OK');
  w.close();
})().catch(error=>{console.error(error);process.exitCode=1;});
