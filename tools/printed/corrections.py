"""Lines whose words build_layout.py had set by rule (equal room, or a heading's usual height) because a
glyph was not found on the print at first: their places on the Complex's 1441H print, measured glyph by
glyph afterwards (28-29 Dec 2026, corrections.tsv: page, line, baseline, each glyph's x, in font units as
in pages.bin). Only places change; which glyph of which font stands where in the order does not.

    python tools/printed/corrections.py [--check]      sets them in app/src/main/assets/printed/pages.bin
"""
import struct
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent


def places():
    out = {}
    for line in (HERE / "corrections.tsv").read_text().splitlines()[1:]:
        p, ln, b, xs = line.split("\t")
        out[(int(p), int(ln))] = (int(b), [int(x) for x in xs.split()])
    return out


def apply(data):
    b, todo = bytearray(data), places()
    i = 6
    fonts, = struct.unpack_from(">H", b, i)
    i += 2
    for _ in range(fonts):
        i += 1 + b[i] + 32
    i += 12
    for p in range(1, 605):
        lines = b[i]
        i += 1
        for ln in range(1, lines + 1):
            count, = struct.unpack_from(">H", b, i + 2)
            new = todo.pop((p, ln), None)
            if new:
                assert len(new[1]) == count, (p, ln)
                struct.pack_into(">i", b, i + 4, new[0])
            i += 10
            for k in range(count):
                if new:
                    struct.pack_into(">i", b, i + 9, new[1][k])
                i += 13
    assert i == len(b) and not todo, todo
    return bytes(b)


if __name__ == "__main__":
    f = HERE.parents[1] / "app/src/main/assets/printed/pages.bin"
    old = f.read_bytes()
    new = apply(old)
    if "--check" in sys.argv:
        assert old == new, "pages.bin is without the corrections"
        print("corrections in place")
    else:
        f.write_bytes(new)
        print(len(places()), "lines set")
