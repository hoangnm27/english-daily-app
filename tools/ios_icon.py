# Usage: python tools/ios_icon.py iosApp/iosApp/Assets.xcassets/AppIcon.appiconset/icon-1024.png
# Renders the Android launcher vector (ic_launcher_background + foreground) to a 1024 px iOS app icon.
import re, sys
from PIL import Image, ImageDraw, ImageChops
S = 4096; crop = (18, 90)  # the part of the 108-unit canvas an Android adaptive icon shows
k = S / (crop[1] - crop[0])
def P(x, y): return ((x - crop[0]) * k, (y - crop[0]) * k)
img = Image.new("RGB", (S, S), "#3E3C39"); d = ImageDraw.Draw(img)
d.rectangle([P(18, 80), P(90, 82.5)], fill="#6E6C69")
sun = Image.new("RGBA", (S, S), (0, 0, 0, 0)); sd = ImageDraw.Draw(sun)
for col, y0, h in [("#C9A25E", 20, 26), ("#C07A48", 48, 8), ("#AE5A44", 58.5, 6.5), ("#9E4A42", 67.5, 5), ("#843C37", 75, 4)]:
    sd.rectangle([P(20, y0), P(88, y0 + h)], fill=col)
mask = Image.new("L", (S, S), 0); ImageDraw.Draw(mask).ellipse([P(24, 22), P(84, 82)], fill=255)
img.paste(sun, (0, 0), ImageChops.multiply(mask, sun.getchannel("A")))
path = "M43,33H56C62,33 65.5,36.5 65.5,41.5C65.5,44.8 63.8,47.4 61,48.6C64.8,49.8 67.5,53.2 67.5,57.6C67.5,63.6 63.2,68 56.6,68H43Z M50,39.5V46H55C57.4,46 58.6,44.8 58.6,42.8C58.6,40.7 57.4,39.5 55,39.5Z M50,51.8V61.5H56C58.9,61.5 60.4,59.9 60.4,56.6C60.4,53.4 58.9,51.8 56,51.8Z"
polys = []; cur = []; x = y = 0
for cmd, args in re.findall(r"([MHVCZ])([^MHVCZ]*)", path):
    n = [float(v) for v in re.findall(r"-?\d+\.?\d*", args)]
    if cmd == "M": cur = [(n[0], n[1])]; x, y = n
    elif cmd == "H": x = n[0]; cur.append((x, y))
    elif cmd == "V": y = n[0]; cur.append((x, y))
    elif cmd == "C":
        for i in range(0, len(n), 6):
            x1, y1, x2, y2, x3, y3 = n[i:i + 6]
            for t in [j / 24 for j in range(1, 25)]:
                u = 1 - t
                cur.append((u**3 * x + 3*u*u*t * x1 + 3*u*t*t * x2 + t**3 * x3, u**3 * y + 3*u*u*t * y1 + 3*u*t*t * y2 + t**3 * y3))
            x, y = x3, y3
    elif cmd == "Z": polys.append(cur)
fill = Image.new("L", (S, S), 0)
for p in polys:
    m = Image.new("L", (S, S), 0); ImageDraw.Draw(m).polygon([P(*q) for q in p], fill=255)
    fill = ImageChops.logical_xor(fill.convert("1"), m.convert("1")).convert("L")
img.paste(Image.new("RGB", (S, S), "#F1E8D6"), (0, 0), fill)
w = int(2.4 * k)
for p in polys:
    pts = [P(*q) for q in p] + [P(*p[0])]
    d.line(pts, fill="#2E2D2B", width=w)
    for (px, py) in pts: d.ellipse([px - w / 2, py - w / 2, px + w / 2, py + w / 2], fill="#2E2D2B")
img.resize((1024, 1024), Image.LANCZOS).save(sys.argv[1])
