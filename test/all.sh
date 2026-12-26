#!/bin/sh
# two scripts with one name for something would silently lose the second one
cat $(grep -o 'src="[a-z]*\.js"' assets/index.html | cut -d'"' -f2 | sed 's#^#assets/#') > /tmp/allp.js; node --check /tmp/allp.js || exit 1
# All page tests side by side, each with its own server. Prints a line per set.
cd "$(dirname "$0")/.."; n=5920
for t in ${*:-seven ui new six audit audit2 queue link photo feed leave wid login peek qbit cam news share dav key}; do n=$((n+1)); (s=$(date +%s); POLKA_PORT=$n timeout 420 python3 test/run_$t.py > /tmp/t_$t.txt 2>&1; echo "$t: $(grep -ac ^PASS /tmp/t_$t.txt) ok, $(( $(date +%s)-s )) s"; grep -aE "^FAIL|Error:|waiting for" /tmp/t_$t.txt | head -6) & done; wait
