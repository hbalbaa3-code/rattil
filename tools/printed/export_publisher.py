"""Reads the Complex's Mushaf Publisher 3.16 as unpacked by fetch_complex.sh, changing nothing.

Writes, into OUT_DIR:
  Quran.mdb            the program's own database, as embedded in Library.LibraryBLL.DLL (byte for byte)
  tables/NAME.csv      every table of it, exported row for row by mdbtools
  xsl/, images/        the program's page layout files and frames, copied
  fonts.txt            each Hafs page font's SHA-256 and size

    python -I tools/printed/export_publisher.py PUBLISHER_DIR OUT_DIR
"""
import hashlib, shutil, subprocess, sys
from pathlib import Path

import dnfile

src, out = Path(sys.argv[1]), Path(sys.argv[2])
out.mkdir(parents=True, exist_ok=True)
pe = dnfile.dnPE(str(src / "Library.LibraryBLL.DLL"))
mdb = next(bytes(r.data) for r in pe.net.resources if str(r.name).endswith("Data.Quran.mdb"))
(out / "Quran.mdb").write_bytes(mdb)
print("Quran.mdb", len(mdb), hashlib.sha256(mdb).hexdigest())
(out / "tables").mkdir(exist_ok=True)
for t in subprocess.run(["mdb-tables", "-1", str(out / "Quran.mdb")], capture_output=True, text=True, check=True).stdout.split():
    csv = subprocess.run(["mdb-export", "-D", "%Y-%m-%d %H:%M:%S", str(out / "Quran.mdb"), t], capture_output=True, check=True).stdout
    (out / "tables" / f"{t}.csv").write_bytes(csv)
    print(t, csv.count(b"\n") - 1, "rows")
for d in ("Images",):
    shutil.copytree(src / d, out / "images", dirs_exist_ok=True)
lines = []
for f in sorted((src / "Fonts Folder").glob("QCF4_*")):
    if "Warsh" in f.name:
        continue
    b = f.read_bytes()
    lines.append(f"{hashlib.sha256(b).hexdigest()}  {len(b)}  {f.name}")
(out / "fonts.txt").write_text("\n".join(lines) + "\n")
print(len(lines), "Hafs page fonts")
