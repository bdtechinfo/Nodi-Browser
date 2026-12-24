#!/bin/bash
set -eu
cd "$(dirname "$0")/.."
r=${ROBO_HOME:-/tmp/robo}
mkdir -p "$r/classes/com/android/tools/test_config" "$r/classes/com/android/tools"
echo "android_resource_apk=$PWD/out/Nodi.apk
android_merged_manifest=$PWD/AndroidManifest.xml
android_merged_assets=$PWD/assets
android_merged_resources=$PWD/res
android_custom_package=io.nodi.browser" >"$r/classes/com/android/tools/test_config.properties"
cp=$(find "$r/lib" -name '*.jar'|paste -sd:)
java -jar /tmp/ecj.jar -nowarn -proc:none -1.8 -encoding UTF-8 -classpath "/tmp/android.jar:lib/zxing-core.jar:lib/webkit-1.14.0.jar:$cp" -d "$r/classes" src/*.java tests/android/*.java
java -Xmx1800m -Drobolectric.dependency.dir="$r/sdk" -Drobolectric.offline=true -cp "$r/classes:$cp:lib/zxing-core.jar:lib/webkit-1.14.0.jar:$r/sdk/*" org.junit.runner.JUnitCore io.nodi.browser.BrowserTest io.nodi.browser.VisualTest io.nodi.browser.PublishTest
