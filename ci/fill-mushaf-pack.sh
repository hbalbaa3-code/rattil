#!/usr/bin/env bash
# Puts the Mushaf (the rattil-data release the app expects) into the install-time asset pack,
# checked against the release's SHA-256, for the app bundle. Never committed.
set -euo pipefail
V=$(grep '^rattil.mushafData=' gradle.properties | cut -d= -f2)
BASE="https://github.com/hbalbaa3-code/rattil-data/releases/download/mushaf-v$V"
OUT="mushaf/src/main/assets/mushaf/v$V"
if [ -f "$OUT/pages/001.json" ]; then echo "pack already filled (v$V)"; exit 0; fi
curl -fsSL "$BASE/mushaf-v$V.json" -o /tmp/mushaf.json
curl -fsSL "$BASE/mushaf-v$V.zip" -o /tmp/mushaf.zip
want=$(python3 -c "import json;print(json.load(open('/tmp/mushaf.json'))['sha256'])")
have=$(sha256sum /tmp/mushaf.zip | cut -d' ' -f1)
[ "$want" = "$have" ] || { echo "::error::mushaf-v$V.zip does not match its SHA-256"; exit 1; }
mkdir -p "$OUT"
unzip -q /tmp/mushaf.zip -d "$OUT"
rm -f /tmp/mushaf.zip
echo "pack filled: v$V, $(find "$OUT" -type f | wc -l) files"
