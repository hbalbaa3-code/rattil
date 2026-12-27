"""
Builds app/src/main/assets/surah/NNN.txt: every surah's name as the Complex's 1441H Mushaf draws it.

The curves are the King Fahd Complex's own, taken as they are from the headings in its print files
of the 1441H Hafs Mushaf (one PDF-compatible .ai file a page); nothing is traced or redrawn. Points
keep a seventy-second of a print point. A file has five lines: two boxes (left, top, right, bottom), of
the word "sura" and of the name, then the outlines of each as SVG path data (relative, even-odd),
and the number of outlines each has. Zero is the heading's right edge, and across, the foot of
"sura".

    python3 tools/build_surah_names.py <1441-mushaf-hafs-ai.zip> <out dir>

Needs pymupdf, numpy and scipy. The print files are not in this repo; the script says how the
assets were made. It stops unless it finds all 114 headings, each with the 14 strokes of "sura".
"""
import json
import sys
import zipfile
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

import fitz
import numpy as np
from scipy.optimize import linear_sum_assignment

# To a print point: the 1441H headings are smaller on their page than the 1422H ones (made with 50)
# were, and this keeps the drawings at the size SurahDrawing.EM is set for.
UNITS = 72
ENTRY = "1441-mushaf-hafs-ai/{:03d}___Hafs39__DM.ai"
INDEX = Path(__file__).resolve().parent.parent / "app/src/main/assets/quran-index.json"

# The heading's inner frame, in print points. Pages 1 and 2 are set apart: their heading stands in
# the page's ornament, at this place, and is printed smaller; it is brought to the others' size.
FRAME = (113, 24)
OPENING = (150, 232, 130, 166)
OPENING_SCALE = 0.788

# The 14 strokes of "sura": width, height, and right edge from the right edge of the large stroke
# (the last here). The word is drawn alike in every heading, but for a hair in a few.
SURA = np.array([
    (1.0, 2.6, -2.0), (5.6, 5.5, -1.9), (0.8, 0.9, -2.5), (1.1, 2.8, -11.3), (6.6, 3.3, -1.5),
    (3.9, 3.6, -6.7), (5.9, 3.9, -12.7), (4.4, 6.7, -18.7), (3.1, 1.6, -19.2), (2.4, 2.2, -19.3),
    (1.8, 0.7, -9.7), (4.1, 4.7, -20.4), (0.8, 0.9, -21.0), (25.4, 11.3, 0.0),
])
FURTHEST = 2.0    # Ibrahim's large stroke is 1.9 narrower; every other is within 1.1

def outlines(drawings):
    """Every closed outline: (fill colour, start, [('l', p) | ('c', a, b, p)])."""
    out = []
    for d in drawings:
        if d.get("fill") is None:
            continue
        cur, last = None, None
        for item in list(d["items"]) + [None]:
            points = [(q.x, q.y) for q in item[1:]] if item and item[0] in "lc" else None
            if points is None or last is None or max(abs(points[0][0] - last[0]), abs(points[0][1] - last[1])) > 1e-3:
                if cur and len(cur[1]) > 1:
                    out.append((d["fill"], cur[0], cur[1]))
                cur, last = (points[0], []) if points else None, None
            if points:
                cur[1].append((item[0], *points[1:]))
                last = points[-1]
    return out


def shape(outline):
    """left, right, top, bottom and area."""
    points = [np.array(outline[1])]
    for seg in outline[2]:
        end = np.array(seg[-1])
        if seg[0] == "c":
            t = np.linspace(0, 1, 7)[1:, None]
            p0, a, b = points[-1], np.array(seg[1]), np.array(seg[2])
            points.extend((1 - t) ** 3 * p0 + 3 * (1 - t) ** 2 * t * a + 3 * (1 - t) * t * t * b + t ** 3 * end)
        else:
            points.append(end)
    p = np.array(points)
    x, y = p[:, 0], p[:, 1]
    area = abs((x * np.roll(y, -1) - np.roll(x, -1) * y).sum() / 2)
    return np.array([x.min(), x.max(), y.min(), y.max(), area])


def headings(job):
    """The headings of a page: {surah: [(outline, shape)]}, the ink inside each frame."""
    archive, n, want = job
    with zipfile.ZipFile(archive) as z:
        page = fitz.open(stream=z.read(ENTRY.format(n)), filetype="pdf")[0]
    found = [(o, shape(o)) for o in outlines(page.get_drawings())]
    if n < 3:
        frames = [OPENING]
    else:
        near = [s for _, s in found if abs(s[1] - s[0] - FRAME[0]) < 3 and abs(s[3] - s[2] - FRAME[1]) < 3]
        frames = sorted({tuple(round(float(v)) for v in s[:4]) for s in near}, key=lambda f: f[2])
    assert len(frames) == len(want), (n, frames, want)

    def inside(o, s, f):
        # A tall mark reaches over the frame's top; a line of the page never starts above its foot.
        dark = sum(o[0]) < 1 and s[1] - s[0] < 110
        return dark and f[0] - 2 < (s[0] + s[1]) / 2 < f[1] + 2 and f[2] - 6 < s[2] < f[3]

    return {surah: [(o, s) for o, s in found if inside(o, s, f)] for f, surah in zip(frames, want)}


def resized(strokes, scale):
    """The same strokes at the other headings' size, about their right edge."""
    x, y = max(s[1] for _, s in strokes), max(s[3] for _, s in strokes)

    def at(p):
        return x + (p[0] - x) / scale, y + (p[1] - y) / scale

    out = [(o[0], at(o[1]), [(seg[0], *map(at, seg[1:])) for seg in o[2]]) for o, _ in strokes]
    return [(o, shape(o)) for o in out]


def split(strokes):
    """The strokes of "sura", the large one's shape, and how far the furthest lies from its place."""
    best = None
    for _, large in strokes:
        if abs(large[1] - large[0] - SURA[-1][0]) > 3 or abs(large[3] - large[2] - SURA[-1][1]) > 1:
            continue
        places = np.array([(s[1] - s[0], s[3] - s[2], s[1] - large[1]) for _, s in strokes])
        cost = np.abs(places[:, None] - SURA[None]).sum(2)
        rows, cols = linear_sum_assignment(cost)
        if len(rows) == len(SURA) and (best is None or cost[rows, cols].sum() < best[0]):
            best = cost[rows, cols].sum(), sorted(int(i) for i in rows), large, cost[rows, cols].max()
    assert best, "no large stroke"
    return best[1:]

def path_data(chosen, ox, oy):
    def at(p):
        return round((p[0] - ox) * UNITS), round((p[1] - oy) * UNITS)

    out, cur = [], (0, 0)
    for _, start, segs in chosen:
        begin = at(start)
        out.append(f"m{begin[0] - cur[0]} {begin[1] - cur[1]}")
        cur = begin
        for seg in segs:
            points = [at(p) for p in seg[1:]]
            out.append(seg[0] + " ".join(f"{p[0] - cur[0]} {p[1] - cur[1]}" for p in points))
            cur = points[-1]
        out.append("z")
        cur = begin
    return "".join(out).replace(" -", "-")


def main():
    archive, out = sys.argv[1:3]
    pages = {}
    for s in json.loads(INDEX.read_text("utf-8"))["surahs"]:
        pages.setdefault(s["page"], []).append(s["n"])
    names = {}
    with ProcessPoolExecutor(8) as pool:
        for part in pool.map(headings, [(archive, n, want) for n, want in sorted(pages.items())]):
            names.update(part)
    assert sorted(names) == list(range(1, 115))

    folder = Path(out)
    folder.mkdir(parents=True, exist_ok=True)
    furthest = []
    for surah, strokes in sorted(names.items()):
        if surah < 3:
            strokes = resized(strokes, OPENING_SCALE)
        sura, large, far = split(strokes)
        assert far < FURTHEST, (surah, far)
        furthest.append((round(float(far), 2), surah))
        name = [i for i in range(len(strokes)) if i not in set(sura)]
        edge, foot = max(s[1] for _, s in strokes), large[3]

        def box(chosen):
            s = np.array([strokes[i][1] for i in chosen])
            return " ".join(str(round(v * UNITS)) for v in (s[:, 0].min() - edge, s[:, 2].min() - foot, s[:, 1].max() - edge, s[:, 3].max() - foot))

        text = [box(sura), box(name), path_data([strokes[i][0] for i in sura], edge, foot),
                path_data([strokes[i][0] for i in name], edge, foot), f"{len(sura)} {len(name)}"]
        (folder / f"{surah:03d}.txt").write_text("\n".join(text) + "\n", encoding="ascii", newline="\n")
    print("names", len(names), "bytes", sum(f.stat().st_size for f in folder.glob("*.txt")), "furthest from their place", sorted(furthest)[-4:])


if __name__ == "__main__":
    main()