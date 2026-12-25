"""
Builds app/src/main/assets/surah/NNN.txt: every surah's name as the printed Madinah Mushaf draws it.

The curves are the King Fahd Complex's own, taken as they are from the headings in its print files
of this Mushaf (one PDF-compatible .ai file a page); nothing is traced or redrawn. Points keep a
fiftieth of a print point. A file has five lines: two boxes (left, top, right, bottom), of the word
"sura" and of the name, then the outlines of each as SVG path data (relative, even-odd), and the
number of outlines each has. Zero is the heading's right edge, and across, the foot of "sura".

    python3 tools/build_surah_names.py <print files dir: NNN.ai> <rattil-data pages dir> <out dir>

Needs pymupdf, numpy and scipy. The print files are not in this repo; the script says how the
assets were made. It stops unless it finds all 114 headings, each with the 14 strokes of "sura".
"""
import json
import sys
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

import fitz
import numpy as np
from scipy.optimize import linear_sum_assignment

UNITS = 50        # to a print point
SURA_STROKES = 14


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
    print_dir, pages_dir, n = job
    lines = json.loads((Path(pages_dir) / f"{n:03d}.json").read_text("utf-8"))["lines"]
    want = [line["s"] for line in lines if line["t"] == "h"]
    if not want:
        return {}
    page = fitz.open(stream=(Path(print_dir) / f"{n:03d}.ai").read_bytes(), filetype="pdf")[0]
    found = [(o, shape(o)) for o in outlines(page.get_drawings())]
    frames = []
    for s in sorted((s for _, s in found if s[1] - s[0] > (150 if n < 3 else 300) and 20 < s[3] - s[2] < 60), key=lambda s: (round(s[2], 1), round(s[3], 1))):
        if not frames or s[2] - frames[-1][2] > 15:
            frames.append(s)
    assert len(frames) == len(want), (n, len(frames), want)

    def inside(o, s, f):
        dark = sum(o[0]) < 1 and s[1] - s[0] < 250
        return dark and f[0] < (s[0] + s[1]) / 2 < f[1] and s[2] > f[2] - 4 and s[3] < f[3] + 4

    return {surah: [(o, s) for o, s in found if inside(o, s, f)] for f, surah in zip(frames, want)}


def measure(strokes):
    """Where "sura" ends on the right, its foot, and its width: from the three rightmost large strokes."""
    large = sorted((s for _, s in strokes if s[4] > 7), key=lambda s: -s[1])[:3]
    right, foot = max(s[1] for s in large), max(s[3] for s in large)
    return right, foot, right - min(s[0] for s in large)


def places(strokes):
    right, foot, width = measure(strokes)
    return np.array([[(s[0] - right) / width, (s[1] - right) / width, (s[2] - foot) / width, (s[3] - foot) / width] for _, s in strokes])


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
    print_dir, pages_dir, out = sys.argv[1:4]
    names = {}
    with ProcessPoolExecutor(8) as pool:
        for part in pool.map(headings, [(print_dir, pages_dir, n) for n in range(1, 605)], chunksize=3):
            names.update(part)
    assert sorted(names) == list(range(1, 115))

    # "Sura" is lettered anew in every heading. Its strokes are found by their place and size,
    # from Qaf's: its name is one letter, far from the word but for one mark, taken out by hand.
    qaf = names[50]
    right, foot, width = measure(qaf)
    near = [i for i, (_, s) in enumerate(qaf) if (s[0] + s[1]) / 2 > right - width - 0.6]
    # The mark is the only small stroke that low.
    low = [i for i in near if qaf[i][1][4] < 4 and qaf[i][1][2] > foot - 8]
    assert len(low) == 1, low
    near.remove(low[0])
    assert len(near) == SURA_STROKES, len(near)
    pattern = places(qaf)[near]

    folder = Path(out)
    folder.mkdir(parents=True, exist_ok=True)
    for surah, strokes in sorted(names.items()):
        cost = np.abs(places(strokes)[:, None] - pattern[None]).sum(2)
        rows, cols = linear_sum_assignment(cost)
        assert cost[rows, cols].max() < 0.25, (surah, cost[rows, cols].max())
        sura = sorted(rows)
        name = [i for i in range(len(strokes)) if i not in set(rows)]
        _, foot, _ = measure(strokes)
        edge = max(s[1] for _, s in strokes)

        def box(chosen):
            s = np.array([strokes[i][1] for i in chosen])
            return " ".join(str(round(v * UNITS)) for v in (s[:, 0].min() - edge, s[:, 2].min() - foot, s[:, 1].max() - edge, s[:, 3].max() - foot))

        text = [box(sura), box(name), path_data([strokes[i][0] for i in sura], edge, foot),
                path_data([strokes[i][0] for i in name], edge, foot), f"{len(sura)} {len(name)}"]
        (folder / f"{surah:03d}.txt").write_text("\n".join(text) + "\n", encoding="ascii", newline="\n")
    print("names", len(names), "bytes", sum(f.stat().st_size for f in folder.glob("*.txt")))


if __name__ == "__main__":
    main()