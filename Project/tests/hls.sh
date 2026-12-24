#!/bin/bash
set -eu
d=$(mktemp -d)
ffmpeg -loglevel error -i "$1" -map 0:v:0 -map 0:a:0 -c copy -hls_time 1 -hls_list_size 0 -f hls "$d/index.m3u8"
printf '#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=1234\nindex.m3u8\n' > "$d/master.m3u8"
printf '#EXTM3U\n#EXT-X-KEY:METHOD=AES-128\n' > "$d/locked.m3u8"
python -m http.server 18766 --bind 127.0.0.1 --directory "$d" &
pid=$!
trap 'kill "$pid"; rm -rf "$d"' EXIT
java -jar "${ECJ:-/tmp/ecj.jar}" -proc:none -1.8 -d "$d" src/{Filespec,Transfer,Playlist,StreamArchive}.java tests/HlsCheck.java
java -ea -cp "$d" io.nodi.browser.HlsCheck http://127.0.0.1:18766 "$d/result.ts"
awk '/^[^#].*.ts$/ {print}' "$d/index.m3u8" | while read -r part;do cat "$d/$part";done | cmp - "$d/result.ts"
ffprobe -v error -show_entries format=duration "$d/result.ts"
