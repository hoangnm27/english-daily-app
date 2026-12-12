"""Merge hand-written content from tools/content/*.json into the app's content JSON.

Each source file maps to one list in one content file (see SOURCES). Items replace existing items
with the same key (id, or topic + question for quick questions) and new items are appended, so
running it twice changes nothing. A key that appears twice across the sources is an error.
Tracks are then written from tools/content_tracks.csv by tools/tag_tracks.py: add the new items there.

Usage: python tools/add_content.py && python tools/tag_tracks.py
"""
import json
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CONTENT = os.path.join(ROOT, "app", "src", "main", "assets", "content")
SRC = os.path.join(ROOT, "tools", "content")

# source file -> list of (key in the source, or None when the source is the list itself; target file; path to the list)
SOURCES = {
    "purchasing_vocab.json": [(None, "vocab.json", ["topics"])],
    "purchasing_listening.json": [(None, "listening.json", ["units"])],
    "purchasing_shadowing.json": [(None, "shadowing.json", ["sets"])],
    "purchasing_roleplays.json": [(None, "speaking.json", ["roleplays"])],
    "purchasing_speaking_extra.json": [("stories", "speaking.json", ["stories"]), ("quick", "speaking.json", ["quick"])],
    "purchasing_emails.json": [(None, "emails.json", ["emails"])],
}
NEW_FILES = {"emails.json": {"emails": []}}


def key(item):
    return item["id"] if "id" in item else (item["topic"], item["q"])


def keep_ipa(old, new):
    """IPA is filled into vocab.json by tools/fill_ipa.py, not written in the sources: keep it."""
    had = {w["word"]: w.get("ipa", "") for w in old.get("words", [])}
    for w in new.get("words", []):
        if not w.get("ipa") and had.get(w["word"]):
            w["ipa"] = had[w["word"]]


def main():
    docs, seen = {}, set()
    for src, targets in SOURCES.items():
        data = json.load(open(os.path.join(SRC, src), encoding="utf-8"))
        for part, target, path in targets:
            items = data[part] if part else data
            if target not in docs:
                p = os.path.join(CONTENT, target)
                docs[target] = json.load(open(p, encoding="utf-8")) if os.path.exists(p) else json.loads(json.dumps(NEW_FILES[target]))
            lst = docs[target]
            for k in path:
                lst = lst[k]
            index = {key(x): i for i, x in enumerate(lst)}
            for item in items:
                k = (target, key(item))
                if k in seen:
                    sys.exit(f"{target}: {key(item)} appears twice in the sources")
                seen.add(k)
                item.setdefault("tracks", [])
                if key(item) in index:
                    keep_ipa(lst[index[key(item)]], item)
                    lst[index[key(item)]] = item
                else:
                    index[key(item)] = len(lst)
                    lst.append(item)
    for target, doc in docs.items():
        text = json.dumps(doc, ensure_ascii=False, indent=1)
        p = os.path.join(CONTENT, target)
        old = open(p, encoding="utf-8").read() if os.path.exists(p) else None
        if text != old:
            with open(p, "w", encoding="utf-8", newline="\n") as f:
                f.write(text)
            print("updated", target)
    print(len(seen), "items from", len(SOURCES), "sources")


if __name__ == "__main__":
    main()
