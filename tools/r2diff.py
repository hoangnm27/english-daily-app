# usage: r2diff.py DIR OLD NEW -> % changed pixels per screen (status bar cropped), side-by-sides in DIR/cmp
import sys, os
from PIL import Image, ImageChops
O, OLD, NEW = sys.argv[1], sys.argv[2], sys.argv[3]; out = os.path.join(O, "cmp"); os.makedirs(out, exist_ok=True)
names = sorted(f[len(NEW) + 1:-4] for f in os.listdir(O) if f.startswith(NEW + "-") and f.endswith(".png"))
for n in names:
    a = os.path.join(O, f"{OLD}-{n}.png")
    if not os.path.exists(a): print(f"{n:14s} MISSING in {OLD}"); continue
    X = Image.open(a).convert("RGB"); Y = Image.open(os.path.join(O, f"{NEW}-{n}.png")).convert("RGB")
    X2, Y2 = X.crop((0, 130, X.width, X.height)), Y.crop((0, 130, Y.width, Y.height))
    d = ImageChops.difference(X2, Y2).convert("L").point(lambda v: 255 if v > 24 else 0)
    px = sum(1 for v in d.getdata() if v) / (d.width * d.height) * 100
    print(f"{n:14s} changed {px:6.2f}%  bbox {d.getbbox()}")
    if px > 0.05:
        m = Image.new("RGB", (X.width * 2 + 20, X.height), "white"); m.paste(X, (0, 0)); m.paste(Y, (X.width + 20, 0))
        m.resize((m.width // 3, m.height // 3)).save(os.path.join(out, n + ".png"))
