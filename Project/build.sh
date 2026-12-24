#!/bin/bash
set -euo pipefail
B=${BUILD_TOOLS:-/tmp/android-14}
J=${ANDROID_JAR:-/tmp/android.jar}
E=${ECJ:-/tmp/ecj.jar}
mkdir -p out
d=$(mktemp -d)
trap 'rm -rf "$d"' EXIT
java -jar "$E" -proc:none -1.8 -encoding UTF-8 -classpath "$J:lib/zxing-core.jar:lib/webkit-1.14.0.jar" -d "$d" src/*.java
if [ -f "${R8:-/tmp/r8new.jar}" ]; then d8=(java -cp "${R8:-/tmp/r8new.jar}" com.android.tools.r8.D8); else d8=("$B/d8"); fi
"${d8[@]}" --min-api 29 --lib "$J" --output "$d" "$d"/io/nodi/browser/*.class lib/zxing-core.jar lib/webkit-1.14.0.jar
"$B/aapt2" compile --dir res -o "$d/res.zip"
"$B/aapt2" link -A assets -I "$J" --manifest AndroidManifest.xml -o "$d/raw.apk" "$d/res.zip"
(cd "$d" && zip -q raw.apk classes.dex)
"$B/zipalign" -f 4 "$d/raw.apk" "$d/app.apk"
if [ "${1:-}" = "--unsigned" ]; then
  cp "$d/app.apk" out/Nodi-unsigned.apk
  exit 0
fi
opts=()
if [[ -n "${NODI_STORE_PASSWORD:-}" ]]; then opts+=(--ks-pass env:NODI_STORE_PASSWORD); fi
if [[ -n "${NODI_KEY_PASSWORD:-}" ]]; then opts+=(--key-pass env:NODI_KEY_PASSWORD); fi
[ -f debug.jks ] || { echo "Restore original debug.jks" >&2; exit 1; }
"$B/apksigner" sign --ks debug.jks "${opts[@]}" --out "$d/signed.apk" "$d/app.apk"
"$B/apksigner" verify --print-certs "$d/signed.apk" | grep -Fx 'Signer #1 certificate SHA-256 digest: 0d530fd1b95500d38eec171012c6c30096bd6a8b266d875165a2fa85ccbfa69c'
cp "$d/signed.apk" out/Nodi.apk
