# Fills the "ipa" field of vocab.json from the CMU Pronouncing Dictionary (BSD-2 licence,
# https://github.com/cmusphinx/cmudict). ARPAbet is converted to IPA (General American).
# Usage: python tools/fill_ipa.py <path-to-cmudict.dict>
import json, os, re, sys
ARPA = {"AA":"ɑ","AE":"æ","AH":"ʌ","AO":"ɔ","AW":"aʊ","AY":"aɪ","EH":"ɛ","ER":"ɝ","EY":"eɪ","IH":"ɪ","IY":"i",
        "OW":"oʊ","OY":"ɔɪ","UH":"ʊ","UW":"u","B":"b","CH":"tʃ","D":"d","DH":"ð","F":"f","G":"ɡ","HH":"h","JH":"dʒ",
        "K":"k","L":"l","M":"m","N":"n","NG":"ŋ","P":"p","R":"r","S":"s","SH":"ʃ","T":"t","TH":"θ","V":"v","W":"w",
        "Y":"j","Z":"z","ZH":"ʒ"}
LONG = {"IY":"iː","UW":"uː","AA":"ɑː","AO":"ɔː"}
VOW = set(["AA","AE","AH","AO","AW","AY","EH","ER","EY","IH","IY","OW","OY","UH","UW"])
ONSET2 = {("P","R"),("P","L"),("P","Y"),("T","R"),("T","W"),("K","R"),("K","L"),("K","W"),("K","Y"),("B","R"),("B","L"),("B","Y"),
          ("G","R"),("G","L"),("F","R"),("F","L"),("F","Y"),("S","T"),("S","P"),("S","K"),("S","M"),("S","N"),("S","W"),("S","L"),
          ("D","R"),("TH","R"),("SH","R"),("M","Y"),("N","Y"),("HH","Y"),("V","Y")}
def place_stress(phones):
    # returns list of (mark, phone): mark goes before the syllable onset
    res = [["", p] for p in phones]
    for i, p in enumerate(phones):
        m = re.match(r"([A-Z]+)(\d)?", p)
        if m.group(2) in ("1", "2"):
            mark = "ˈ" if m.group(2) == "1" else "ˌ"
            j = i
            cons = []
            k = i - 1
            while k >= 0 and re.match(r"[A-Z]+", phones[k]).group(0) not in VOW:
                cons.append(k); k -= 1
            cons.reverse()
            if k < 0: j = 0
            elif len(cons) >= 2 and (re.sub(r"\d","",phones[cons[-2]]), re.sub(r"\d","",phones[cons[-1]])) in ONSET2: j = cons[-2]
            elif cons: j = cons[-1]
            res[j][0] = mark + res[j][0]
            res[i][1] = re.sub(r"\d", "0", p)  # keep vowel quality: treat as unstressed for mark, quality below
            res[i].append(m.group(2))
    return res
def to_ipa(phones):
    out = []
    for item in place_stress(phones):
        mark, p = item[0], item[1]
        st = item[2] if len(item) > 2 else None
        m = re.match(r"([A-Z]+)(\d)?", p); base = m.group(1)
        if st is None: st = m.group(2)
        if base == "AH" and st == "0": sym = "ə"
        elif base == "ER" and st == "0": sym = "ɚ"
        elif base in LONG and st in ("1", "2"): sym = LONG[base]
        else: sym = ARPA[base]
        out.append(mark + sym)
    res = "".join(out)
    if sum(1 for ph in phones if re.sub(r"\d", "", ph) in VOW) == 1: res = res.replace("ˈ", "").replace("ˌ", "")
    return res
def _old_to_ipa(phones):
    out = []
    for p in phones:
        m = re.match(r"([A-Z]+)(\d)?", p); base, st = m.group(1), m.group(2)
        if base == "AH" and st == "0": sym = "ə"
        elif base == "ER" and st == "0": sym = "ɚ"
        else: sym = LONG.get(base, ARPA[base]) if st in ("1","2") or base not in LONG else LONG[base]
        if st == "1": out.append("ˈ" + sym)
        elif st == "2": out.append("ˌ" + sym)
        else: out.append(sym)
    # move stress marks before the syllable onset (simple: before preceding consonants)
    s = "".join(out)
    return s
d = {}
for line in open(sys.argv[1], encoding="utf-8"):
    parts = line.split("#")[0].split()
    if not parts: continue
    w = parts[0]
    if "(" in w: continue
    d[w] = parts[1:]
p = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "assets", "content", "vocab.json")
data = json.load(open(p, encoding="utf-8"))
miss = []
for t in data["topics"]:
    for x in t["words"]:
        if x.get("ipa"):
            continue  # keep existing and hand-made transcriptions
        toks = re.findall(r"[a-z']+", x["word"].lower())
        if toks and all(k in d for k in toks):
            x["ipa"] = "/" + " ".join(to_ipa(d[k]) for k in toks) + "/"
        else:
            x["ipa"] = ""; miss.append(x["word"])
json.dump(data, open(p, "w", encoding="utf-8", newline="\n"), ensure_ascii=False, indent=1)
print("filled", sum(1 for t in data["topics"] for x in t["words"] if x["ipa"]), "missing", len(miss), miss[:30])
