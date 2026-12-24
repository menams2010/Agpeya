"""Per-design colour catalogues: every home layout gets its own small set of palettes.

Each catalogue is the layout's original palette, then up to five palettes built from the colours of that layout's
own screen (its artwork, sky, glass, cloth...), each in a different colour family, light and dark, every text pair
at least 4.5:1. The user then fine-tunes the chosen one on the Colours page.

Usage: python layout_catalog.py <layout_palettes.json> <folder of layout screenshots> <out json> <out html>
"""
import json, sys, pathlib, colorsys
import numpy as np
from PIL import Image

pal_path, shots, out_json, out_html = map(pathlib.Path, sys.argv[1:5])
layouts = json.loads(pal_path.read_text(encoding="utf-8"))

# ---- colour maths (OKLab / OKLCH, WCAG contrast) -------------------------------------------------------------
def srgb_to_lin(c):
    c = np.asarray(c, float) / 255
    return np.where(c <= 0.04045, c / 12.92, ((c + 0.055) / 1.055) ** 2.4)

def lin_to_srgb(c):
    c = np.clip(c, 0, 1)
    return np.where(c <= 0.0031308, c * 12.92, 1.055 * c ** (1 / 2.4) - 0.055) * 255

def to_oklch(rgb):
    r, g, b = srgb_to_lin(rgb)
    l = np.cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b)
    m = np.cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b)
    s = np.cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b)
    L = 0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s
    a = 1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s
    bb = 0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s
    return float(L), float(np.hypot(a, bb)), float(np.degrees(np.arctan2(bb, a)) % 360)

def from_oklch(L, C, H):
    # reduce chroma until the colour fits in sRGB
    for _ in range(40):
        a, b = C * np.cos(np.radians(H)), C * np.sin(np.radians(H))
        l = (L + 0.3963377774 * a + 0.2158037573 * b) ** 3
        m = (L - 0.1055613458 * a - 0.0638541728 * b) ** 3
        s = (L - 0.0894841775 * a - 1.2914855480 * b) ** 3
        rgb = np.array([4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s,
                        -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s,
                        -0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s])
        if rgb.min() >= -1e-4 and rgb.max() <= 1 + 1e-4:
            break
        C *= 0.92
    return "#%02X%02X%02X" % tuple(int(round(v)) for v in lin_to_srgb(rgb))

def hx(h):
    h = h.lstrip("#"); return [int(h[i:i + 2], 16) for i in (0, 2, 4)]

def lum(h):
    r, g, b = srgb_to_lin(hx(h)); return 0.2126 * r + 0.7152 * g + 0.0722 * b

def contrast(a, b):
    x, y = sorted((lum(a), lum(b)), reverse=True); return (x + 0.05) / (y + 0.05)

# ---- colour families (Arabic names shown in the app) -----------------------------------------------------------
FAMILIES = [  # (from hue, to hue, Arabic, English)
    (0, 18, "وردي", "Rose"), (18, 40, "أحمر", "Red"), (40, 62, "برتقالي", "Orange"), (62, 95, "ذهبي", "Gold"),
    (95, 125, "زيتوني", "Olive"), (125, 165, "أخضر", "Green"), (165, 205, "فيروزي", "Teal"),
    (205, 240, "سماوي", "Sky"), (240, 275, "أزرق", "Blue"), (275, 310, "بنفسجي", "Violet"),
    (310, 345, "أرجواني", "Purple"), (345, 360, "وردي", "Rose"),
]

def family(H):
    return next(f for f in FAMILIES if f[0] <= H < f[1])

# ---- palette builder -----------------------------------------------------------------------------------------
def build(H, C, dark):
    """A full palette around hue H: tinted surface and card, readable text, an accent that clears 4.5:1."""
    tint = min(C, 0.12)
    if dark:
        surface, card = from_oklch(0.19, tint * 0.30, H), from_oklch(0.25, tint * 0.36, H)
        text = from_oklch(0.94, tint * 0.12, H)
        L = 0.74
        while True:
            accent = from_oklch(L, max(C, 0.09), H)
            if contrast(accent, card) >= 4.5 or L >= 0.92: break
            L += 0.02
    else:
        surface, card = from_oklch(0.965, tint * 0.16, H), from_oklch(0.915, tint * 0.26, H)
        text = from_oklch(0.25, tint * 0.25, H)
        L = 0.52
        while True:
            accent = from_oklch(L, max(C, 0.09), H)
            if contrast(accent, card) >= 4.5 or L <= 0.25: break
            L -= 0.02
    on = "#FFFFFF" if contrast("#FFFFFF", accent) >= contrast("#000000", accent) else "#000000"
    return {"surface": surface, "card": card, "accent": accent, "text": text, "onAccent": on}

def buckets(key, mode):
    img = Image.open(shots / f"{key}_{mode}_arabic.png").convert("RGB").resize((90, 200))
    px = (np.asarray(img).reshape(-1, 3) // 24) * 24 + 12  # coarse buckets
    vals, counts = np.unique(px, axis=0, return_counts=True)
    return {tuple(int(x) for x in v): n / len(px) for v, n in zip(vals, counts)}

def designed_mode(key):
    return "dark" if layouts[key]["designedDark"] else "light"

# Colours many screens share (the prayer-hour pictures, the default gold) count for less, so each catalogue is
# built from what makes that design different.
SCREENS = {k: buckets(k, designed_mode(k)) for k in layouts if (shots / f"{k}_{designed_mode(k)}_arabic.png").exists()}
DF = {}
for b in SCREENS.values():
    for v, share in b.items():
        if share > 0.002: DF[v] = DF.get(v, 0) + 1

def scene_colours(key, mode):
    found = {}
    for v, share in SCREENS[key].items():
        L, C, H = to_oklch(v)
        if C < 0.045 or L < 0.2 or L > 0.95 or share < 0.001: continue
        score = share * np.log((len(SCREENS) + 1) / (DF.get(v, 0) + 1))
        f = family(H)[2]
        best = found.get(f)
        if best is None or score > best["top"]:
            found[f] = {"H": H, "C": C, "top": score, "score": (best or {"score": 0})["score"] + score}
        else:
            best["score"] += score
    return sorted(found.items(), key=lambda t: -t[1]["score"])


catalogues = {}
USED = {}
SETS = set()
for key, lp in layouts.items():
    mode = "dark" if lp["designedDark"] else "light"
    if not (shots / f"{key}_{mode}_arabic.png").exists():
        continue
    acc = lp[mode]["accent"]
    aL, aC, aH = to_oklch(hx(acc))
    own_family = family(aH)[2] if aC >= 0.045 else None
    entries = [{"id": "original", "name_ar": "الأصلي", "name_en": "Original",
                "light": dict(lp["light"]), "dark": dict(lp["dark"])}]
    # Candidates: the colours that set this screen apart, then colours that go with its own accent
    # (neighbours, complement, split complement). Each family once per catalogue, and families other
    # catalogues already use often count for less, so no two designs end up with the same set.
    cands = [(info["score"] / max(1e-9, scene_colours(key, mode)[0][1]["score"]), info["H"], info["C"])
             for f, info in scene_colours(key, mode)]
    for off, w in ((25, .5), (-25, .5), (110, .4), (-110, .4), (35, .55), (-35, .55), (180, .5), (150, .45), (210, .45), (70, .35), (-70, .35)):
        cands.append((w, (aH + off) % 360, max(aC, .09)))
    taken = {own_family}
    while len(entries) < 6:
        best = None
        for sc, H, C in cands:
            f = family(H)[2]
            if f in taken: continue
            if len(entries) == 5 and frozenset(taken | {f}) in SETS: continue  # a set another design has
            v = sc / (1 + 0.5 * USED.get(f, 0))
            if best is None or v > best[0]: best = (v, H, C, f)
        if best is None: break
        _, H, C, f = best
        taken.add(f); USED[f] = USED.get(f, 0) + 1
        fam = family(H)
        entries.append({"id": fam[3].lower(), "name_ar": fam[2], "name_en": fam[3],
                        "light": build(H, C, False), "dark": build(H, C, True)})
    SETS.add(frozenset(taken))
    # Always two quieter choices at the end when the screen gives fewer colours.
    if len(entries) < 6:
        entries.append({"id": "calm", "name_ar": "هادئ", "name_en": "Calm",
                        "light": build(aH, 0.02, False), "dark": build(aH, 0.02, True)})
    if len(entries) < 6:
        entries.append({"id": "contrast", "name_ar": "تباين عالٍ", "name_en": "High contrast",
                        "light": {"surface": "#FFFFFF", "card": "#F0F0F0", "accent": from_oklch(0.38, max(aC, .1), aH), "text": "#000000"},
                        "dark": {"surface": "#000000", "card": "#161616", "accent": from_oklch(0.84, max(aC, .1), aH), "text": "#FFFFFF"}})
    for e in entries:
        for m in ("light", "dark"):
            p = e[m]
            p["contrast"] = round(min(contrast(p["text"], p["surface"]), contrast(p["text"], p["card"]), contrast(p["accent"], p["card"])), 2)
    catalogues[key] = {"designedDark": lp["designedDark"], "palettes": entries}

out_json.write_text(json.dumps(catalogues, ensure_ascii=False, indent=1), encoding="utf-8")

# ---- overview sheet ------------------------------------------------------------------------------------------
def chip(p, name):
    return (f'<div class="v" style="background:{p["surface"]};color:{p["text"]}"><div style="background:{p["card"]}">'
            f'<b style="background:{p["accent"]}"></b><u style="background:{p["text"]}"></u></div><small>{name}</small></div>')

rows = []
for key, cat in catalogues.items():
    mode = "dark" if cat["designedDark"] else "light"
    rows.append(f'<div class="r"><img src="{(shots / f"{key}_{mode}_arabic.png").as_uri()}"><div><h3>{key.replace("_", " ").title()}</h3>'
                f'<div class="l">{"".join(chip(e["light"], e["name_ar"]) for e in cat["palettes"])}</div>'
                f'<div class="l">{"".join(chip(e["dark"], e["name_ar"]) for e in cat["palettes"])}</div></div></div>')
worst = min(e[m]["contrast"] for c in catalogues.values() for e in c["palettes"] for m in ("light", "dark"))
total = sum(len(c["palettes"]) for c in catalogues.values())
out_html.write_text(f'''<!doctype html><html dir="rtl" lang="ar"><meta charset="utf-8"><style>
*{{box-sizing:border-box;margin:0}} u{{text-decoration:none;display:block}}
body{{font-family:"Segoe UI",Tahoma,sans-serif;background:#EEE8DF;padding:28px;width:2400px;color:#2A2118}}
h1{{font-size:30px}} p{{opacity:.75;margin:6px 0 20px;font-size:15px}}
.g{{display:grid;grid-template-columns:repeat(3,1fr);gap:14px}}
.r{{background:#FBF8F2;border-radius:18px;padding:10px;display:flex;gap:10px}} .r img{{width:74px;height:160px;object-fit:cover;object-position:top;border-radius:10px}}
.r>div{{flex:1;display:flex;flex-direction:column;gap:6px}} h3{{font-size:14px;direction:ltr;text-align:right}}
.l{{display:flex;gap:5px}} .v{{flex:1;border-radius:10px;padding:5px;box-shadow:0 0 0 1px rgba(0,0,0,.12)}}
.v div{{border-radius:6px;padding:5px;display:flex;flex-direction:column;gap:3px}} .v b{{height:7px;width:70%;border-radius:4px}} .v u{{height:3px;width:85%;opacity:.7;border-radius:2px}}
.v small{{display:block;font-size:10.5px;text-align:center;margin-top:3px;font-weight:600}}
</style><body><h1>كتالوج ألوان لكل تصميم</h1>
<p>{len(catalogues)} تصميمًا × حتى 6 لوحات = {total} لوحة. الأولى «الأصلي»، والباقي مأخوذ من ألوان شاشة التصميم نفسه. الصف الأول فاتح والثاني داكن. أقل تباين في كل اللوحات: {worst}:1.</p>
<div class="g">{"".join(rows)}</div></body></html>''', encoding="utf-8")
print(len(catalogues), "catalogues,", total, "palettes, worst contrast", worst)
