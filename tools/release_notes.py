"""Prints the CHANGELOG section for one version, for the GitHub release body.

Run: python3 tools/release_notes.py 1.4.0
"""
import pathlib
import sys

version = sys.argv[1]
text = (pathlib.Path(__file__).resolve().parent.parent / "CHANGELOG.md").read_text(encoding="utf-8")
out, inside = [], False
for line in text.splitlines():
    if line.startswith("## "):
        if inside:
            break
        inside = line.startswith(f"## [{version}]")
        continue
    if inside:
        out.append(line)
print("\n".join(out).strip() or f"BiKid's English {version}")
