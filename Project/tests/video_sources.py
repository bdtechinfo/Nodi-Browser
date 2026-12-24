from pathlib import Path
from playwright.sync_api import sync_playwright
import sys,json
with sync_playwright() as pw:
 b=pw.chromium.launch(executable_path='/usr/bin/chromium',args=['--no-sandbox'])
 p=b.new_page(viewport={'width':390,'height':844},has_touch=True)
 p.route("https://test.invalid/**",lambda r:r.fulfill(path=sys.argv[1],content_type="video/mp4",headers={"Access-Control-Allow-Origin":"*"}))
 prompts=[]
 def record(d):
  prompts.append((d.message,d.default_value))
  d.dismiss()
 p.on("dialog",record)
 p.set_content('<video muted width="360" src="https://test.invalid/start"></video><video hidden></video>')
 p.evaluate(Path('assets/player.js').read_text())
 p.evaluate("""async()=>{const v=document.querySelector('video');await v.play();v.pause();Object.defineProperty(v,'currentSrc',{value:'blob:mock'});Object.defineProperty(v,'src',{value:''});performance.clearResourceTimings()}""")
 p.evaluate("fetch('https://test.invalid/video.m3u8?quality=720').then(r=>r.blob())")
 p.wait_for_timeout(250)
 btn=p.locator('html > div')
 btn.tap()
 print("two video elements:",prompts[-1])
 assert 'video.m3u8' in prompts[-1][1]
 p.evaluate("fetch('https://test.invalid/clip.mp4?quality=1080').then(r=>r.blob())")
 p.wait_for_timeout(250)
 btn.tap()
 assert 'clip.mp4' in prompts[-1][1]
 p.evaluate("""()=>{let s=document.createElement('source');s.type='video/mp4';s.src='https://test.invalid/download?id=9';document.querySelector('video').append(s)}""")
 btn.tap()
 assert 'download?id=9' in prompts[-1][1]
 print('multi-player, direct file fallback, extensionless source OK')
 b.close()
