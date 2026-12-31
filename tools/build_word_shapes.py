"""Measures every different word of the Complex's document in the Complex's font, outside Android.

Writes app/src/main/assets/words.bin, which the app holds its phone's own text engine to before it
draws a word (data/WordShapes.kt). Shaped by HarfBuzz, right to left, one word at a time; the ink's
box from the outlines' own bounds. Nothing here changes the two files: they are only read.

    python tools/build_word_shapes.py [--check]

--check: compares with the file in the app instead of writing it. Needs uharfbuzz and fonttools.
"""
import hashlib, re, struct, sys, zipfile
from pathlib import Path

import uharfbuzz as hb
from fontTools.ttLib import TTFont

ASSETS = Path(__file__).resolve().parent.parent / "app/src/main/assets"
TEXT, FONT, OUT = ASSETS / "hafs/KFGQPC Hafs V30.docx", ASSETS / "hafs/KFGQPC Hafs V30.ttf", ASSETS / "words.bin"
SHA = {
    TEXT: "6e54d8811c82d586fadc1558fede6170954508ec2456db52fe545646d6515676",
    FONT: "c9dd7e71a454565b13d89e5e6f2663a918acb0a20a23eea31eccb32a3aeec47a",
}
for f, sha in SHA.items():
    assert hashlib.sha256(f.read_bytes()).hexdigest() == sha, f"{f.name} is not the Complex's file"


def words():
    """Every different word, in the order it first stands in the document; a basmala over a surah whole."""
    xml = zipfile.ZipFile(TEXT).read("word/document.xml").decode("utf-8")
    text = "".join(
        m[1] if m[1] is not None else "\n"
        for m in re.finditer(r"<w:t(?: [^>]*)?>([^<]*)</w:t>|<w:br(?: [^>]*)?/>|</w:p>", xml)
    )
    seen = {}
    lines = [l.strip(" ") for l in text.split("\n") if l.strip(" ")]
    rest = " \u0671\u0644\u0644\u0651\u064E\u0647\u0650 \u0671\u0644\u0631\u0651\u064E\u062D\u06E1\u0645\u064E\u0670\u0646\u0650 \u0671\u0644\u0631\u0651\u064E\u062D\u0650\u064A\u0645\u0650"
    basmalas = {"\u0628\u0650\u0633\u06E1\u0645\u0650" + rest, "\u0628\u0651\u0650\u0633\u06E1\u0645\u0650" + rest}
    for line in lines:
        if line.startswith("\u0633\u064f\u0648\u0631\u064e\u0629\u064f ") and "\u06dd" not in line:
            continue
        for w in [line] if line in basmalas else line.split(" "):
            seen.setdefault(w)
    return list(seen)


face = hb.Face(FONT.read_bytes())
font = hb.Font(face)
tt = TTFont(FONT)
order, glyf = tt.getGlyphOrder(), tt["glyf"]
assert face.upem == 2048


def shape(word):
    buf = hb.Buffer()
    buf.add_str(word)
    buf.direction, buf.script, buf.language = "rtl", "Arab", "ar"
    hb.shape(font, buf)
    x, box = 0, None
    for i, p in zip(buf.glyph_infos, buf.glyph_positions):
        assert i.codepoint, f"no glyph in {ascii(word)}"
        g = glyf[order[i.codepoint]]
        if g.numberOfContours:
            a, b = x + p.x_offset, p.y_offset
            now = (a + g.xMin, b + g.yMax, a + g.xMax, b + g.yMin)
            box = now if box is None else (min(box[0], now[0]), max(box[1], now[1]), max(box[2], now[2]), min(box[3], now[3]))
        x += p.x_advance
    return (x, *box)


W = words()
data = struct.pack(">i", len(W)) + b"".join(struct.pack(">5h", *shape(w)) for w in W)
if "--check" in sys.argv:
    assert OUT.read_bytes() == data, "words.bin is not of these files"
else:
    OUT.write_bytes(data)
print(len(W), "words", len(data), "bytes", "checked" if "--check" in sys.argv else "written")