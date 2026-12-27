"""
The heading's frame as the Complex's 1441H print draws it over a surah: the grey band across the
column and the light cartouche inside it that holds the name. The curves are the print's own,
taken unchanged from one page's vector file; nothing is traced or redrawn.

    python3 tools/printed/header_frame.py <print dir> <out dir>

Writes frame-dump.json (every filled outline near the page's first heading, for a look) and
header.txt: one line per outline, "fill-grey-0-255 svg-path", in print points, zero at the band's
right edge and its vertical middle.
"""
import json
import sys
from pathlib import Path

import fitz

PAGE = 50  # Al Imran opens the page: one heading, on its first line.


def path_of(items, x0, y0):
    out = []
    at = None
    for it in items:
        kind = it[0]
        if kind == "l":
            a, b = it[1], it[2]
            if at is None or abs(at.x - a.x) > 1e-3 or abs(at.y - a.y) > 1e-3:
                out.append(f"M{a.x - x0:.3f} {a.y - y0:.3f}")
            out.append(f"L{b.x - x0:.3f} {b.y - y0:.3f}")
            at = b
        elif kind == "c":
            a, c1, c2, b = it[1], it[2], it[3], it[4]
            if at is None or abs(at.x - a.x) > 1e-3 or abs(at.y - a.y) > 1e-3:
                out.append(f"M{a.x - x0:.3f} {a.y - y0:.3f}")
            out.append(f"C{c1.x - x0:.3f} {c1.y - y0:.3f} {c2.x - x0:.3f} {c2.y - y0:.3f} {b.x - x0:.3f} {b.y - y0:.3f}")
            at = b
        elif kind == "re":
            r = it[1]
            out.append(f"M{r.x0 - x0:.3f} {r.y0 - y0:.3f}H{r.x1 - x0:.3f}V{r.y1 - y0:.3f}H{r.x0 - x0:.3f}Z")
            at = None
        elif kind == "qu":
            q = it[1]
            pts = [q.ul, q.ur, q.lr, q.ll]
            out.append(f"M{pts[0].x - x0:.3f} {pts[0].y - y0:.3f}" + "".join(f"L{p.x - x0:.3f} {p.y - y0:.3f}" for p in pts[1:]) + "Z")
            at = None
    return "".join(out) + "Z"


def main(src, out):
    out = Path(out)
    out.mkdir(parents=True, exist_ok=True)
    f = next(Path(src).rglob(f"{PAGE:03d}___*.ai"))
    doc = fitz.open(f)
    page = doc[0]
    drawings = page.get_drawings()
    dump = []
    for d in drawings:
        r = d["rect"]
        dump.append({"rect": [round(r.x0, 2), round(r.y0, 2), round(r.x1, 2), round(r.y1, 2)], "fill": d.get("fill"),
                     "color": d.get("color"), "type": d.get("type"), "even_odd": d.get("even_odd"), "items": len(d["items"])})
    (out / "frame-dump.json").write_text(json.dumps({"page": PAGE, "size": [page.rect.width, page.rect.height], "drawings": dump}, indent=0))
    # The heading's band: the widest light fill near the top of the column.
    band = None
    for d in drawings:
        r, fill = d["rect"], d.get("fill")
        if fill is None or r.y1 > page.rect.height * 0.3 or r.width < page.rect.width * 0.5 or r.height > 40:
            continue
        if min(fill) > 0.5 and (band is None or r.width > band["rect"].width):
            band = d
    if band is None:
        sys.exit("no heading band found")
    b = band["rect"]
    x0, y0 = b.x1, (b.y0 + b.y1) / 2
    lines = []
    for d in drawings:
        r, fill = d["rect"], d.get("fill")
        if fill is None or min(fill) < 0.5:
            continue  # the name's ink, the page's text
        if r.x0 < b.x0 - 0.5 or r.x1 > b.x1 + 0.5 or r.y0 < b.y0 - 0.5 or r.y1 > b.y1 + 0.5:
            continue
        grey = round(255 * sum(fill) / len(fill))
        lines.append(f"{grey} {'e' if d.get('even_odd') else 'n'} {path_of(d['items'], x0, y0)}")
    (out / "header.txt").write_text(f"{b.width:.3f} {b.height:.3f}\n" + "\n".join(lines) + "\n")
    print(f"page {PAGE}: band {b}, {len(lines)} outlines")


if __name__ == "__main__":
    main(*sys.argv[1:3])
