const vm = require('node:vm');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const video = {
  isConnected:true, currentSrc:'blob:local', src:'', querySelectorAll:()=>[],
  getBoundingClientRect:()=>({left:0,right:320,top:0,bottom:180})
};
let prompt;
const listeners={},styles={},attributes={},timers=new Map();
let focused=false;
const element = {remove(){},toggleAttribute(k,on){attributes[k]=on},matches(){return focused},append(){},style:{setProperty(k,v){styles[k]=v}},attachShadow(){return this},setAttribute(){},addEventListener(k,handler){listeners[k]=handler}};
const context = {
  URL, location:{href:'https://example.org/'}, innerWidth:320, innerHeight:640,
  getComputedStyle:()=>({}),setTimeout(fn,ms){timers.set(ms,fn);return ms},clearTimeout(ms){timers.delete(ms)},
  document:{documentElement:element,createElement:()=>element,addEventListener(){},querySelectorAll:()=>[video]},
  window:{addEventListener(){},matchMedia:()=>({}),prompt:(...a)=>prompt=a},
  performance:{getEntriesByType:()=>[
    {name:'https://example.org/watch?key=123',contentType:'application/vnd.apple.mpegurl'},
    {name:'https://example.org/clip',contentType:'video/mp4'},
    {name:'https://example.org/seg.m4s',contentType:'video/mp4'},
    {name:'https://example.org/ad?file=bad.mp4'},
    {name:'https://example.org/part.ts'},
    {name:'http://example.org/plain.mp4'}
  ]}
};
vm.runInNewContext(fs.readFileSync(__dirname+'/../assets/player.js','utf8'),context);
context.window.__nodiMode("auto",true);
assert.equal(attributes["data-still"],true);
assert.equal(styles.transition,"none");
assert.equal(styles.top,"66px");
focused=true;listeners.focus();timers.get(3000)();
assert.equal(styles.opacity,"1");
focused=false;listeners.blur();timers.get(3000)();
assert.equal(styles.opacity,"0");
context.window.__nodiMode("always",false);
assert.equal(styles.opacity,"1");assert(!timers.has(3000));
assert.equal(attributes["data-still"],false);
console.log("Overlay position, reduced motion, focus, blur and auto-hide OK");
const scan=context.window.__nodiRescan;
scan();
assert.equal(prompt[0],'nodi:playlist-options');
assert.deepEqual(JSON.parse(prompt[1]),['https://example.org/watch?key=123','https://example.org/clip']);
context.location.href+='next';
scan();
assert.deepEqual(JSON.parse(prompt[1]),[]);
video.currentSrc='https://example.org/video.mp4';
scan();
assert.deepEqual(prompt,['nodi:download-video',video.currentSrc]);
video.mediaKeys={};
scan();
assert.equal(prompt[0],'nodi:protected');
console.log('Player source filtering, page reset, direct video and protected playback OK');

const control=context.window.__nodiControl;
Object.assign(video,{currentTime:5,duration:45,paused:false,muted:false,loop:false,playbackRate:1,
 pause(){this.paused=true},play(){this.paused=false;return Promise.resolve()}});
assert(control(0));assert(video.paused);assert(control(0));assert(!video.paused);
assert(control(1));assert.equal(video.currentTime,0);
assert(control(2));assert.equal(video.currentTime,10);
assert(control(3));assert(control(4));assert(control(5,1.5));assert(control(6,60));
assert.deepEqual([...context.window.__nodiState()],[45,45,false,true,true,1.5]);
video.duration=Infinity;assert.equal(control(6,10),false);
video.isConnected=false;assert.equal(context.window.__nodiState(),null);
console.log('Playback controls, seek bounds, live and detached states OK');
