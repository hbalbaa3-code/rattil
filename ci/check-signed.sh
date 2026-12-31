#!/usr/bin/env bash
# check-signed.sh APK AAB: both signed with the upload key Google Play already took (build 221's
# certificate), and all the Complex's files inside both, byte for byte as published. Needs GH_TOKEN.
set -euo pipefail
APK=$1; AAB=$2
BT=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)
gh release download build-221 -p rattil.apk -O /tmp/b221.apk --clobber -R "$GITHUB_REPOSITORY"
new=$("$BT/apksigner" verify --print-certs "$APK" | grep -m1 'SHA-256 digest' | awk '{print $NF}')
old=$("$BT/apksigner" verify --print-certs /tmp/b221.apk | grep -m1 'SHA-256 digest' | awk '{print $NF}')
bundle=$(keytool -printcert -jarfile "$AAB" | grep -m1 'SHA256:' | awk '{print $NF}' | tr -d ':' | tr 'A-F' 'a-f')
echo "APK $new, bundle $bundle, build 221 $old"
[ -n "$old" ] && [ "$new" = "$old" ] || { echo "::error::the APK is not signed with the key of build 221"; exit 1; }
[ "$bundle" = "$old" ] || { echo "::error::the bundle is not signed with the key of build 221"; exit 1; }
echo "::notice title=Signing::APK and bundle signed with the upload key of build 221 (certificate SHA-256 $old)"
python3 - "$APK" assets/ "$AAB" base/assets/ <<'PY'
import hashlib, struct, sys, zipfile
want = {"hafs/KFGQPC Hafs V30.ttf": "c9dd7e71a454565b13d89e5e6f2663a918acb0a20a23eea31eccb32a3aeec47a",
        "hafs/KFGQPC Hafs V30.docx": "6e54d8811c82d586fadc1558fede6170954508ec2456db52fe545646d6515676"}
b = open("app/src/main/assets/printed/pages.bin", "rb").read()
i = 8
for _ in range(struct.unpack(">H", b[6:8])[0]):
    n = b[i]; name = b[i + 1:i + 1 + n].decode(); want[f"printed/fonts/{name}.ttf"] = b[i + 1 + n:i + 33 + n].hex(); i += 33 + n
assert len(want) == 50, f"{len(want)} files named, not 50"
for archive, pre in zip(sys.argv[1::2], sys.argv[2::2]):
    z = zipfile.ZipFile(archive)
    for name, sha in want.items():
        if hashlib.sha256(z.read(pre + name)).hexdigest() != sha:
            print(f"::error title=Mushaf::{name} in {archive} is not the Complex's file"); sys.exit(1)
print(f"::notice title=Mushaf::all {len(want)} of the Complex's files in the APK and the bundle, byte for byte as published")
PY
