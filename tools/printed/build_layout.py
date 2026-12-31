"""Writes the printed Mushaf's layout for the app (app/src/main/assets/printed/pages.bin): every
glyph of the Complex's QCF4 page fonts, in the order and on the page and line the Complex's own word
table (Mushaf Publisher 3.16, Quran.mdb) gives it, set where the Complex's 1441H print has it.

Nothing of the Complex's is changed: the fonts are only read, each glyph is drawn whole at one size,
and only its place on the line comes from the print (check_print.py's places.tsv). A line whose every
glyph was found on the print keeps the print's own places; on any other line the words stand right to
left with equal room between them across the line, or centred where the Complex's own program centres
the line (its XslFile.xsl) and on the two opening pages.

    python tools/printed/build_layout.py WORD_CSV FONT_DIR PLACES_TSV [--check]

The file (big-endian):
  magic "RTLP", version 1; a line: kind, centred, words, baseline (font units below the page's top), em (of 1000)
  fonts: count, then each font's name (UTF-8, length first) and SHA-256 (32 bytes)
  geometry, in font units: column width, first baseline, line pitch; opening pages' em (of 1000)
  604 pages, each: line count, then per line: kind (0 words, 1 basmala, 2 surah name), centred (0/1),
    word count, then per word: type, font index, glyph code (u16), its advance (u16, in units of an em of 2500 whatever
    the font's own units: QCF4_QBSML has 2048), surah (u8), ayah (u16), pen x from
    the column's right edge (s32, font units, growing leftwards: the glyph's right end is at x - advance... see PrintedLayout.kt)
"""
import csv, hashlib, struct, sys
from collections import defaultdict
from pathlib import Path

from fontTools.ttLib import TTFont

WORDS, FONTS, PLACES = Path(sys.argv[1]), Path(sys.argv[2]), Path(sys.argv[3])
OUT = Path(__file__).resolve().parents[2] / "app/src/main/assets/printed/pages.bin"
UPEM = 2500
EM_PX = 64.0                  # the fonts' em on the print at 300 dpi (check_print.py)
S = EM_PX / UPEM              # print pixels per font unit
OPENING_EM = 52.0 / 64.0      # the two opening pages are set smaller
FIRST_LINE, PITCH = 357.0, 111.9
BASELINE_BELOW_CENTRE = 22.4  # pixels, measured over 8,765 lines
# Lines the Complex's own program centres (its XslFile.xsl), beside the basmala and the surah names.
CENTRED = {(255, 2), (528, 9), (534, 6), (545, 6), (586, 1), (593, 2), (594, 5), (600, 10),
           (602, 5), (602, 11), (602, 15), (603, 10), (603, 15), (604, 4), (604, 9), (604, 14), (604, 15)}

rows = list(csv.DictReader(open(WORDS, encoding="utf-8")))
font_names = sorted({r["FontName"] for r in rows}, key=lambda n: (n != "QCF4_QBSML", n))
fonts = {}
for n in font_names:
    f = TTFont(FONTS / f"{n}.ttf")
    fonts[n] = (f.getBestCmap(), f["hmtx"], f["glyf"], f["head"].unitsPerEm)


def glyph(r):
    """The glyph's advance in units of an em of UPEM (QCF4_QBSML has 2048 to its em, the others 2500),
    and its ink's left and right in its own font's units."""
    cm, hm, gl, upem = fonts[r["FontName"]]
    g = cm[int(r["FontCode"])]
    return int(round(hm[g][0] * UPEM / upem)), gl[g].xMin, gl[g].xMax


from PIL import ImageFont

_pil = {}


def ink_box(r, em):
    """The glyph's ink about its pen and baseline as check_print.py drew it (Pillow, the same outlines)."""
    k = (r["FontName"], em)
    if k not in _pil:
        _pil[k] = ImageFont.truetype(str(FONTS / f"{r['FontName']}.ttf"), em)
    return _pil[k].getbbox(chr(int(r["FontCode"])), anchor="ls")


places = {}
for line in open(PLACES, encoding="utf-8").read().splitlines()[1:]:
    f = line.split("\t")
    # page, the ink's right end, its top, share found, type
    places[f[2]] = (int(f[0]), int(f[4]), float(f[8]), f[3], int(f[5]))

by_line = defaultdict(list)
for r in rows:
    by_line[(int(r["PageNo"]), int(r["LineNo"]))].append(r)
for v in by_line.values():
    v.sort(key=lambda r: int(r["ID"]))

# The column: where full lines begin and end on the print, odd and even pages apart (the print's
# pages lie on opposite sides of the spine).
rights, widths = {0: [], 1: []}, []
measured = {}
baseline = {}


def em_of(p, r):
    """The glyph's em on the print, in pixels: smaller on the two opening pages, and the basmala over a surah."""
    return 52 if p <= 2 else (60 if r["Type"] == "4" else 64)


for (p, ln), ws in by_line.items():
    need = {"6": 0.85, "4": 0.95, "5": 0.95}
    good = all(places[r["ID"]][2] >= need.get(r["Type"], 0.97 if p > 2 else 0.96) for r in ws)
    pens, bases, advs = [], [], []
    for r in ws:
        e = em_of(p, r)
        l, t, rr, b = ink_box(r, e)
        right_ink, top_ink = places[r["ID"]][1], places[r["ID"]][4]
        pens.append(right_ink - rr)        # the pen's place: the ink's right end less the glyph's own reach
        advs.append(glyph(r)[0] * S * e / 64)
        if r["Type"] in ("1", "4", "5"):
            bases.append(top_ink - t)      # the baseline: the ink's top less how high the glyph reaches
    # In order from the right, none far over the one before it.
    ordered = all(pens[i + 1] + advs[i + 1] <= pens[i] + advs[i] * 0.5 + 8 for i in range(len(ws) - 1))
    if good and ordered:
        measured[(p, ln)] = pens
        baseline[(p, ln)] = sorted(bases)[len(bases) // 2] if bases else None
        if p > 2 and (p, ln) not in CENTRED and len(ws) > 3 and not ({r["Type"] for r in ws} & {"4", "5"}):
            rights[p % 2].append(pens[0] + advs[0])
            widths.append(pens[0] + advs[0] - pens[-1])
med = lambda v: sorted(v)[len(v) // 2]
right_of = {k: med(v) for k, v in rights.items()}
column = med(widths)
print(f"column {column:.1f} px, right edge odd {right_of[1]:.1f} even {right_of[0]:.1f}; measured lines {len(measured)} of {len(by_line)}")


def pack_str(s):
    b = s.encode("utf-8")
    return struct.pack(">B", len(b)) + b


out = bytearray(b"RTLP" + struct.pack(">H", 1))
out += struct.pack(">H", len(font_names))
for n in font_names:
    out += pack_str(n) + hashlib.sha256((FONTS / f"{n}.ttf").read_bytes()).digest()
units = lambda px: int(round(px / S))
out += struct.pack(">iii", units(column), units(right_of[1] - right_of[0]), units(PITCH))
kinds = {"4": 1, "5": 2}
fallback = 0
# Where the print's own place of a heading or basmala was not found: its line's usual baseline.
heading_drop = {}
for k in (1, 2):
    v = [baseline[(p, ln)] - (FIRST_LINE + (ln - 1) * PITCH) for (p, ln), ws in by_line.items()
         if p > 2 and baseline.get((p, ln)) is not None and {r["Type"] for r in ws} == {"4" if k == 1 else "5"}]
    heading_drop[k] = sorted(v)[len(v) // 2]
def drift(p, ln):
    """How far the print's lines stand off the grid about line [ln] of page [p] (a page may sit a few
    pixels high or low, or lean): from the nearest measured lines of words above and below it."""
    if p <= 2:
        return 0.0
    off = {l: baseline[(p, l)] - (FIRST_LINE + (l - 1) * PITCH + BASELINE_BELOW_CENTRE)
           for (pp, l) in measured if pp == p and baseline.get((p, l)) is not None
           and not ({r["Type"] for r in by_line[(p, l)]} & {"4", "5"})}
    above = max((l for l in off if l < ln), default=None)
    below = min((l for l in off if l > ln), default=None)
    if above is None and below is None:
        return 0.0
    if above is None:
        return off[below]
    if below is None:
        return off[above]
    return off[above] + (off[below] - off[above]) * (ln - above) / (below - above)


for p in range(1, 605):
    lines = sorted(ln for (pp, ln) in by_line if pp == p)
    out += struct.pack(">B", len(lines))
    for ln in lines:
        ws = by_line[(p, ln)]
        t = {r["Type"] for r in ws}
        kind = kinds.get(next(iter(t)), 0) if len(t) == 1 and t <= {"4", "5"} else 0
        centred = kind != 0 or p <= 2 or (p, ln) in CENTRED
        em = em_of(p, ws[0])
        advs = [glyph(r)[0] * em / 64 for r in ws]
        right = right_of[p % 2]
        if (p, ln) in measured:
            xs = [int(round((right - pen) / S)) for pen in measured[(p, ln)]]
            b = baseline[(p, ln)]
        else:
            # Equal room between the words across the column, or the words centred with the font's
            # own advances side by side.
            total = sum(advs)
            col = units(column)
            gap = 0 if centred else (col - total) / max(1, len(ws) - 1)
            x = (col - total) / 2 if centred else 0
            xs = []
            for a in advs:
                x += a
                xs.append(int(round(x)))
                x += gap
            fallback += 1
            b = None
        if b is None:
            grid = FIRST_LINE + (ln - 1) * PITCH
            b = grid + (heading_drop[kind] if kind else BASELINE_BELOW_CENTRE) + drift(p, ln)
        out += struct.pack(">BBHiH", kind, 1 if centred else 0, len(ws), units(b - 300.0), em * 1000 // 64)
        for r, x in zip(ws, xs):
            out += struct.pack(">BBHHBHi", int(r["Type"]), font_names.index(r["FontName"]), int(r["FontCode"]),
                               glyph(r)[0], int(r["Sura"]), int(r["Verse"]), x)
print("lines set with equal room or centred (a glyph not found on the print):", fallback)
# Those of them measured on the print afterwards.
from corrections import apply
out = apply(bytes(out))
if "--check" in sys.argv:
    assert OUT.read_bytes() == bytes(out), "pages.bin is not of these files"
    print("pages.bin checked")
else:
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_bytes(bytes(out))
    print(len(out), "bytes written")
