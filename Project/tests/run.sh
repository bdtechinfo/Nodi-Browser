#!/bin/bash
set -eu
d=$(mktemp -d)
python -c 'import sys; sys.path.insert(0,"replica");import probe;probe.time=type("Test",(),{"sleep":lambda x:None});probe.ThreadingHTTPServer(("127.0.0.1",18765),probe.Handler).serve_forever()' &
pid=$!
trap 'kill "$pid"; rm -rf "$d"' EXIT
java -jar "${ECJ:-/tmp/ecj.jar}" -proc:none -1.8 -d "$d" src/{Filespec,Transfer,Playlist,StreamArchive}.java tests/Check.java
java -ea -cp "$d" io.nodi.browser.Check http://127.0.0.1:18765
