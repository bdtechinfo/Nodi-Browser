#!/bin/bash
set -eu
d=$(mktemp -d)
trap 'rm -rf "$d"' EXIT
java -jar "${ECJ:-/tmp/ecj.jar}" -proc:none -1.8 -cp lib/zxing-core.jar -d "$d" src/{Qr,HostRules}.java tests/FeaturesCheck.java
java -ea -cp "$d:lib/zxing-core.jar" io.nodi.browser.FeaturesCheck
