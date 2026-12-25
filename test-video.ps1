param([string]$Ffmpeg="ffmpeg",[switch]$Extended)
$ErrorActionPreference="Stop"
function Invoke-TestCommand($exe) {
    & $exe @args
    if ($LASTEXITCODE -ne 0) { throw "$exe failed" }
}
Push-Location "$PSScriptRoot/Project"
try {
    $dir=(New-Item -ItemType Directory "out/$([guid]::NewGuid())" -Force).FullName
    Invoke-TestCommand $Ffmpeg -loglevel error -f lavfi -i testsrc2=size=320x180:rate=24 -t 12 '-c:v' libx264 -g 48 "$dir/clip.mp4"
    Invoke-TestCommand $Ffmpeg -loglevel error -i "$dir/clip.mp4" -c copy -hls_time 2 -hls_list_size 0 -f hls "$dir/index.m3u8"
    "#EXTM3U`n#EXT-X-STREAM-INF:BANDWIDTH=1234`nindex.m3u8" | Set-Content "$dir/master.m3u8" -Encoding ascii
    "#EXTM3U`n#EXT-X-KEY:METHOD=AES-128" | Set-Content "$dir/locked.m3u8" -Encoding ascii
    if($Extended){
        foreach($ext in 'mp4','m4v','mkv','webm','mov','avi','3gp','flv','mpeg','mpg','ts','mts','m2ts','wmv','asf','ogv'){
            $codec = switch -Regex ($ext){
                '^webm$' { '-c:v','libvpx','-deadline','realtime' }
                '^ogv$' { '-c:v','libtheora' }
                '^(wmv|asf)$' { '-c:v','wmv2' }
                '^(mpeg|mpg)$' { '-c:v','mpeg1video' }
                '^(mts|m2ts)$' { '-c:v','libx264','-f','mpegts','-mpegts_m2ts_mode','1' }
                default { '-c:v','libx264' }
            }
            Invoke-TestCommand $Ffmpeg -loglevel error -f lavfi -i color=blue:s=160x128:r=25 -t 1 @codec "$dir/sample.$ext"
        }
        Invoke-TestCommand $Ffmpeg -loglevel error -i "$dir/clip.mp4" -c copy -f dash -seg_duration 2 "$dir/index.mpd"
        'not a known container' | Set-Content "$dir/opaque" -Encoding ascii
        '<MPD><Period><AdaptationSet><Representation><SegmentList><SegmentURL media="sample.ts"/></SegmentList></Representation></AdaptationSet></Period></MPD>' | Set-Content "$dir/list.mpd" -Encoding ascii
        '<MPD><ContentProtection/></MPD>' | Set-Content "$dir/protected.mpd" -Encoding ascii
        '<!DOCTYPE bad><MPD/>' | Set-Content "$dir/malformed.mpd" -Encoding ascii
        "#EXTM3U`npart.ts" | Set-Content "$dir/live.m3u8" -Encoding ascii
    }
    $android = Join-Path $env:LOCALAPPDATA "Android/Sdk/platforms/android-35/android.jar"
    Invoke-TestCommand javac -encoding UTF-8 -cp $android -d $dir src/Transfer.java src/Filespec.java src/MediaInfo.java src/MediaLinks.java src/Playlist.java src/StreamArchive.java tests/Check.java tests/HlsCheck.java tests/MediaInfoCheck.java tests/MediaCheck.java tests/VideoTest.java
    Invoke-TestCommand java -ea -cp $dir io.nodi.browser.VideoTest $dir
    Invoke-TestCommand $Ffmpeg -v error -xerror -i "$dir/result.ts" -f null -
} finally {
    if ($dir -and (Split-Path $dir -Parent) -eq "$PSScriptRoot\Project\out") { Remove-Item -LiteralPath $dir -Recurse -Force }
    Pop-Location
}
