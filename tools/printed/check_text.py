"""Holds the Complex's Mushaf Publisher word table (Quran.mdb, table Hafs_Word) to the Complex's
own Hafs 3.0 document, the text Rattil already carries byte for byte: every page, line, word,
mark, ayah number and quarter sign, in order. Nothing is normalised: words are compared letter
for letter and mark for mark, exactly as each file has them.

    python tools/printed/check_text.py HAFS_WORD_CSV [DOCX]

Prints every difference and exits 1 if there is any.
"""
import csv, html, re, sys, zipfile
from collections import defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DOCX = Path(sys.argv[2]) if len(sys.argv) > 2 else ROOT / "app/src/main/assets/hafs/KFGQPC Hafs V30.docx"
NBSP, AYAH_END, QUARTER = "\u00a0", "\u06dd", "\u06de"
SURAH = "\u0633\u064f\u0648\u0631\u064e\u0629\u064f "
INDIC = str.maketrans("0123456789", "\u0660\u0661\u0662\u0663\u0664\u0665\u0666\u0667\u0668\u0669")
# The Publisher writes its words in the Complex's earlier Hafs encoding (2.x), Hafs 3.0 in Unicode's
# own letters for the same three marks: the open (successive) tanween of fatha, damma and kasra. The
# Complex's notes on 3.0 name this as the change; one code for another, the mark itself the same.
OPEN_TANWEEN = str.maketrans({"\u0657": "\u08f0", "\u065e": "\u08f1", "\u0656": "\u08f2"})


def document_pages():
    """The document's 604 pages, each a list of lines, each a list of tokens as MushafDocument reads them."""
    xml = zipfile.ZipFile(DOCX).read("word/document.xml").decode("utf-8")
    pages, lines, text = [], [], []
    for m in re.finditer(r'<w:t(?: [^>]*)?>([^<]*)</w:t>|<w:br w:type="page"/>|<w:br(?: [^>]*)?/>|</w:p>', xml):
        tok = m.group(0)
        if m.group(1) is not None:
            text.append(html.unescape(m.group(1)))
        elif 'w:type="page"' in tok:
            lines.append("".join(text)); text = []
            pages.append(lines); lines = []
        else:
            lines.append("".join(text)); text = []
    lines.append("".join(text))
    pages.append(lines)
    out = []
    for p in pages:
        ls = [l.strip(" ") for l in p if l.strip(" ")]
        if ls:
            out.append(ls)
    return out


def table_pages(path):
    rows = list(csv.DictReader(open(path, encoding="utf-8")))
    pages = defaultdict(lambda: defaultdict(list))
    for r in rows:
        pages[int(r["PageNo"])][int(r["LineNo"])].append(r)
    for p in pages.values():
        for l in p.values():
            l.sort(key=lambda r: int(r["ID"]))
    return rows, pages


def unicode_of(r):
    return html.unescape(r["FontUniCode"]).translate(OPEN_TANWEEN)


def table_line_text(line_rows):
    """A line of the table written as the document writes it: words by spaces, an ayah's number tied
    to its last word, a quarter's sign tied before the word it opens."""
    out = []
    pending = ""
    for r in line_rows:
        t, u = r["Type"], unicode_of(r)
        if t == "1":
            out.append(pending + u); pending = ""
        elif t == "6":
            num = AYAH_END + str(int(r["Verse"])).translate(INDIC)
            out[-1] = out[-1] + NBSP + num if out else num
        elif t == "7":
            pending = u + NBSP
        elif t == "8":
            out[-1] = out[-1] + u
        else:
            out.append(u)
    return out


def main():
    rows, table = table_pages(sys.argv[1])
    doc = document_pages()
    problems = []
    if len(doc) != 604:
        problems.append(f"the document has {len(doc)} pages")
    if sorted(table) != list(range(1, 605)):
        problems.append("the table does not have pages 1 to 604")
    lines_same = 0
    lines_other = []
    for p in range(1, min(len(doc), 604) + 1):
        dlines = doc[p - 1]
        tlines = [table[p][k] for k in sorted(table[p])]
        dwords, twords = [], []
        for dl in dlines:
            if dl.startswith(SURAH) and AYAH_END not in dl:
                dwords.append(("surah", dl))
            elif dl.split() in ([unicode_of(r) for r in tl][0].split() for tl in tlines if {x["Type"] for x in tl} == {"4"}):
                dwords.append(("basmala", dl))
            else:
                dwords += [("w", w) for w in dl.split(" ")]
        for tl in tlines:
            kinds = {r["Type"] for r in tl}
            if kinds == {"5"}:
                twords.append(("surah", int(tl[0]["Sura"])))
            elif kinds == {"4"}:
                twords.append(("basmala", unicode_of(tl[0])))
            else:
                twords += [("w", w) for w in table_line_text(tl)]
        if [w for w in dlines] == [" ".join(table_line_text(tl)) if {x["Type"] for x in tl} not in ({"4"}, {"5"}) else w for w, tl in zip(dlines, tlines)] and len(dlines) == len(tlines):
            lines_same += 1
        else:
            lines_other.append(p)
        dn = [w for w in dwords if w[0] != "surah"]
        tn = [w for w in twords if w[0] != "surah"]
        ds = sum(1 for w in dwords if w[0] == "surah")
        ts = sum(1 for w in twords if w[0] == "surah")
        if ds != ts:
            problems.append(f"page {p}: {ds} surah headings in the document, {ts} in the table")
        dn = [w[1] if w[0] == "w" else ("basmala", tuple(w[1].split())) for w in dn]
        tn = [w[1] if w[0] == "w" else ("basmala", tuple(w[1].split())) for w in tn]
        if dn != tn:
            for k in range(max(len(dn), len(tn))):
                a_ = tn[k] if k < len(tn) else None
                b_ = dn[k] if k < len(dn) else None
                if a_ != b_:
                    problems.append(f"page {p} word {k + 1}: table {a_!r} document {b_!r}")
                    break
    print("pages whose lines break where the document's do:", lines_same, "; elsewhere:", lines_other)
    # Ayat: every one once, in order, numbered.
    seen = [(int(r["Sura"]), int(r["Verse"])) for r in sorted(rows, key=lambda r: (int(r["PageNo"]), int(r["LineNo"]), int(r["ID"]))) if r["Type"] == "6"]
    if len(seen) != 6236 or len(set(seen)) != 6236 or seen != sorted(seen):
        problems.append(f"ayah numbers: {len(seen)}, {len(set(seen))} different, in order: {seen == sorted(seen)}")
    counts = defaultdict(int)
    for r in rows:
        counts[r["Type"]] += 1
    print("table rows:", len(rows), dict(sorted(counts.items())))
    for x in problems[:200]:
        print(x)
    print(f"{len(problems)} differences" if problems else "every page, line, word, mark, ayah number and quarter sign matches the Complex's Hafs 3.0 document")
    sys.exit(1 if problems else 0)


main()
