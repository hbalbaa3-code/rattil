"""Draws pages from the app's printed layout (assets/printed/pages.bin) in the Complex's QCF4 fonts,
as the app does: each glyph whole, at its place. For picture sheets and for holding the layout to
the print.

    python tools/printed/render_pages.py FONT_DIR OUT_DIR PAGES [--print PRINT_DIR] [--width PX]

With --print, each page is also laid over the print (the print grey, the drawing blue where it
falls on the print's ink and red where it does not) and the share of each that matches is printed.
"""
import struct, sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageFont

ROOT = Path(__file__).resolve().parents[2]
args = sys.argv[1:]
FONTS, OUT, PAGES = Path(args[0]), Path(args[1]), args[2]
PRINT = Path(args[args.index("--print") + 1]) if "--print" in args else None
OUT.mkdir(parents=True, exist_ok=True)
data = (ROOT / "app/src/main/assets/printed/pages.bin").read_bytes()


class R:
    def __init__(self, b):
        self.b, self.i = b, 0

    def take(self, fmt):
        v = struct.unpack_from(">" + fmt, self.b, self.i)
        self.i += struct.calcsize(">" + fmt)
        return v if len(v) > 1 else v[0]


def read():
    r = R(data)
    assert r.b[:4] == b"RTLP"
    r.i = 4
    r.take("H")
    names = []
    for _ in range(r.take("H")):
        n = r.take("B")
        names.append(r.b[r.i: r.i + n].decode()); r.i += n + 32
    column, shift, pitch = r.take("iii")
    pages = []
    for _ in range(604):
        lines = []
        for _ in range(r.take("B")):
            kind, centred, n, base, em = r.take("BBHiH")
            words = [r.take("BBHHBHi") for _ in range(n)]
            lines.append((kind, centred, words, base, em))
        pages.append(lines)
    return names, column, shift, pitch, pages


names, COLUMN, SHIFT, PITCH, pages = read()
UPEM = 2500
_f = {}


def font(name, px):
    k = (name, round(px, 3))
    if k not in _f:
        _f[k] = ImageFont.truetype(str(FONTS / f"{name}.ttf"), px)
    return _f[k]


def draw(p, s, right, top, img):
    """Page [p] onto [img]: [s] pixels per font unit, the column's right edge at [right], the page's
    top at [top]."""
    for li, (kind, centred, words, b, e) in enumerate(pages[p - 1]):
        em = UPEM * s * e / 1000
        base = top + b * s
        for (t, fi, code, adv, sura, ayah, x) in words:
            f = font(names[fi], em)
            pen = right - x * s
            img.text((pen, base), chr(code), font=f, fill=0, anchor="ls")


if __name__ == "__main__":
    from PIL import ImageDraw
    sel = range(1, 605) if PAGES == "all" else [int(x) for x in PAGES.split(",")]
    S300 = 64.0 / UPEM
    for p in sel:
        if PRINT:
            pr = np.array(Image.open(PRINT / f"{p:03d}.png").convert("L"))
            canvas = Image.new("L", (pr.shape[1], pr.shape[0]), 255)
            right = 1209.1 if p % 2 else 1402.9
            draw(p, S300, right, 300.0, ImageDraw.Draw(canvas))
            mine = np.array(canvas) < 128
            ink = pr < 128
            from scipy.ndimage import binary_dilation as dil
            a = (mine & dil(ink, iterations=2)).sum() / max(1, mine.sum())
            b = (ink & dil(mine, iterations=2))[250:2010].sum() / max(1, ink[250:2010].sum())
            rgb = np.stack([pr] * 3, -1)
            rgb = np.where(rgb < 128, 170, 255).astype(np.uint8)
            rgb[mine & dil(ink, iterations=2)] = [0, 60, 220]
            rgb[mine & ~dil(ink, iterations=2)] = [230, 0, 0]
            Image.fromarray(rgb).save(OUT / f"over-{p:03d}.png")
            print(f"page {p}: {a:.4f} of the drawing on the print's ink, {b:.4f} of the print's ink drawn")
        else:
            w = 1080
            s = (w - 80) / COLUMN
            h = int(16 * PITCH * s + 120)
            canvas = Image.new("L", (w, h), 255)
            draw(p, s, w - 40, 30, ImageDraw.Draw(canvas))
            canvas.save(OUT / f"page-{p:03d}.png")
