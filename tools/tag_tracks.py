"""Write the learning tracks from tools/content_tracks.csv into the content JSON.

Every adult item gets a "tracks" list: the ids from the table, or [] (general) when the item is not
listed. Running it twice changes nothing. It fails on an unknown id or kind, so the table and the
content cannot drift apart silently.
"""
import csv
import json
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CONTENT = os.path.join(ROOT, "app", "src", "main", "assets", "content")
TABLE = os.path.join(ROOT, "tools", "content_tracks.csv")

# Must match Tracks.all in shared/src/commonMain/kotlin/com/hoangnm27/englishdaily/data/Tracks.kt.
KNOWN = {
    "work", "it", "office", "purchasing", "sales", "customer-service", "marketing", "hr", "finance", "banking",
    "logistics", "real-estate", "hospitality", "tourism", "healthcare", "education", "beauty-retail",
}

# kind -> (file, path to the item list, key that the table matches)
KINDS = {
    "vocab": ("vocab.json", ["topics"], "id"),
    "listening": ("listening.json", ["units"], "id"),
    "roleplay": ("speaking.json", ["roleplays"], "id"),
    "story": ("speaking.json", ["stories"], "id"),
    "quick": ("speaking.json", ["quick"], "topic"),
    "shadowing": ("shadowing.json", ["sets"], "id"),
    "email": ("emails.json", ["emails"], "id"),
}


def load_table():
    rows = {}
    with open(TABLE, encoding="utf-8") as f:
        lines = [l for l in f if l.strip() and not l.startswith("#")]
    for r in csv.DictReader(lines):
        kind, key, tracks = r["kind"].strip(), r["id"].strip(), r["tracks"].split()
        if kind not in KINDS:
            sys.exit(f"unknown kind {kind!r} for {key}")
        bad = [t for t in tracks if t not in KNOWN]
        if bad or not tracks:
            sys.exit(f"{kind} {key}: unknown or empty tracks {bad or tracks}")
        if (kind, key) in rows:
            sys.exit(f"{kind} {key} is listed twice")
        rows[(kind, key)] = tracks
    return rows


def main():
    rows = load_table()
    files = {}
    for kind, (name, path, key) in KINDS.items():
        doc = files.setdefault(name, json.load(open(os.path.join(CONTENT, name), encoding="utf-8")))
        items = doc
        for p in path:
            items = items[p]
        seen = set()
        for item in items:
            k = item[key]
            item["tracks"] = rows.get((kind, k), [])
            seen.add(k)
        missing = [k for (kd, k) in rows if kd == kind and k not in seen]
        if missing:
            sys.exit(f"{kind}: table lists ids that are not in {name}: {missing}")
    for name, doc in files.items():
        with open(os.path.join(CONTENT, name), "w", encoding="utf-8", newline="") as f:
            f.write(json.dumps(doc, indent=1, ensure_ascii=False))
    print(f"{len(rows)} rows applied to {', '.join(sorted(files))}")


if __name__ == "__main__":
    main()
