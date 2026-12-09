#!/usr/bin/env bash
# Puts the Mushaf (the rattil-data release this build pins) into mushaf-bundle/, the assets the app
# bundle's base module takes (-Prattil.mushafInBundle=true; build 177), checked against the SHA-256 pinned in gradle.properties; never committed. The
# files go in exactly as the release has them (unzip keeps their bytes); the zip stays at
# /tmp/mushaf.zip for the checks after the build.
set -euo pipefail
V=$(grep '^rattil.mushafData=' gradle.properties | cut -d= -f2)
BASE="https://github.com/hbalbaa3-code/rattil-data/releases/download/mushaf-v$V"
OUT="mushaf-bundle/assets/mushaf/v$V"
curl -fsSL "$BASE/mushaf-v$V.json" -o /tmp/mushaf.json
curl -fsSL "$BASE/mushaf-v$V.zip" -o /tmp/mushaf.zip
pinned=$(grep '^rattil.mushafSha256=' gradle.properties | cut -d= -f2 | tr -d '[:space:]' | tr 'A-F' 'a-f')
want=$(python3 -c "import json;print(json.load(open('/tmp/mushaf.json'))['sha256'])")
have=$(sha256sum /tmp/mushaf.zip | cut -d' ' -f1)
# Trust only the hash pinned in gradle.properties, not the release's own manifest (audit D-01).
[ "$want" = "$pinned" ] || { echo "::error::the release manifest of mushaf-v$V does not carry the pinned SHA-256"; exit 1; }
[ "$have" = "$pinned" ] || { echo "::error::mushaf-v$V.zip does not match the pinned SHA-256"; exit 1; }
rm -rf "$OUT"
mkdir -p "$OUT"
unzip -q /tmp/mushaf.zip -d "$OUT"
echo "Mushaf for the bundle: v$V, $(find "$OUT" -type f | wc -l) files"
