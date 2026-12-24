from playwright.sync_api import sync_playwright
from pathlib import Path
import sys
with sync_playwright() as p:
    browser=p.chromium.launch(executable_path='/usr/bin/chromium',args=['--no-sandbox'])
    for width,height in [(390,844),(1280,800)]:
        page=browser.new_page(viewport={"width":width,"height":height})
        page.route("https://test.invalid/sample.mp4",lambda route:route.fulfill(path=sys.argv[1],content_type="video/mp4"))
        page.set_content('<body style="height:2000px"><div style="height:180px"></div><video muted controls style="width:90%; max-width:600px" src="https://test.invalid/sample.mp4"></video></body>')
        prompts=[]
        def capture(dialog):
            prompts.append([dialog.message,dialog.default_value])
            dialog.dismiss()
        page.on("dialog",capture)
        for _ in range(2):page.evaluate(Path("assets/player.js").read_text())
        video=page.locator('video')
        overlay=page.locator('html > div')
        assert not overlay.count()
        video.evaluate("""v=>{v.addEventListener('play',()=>window.shownAtPlay=!!document.querySelector('html > div'));return v.play()}""")
        assert page.evaluate("window.shownAtPlay")
        overlay.wait_for(timeout=1000)
        page.wait_for_timeout(3300)
        assert overlay.evaluate("v=>getComputedStyle(v).pointerEvents")=="none"
        a=video.bounding_box()
        page.mouse.move(a["x"]+30,a["y"]+30)
        assert overlay.evaluate("v=>getComputedStyle(v).pointerEvents")=="auto"
        page.evaluate("window.__nodiMode('off')")
        assert not overlay.count()
        page.evaluate("window.__nodiMode('always')")
        overlay.wait_for(timeout=1000)
        page.wait_for_timeout(250)
        print(width, "auto-hide, reveal, off, always OK")
        for step in range(2):
            a,b=video.bounding_box(),overlay.bounding_box()
            assert abs(a['x']+a['width']-b['x']-b['width']-10)<1 and abs(a['y']+a['height']/2-b['y']-22)<1
            if not step:
                assert video.evaluate("v=>__nodiControl(0)&&v.paused&&__nodiControl(1)&&v.currentTime===0")
                assert video.evaluate("v=>__nodiControl(3)&&!v.muted&&__nodiControl(4)&&v.loop&&__nodiControl(5,1.5)&&v.playbackRate===1.5")
                print(width,"pause, seek back, mute, loop and playback rate OK")
                page.evaluate('scrollTo(0,100)')
                page.wait_for_timeout(100)
        overlay.click()
        print(prompts)
        assert prompts==[['nodi:download-video','https://test.invalid/sample.mp4']]
        page.route("https://test.invalid/movie.m3u8",lambda r:r.fulfill(body="#EXTM3U",headers={"Access-Control-Allow-Origin":"*"}))
        page.evaluate("fetch('https://test.invalid/movie.m3u8').then(r=>r.text())")
        video.evaluate("v=>{Object.defineProperty(v,'currentSrc',{value:'blob:local'});Object.defineProperty(v,'src',{value:''})}")
        overlay.click()
        assert prompts[-1][0]=="nodi:playlist-options" and __import__("json").loads(prompts[-1][1])[0]=="https://test.invalid/movie.m3u8",prompts
        print("Playlist fallback OK")
        page.evaluate("scrollTo(0,1000)")
        overlay.wait_for(state="detached",timeout=1200)
        print(width,'play, right edge, pause, scroll, download request, hide OK')
    browser.close()
