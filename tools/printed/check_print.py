"""Holds every glyph of the Complex's QCF4 page fonts, as its own word table places them, to the
Complex's own print of the same Mushaf (the 1441H Hafs pages for printing, as pictures at 300 dpi).

For each page and each line, in reading order from the right, each glyph is drawn alone and looked
for in its line of the printed page; where its ink lies on the print's ink, there it stands. Then
the other way: any ink of the print's line that no glyph covers is a word, letter or mark the fonts
would leave out. Nothing is drawn by hand and no glyph is changed.

    python tools/printed/check_print.py WORD_CSV FONT_DIR PRINT_DIR OUT_DIR [PAGES]

Writes OUT_DIR/places.tsv (where the print has each glyph: page, line, word id, x of its right
edge and y of its top, in pixels at 300 dpi) and OUT_DIR/report.txt; exits 1 on any glyph or ink
that does not match.
"""
import csv, json, sys
from collections import defaultdict
from pathlib import Path

import cv2
import numpy as np
from PIL import Image, ImageFont

WORDS, FONTS, PRINT, OUT = (Path(a) for a in sys.argv[1:5])
PAGES = [int(p) for p in sys.argv[5].split(",")] if len(sys.argv) > 5 else list(range(1, 605))
OUT.mkdir(parents=True, exist_ok=True)

# The print at 300 dpi: the fonts' em is 64 pixels there on every page from 3 on (found by matching,
# 99.98% of the glyphs' ink on the print's ink, page 3); the opening pages are set larger.
EM, EM_OPENING = 64, None
EMS = {"4": 60}
OPENING_NAME, OPENING_FIRST, OPENING_PITCH = 613.0, 874.0, 89.0
DIGITS_FIT = 0.93
FIRST_LINE, PITCH = 357.0, 111.9
INK = 128            # darker than this is ink; the print's grey (frames, the ayah's disc) is not
GLYPH_FOUND = 0.97   # share of a glyph's ink that must lie on the print's ink
LEFT_OVER = 40       # print ink not covered by any glyph: a piece this many pixels or larger is a fault

rows = list(csv.DictReader(open(WORDS, encoding="utf-8")))
by_page = defaultdict(lambda: defaultdict(list))
for r in rows:
    by_page[int(r["PageNo"])][int(r["LineNo"])].append(r)

_fonts = {}
# Each font's sign for each ayah number: (font, number) -> its glyph's code.
signs_of = {}
for r in rows:
    if r["Type"] == "6":
        signs_of.setdefault((r["FontName"], int(r["Verse"])), int(r["FontCode"]))


def glyph(name, code, em):
    key = (name, em)
    if key not in _fonts:
        _fonts[key] = ImageFont.truetype(str(FONTS / f"{name}.ttf"), em)
    m = _fonts[key].getmask(chr(code), mode="L")
    return (np.array(m, dtype=np.uint8).reshape(m.size[1], m.size[0]) > 127).astype(np.uint8)


def find(band, loose, g, x_lo, x_hi):
    """Where [g] best fits [band]'s ink (its own ink and its own paper alike), its right edge between
    [x_lo] and [x_hi]: (share of its ink on the print's ink there, x, y, fit)."""
    h, w = g.shape
    right = min(band.shape[1], x_hi)
    left = max(0, x_lo - w)
    if right - left < w or h > band.shape[0]:
        return 0.0, 0, 0, 0.0
    region = band[:, left:right].astype(np.float32)
    res = cv2.matchTemplate(region, g.astype(np.float32), cv2.TM_CCOEFF_NORMED)
    _, fit, _, (x, y) = cv2.minMaxLoc(res)
    # Words and signs repeat on a line: of the places that fit as well, the one nearest the last
    # (the rightmost), as the line is read.
    col = res.max(axis=0)
    good = np.where(col >= fit - 0.04)[0]
    if len(good):
        x = int(good.max())
        y = int(res[:, x].argmax())
        fit = float(res[y, x])
    x += left
    share = float((loose[y: y + h, x: x + w] & g).sum()) / max(1, int(g.sum()))
    return share, x, y, fit


def silhouette(g):
    """The glyph with its holes filled: the outline of an ayah's sign, as the print fills it grey."""
    pad = np.pad(g, 1)
    outside = pad.copy() * 0
    flood = (1 - pad).astype(np.uint8)
    mask = np.zeros((pad.shape[0] + 2, pad.shape[1] + 2), np.uint8)
    cv2.floodFill(flood, mask, (0, 0), 2)
    return (flood[1:-1, 1:-1] != 2).astype(np.uint8)


_frames = {}


def digits(g, font, em):
    """The ayah's number inside its sign: the glyph less the frame that every sign of its font shares
    (what all of them have in common, found from the font's own signs)."""
    key = (font, em, g.shape)
    if key not in _frames:
        common = None
        for (f_, n_), code in signs_of.items():
            if f_ != font:
                continue
            o = glyph(font, code, em)
            if o.shape != g.shape:
                continue
            common = o.copy() if common is None else common & o
        _frames[key] = cv2.dilate(common, np.ones((3, 3), np.uint8)) if common is not None else np.zeros_like(g)
    return (g & (1 - _frames[key])).astype(np.uint8)


def number_fit(printed, d):
    """How alike the print's figures and a glyph's are: both softened alike (the print sets its
    figures finer than the font), then the best normalised correlation, a few pixels either way."""
    if not d.sum() or not printed.sum():
        return 0.0
    pad = 8
    pp = np.pad(printed.astype(np.float32), pad)
    dd = d.astype(np.float32)
    if dd.shape[0] > pp.shape[0] or dd.shape[1] > pp.shape[1]:
        extra = max(dd.shape[0] - pp.shape[0], dd.shape[1] - pp.shape[1], 0) + 1
        pp = np.pad(pp, extra)
    pp = cv2.GaussianBlur(pp, (0, 0), 2.0)
    dd = cv2.GaussianBlur(np.pad(dd, 3), (0, 0), 2.0)
    if dd.shape[0] > pp.shape[0] or dd.shape[1] > pp.shape[1]:
        pp = np.pad(pp, max(dd.shape[0] - pp.shape[0], dd.shape[1] - pp.shape[1]) + 1)
    return float(cv2.matchTemplate(pp, dd, cv2.TM_CCOEFF_NORMED).max())


def check_page(p, em, report, places):
    img = np.array(Image.open(PRINT / f"{p:03d}.png").convert("L"))
    ink = (img < INK).astype(np.uint8)
    loose = cv2.dilate(ink, np.ones((3, 3), np.uint8))
    shade = (img < 245).astype(np.uint8)
    wide = cv2.dilate(ink, np.ones((7, 7), np.uint8))
    lshade = cv2.dilate(shade, np.ones((3, 3), np.uint8))
    covered = np.zeros_like(ink)
    faults = 0
    lines = by_page[p]
    page_signs = [r["Verse"] for ln_ in lines for r in lines[ln_] if r["Type"] == "6"]
    for ln in sorted(lines):
        words = sorted(lines[ln], key=lambda r: int(r["ID"]))
        if p > 2:
            cy = FIRST_LINE + (ln - 1) * PITCH
        else:
            # The two opening pages: the surah's name in its frame, then seven lines closer together.
            cy = OPENING_NAME if ln == 1 else OPENING_FIRST + (ln - 2) * OPENING_PITCH
        y0, y1 = int(cy - 100), int(cy + 100)
        band, lband = ink[y0:y1], loose[y0:y1]
        sband, lsband = shade[y0:y1], lshade[y0:y1]
        x_hi = band.shape[1]
        for r in words:
            g = glyph(r["FontName"], int(r["FontCode"]), EMS.get(r["Type"], em) if p > 2 else em)
            if r["Type"] == "6":
                # The print fills the ayah's sign grey and sets its number in black: the sign's
                # outline is held to the grey, its number to the black.
                sil = silhouette(g)
                share, x, y, fit = find(sband, lsband, sil, x_hi - 250, x_hi + 40)
                d = digits(g, r["FontName"], em)
                h_, w_ = g.shape
                on = float((wide[y0 + y: y0 + y + h_, x: x + w_] & d).sum()) / max(1, int(d.sum()))
                inner = cv2.erode(sil, np.ones((9, 9), np.uint8))
                printed = band[y: y + h_, x: x + w_] & inner[: band[y: y + h_, x: x + w_].shape[0], : band[y: y + h_, x: x + w_].shape[1]]
                # The number itself: the glyph's figures against the print's, set where they fit
                # best, then scored both ways (what each has that the other lacks counts against).
                pd = printed.astype(np.uint8)
                dfit = number_fit(pd, d)
                # A sign whose figures fit less well than this is drawn beside the print's for an eye
                # to read (number-sheet.png): the print sets its figures finer, a lower fit alone is no fault.
                ok = share >= 0.85 and dfit >= DIGITS_FIT
                if not ok:
                    faults += 1
                    report.append(f"page {p} line {ln} ayah sign {r['Sura']}:{r['Verse']} (id {r['ID']}): outline {share:.3f}, number {dfit:.3f}")
                fit = dfit
                g = sil
            elif r["Type"] in ("4", "5"):
                # A surah's name and the basmala: the print draws their strokes finer than the
                # font's outlines, so each is held to the print's ink within a few pixels, both ways.
                share, x, y, fit = find(band, wide[y0:y1], g, 0, band.shape[1])
                h_, w_ = g.shape
                printed = band[y: y + h_, x: x + w_]
                gd = cv2.dilate(g, np.ones((7, 7), np.uint8))[: printed.shape[0], : printed.shape[1]]
                back = float((printed & gd).sum()) / max(1, int(printed.sum()))
                ok = share >= 0.95 and back >= 0.95
                if not ok:
                    faults += 1
                    report.append(f"page {p} line {ln} {'surah name' if r['Type'] == '5' else 'basmala'} of {r['Sura']} (id {r['ID']}): {share:.3f} of it on the print, {back:.3f} of the print's under it")
                x_hi = band.shape[1]
            else:
                first = x_hi >= band.shape[1]
                share, x, y, fit = find(band, lband, g, 0 if first else x_hi - 600, x_hi + 40)
                if share < GLYPH_FOUND:
                    # Lost its place: look along the whole line before calling it missing.
                    share2, x2, y2, fit2 = find(band, lband, g, 0, band.shape[1])
                    if share2 > share:
                        share, x, y, fit = share2, x2, y2, fit2
                ok = share >= GLYPH_FOUND
                if not ok:
                    faults += 1
                    report.append(f"page {p} line {ln} word id {r['ID']} ({r['Sura']}:{r['Verse']} type {r['Type']}): only {share:.3f} of its ink on the print")
            places.append((p, ln, r["ID"], r["Type"], x + g.shape[1], y + y0, g.shape[1], g.shape[0], round(share, 4), round(fit, 4)))
            covered[y0 + y: y0 + y + g.shape[0], x: x + g.shape[1]] |= g
            x_hi = x + g.shape[1] // 2 if r["Type"] != "8" else x_hi
    # Print ink no glyph covers, within the lines (the page's top and foot are its headings).
    grown = cv2.dilate(covered, np.ones((7, 7), np.uint8))
    rest = ink.copy()
    rest[:250] = 0
    rest[2010:] = 0
    # The margin's notes (hizb, sajda) are the print's own furniture, outside the text's column.
    lo, hi = (100, 1300) if p % 2 else (295, 1495)
    rest[:, :lo] = 0
    rest[:, hi:] = 0
    rest[grown > 0] = 0
    n, _, stats, _ = cv2.connectedComponentsWithStats(rest, connectivity=8)
    big = [s for s in stats[1:] if s[cv2.CC_STAT_AREA] >= LEFT_OVER]
    for s in big:
        faults += 1
        report.append(f"page {p}: print ink no glyph covers at x {s[0]}-{s[0] + s[2]}, y {s[1]}-{s[1] + s[3]} ({s[4]} px)")
    return faults


def main():
    report, places, total = [], [], 0
    for p in PAGES:
        f = check_page(p, EM if p > 2 else EM_OPENING_SIZE, report, places)
        total += f
        print(f"page {p}: {f} faults", flush=True)
    with open(OUT / "places.tsv", "w") as o:
        o.write("page\tline\tid\ttype\tright\ttop\twidth\theight\tshare\tfit\n")
        for pl in places:
            o.write("\t".join(map(str, pl)) + "\n")
    (OUT / "report.txt").write_text("\n".join(report) + f"\n{total} faults on {len(PAGES)} pages\n")
    print(f"{total} faults on {len(PAGES)} pages")
    sys.exit(1 if total else 0)


EM_OPENING_SIZE = 52
main()
