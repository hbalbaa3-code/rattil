#!/usr/bin/env bash
# Fetches the King Fahd Complex's own Mushaf files from qurancomplex.gov.sa and checks each against
# the SHA-256 the Complex publishes beside it. Nothing is changed; the files are only unpacked.
#
#   tools/printed/fetch_complex.sh OUT_DIR [publisher] [print]
#
# publisher: "Mushaf Publisher 3.16" (مصحف المدينة النبوية للنشر الحاسوبي), whose installer holds
#            the QCF4 page fonts of the 1441H print and the program's own Quran.mdb (every word's
#            page, line and glyph). Unpacked to OUT_DIR/publisher.
# print:     the 1441H Hafs Mushaf as 604 vector pages (مصحف المدينة النبوية لأعمال الطباعة), the
#            reference every drawn page is held to. Unpacked to OUT_DIR/print.
set -euo pipefail
out=$1; shift
want=${*:-publisher print}
mkdir -p "$out"
get() { # url sha256 file
  if [ -f "$3" ] && [ "$(sha256sum "$3" | cut -d' ' -f1)" = "$2" ]; then return; fi
  curl -sSL --retry 8 --retry-delay 30 --retry-all-errors -m 1800 -A "Mozilla/5.0" -o "$3" "$1"
  got=$(sha256sum "$3" | cut -d' ' -f1)
  [ "$got" = "$2" ] || { echo "::error::$1 is not the Complex's file (SHA-256 $got)"; exit 1; }
  echo "$(basename "$3"): the Complex's SHA-256 $2"
}
for w in $want; do case $w in
  publisher)
    get https://qurancomplex.gov.sa/files/downloads/Mushaf-Publisher-3.16.zip \
      16e7dc5e91c6118f9fceb87244862afac2a616adc6472adac84e2836ac39e28a "$out/Mushaf-Publisher-3.16.zip"
    rm -rf "$out/publisher" "$out/z" && mkdir -p "$out/publisher"
    7z x -y -o"$out/z" "$out/Mushaf-Publisher-3.16.zip" >/dev/null
    msiextract -C "$out/publisher" "$out/z/Mushaf-Publisher-3.16/SetupProject.msi" >/dev/null
    rm -rf "$out/z"
    ;;
  print)
    get https://qurancomplex.gov.sa/files/downloads/1441-mushaf-hafs-ai.zip \
      c2fa8d93a7c4f689b58eb32756e1ae56cd1b7ce4826f63e09723be8b092224fb "$out/1441-mushaf-hafs-ai.zip"
    rm -rf "$out/print" && mkdir -p "$out/print"
    7z x -y -o"$out/print" "$out/1441-mushaf-hafs-ai.zip" >/dev/null
    ;;
esac; done
