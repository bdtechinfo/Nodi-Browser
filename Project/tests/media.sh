#!/bin/bash
set -eu
d=$(mktemp -d)
trap 'if [ -n "${pid:-}" ];then kill "$pid";fi; rm -rf "$d"' EXIT
for ext in mp4 m4v mkv webm mov avi 3gp flv mpeg mpg ts mts m2ts wmv asf ogv;do
 case "$ext" in
  webm) opts="-c:v libvpx -deadline realtime";;
  ogv) opts="-c:v libtheora";;
  wmv|asf) opts="-c:v wmv2";;
  mpeg|mpg) opts="-c:v mpeg1video";;
  mts|m2ts) opts="-c:v libx264 -f mpegts -mpegts_m2ts_mode 1";;
  *) opts="-c:v libx264";;
 esac
 ffmpeg -loglevel error -f lavfi -i color=blue:s=160x128:r=25 -t 1 $opts "$d/sample.$ext"
done
printf 'not a known container' > "$d/opaque"
ffmpeg -loglevel error -i "$1" -map 0:v:0 -map 0:a:0 -c copy -f dash -seg_duration 2 "$d/index.mpd"
ffmpeg -loglevel error -i "$1" -map 0:v:0 -map 0:a:0 -c copy -f hls -hls_time 2 -hls_list_size 0 "$d/index.m3u8"
printf '<MPD><Period><AdaptationSet><Representation><SegmentList><SegmentURL media="sample.ts"/></SegmentList></Representation></AdaptationSet></Period></MPD>' > "$d/list.mpd"
printf '<MPD><ContentProtection/></MPD>' > "$d/protected.mpd"
printf '<!DOCTYPE bad><MPD/>' > "$d/malformed.mpd"
printf '#EXTM3U\n#EXT-X-KEY:METHOD=AES-128\n' > "$d/locked.m3u8"
printf '#EXTM3U\npart.ts\n' > "$d/live.m3u8"
python -m http.server 18767 --bind 127.0.0.1 --directory "$d" 2>"$d/log" &
pid=$!
java -jar "${ECJ:-/tmp/ecj.jar}" -nowarn -proc:none -1.8 -d "$d" src/{Filespec,Transfer,Playlist,StreamArchive}.java tests/MediaCheck.java
java -ea -cp "$d" io.nodi.browser.MediaCheck http://127.0.0.1:18767 "$d"
