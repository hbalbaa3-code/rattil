"""Holds what a phone drew (androidTest ProofTest) to the Complex's font, drawn here by another program.

HarfBuzz shapes and FreeType draws every word again from the font itself; the two pictures must show
the same ink point for point. The two agree to within 40 of 255 at every point of every word (the
smoothing of edges), so 60 is a difference. Android places a glyph on quarters of a pixel along the line and on whole
pixels across it; one that falls within 0.07 pixel of a tie may be rounded either way, no other may.
A glyph over 256 pixels (letters and the prostration line over them are one glyph, at large sizes) a phone
draws from its outline, where it truly falls, with edges smoothed its own way: it is held to one pixel.

    python tools/check_proof.py words  FOLDER [--plant N]
    python tools/check_proof.py pages  FOLDER [--plant N] [--density D]   (D as given to ProofTest#everyPage; 2)
    python tools/check_proof.py screens FOLDER PAGES [--plant N] [--density D] [--where]   (photographs of the reader; PAGES: ProofTest#everyPage
                                                        at the reader's own size, for where the words stand)

--plant N: spoils N words of our own drawing first (a glyph dropped, moved two pixels, or another in
its place) and says how many of them the comparison sees. Needs uharfbuzz, freetype-py, numpy, pillow.
"""
import math, random, re, sys, zipfile
from multiprocessing import Pool
from pathlib import Path

import freetype as ft
import numpy as np
import uharfbuzz as hb
from PIL import Image

ASSETS = Path(__file__).resolve().parent.parent / "app/src/main/assets"
TEXT, FONT = ASSETS / "hafs/KFGQPC Hafs V30.docx", ASSETS / "hafs/KFGQPC Hafs V30.ttf"
REST = " \u0671\u0644\u0644\u0651\u064E\u0647\u0650 \u0671\u0644\u0631\u0651\u064E\u062D\u06E1\u0645\u064E\u0670\u0646\u0650 \u0671\u0644\u0631\u0651\u064E\u062D\u0650\u064A\u0645\u0650"
BASMALAS = {"\u0628\u0650\u0633\u06E1\u0645\u0650" + REST, "\u0628\u0651\u0650\u0633\u06E1\u0645\u0650" + REST}
SURAH = "\u0633\u064F\u0648\u0631\u064E\u0629\u064F "


def lines():
    xml = zipfile.ZipFile(TEXT).read("word/document.xml").decode("utf-8")
    text = "".join(m[1] if m[1] is not None else "\n" for m in re.finditer(r"<w:t(?: [^>]*)?>([^<]*)</w:t>|<w:br(?: [^>]*)?/>|</w:p>", xml))
    return [l.strip(" ") for l in text.split("\n") if l.strip(" ")]


class Pen:
    """The font at one size, whole glyphs kept as pictures at quarter pixels."""

    def __init__(self):
        data = FONT.read_bytes()
        self.hb = hb.Font(hb.Face(data))
        self.ft = ft.Face(str(FONT))
        self.shapes, self.size, self.cache = {}, None, {}

    def shape(self, w):
        if w not in self.shapes:
            b = hb.Buffer(); b.add_str(w); b.direction, b.script, b.language = "rtl", "Arab", "ar"
            hb.shape(self.hb, b)
            x, out = 0, []
            for i, p in zip(b.glyph_infos, b.glyph_positions):
                out.append((i.codepoint, x + p.x_offset, p.y_offset)); x += p.x_advance
            self.shapes[w] = (out, x)
        return self.shapes[w]

    def glyph(self, gid, fx, fy):
        k = (gid, fx, fy)
        if k not in self.cache:
            self.ft.set_transform(ft.Matrix(0x10000, 0, 0, 0x10000), ft.Vector(fx * 16, fy * 16))
            self.ft.load_glyph(gid, ft.FT_LOAD_NO_HINTING | ft.FT_LOAD_NO_BITMAP | ft.FT_LOAD_RENDER)
            s = self.ft.glyph; b = s.bitmap
            a = np.array(b.buffer, np.uint8).reshape(b.rows, b.pitch)[:, :b.width] if b.rows else None
            self.cache[k] = (a, s.bitmap_left, s.bitmap_top)
        return self.cache[k]

    def set(self, size):
        if size != self.size:
            self.size, self.cache = size, {}
            self.ft.set_char_size(round(size * 64))

    def draw(self, on, w, x, y, spoil=None, theirs=None, seen=None, big=None, cut=None):
        """seen: the rows of the picture that were photographed; cut: gets where a letter passes their edge."""
        out = self.shape(w)[0]
        if spoil: out = spoil(out)
        k = self.size / 2048
        for gid, gx, gy in out:
            px, py = (x + gx * k) * 4 + .5, y - gy * k + .5
            # As Android places a glyph: quarters of a pixel along the line, whole pixels across it.
            best = None
            for qx in {math.floor(px - 4 * TIE), math.floor(px + 4 * TIE)} if theirs is not None else {math.floor(px)}:
                for Y in {math.floor(py - TIE), math.floor(py + TIE)} if theirs is not None else {math.floor(py)}:
                    a, l, t = self.glyph(gid, qx % 4, 0)
                    if a is None: continue
                    X, top = qx // 4 + l, Y - t
                    if top + a.shape[0] <= 0 or X + a.shape[1] <= 0 or top >= on.shape[0] or X >= on.shape[1]: continue
                    y0, x0 = max(0, -top), max(0, -X)
                    at = np.s_[top + y0:top + a.shape[0], X + x0:X + a.shape[1]]
                    a = a[y0:y0 + on[at].shape[0], x0:x0 + on[at].shape[1]]
                    # Ink of ours that is not in theirs: the right one of a tie has none.
                    over = None if theirs is None else a.astype(np.int16) - theirs[at]
                    if over is not None: over = np.clip(over - 40, 0, None)
                    if over is not None and seen: over[:max(0, seen.start - at[0].start)] = 0; over[max(0, seen.stop - at[0].start):] = 0
                    far = 0 if over is None else int(over.sum())
                    if best is None or far < best[0]: best = (far, at, a)
            if best:
                to = on[best[1]]
                np.maximum(to, best[2], out=to)
                ys, xs = best[1]
                if seen and (ys.start < seen.stop < ys.stop or ys.start < seen.start < ys.stop or (gid and ys.start - 1 < seen.stop <= ys.stop) or ys.start <= seen.start < ys.stop + 1):
                    cut.append((ys, xs))
                elif seen: cut.append(None if ys.start >= seen.start and ys.stop <= seen.stop else False)
                whole = self.glyph(gid, 0, 0)[0]
                if big is not None and max(whole.shape) > 256 - 2: big.append(best[1])


TIE = 0.07


def differ(a, b):
    return np.abs(a.astype(np.int16) - b) >= 60


def near(a, b):
    """Where a and b differ by more than a pixel's place: ink of one with none of the other's beside it."""
    def spread(m):
        m = np.pad(m, 1); o = m.copy()
        for dy in (-1, 0, 1):
            for dx in (-1, 0, 1): o |= np.roll(m, (dy, dx), (0, 1))
        return o[1:-1, 1:-1]
    return ((a >= 160) & ~spread(b >= 64)) | ((b >= 160) & ~spread(a >= 64))


def ink(file, box=None):
    a = Image.open(file).convert("RGB")
    if box: a = a.crop(box)
    a = np.asarray(a).min(axis=2).astype(np.float32)
    # The reader's paper has a grain of its own: its palest common tone is no ink.
    paper = 255.0 if box is None else float(np.median(a))
    dark = min(float(np.percentile(a, .02)), 60.0) if box else min(float(a.min()), 60.0)
    return np.clip((paper - a) * 255 / (paper - dark), 0, 255).astype(np.uint8)


def spoiler(rng, pen):
    """One mistake in a word, of three kinds; only glyphs that leave ink."""
    kind = rng.randrange(3)

    def spoil(out):
        real = [i for i, g in enumerate(out) if pen.glyph(g[0], 0, 0)[0] is not None]
        i = rng.choice(real); g = out[i]
        if kind == 0: return out[:i] + out[i + 1:]
        if kind == 1:
            d = 2 * 2048 / pen.size
            dx, dy = rng.choice([(d, 0), (-d, 0), (0, d), (0, -d)])
            return out[:i] + [(g[0], g[1] + dx, g[2] + dy)] + out[i + 1:]
        near = [n for n in range(max(1, g[0] - 40), min(pen.ft.num_glyphs, g[0] + 40)) if n != g[0] and pen.glyph(n, 0, 0)[0] is not None]
        return out[:i] + [(rng.choice(near), g[1], g[2])] + out[i + 1:]

    return kind, spoil


PEN = None


def start():
    global PEN
    PEN = Pen()


def sheet(job):
    file, cells, plant = job
    PEN.set(48)
    theirs = ink(file)
    ours = np.zeros_like(theirs)
    rng = random.Random(str(file))
    bad = set(rng.sample(range(len(cells)), min(plant, len(cells))))
    kinds = {}
    for n, (w, x, row, wide) in enumerate(cells):
        s = None
        if n in bad: kinds[n], s = spoiler(rng, PEN)
        # each word on its own cell, as its marks may pass into the next one's row
        PEN.draw(ours, w, x + 48, row * 96 + 60, s)
    d = differ(theirs, ours)
    seen = {n: int(d[row * 96:row * 96 + 96, x:x + wide].sum()) for n, (w, x, row, wide) in enumerate(cells)}
    stray = int(d.sum()) - sum(seen.values())
    wrong = [(ascii(cells[n][0]), c) for n, c in seen.items() if c and n not in bad]
    return len(cells), wrong, stray, len(bad), [(k, ascii(cells[n][0])) for n, k in kinds.items() if not seen[n]]


def words(folder, plant):
    seen = {}
    for l in lines():
        if l.startswith(SURAH) and "\u06DD" not in l: continue
        for w in [l] if l in BASMALAS else l.split(" "): seen.setdefault(w)
    pen = Pen()
    sheets, cells, x, row = [], [], 0, 0
    for w in seen:
        wide = math.ceil(pen.shape(w)[1] * 48 / 2048) + 96
        if x + wide > 2048:
            x, row = 0, row + 1
            if row == 24: sheets.append(cells); cells, row = [], 0
        cells.append((w, x, row, wide)); x += wide
    sheets.append(cells)
    files = sorted(folder.glob("w*.png"))
    assert len(files) == len(sheets), (len(files), len(sheets))
    each = math.ceil(plant / len(files))
    return [(f, c, each) for f, c in zip(files, sheets)]


def places(folder):
    pages, cur = [], None
    for l in (folder / "places.txt").read_text(encoding="utf8").split("\n"):
        if not l: continue
        k, _, v = l.partition(" ")
        if k == "page":
            n, size, pitch, top, side = v.split(" ")
            cur = (int(n), float(size), float(pitch), float(top), [], float(side)); pages.append(cur)
        elif k == "t": cur[4].append(("t", [(float(p.split(";", 1)[0]), p.split(";", 1)[1]) for p in v.split("|")]))
        else: cur[4].append((k, v))
    return pages


def page(job):
    # The margin beside the lines is the one the page was drawn with, as the phone wrote it down.
    folder, (n, size, pitch, top, rows, margin), plant, screen, marginY = job
    if screen:
        x0, y0, w, h, part = screen
        file = folder / f"s{n:03d}{part}.png"
        high = Image.open(file).height
        # What of the page is on this photograph; the rest of it stays blank in both.
        theirs = np.zeros((h, w), np.uint8)
        on = np.s_[max(0, -y0):min(h, high - y0)]
        theirs[on] = ink(file, (x0, y0 + on.start, x0 + w, y0 + on.stop))
    else:
        theirs = ink(folder / f"p{n:03d}.png")
    ours = np.zeros_like(theirs)
    big, cut = [], []
    judged = set()
    PEN.set(size)
    rng = random.Random(n)
    all_words = [(r, i) for r, (k, v) in enumerate(rows) if k == "t" for i in range(len(v))]
    bad = set(rng.sample(all_words, min(plant, len(all_words))))
    skip = np.zeros_like(theirs, bool)
    if screen:
        skip[:on.start] = True
        skip[on.stop:] = True
    boxes = {}
    kinds = {}
    for r, (k, v) in enumerate(rows):
        centre = marginY + top + pitch * (r + .5)
        y = centre + (1.2183 - .6215) / 2 * size
        if k == "h":
            tall = min(pitch, (theirs.shape[1] - 2 * margin) * .11)
            skip[max(0, int(centre - tall / 2)):int(centre + tall / 2) + 1] = True
        elif k == "b":
            wide = PEN.shape(v)[1] * size / 2048
            room = theirs.shape[1] - 2 * margin
            if wide > room:
                PEN.set(size * room / wide); wide = room
            PEN.draw(ours, v, (theirs.shape[1] - wide) / 2, y, None, theirs, on if screen else None, None, cut)
            PEN.set(size)
        else:
            for i, (x, w) in enumerate(v):
                s = None
                if (r, i) in bad: kinds[(r, i)], s = spoiler(rng, PEN)
                before = len(cut)
                PEN.draw(ours, w, margin + x, y, s, theirs, on if screen else None, big if screen else None, cut)
                if screen and cut[before:] and all(q is None for q in cut[before:]): judged.add((r, i))
                wide = PEN.shape(w)[1] * size / 2048
                boxes[(r, i)] = (int(y - 1.3 * size), int(y + .7 * size), int(margin + x - .3 * size), int(margin + x + wide + .3 * size))
    d = differ(theirs, ours) & ~skip
    for ys, xs in big:
        at = np.s_[max(0, ys.start - 2):ys.stop + 2, max(0, xs.start - 2):xs.stop + 2]
        y0, x0 = max(0, at[0].start - 2), max(0, at[1].start - 2)
        round_it = near(theirs[y0:at[0].stop + 2, x0:at[1].stop + 2], ours[y0:at[0].stop + 2, x0:at[1].stop + 2])
        d[at] = round_it[at[0].start - y0:, at[1].start - x0:][:d[at].shape[0], :d[at].shape[1]] & ~skip[at]
    # The photographs of a page overlap by more than a line: a letter cut by the edge of one is whole on the next.
    for ys, xs in (q for q in cut if q):
        d[max(0, ys.start - 2):ys.stop + 2, max(0, xs.start - 2):xs.stop + 2] = False
    if screen and d.any() and "--where" in sys.argv:
        ys = np.nonzero(d.any(axis=1))[0]
        print(f"page {n}{part}: rows {ys[0] + y0} to {ys[-1] + y0} of the photograph, which shows {on.start + y0} to {on.stop + y0}", flush=True)
    if not bad:
        return n, int(d.sum()), 0, judged if screen else []
    missed = []
    for b in bad:
        if screen and b not in judged: continue
        y0, y1, x0, x1 = boxes[b]
        if not d[max(0, y0):y1, max(0, x0):x1].any(): missed.append((n, kinds[b], ascii(rows[b[0]][1][b[1]][1])))
    return n, 0, len(bad & judged) if screen else len(bad), missed


def main():
    what, folder = sys.argv[1], Path(sys.argv[2])
    plant = int(sys.argv[sys.argv.index("--plant") + 1]) if "--plant" in sys.argv else 0
    failed = False
    with Pool(4, start) as pool:
        if what == "words":
            total, wrong, stray, bad, missed = 0, [], 0, 0, []
            for a, b, c, d, e in pool.imap(sheet, words(folder, plant)):
                total += a; wrong += b; stray += c; bad += d; missed += e
            print(f"{total} words, {len(wrong)} drawn otherwise, {stray} stray points", wrong[:10])
            failed = bool(wrong or stray)
        elif what == "screens":
            # The reader's own margin above and below: 6 dp; --density as the phone gives it (450 dots to the inch: 2.8125).
            density = float(sys.argv[sys.argv.index("--density") + 1]) if "--density" in sys.argv else 2.8125
            P = {p[0]: p for p in places(Path(sys.argv[3]))}
            jobs = []
            for a in (l.split() for l in (folder / "bounds.txt").read_text().splitlines()):
                n, x, y, w, h = (int(float(v)) for v in a[:5])
                jobs.append((folder, P[n], math.ceil(plant / 604), (x, y, w, h, f"-{a[5]}" if (folder / f"s{n:03d}-0.png").exists() else ""), 6 * density))
            wrong, bad, missed, judged = [], 0, [], {}
            for n, c, b, m in pool.imap(page, jobs, 8):
                if c: wrong.append((n, c))
                bad += b
                if plant: missed += m
                else: judged.setdefault(n, set()).update(m)
            print(f"{len(jobs)} photographs of {len({j[1][0] for j in jobs})} pages, {len(wrong)} otherwise", wrong[:20])
            failed = bool(wrong)
            if not plant:
                want = {n: sum(len(v) for k, v in P[n][4] if k == "t") for n in judged}
                short = {n: want[n] - len(judged[n]) for n in judged if want[n] != len(judged[n])}
                print(f"{sum(len(v) for v in judged.values())} words of {sum(want.values())} seen whole and judged", dict(list(short.items())[:10]))
        else:
            density = float(sys.argv[sys.argv.index("--density") + 1]) if "--density" in sys.argv else 2.0
            P = places(folder)
            assert [p[0] for p in P] == list(range(1, 605))
            # The words on the pages, in order, are the document's.
            drawn = []
            for p in P:
                for k, v in p[4]:
                    drawn.append("#" if k == "h" else v if k == "b" else " ".join(w for _, w in v))
            # A quarter's sign and an ayah's number are tied to their words by the document's own hard spaces.
            doc = ["#" if l.startswith(SURAH) and "\u06DD" not in l else l for l in lines()]
            assert " ".join(drawn) == " ".join(doc), "the words are not the document's, in order"
            headers = [int(v) for p in P for k, v in p[4] if k == "h"]
            assert headers == list(range(1, 115)), "the surahs' names are not in order"
            each = math.ceil(plant / 604)
            wrong, bad, missed = [], 0, []
            for n, c, b, m in pool.imap(page, [(folder, p, each, None, 6 * density) for p in P], 8):
                if c: wrong.append((n, c))
                bad += b; missed += m
            print(f"604 pages, words all the document's in order, {len(wrong)} pages drawn otherwise", wrong[:20])
            failed = bool(wrong)
        if plant: print(f"planted {bad}, missed {len(missed)}", missed[:10])
    # A difference is a failure of the run, not a line in its report.
    if failed or (plant and missed): sys.exit(1)


if __name__ == "__main__":
    main()