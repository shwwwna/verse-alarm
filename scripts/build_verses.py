#!/usr/bin/env python3
"""Builds app/src/main/assets/verses.json from a clone of https://github.com/shwwwna/verses.

Usage: scripts/build_verses.py path/to/verses

Order is the order verses are learned in: the short passages first (30 words or fewer in KJV), then the rest up to 45 words,
then longer passages one verse at a time. Within each group it follows the song list.
"""
import json, pathlib, re, sys

SHORT, LONG = 30, 45
WORD = re.compile(r"[^\W_]+(?:['’-][^\W_]+)*")

source = pathlib.Path(sys.argv[1])
books = {}


def text(translation, book, chapter, first, last):
    name = {"psalm": "psalms"}.get(book.lower(), book.lower().replace(" ", ""))
    key = translation, name
    if key not in books:
        books[key] = json.loads((source / f"data/bible/{translation}/{name}.json").read_text(encoding="utf-8"))["chapters"]
    verses = books[key][chapter - 1][first - 1:last]
    assert len(verses) == last - first + 1 and all(v.strip() for v in verses), f"{translation} {book} {chapter}:{first}-{last}"
    lines = " ".join(verses).replace("\u00a0", " ").split("\n")
    return "\n".join(re.sub(r" +", " ", line).strip() for line in lines).strip()


def entry(book, chapter, first, last):
    ref = f"{book} {chapter}:{first}" + (f"-{last}" if last > first else "")
    return {"ref": ref, **{t: text(t, book, chapter, first, last) for t in ("kjv", "web")}}


groups = [], [], []
for song in json.loads((source / "data/songs.json").read_text(encoding="utf-8"))["songs"]:
    for ref in song["refs"]:
        book, chapter, first, last = re.fullmatch(r"(.+) (\d+):(\d+)(?:-(\d+))?", ref).groups()
        chapter, first, last = int(chapter), int(first), int(last or first)
        whole = entry(book, chapter, first, last)
        words = len(WORD.findall(whole["kjv"]))
        if words <= LONG or first == last:
            groups[0 if words <= SHORT else 1 if words <= LONG else 2].append(whole)
        else:
            groups[2].extend(entry(book, chapter, v, v) for v in range(first, last + 1))

verses = list({v["ref"]: v for v in reversed([v for g in groups for v in g])}.values())[::-1]  # first mention wins
out = pathlib.Path(__file__).parent.parent / "app/src/main/assets/verses.json"
out.parent.mkdir(exist_ok=True)
out.write_text("[\n" + ",\n".join(json.dumps(v, ensure_ascii=False) for v in verses) + "\n]\n", encoding="utf-8")
counts = [len(WORD.findall(v[t])) for v in verses for t in ("kjv", "web")]
print(f"{len(verses)} verses ({', '.join(str(len(g)) for g in groups)} before removing repeats), "
      f"{min(counts)}-{max(counts)} words, {out.stat().st_size // 1024} KB")
