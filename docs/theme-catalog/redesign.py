"""Mockup v2: Appearance split into Designs and Colours, laid out like the reference theme-picker image.

Usage: python redesign.py <repo root> <folder of layout screenshots> <output html>
"""
import json, sys, pathlib, re, html

root = pathlib.Path(sys.argv[1]).resolve()
shots = pathlib.Path(sys.argv[2]).resolve()
out = pathlib.Path(sys.argv[3]).resolve()
here = pathlib.Path(__file__).resolve().parent
cats = json.loads((here / "layout_catalogs.json").read_text(encoding="utf-8"))
AR = str.maketrans("0123456789", "٠١٢٣٤٥٦٧٨٩")
strings = "".join((root / f"app/src/main/res/values/{n}.xml").read_text(encoding="utf-8") for n in ("layout_strings", "ui_strings"))


def s(name, fallback=""):
    m = re.search(rf'<string name="{name}">(.*?)</string>', strings)
    return html.unescape(m.group(1)).replace("\\'", "'") if m else fallback


def rgba(h, a):
    h = h.lstrip('#')
    return f"rgba({int(h[0:2],16)},{int(h[2:4],16)},{int(h[4:6],16)},{a})"


def art(n):
    return (root / f"app/src/main/res/drawable-nodpi/prayer_{n}_art.webp").as_uri()


def shot(key, mode):
    return (shots / f"{key}_{mode}_arabic.png").as_uri()


LIGHT = {"surface": "#F4EFE7", "card": "#FFFCF7", "accent": "#7D5A26", "text": "#2A1F16"}
DARK = {"surface": "#17110D", "card": "#251C16", "accent": "#E0B36A", "text": "#F2E7D8"}
CHEV = {"l": "15,5 8,12 15,19", "r": "9,5 16,12 9,19"}


def ink(dark):
    return "#000" if dark else "#fff"


def chev(d, size=26):
    return f'<svg width="{size}" height="{size}" viewBox="0 0 24 24"><polyline points="{CHEV[d]}" fill="none" stroke="currentColor" stroke-width="3" stroke-linecap="round" stroke-linejoin="round"/></svg>'


def arrow(P, side, cls=""):
    # RTL: the right arrow goes back, the left arrow goes forward.
    return (f'<span class="arr {side} {cls}" style="background:{P["card"]};color:{P["text"]};'
            f'box-shadow:0 2px 6px rgba(0,0,0,.28),0 0 0 1px {rgba(P["text"], .18)}">{chev("l" if side == "left" else "r")}</span>')


def appbar(P, title, back=True):
    return f'''<div class="bar"><span class="bt">{'<b>' + chev('r', 24) + '</b>' if back else ''}{title}</span>
<span class="bi" style="color:{rgba(P['text'], .8)}">⌕</span></div>'''


def section(P, title, extra=""):
    return f'<div class="sec"><b>{title}</b>{extra}</div>'


def chips(P, dark, items, sel=0):
    return '<div class="chips">' + ''.join(
        f'<span style="{"background:" + P["accent"] + ";color:" + ink(dark) + ";border-color:" + P["accent"] if i == sel else "border-color:" + rgba(P["text"], .28)}">{c}</span>'
        for i, c in enumerate(items)) + '</div>'


def savebar(P, dark, changed):
    on = changed
    return f'''<div class="save" style="background:{P['surface']};border-top:1px solid {rgba(P['text'], .1)}">
<span class="cancel" style="color:{P['text'] if on else rgba(P['text'], .35)};border-color:{rgba(P['text'], .3 if on else .15)}">إلغاء</span>
<span class="apply" style="background:{P['accent'] if on else rgba(P['text'], .12)};color:{ink(dark) if on else rgba(P['text'], .4)}">{'حفظ' if on else 'لا تغييرات'}</span></div>'''


def nav(P):
    return f'''<div class="nav" style="background:{P['surface']}"><span><em>☀</em>الصلوات</span><span><em>▦</em>لقاءات الصلاة</span>
<span><em style="background:{rgba(P['accent'], .22)};color:{P['accent']}">⚙</em>الإعدادات</span></div>'''


def phone(P, dark, body, caption, changed=None):
    foot = (savebar(P, dark, changed) if changed is not None else '') + nav(P)
    return f'''<div class="col"><div class="cap"><span>{caption[0]}</span>{caption[1]}</div>
<div class="phone" style="background:{P['surface']};color:{P['text']}"><div class="status"><span>9:30</span><span>▾ ▴ ▮</span></div>
<div class="scroll">{body}</div>{foot}</div></div>'''


# 1 · Settings hub -----------------------------------------------------------------
def hub():
    P = LIGHT
    def card(ic, t, d, new=False, wide=False):
        return (f'<div class="hc{" wide" if wide else ""}" style="background:{P["card"]};{"box-shadow:0 0 0 2px " + rgba(P["accent"], .55) if new else ""}">' +
                (f'<span class="tag" style="background:{P["accent"]}">جديد</span>' if new else '') +
                f'<span class="ic" style="background:{rgba(P["accent"], .13)};color:{P["accent"]}">{ic}</span>'
                f'<div><b>{t}</b><small style="color:{rgba(P["text"], .68)}">{d}</small></div></div>')
    strip_imgs = "".join('<img src="' + shot(k, "light") + '">' for k in ("TODAY", "COPTIC_ICON", "CHURCH_DOME"))
    strip_dots = "".join('<i style="background:' + t["light"]["accent"] + '"></i>' for t in cats["TODAY"]["palettes"])
    # The two new cards get a preview strip, so the split is obvious at a glance.
    designs = (f'<div class="hc big" style="background:{P["card"]};box-shadow:0 0 0 2px {rgba(P["accent"], .55)}"><span class="tag" style="background:{P["accent"]}">جديد</span>'
               f'<div class="strip">{strip_imgs}</div>'
               f'<b>التصميمات</b><small style="color:{rgba(P["text"], .68)}">شكل الشاشة الرئيسية · 63 تصميمًا</small></div>')
    colours = (f'<div class="hc big" style="background:{P["card"]};box-shadow:0 0 0 2px {rgba(P["accent"], .55)}"><span class="tag" style="background:{P["accent"]}">جديد</span>'
               f'<div class="strip dots">{strip_dots}</div>'
               f'<b>الألوان</b><small style="color:{rgba(P["text"], .68)}">كتالوج ألوان لكل تصميم · فاتح وداكن · تعديل</small></div>')
    body = appbar(P, "الإعدادات", back=False) + f'''<div class="hub">{designs}{colours}
{card("📖", s("ui_reading_settings", "القراءة"), "الخط · الحجم · أسلوب القراءة")}
{card("♫", s("ui_psalms_settings", "مزامير الساعات"), "المزامير لكل ساعة")}
{card("⏰", s("ui_prayer_schedule_settings", "التنبيهات"), "مواعيد الصلوات")}
{card("⛪", s("ui_app_preferences", "صلوات السواعي"), "اللغة · البداية")}
{card("☁", s("ui_backup_section", "النسخ الاحتياطي والمزامنة"), "Google Drive", wide=True)}</div>'''
    return phone(P, False, body, ("١", "الإعدادات: «المظهر» يصبح «التصميمات» و«الألوان»، كلٌّ ببطاقة تعرض محتواها"))


# 2 · Designs ----------------------------------------------------------------------
LAYOUTS = ["TODAY", "IMMERSIVE", "DAY_CLOCK", "ICONOSTASIS", "COPTIC_ICON", "SYNAXARIUM", "CHURCH_DOME", "MANUSCRIPT"]


def lname(k):
    return s("ui_layout_" + k.lower(), k.title().replace("_", " "))


def designs():
    P, dark, cur = LIGHT, False, "TODAY"
    preview = f'''<div class="car">{arrow(P, 'right')}{arrow(P, 'left')}
<div class="pp"><div class="pf"><img src="{shot(cur, 'light')}"></div><small>فاتح</small></div>
<div class="pp"><div class="pf"><img src="{shot(cur, 'dark')}"></div><small>داكن</small></div></div>
<div class="pname"><b>{lname(cur)}</b><span style="color:{rgba(P['text'], .6)}">١ من ٦٣</span></div>
<div class="prog" style="background:{rgba(P['text'], .14)}"><i style="background:{P['accent']}"></i></div>
<p class="pdesc" style="color:{rgba(P['text'], .72)}">{s('ui_layout_today_help')}</p>'''
    cards = ''.join(f'''<div class="lc" style="background:{P['card']};border-color:{P['accent'] if k == cur else rgba(P['text'], .12)}">
<img src="{shot(k, 'light')}">{'<span class="ok" style="background:' + P['accent'] + '">✓</span>' if k == cur else ''}<small style="font-weight:{700 if k == cur else 500}">{lname(k)}</small></div>''' for k in LAYOUTS)
    body = appbar(P, "التصميمات") + section(P, "معاينة التصميم", f'<span class="full" style="color:{P["accent"]}">⛶ ملء الشاشة</span>') + preview
    return phone(P, dark, body, ("٢", "التصميمات: معاينة كبيرة بالنسختين وأسهم كبيرة فقط، ثم حفظ"), changed=False)


# 3/4 · Colours ----------------------------------------------------------------------
def mini_home(p):
    return f'''<div class="mp" style="background:{p['surface']};color:{p['text']}"><div class="mb">أجبيتي</div>
<div class="mh" style="background:{p['card']}"><img src="{art('sext')}"><div><i style="color:{p['accent']}">الآن · 12:00</i><b>الساعة السادسة</b>
<span style="background:{p['accent']};color:{p.get('onAccent', '#fff')}">صلِّ الآن</span></div></div>
<div class="mr">{''.join(f'<div style="background:{p["card"]};{"outline:2px solid " + p["accent"] if n == "sext" else ""}"><img src="{art(n)}"></div>' for n in ("prime", "terce", "sext"))}</div>
<div class="mn" style="border-top:1px solid {rgba(p['text'], .12)}"><u style="background:{rgba(p['accent'], .3)}"></u><u style="background:{rgba(p['text'], .25)}"></u><u style="background:{rgba(p['text'], .25)}"></u></div></div>'''


def mini_reader(p):
    ln = lambda ws: ''.join(f'<u style="background:{rgba(p["text"], .55)};width:{w}%"></u>' for w in ws)
    return f'''<div class="mp" style="background:{p['surface']};color:{p['text']}"><div class="mb">الساعة السادسة</div>
<div class="mt" style="color:{p['accent']}">المزمور الخامس عشر</div><div class="ml">{ln((92, 85, 96, 70, 90, 80, 94))}</div>
<div class="mt" style="color:{p['accent']}">الإنجيل</div><div class="ml">{ln((88, 95, 76))}</div>
<div class="mprog" style="background:{rgba(p['text'], .12)}"><i style="background:{p['accent']}"></i></div></div>'''


def colours(dark, key, sel, adjusted, caption):
    mode = "dark" if dark else "light"
    cat = cats[key]["palettes"]
    P = dict(cat[sel][mode])
    if adjusted:  # «درجة الخلفية» moved one step deeper
        P["surface"], P["card"] = P["card"], P["surface"]
    changed = sel != 0 or adjusted
    n = len(cat)
    head = f'''<div class="card cur" style="background:{P['card']}"><img src="{shot(key, mode)}">
<div><small style="color:{rgba(P['text'], .65)}">ألوان التصميم الحالي</small><b>{lname(key)}</b>
<small style="color:{rgba(P['text'], .65)}">كتالوج خاص به، {str(n).translate(AR)} لوحات</small></div>
<span style="color:{P['accent']}">تغيير التصميم {chev('l', 14)}</span></div>'''
    preview = f'''<div class="car">{arrow(P, 'right')}{arrow(P, 'left')}
<div class="pp">{mini_home(P)}<small>الشاشة الرئيسية</small></div><div class="pp">{mini_reader(P)}<small>شاشة الصلاة</small></div></div>
'''
    def vcard(i, e):
        p, on = e[mode], i == sel
        return (f'<div class="vc" style="border-color:{P["accent"] if on else rgba(P["text"], .14)}">'
                f'<div class="vp" style="background:{p["surface"]}"><div style="background:{p["card"]}"><b style="background:{p["accent"]}"></b><u style="background:{p["text"]}"></u></div></div>'
                + (f'<span class="ok" style="background:{P["accent"]};color:{ink(dark)}">✓</span>' if on else '')
                + f'<small style="font-weight:{700 if on else 500}">{e["name_ar"]}</small></div>')
    row = '<div class="vrow">' + ''.join(vcard(i, e) for i, e in enumerate(cat)) + '</div>'
    def slider(title, value, pos, lim=None, ends=None):
        return (f'<div class="cr"><b>{title}</b><span style="color:{P["accent"]}">{value}</span></div>'
                f'<div class="sl"><i style="background:{rgba(P["text"], .18)}"></i><i class="fill" style="background:{P["accent"]};width:{pos}%"></i>'
                + (f'<i class="lim" style="background:{rgba(P["text"], .5)};left:{lim}%"></i>' if lim else '')
                + f'<i class="th" style="background:{P["accent"]};right:{pos}%"></i></div>'
                + (f'<div class="ends" style="color:{rgba(P["text"], .6)}"><span>{ends[0]}</span><span>{ends[1]}</span></div>' if ends else ''))
    accents = ''.join(f'<i style="background:{e[mode]["accent"]};{"box-shadow:0 0 0 2px " + P["card"] + ",0 0 0 4px " + P["accent"] if i == sel else ""}"></i>' for i, e in enumerate(cat))
    adjust = f'''<div class="card ctl" style="background:{P['card']}">
<div class="cr"><b>تعديل «{cat[sel]['name_ar']}»</b><span style="color:{P['accent'] if changed else rgba(P['text'], .35)}">↺ رجوع للأصلي</span></div>
<div class="cr"><b>لون التمييز</b><span class="acc">{accents}<em style="border-color:{rgba(P['text'], .4)};color:{P['text']}">+</em></span></div>
{slider('درجة الخلفية', 'أغمق' if adjusted else 'عادي', 62 if adjusted else 50, ends=('أفتح', 'أغمق'))}
{slider('قوة اللون', 'عادي', 50, lim=14)}
<small style="color:{rgba(P['text'], .68)}">التعديل يُحفظ لهذا التصميم وحده، ويتوقف عند العلامة حتى يبقى النص واضحًا.</small></div>'''
    dyn = f'''<div class="card dyn" style="background:{P['card']}"><div class="dr"><span class="dic" style="color:{P['accent']}">◑</span>
<div><b>ألوان الهاتف (Material You)</b><small style="color:{rgba(P['text'], .7)}">بدل الكتالوج · أندرويد 12 وأحدث</small></div>
<span class="sw" style="background:{rgba(P['text'], .22)}"><i style="background:{P['card']};box-shadow:0 0 0 1px {rgba(P['text'], .3)}"></i></span></div></div>'''
    seg = lambda label, on: f'<span style="{"background:" + P["accent"] + ";color:" + ink(dark) if on else ""}">{label}</span>'
    banner = (f'<div class="banner" style="background:{rgba(P["accent"], .16)};color:{P["text"]};border:1px solid {rgba(P["accent"], .5)}">'
              f'معاينة «{cat[sel]["name_ar"]}»{" مع تعديل" if adjusted else ""} · احفظ بالأسفل للاحتفاظ بها</div>') if changed else ''
    body = (appbar(P, "الألوان") + banner + head
            + section(P, "معاينة حيّة", f'<div class="seg" style="border-color:{rgba(P["text"], .3)}">{seg("◐ تلقائي", False)}{seg("☀ فاتح", not dark)}{seg("☾ داكن", dark)}</div>')
            + preview + section(P, "كتالوج " + lname(key), f'<span class="full" style="color:{rgba(P["text"], .6)}">«{cat[sel]["name_ar"]}»، {str(sel + 1).translate(AR)} من {str(n).translate(AR)}</span>') + row + adjust + dyn)
    return phone(P, dark, body, caption, changed=changed)


frames = (hub() + designs()
          + colours(False, "TODAY", 0, False, ("٣", "الألوان تتبع التصميم المختار: كتالوج «اليوم أولاً» بلوحاته الست، والأولى «الأصلي»"))
          + colours(True, "ICONOSTASIS", 3, True, ("٤", "تصميم «" + lname("ICONOSTASIS") + "» له كتالوج آخر: اختيار لوحة ثم تعديلها «أغمق» مع «داكن»، فيتفعّل «حفظ»")))

doc = f'''<!doctype html><html dir="rtl" lang="ar"><meta charset="utf-8"><style>
*{{box-sizing:border-box;margin:0}} u{{text-decoration:none;display:block}}
body{{font-family:"Segoe UI",Tahoma,sans-serif;background:linear-gradient(180deg,#F1ECE4,#E4DDD2);padding:34px 38px;width:1880px;color:#2A2118}}
h1{{font-size:34px;letter-spacing:-.3px}} .sub{{font-size:16px;opacity:.72;margin:6px 0 26px}}
.row{{display:flex;gap:30px}} .col{{width:420px}}
.cap{{display:flex;gap:10px;align-items:flex-start;font-size:14px;font-weight:600;margin-bottom:14px;min-height:42px;line-height:1.45}}
.cap span{{flex:none;width:26px;height:26px;border-radius:50%;background:#2A2118;color:#fff;display:grid;place-items:center;font-size:13px}}
.phone{{width:420px;height:960px;border-radius:44px;box-shadow:0 0 0 9px #1b1918,0 0 0 11px #3a3633,0 18px 40px rgba(0,0,0,.28);overflow:hidden;position:relative;display:flex;flex-direction:column}}
.status{{display:flex;justify-content:space-between;padding:12px 26px 4px;font-size:12px;font-weight:600;direction:ltr}}
.scroll{{flex:1;overflow:hidden;padding:4px 14px 10px;display:flex;flex-direction:column;gap:10px}} .scroll>*{{flex:none}}
.bar{{display:flex;justify-content:space-between;align-items:center;padding:4px 2px 2px}} .bt{{font-size:23px;font-weight:600;display:flex;align-items:center;gap:8px}} .bt b{{display:flex}} .bi{{font-size:22px}}
.sec{{display:flex;justify-content:space-between;align-items:center;margin-top:2px}} .sec b{{font-size:15.5px}} .full{{font-size:12.5px;font-weight:700}}
.card{{border-radius:20px;padding:12px 14px}} .banner{{border-radius:14px;padding:8px 12px;font-size:12px;font-weight:600}}
.hub{{display:grid;grid-template-columns:1fr 1fr;gap:10px}} .hc{{border-radius:20px;padding:13px;display:flex;flex-direction:column;gap:8px;position:relative}}
.hc b{{font-size:15px;display:block}} .hc small{{font-size:11px;line-height:1.45;display:block}} .hc.wide{{grid-column:span 2;flex-direction:row;align-items:center}}
.hc.big{{padding:10px 10px 12px}} .strip{{display:flex;gap:4px;height:92px}} .strip img{{flex:1;width:0;object-fit:cover;object-position:top;border-radius:8px;box-shadow:0 0 0 1px rgba(0,0,0,.12)}}
.strip.dots{{flex-wrap:wrap;align-content:center;justify-content:center;gap:7px;background:rgba(0,0,0,.04);border-radius:10px;padding:8px}} .strip.dots i{{width:28px;height:28px;border-radius:50%;box-shadow:0 0 0 2px #fff,0 0 0 3px rgba(0,0,0,.12)}}
.ic{{width:40px;height:40px;border-radius:13px;display:grid;place-items:center;font-size:19px;flex:none}}
.tag{{position:absolute;left:10px;top:10px;font-size:10px;font-weight:700;padding:2px 8px;border-radius:10px;color:#fff;z-index:1}}
.car{{position:relative;display:flex;justify-content:center;gap:12px;padding:0 30px}}
.pp{{display:flex;flex-direction:column;align-items:center;gap:5px}} .pp small{{font-size:11.5px;opacity:.7}}
.pf{{width:178px;height:410px;border-radius:18px;padding:4px;background:#1b1918}} .pf img{{width:100%;height:100%;object-fit:cover;object-position:top;border-radius:14px;display:block}}
.arr{{position:absolute;top:50%;transform:translateY(-62%);width:54px;height:54px;border-radius:50%;display:grid;place-items:center;z-index:3;direction:ltr}}
.arr.right{{right:-4px}} .arr.left{{left:-4px}} .arr.sm{{width:46px;height:46px;transform:translateY(-50%)}}
.pdots{{direction:rtl;display:flex;justify-content:center;gap:5px;margin-top:-4px}} .pdots i{{height:7px;border-radius:4px}}
.swrow{{display:flex;justify-content:center;align-items:center;gap:5px;font-size:11px}} .swrow i{{width:16px;height:16px;border-radius:50%;box-shadow:0 0 0 1.5px currentColor}} .swrow small{{margin-left:8px;opacity:.75}}
.prog{{height:5px;border-radius:3px;margin:-2px 60px 0;direction:rtl}} .prog i{{display:block;height:100%;width:6%;border-radius:3px}}
.src{{display:flex;border:1.5px solid;border-radius:20px;padding:4px;gap:4px}} .src span{{flex:1;text-align:center;border-radius:16px;padding:6px 4px;display:flex;flex-direction:column;line-height:1.25}} .src b{{font-size:13px}} .src small{{font-size:10.5px;opacity:.8}}
.phint{{font-size:11px;text-align:center;margin-top:-4px}}
.pname{{display:flex;justify-content:center;gap:10px;align-items:baseline}} .pname b{{font-size:16px}} .pname span{{font-size:12px}}
.pdesc{{font-size:11.5px;text-align:center;line-height:1.5;padding:0 10px;margin-top:-4px}}
.chips{{display:flex;gap:6px;overflow:hidden;white-space:nowrap}} .chips span{{border:1.5px solid;border-radius:17px;padding:5px 12px;font-size:12px;font-weight:600}}
.rowwrap{{position:relative}} .lrow,.trow{{display:flex;gap:9px;overflow:hidden;padding:4px 2px}}
.lc{{flex:none;width:104px;border:2.5px solid;border-radius:16px;padding:4px;text-align:center;position:relative}} .lc img{{width:100%;height:150px;object-fit:cover;object-position:top;border-radius:11px;display:block}}
.lc small,.tc small{{display:block;font-size:11px;margin-top:4px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}}
.ok{{position:absolute;top:-8px;left:-8px;width:22px;height:22px;border-radius:50%;color:#fff;font-size:12px;display:grid;place-items:center;font-weight:700;z-index:2}}
.bgs{{display:flex;gap:7px}} .bgs i{{flex:1;height:64px;border-radius:12px;background:linear-gradient(160deg,#c9a77a,#6d5236)}}
.dyn{{padding:0}} .dr{{display:flex;align-items:center;gap:10px;padding:9px 14px}} .dr div{{flex:1}} .dr b{{font-size:14px;display:block}} .dr small{{font-size:11px}} .dic{{font-size:24px}}
.sw{{width:48px;height:28px;border-radius:14px;padding:4px;display:flex}} .sw i{{width:20px;height:20px;border-radius:50%}}
.dd{{display:flex;justify-content:space-between;align-items:center;padding:9px 14px;font-size:12px}} .dd span{{display:flex;gap:6px}} .dd i{{width:20px;height:20px;border-radius:50%}}
.mp{{width:150px;height:226px;border-radius:18px;padding:9px 7px;display:flex;flex-direction:column;gap:6px;box-shadow:0 0 0 4px #1b1918;overflow:hidden}}
.mb{{font-size:12px;font-weight:700}} .mh{{border-radius:10px;padding:5px;display:flex;gap:5px;align-items:center}} .mh img{{width:38px;height:38px;border-radius:7px;object-fit:cover}}
.mh div{{display:flex;flex-direction:column;gap:2px}} .mh i{{font-size:8px;font-style:normal;font-weight:700}} .mh b{{font-size:9px}} .mh span{{border-radius:10px;font-size:7.5px;padding:2px 7px;align-self:flex-start;font-weight:700}}
.mr{{display:flex;gap:4px}} .mr div{{flex:1;border-radius:8px;padding:4px;text-align:center}} .mr img{{width:28px;height:28px;border-radius:6px;object-fit:cover}}
.mn{{margin-top:auto;display:flex;justify-content:space-around;padding-top:7px}} .mn u{{width:22px;height:10px;border-radius:5px}}
.mt{{font-size:9.5px;font-weight:700}} .ml{{display:flex;flex-direction:column;gap:4px}} .ml u{{height:3px;border-radius:2px}}
.mprog{{margin-top:auto;height:4px;border-radius:2px}} .mprog i{{display:block;width:40%;height:100%;border-radius:2px}}
.tc{{flex:none;width:96px;border:2.5px solid;border-radius:16px;padding:4px;text-align:center;position:relative}}
.tp{{height:70px;border-radius:11px;padding:6px 5px;display:flex;flex-direction:column;gap:4px;box-shadow:0 0 0 1px rgba(0,0,0,.12)}}
.tp div{{border-radius:5px;padding:4px;display:flex;flex-direction:column;gap:3px}} .tp div:first-child{{flex:1}} .tp b{{height:6px;width:60%;border-radius:3px}} .tp u{{height:3px;width:85%;border-radius:2px;opacity:.75}}
.tp.def{{align-items:center;justify-content:center;font-size:20px;gap:2px}} .tp.def small{{font-size:9px;margin:0}}
.dots{{display:flex;justify-content:center;gap:3px;margin-top:3px;min-height:12px}} .dots i{{width:12px;height:12px;border-radius:50%;box-shadow:0 0 0 1px rgba(0,0,0,.25)}} .dots em{{font-size:9px;font-style:normal}}
.ctl{{display:flex;flex-direction:column;gap:8px}} .cr{{display:flex;justify-content:space-between;align-items:center;font-size:14px}} .cr span{{font-size:12.5px;font-weight:700}} .ctl small{{font-size:11px}}
.cr.mode{{padding-top:9px}} .seg{{display:flex;border:1.5px solid;border-radius:18px;padding:2px}} .seg span{{border-radius:15px;padding:4px 10px;font-size:11.5px;font-weight:600}}
.sl{{position:relative;height:20px}} .sl i{{position:absolute;top:8px;right:0;left:0;height:4px;border-radius:2px}} .sl .fill{{left:auto}}
.sl .lim{{top:3px;height:14px;width:2px;right:auto}} .sl .th{{top:0;width:20px;height:20px;border-radius:50%;left:auto;margin-right:-10px}}
.cur{{display:flex;align-items:center;gap:10px;padding:6px 12px}} .cur img{{width:32px;height:56px;object-fit:cover;object-position:top;border-radius:8px;box-shadow:0 0 0 1px rgba(0,0,0,.15)}}
.cur div{{flex:1;display:flex;flex-direction:column;line-height:1.35}} .cur b{{font-size:15px}} .cur small{{font-size:10.5px}} .cur>span{{font-size:12px;font-weight:700;display:flex;align-items:center;gap:2px}}
.vrow{{display:grid;grid-template-columns:repeat(6,1fr);gap:6px}} .vc{{border:2.5px solid;border-radius:14px;padding:3px;text-align:center;position:relative}}
.vp{{height:46px;border-radius:10px;padding:6px 5px;box-shadow:0 0 0 1px rgba(0,0,0,.12)}} .vp div{{border-radius:5px;padding:4px;display:flex;flex-direction:column;gap:3px}}
.vp b{{height:6px;width:70%;border-radius:3px}} .vp u{{height:3px;width:85%;border-radius:2px;opacity:.75}} .vc small{{display:block;font-size:10.5px;margin-top:3px;white-space:nowrap}}
.acc{{display:flex;gap:6px;align-items:center}} .acc i{{width:20px;height:20px;border-radius:50%}} .acc em{{width:20px;height:20px;border-radius:50%;border:1.5px dashed;display:grid;place-items:center;font-style:normal;font-size:13px}}
.ends{{display:flex;justify-content:space-between;font-size:10.5px;margin-top:-4px}}
.studio{{font-size:12.5px;font-weight:700;text-align:center;padding:4px}}
.save{{display:flex;gap:10px;padding:10px 14px}} .cancel{{border:1.5px solid;border-radius:24px;padding:11px 22px;font-size:14.5px;font-weight:600}}
.apply{{flex:1;border-radius:24px;padding:11px;font-size:15px;font-weight:700;text-align:center}}
.nav{{display:flex;justify-content:space-around;padding:8px 0 18px;font-size:11px}} .nav span{{display:flex;flex-direction:column;align-items:center;gap:3px}} .nav em{{font-style:normal;padding:3px 18px;border-radius:15px;font-size:15px}}
.notes{{margin-top:28px;display:grid;grid-template-columns:repeat(4,1fr);gap:16px;font-size:13.5px;line-height:1.6}}
.notes div{{background:#FBF8F2;border-radius:18px;padding:13px 17px}} .notes b{{display:block;font-size:14.5px;margin-bottom:3px}}
</style><body><h1>المظهر بصفحتين: «التصميمات» و«الألوان» · تصميم جديد</h1>
<p class="sub">مبني على الصورة المرسلة: معاينة كبيرة بأسهم في كل صفحة، وزر حفظ كبير بالأسفل. الألوان: لكل تصميم كتالوج ألوان خاص به، ويمكن تعديل اللوحة المختارة.</p>
<div class="row">{frames}</div>
<div class="notes">
<div><b>الإعدادات</b>بطاقتا «التصميمات» و«الألوان» تعرضان محتواهما: صور مصغّرة للتصميمات ودوائر ألوان الثيمات.</div>
<div><b>التصميمات</b>صفحة بسيطة: معاينة كبيرة بالنسختين الفاتحة والداكنة، وأسهم كبيرة تنتقل بين الـ63 تصميمًا، مع الاسم والوصف وشريط يبيّن المكان. لا فلاتر ولا قوائم.</div>
<div><b>الألوان</b>لا لوحات عامة بعد الآن. لكل تصميم من الـ63 كتالوج خاص: «الأصلي» ثم حتى خمس لوحات من ألوان شاشته هو، بالفاتح والداكن. الأسهم تمرّ عليها، و«تعديل» يغيّر لون التمييز ودرجة الخلفية وقوة اللون لهذا التصميم وحده.</div>
<div><b>الحفظ</b>زر «حفظ» كبير بالأسفل مثل «Apply Theme» في الصورة، مع «إلغاء» بجانبه. يبقى رماديًا حتى تغيّر شيئًا، فيتلوّن ويظهر شريط المعاينة.</div>
</div></body></html>'''
out.write_text(doc, encoding="utf-8")
