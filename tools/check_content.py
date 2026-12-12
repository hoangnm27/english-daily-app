"""Checks every content JSON: it parses, and its text uses ASCII punctuation (Vietnamese letters are allowed).

Run: python3 tools/check_content.py   (exit code 1 on any problem)
"""
import json
import pathlib
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent / "app" / "src" / "main" / "assets" / "content"
BANNED = {"—": "em dash", "–": "en dash", "‘": "curly quote", "’": "curly quote",
          "“": "curly quote", "”": "curly quote", "…": "ellipsis", "→": "arrow", " ": "nbsp"}


def walk(value, path, problems):
    if isinstance(value, dict):
        for k, v in value.items():
            walk(v, f"{path}.{k}", problems)
    elif isinstance(value, list):
        for i, v in enumerate(value):
            walk(v, f"{path}[{i}]", problems)
    elif isinstance(value, str):
        for ch, name in BANNED.items():
            if ch in value:
                problems.append(f"{path}: {name} in {value[:60]!r}")


def main():
    problems = []
    files = sorted(ROOT.glob("*.json"))
    for f in files:
        try:
            data = json.loads(f.read_text(encoding="utf-8"))
        except ValueError as e:
            problems.append(f"{f.name}: does not parse: {e}")
            continue
        walk(data, f.name, problems)
    for p in problems[:50]:
        print(p)
    print(f"{len(files)} files, {len(problems)} problems")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
