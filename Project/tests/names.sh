#!/bin/bash
set -eu
d=$(mktemp -d)
trap 'rm -rf "$d"' EXIT
java -jar "${ECJ:-/tmp/ecj.jar}" -nowarn -proc:none -1.8 -d "$d" src/{Filespec,Transfer,StreamArchive,Playlist}.java tests/LongName.java
java -cp "$d" io.nodi.browser.LongName
