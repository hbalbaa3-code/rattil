"""Lays every page the app drew on a phone (PrintedProofTest: the app's own drawing, on that
Android's own text engine, at the print's scale) over the same page of the Complex's 1441H print,
and says how far each agrees. The judge is the print, not the app.

    python3 tools/printed/check_device.py DEVICE_DIR PRINT300_DIR OUT_DIR

For each page: the share of the phone's ink that falls on the print's ink, and the share of the
print's ink (in the text's column) the phone drew. Writes OUT_DIR/device-report.txt, and a picture
sheet a page (over-NNN.jpg: the print in grey, the phone's ink in blue where it is on the print's
ink and in red where it is not). Exits non-zero when a page falls below the floor every page of the
check run on the print itself passed (render_pages.py: the same glyphs, set by the same layout).
"""
import sys
from pathlib import Path

import numpy as np
from PIL import Image
from scipy.ndimage import binary_dilation as dil

DEVICE, PRINT, OUT = (Path(a) for a in sys.argv[1:4])
OUT.mkdir(parents=True, exist_ok=True)
MARGIN = 40.0
TOP = 300.0 - 600 * 64 / 2500           # the page's top on the print (PrintedLayout.TOP)
RIGHT = {1: 1208.5, 0: 1402.4}           # the column's right edge on odd and even pages (build_layout.py)
COLUMN = 40082 * 64 / 2500               # the column's width, print pixels
# Floors: below these a page is shown to the eye before anything else.
ON_PRINT, PRINT_DRAWN = 0.80, 0.95

report = []
low = []
for p in range(1, 605):
    dev = DEVICE / f"p{p:03d}.png"
    if not dev.exists():
        report.append(f"page {p}: not drawn")
        low.append(p)
        continue
    d = np.array(Image.open(dev).convert("L")) < 128
    pr = np.array(Image.open(PRINT / f"{p:03d}.png").convert("L"))
    ink = pr < 128
    x0 = int(round(RIGHT[p % 2] - COLUMN - MARGIN))
    y0 = int(round(TOP - MARGIN))
    near = dil(ink, iterations=2)
    best = None
    # The two opening pages stand in the middle of the app's page, not where the print's ornament
    # holds them: found first by a coarse search down the page.
    if p <= 2:
        coarse = None
        for dy in range(-296, 297, 8):
            for dx in range(-120, 121, 8):
                win = near[y0 + dy:y0 + dy + d.shape[0], x0 + dx:x0 + dx + d.shape[1]]
                if win.shape == d.shape:
                    a = (d & win).sum() / max(1, d.sum())
                    if coarse is None or a > coarse[0]:
                        coarse = (a, dy, dx)
        y0 += coarse[1]
        x0 += coarse[2]
    for dy in range(-4, 5):
        for dx in range(-4, 5):
            ys, xs = y0 + dy, x0 + dx
            win = near[ys:ys + d.shape[0], xs:xs + d.shape[1]]
            if win.shape != d.shape:
                continue
            a = (d & win).sum() / max(1, d.sum())
            if best is None or a > best[0]:
                best = (a, dx, dy)
    a, dx, dy = best
    ys, xs = y0 + dy, x0 + dx
    pink = ink[ys:ys + d.shape[0], xs:xs + d.shape[1]].copy()
    # The print's ink in the column only: its margin notes (hizb, sajda) and page frame are not the page's text.
    pink[:, : int(MARGIN * 0.5)] = False
    pink[:, d.shape[1] - int(MARGIN * 0.5):] = False
    b = (pink & dil(d, iterations=2)).sum() / max(1, pink.sum())
    report.append(f"page {p}: {a:.4f} of the phone's ink on the print's, {b:.4f} of the print's ink drawn (shift {dx},{dy})")
    if a < ON_PRINT or b < PRINT_DRAWN:
        low.append(p)
    grey = pr[ys:ys + d.shape[0], xs:xs + d.shape[1]]
    rgb = np.stack([np.where(grey < 128, 175, 255)] * 3, -1).astype(np.uint8)
    on = d & dil(pink, iterations=2)
    rgb[on] = [0, 60, 220]
    rgb[d & ~on] = [230, 0, 0]
    Image.fromarray(rgb).save(OUT / f"over-{p:03d}.jpg", quality=88)

head = open(DEVICE / "device.txt").read() if (DEVICE / "device.txt").exists() else ""
text = head + "\n" + "\n".join(report) + f"\n\npages below the floor ({ON_PRINT}, {PRINT_DRAWN}): {low}\n"
(OUT / "device-report.txt").write_text(text)
print(text[-2000:])
sys.exit(1 if low else 0)
