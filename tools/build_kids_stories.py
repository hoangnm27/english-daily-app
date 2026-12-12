"""Builds the kids' picture-book pack from Global African Storybook sources.

Inputs (clone them first, outside the repo):
  git clone --depth 1 --filter=blob:none --sparse https://github.com/global-asp/asp-source.git && git -C asp-source sparse-checkout set en
  git clone --depth 1 https://github.com/global-asp/asp-imagebank.git

Usage: python tools/build_kids_stories.py <asp-source> <asp-imagebank>

Only CC BY stories are used (CC BY-NC and BY-NC-SA ones are skipped). Stories with themes that are
not right for young children are skipped by keyword and by an explicit list after reading. Each story
keeps its text author, illustrator and licence, shown in the app. Images are resized to 400 px WebP.
"""
import glob
import json
import os
import re
import sys

from PIL import Image

SRC, IMG = sys.argv[1], sys.argv[2]
OUT_JSON = "app/src/main/assets/kids/stories.json"
OUT_IMG = "app/src/main/assets/kids/stories"

# Themes that are not for a 3-12 year old reading alone.
SENSITIVE = re.compile(
    r"\b(die|died|dies|dead|death|kill|killed|blood|hiv|aids|war|gun|drunk|beer|beat|beaten|funeral|"
    r"grave|sick|disease|hospital|witch|ghost|stole|steal|thief|cried and cried|knife|burn|burnt|"
    r"poor|hungry|hunger|orphan|alone|lost|snake bit|bitten|eat him|eat you|ate him)\b",
    re.I,
)
# Read and left out: still sad, scary or confusing for young children after the keyword pass.
EXCLUDE = {
    "0046", "0077", "0091",  # miscarriage; a scary title; a body-parts monster
    "0098", "0130", "0151", "0093",  # sentences that do not follow on, or broken text; a duplicate title
    "0113", "0122",  # a word with a rude modern meaning; a near copy of "I like to read!"
}
# Small fixes to the source text (punctuation, a doubled word), keyed by story number.
FIXES = {
    "0007": [("Where can I get water.", "Where can I get water?"), ("Can this water be cold.", "Can this water be cold?")],
    "0057": [("where is mother mother?", "where is mother?")],
    "0060": [("Monday,Nakitto", "Monday, Nakitto")],
    "0306": [("This my daughter Polar.", "This is my daughter Polar."), ("Polar tells her friends too", "Polar tells her friends too.")],
}

# Bands by total words: 3-5 listen (very short), 6-8 read along, 9-12 read alone.
BANDS = [("3-5", 8, 60), ("6-8", 60, 170), ("9-12", 170, 420)]
PER_BAND = 16


def parse(path):
    text = open(path, encoding="utf-8").read()
    title = text.splitlines()[0].lstrip("# ").strip()
    parts = [p.strip() for p in text.split("\n##")[1:]]
    pages = [re.sub(r"\s*\n\s*", " ", p) for p in parts if p and not p.startswith("* License")]
    meta = dict(re.findall(r"\* (License|Text|Illustration): (.+)", text))
    lic = meta.get("License", "").strip("[]")
    return title, pages, lic, meta.get("Text", "").strip(), meta.get("Illustration", "").strip()


def main():
    chosen = {b[0]: [] for b in BANDS}
    titles = set()
    for path in sorted(glob.glob(os.path.join(SRC, "en", "*.md"))):
        num = os.path.basename(path)[:4]
        title, pages, lic, author, illus = parse(path)
        for a, b in FIXES.get(num, []):
            pages = [p.replace(a, b) for p in pages]
        title = title.rstrip(".")
        if lic != "CC-BY" or num in EXCLUDE or not pages or title.lower() in titles or not title:
            continue
        body = " ".join(pages)
        if SENSITIVE.search(body) or SENSITIVE.search(title):
            continue
        words = len(re.findall(r"[A-Za-z']+", body))
        longest = max(len(re.findall(r"[A-Za-z']+", p)) for p in pages)
        imgs = sorted(glob.glob(os.path.join(IMG, "medium", num, "*.jpg")))
        if len(imgs) < len(pages) + 1:
            continue  # page i is image i+1 (image 01 is the cover); skip stories without a picture per page
        for band, lo, hi in BANDS:
            if lo <= words < hi and len(chosen[band]) < PER_BAND:
                if band == "3-5" and longest > 12:
                    break
                titles.add(title.lower())
                chosen[band].append(dict(id=f"asp{num}", num=num, title=title, band=band, pages=pages,
                                         author=author, illustrator=illus, license="CC BY 4.0", words=words))
                break
    os.makedirs(OUT_IMG, exist_ok=True)
    stories = []
    for band, _, _ in BANDS:
        for s in chosen[band]:
            d = os.path.join(OUT_IMG, s["id"])
            os.makedirs(d, exist_ok=True)
            for i in range(len(s["pages"]) + 1):  # 0 = cover
                src = os.path.join(IMG, "medium", s["num"], f"{i + 1:02d}.jpg")
                im = Image.open(src).convert("RGB")
                im.thumbnail((400, 400))
                im.save(os.path.join(d, f"{i:02d}.webp"), "WEBP", quality=55, method=6)
            s["source"] = f"https://africanstorybook.org (Global African Storybook Project, story {s['num']})"
            del s["num"]
            stories.append(s)
    json.dump({"stories": stories}, open(OUT_JSON, "w", encoding="utf-8"), ensure_ascii=False, indent=1)
    for band, _, _ in BANDS:
        print(band, len(chosen[band]), [s["title"] for s in chosen[band]])


if __name__ == "__main__":
    main()
