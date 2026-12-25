"""
Builds app/src/main/assets/ayat.txt: where each ayah is on the Mushaf's pages, for search.

One line per ayah, in order: `surah|ayah|page:line:first-last[;page:line:first-last...]`, where
`line` is the index of the line in that page's layout (rattil-data pages/NNN.json, headers and
basmalas counted) and first-last are the indices of its glyph tokens in that line's "g" list.
From zonetecde/mushaf-layout (QPC2, per-word locations), with rattil-data's corrections (its
tools/corrections.py: the few places the dataset has otherwise than the print), checked token by
token against the rattil-data pages so the two always agree.

    python3 tools/build_ayat_index.py <zonetecde QPC2 dir> <rattil-data pages dir> <out> <rattil-data tools dir>
"""
import json
import sys
from pathlib import Path

src, pages_dir, out, tools = (Path(a) for a in sys.argv[1:5])
sys.path.insert(0, str(tools))
import corrections  # noqa: E402

dataset = corrections.apply([
    json.loads((src / f"page-{p:03d}.json").read_text(encoding="utf-8"))["lines"] for p in range(1, 605)
])
spans = {}  # (s, a) -> list of [page, line, first, last]
for p in range(1, 605):
    r = json.loads((pages_dir / f"{p:03d}.json").read_text(encoding="utf-8"))
    zl, rl = dataset[p - 1], r["lines"]
    assert len(zl) == len(rl), (p, len(zl), len(rl))
    for i, (a, b) in enumerate(zip(zl, rl)):
        if b["t"] != "x":
            continue
        tokens = []
        for w in a["words"]:
            s, ay, _ = (int(x) for x in w["location"].split(":"))
            for g in w["qpcV2"].split(" "):
                if g:
                    tokens.append(((s, ay), g))
        assert [g for _, g in tokens] == b["g"], (p, i)
        for k, (key, _) in enumerate(tokens):
            lst = spans.setdefault(key, [])
            if lst and lst[-1][0] == p and lst[-1][1] == i and lst[-1][3] == k - 1:
                lst[-1][3] = k
            else:
                lst.append([p, i, k, k])
keys = sorted(spans)
assert len(keys) == 6236, len(keys)
with out.open("w", encoding="utf-8", newline="\n") as f:
    for s, a in keys:
        parts = ";".join(f"{p}:{l}:{x}-{y}" for p, l, x, y in spans[(s, a)])
        f.write(f"{s}|{a}|{parts}\n")
print("ayat", len(keys), "bytes", out.stat().st_size)
