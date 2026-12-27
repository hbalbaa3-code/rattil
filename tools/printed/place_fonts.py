"""Copies the Complex's QCF4 fonts the printed layout names into the app's assets, byte for byte,
and stops unless each is the very file the layout was made with (its SHA-256 in pages.bin).

    python3 tools/printed/place_fonts.py FONT_DIR ASSETS_PRINTED_DIR
"""
import hashlib
import shutil
import struct
import sys
from pathlib import Path

src, dst = Path(sys.argv[1]), Path(sys.argv[2])
b = (dst / "pages.bin").read_bytes()
assert b[:4] == b"RTLP", "not the printed layout"
i = 6
n = struct.unpack(">H", b[i:i + 2])[0]
i += 2
(dst / "fonts").mkdir(parents=True, exist_ok=True)
for _ in range(n):
    ln = b[i]
    name = b[i + 1:i + 1 + ln].decode()
    sha = b[i + 1 + ln:i + 1 + ln + 32].hex()
    i += 1 + ln + 32
    f = src / f"{name}.ttf"
    got = hashlib.sha256(f.read_bytes()).hexdigest()
    if got != sha:
        sys.exit(f"::error::{name}.ttf is not the file the printed layout was made with ({got})")
    shutil.copyfile(f, dst / "fonts" / f.name)
print(f"::notice title=Printed page::the Complex's {n} QCF4 fonts, byte for byte, each checked by its SHA-256")
