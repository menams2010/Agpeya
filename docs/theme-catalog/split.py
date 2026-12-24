"""Mockup: Appearance split into two settings pages, Designs (layouts) and Colours (colour themes).

Usage: python split.py <repo root> <folder of layout screenshots> <output html>
The screenshots are the ones LayoutAppearanceTest saves (<STYLE>_light_arabic.png).
"""
import json, sys, pathlib, re, html

root = pathlib.Path(sys.argv[1]).resolve()
shots = pathlib.Path(sys.argv[2]).resolve()
out = pathlib.Path(sys.argv[3]).resolve()
here = pathlib.Path(__file__).resolve().parent
themes = json.loads((here / "themes.json").read_text(encoding="utf-8"))
strings = (root / "app/src/main/res/values/layout_strings.xml").read_text(encoding="utf-8")
strings += (root / "app/src/main/res/values/ui_strings.xml").read_text(encoding="utf-8")


def s(name, fallback):
    m = re.search(rf'<string name="{name}">(.*?)</string>', strings)
    return html.unescape(m.group(1)).replace("\\'", "'") if m else fallback


def rgba(h, a):
    h = h.lstrip('#')
    return f"rgba({int(h[0:2],16)},{int(h[2:4],16)},{int(h[4:6],16)},{a})"


def art(n):
    return (root / f"app/src/main/res/drawable-nodpi/prayer_{n}_art.webp").as_uri()


DEFAULT = {"surface": "#F3EEE6", "card": "#FBF8F2", "accent": "#7D5A26", "text": "#2A1F16"}
DEFAULT_DARK = {"surface": "#1C1511", "card": "#2A211B", "accent": "#E0B36A", "text": "#F2E7D8"}


def on(P, dark):
    return "#000" if dark else "#fff"


def topbar(P, title, dark, preview=False, back=True):
    btn = lambda label, active, primary: (
        f'<span class="pb" style="border-color:{P["accent"] if active and primary else rgba(P["text"], .3)};'
        f'color:{(on(P, dark) if primary else P["text"]) if active else rgba(P["text"], .35)};'
        f'{"background:" + P["accent"] if active and primary else ""}">{label}</span>')
    return f'''<div class="top"><span class="ttl">{'<b>→</b>' if back else ''}{title}</span><span class="menu">☰</span></div>
<div class="acts">{btn('حفظ', preview, True)}{btn('إلغاء', preview, False)}<span class="saved">الإعدادات المحفوظة</span></div>'''


def nav(P):
    return f'''<div class="nav" style="background:{P['surface']};border-top:1px solid {rgba(P['text'], .1)}">
<span><em>☀</em>الصلوات</span><span><em>▦</em>لقاءات الصلاة</span><span><em style="background:{rgba(P['accent'], .2)}">⚙</em>الإعدادات</span></div>'''


def phone(P, body, caption):
    return f'''<div class="col"><div class="cap">{caption}</div>
<div class="phone" style="background:{P['surface']};color:{P['text']}">{body}{nav(P)}</div></div>'''


def arrows(P, label=None):
    """Previous (right, RTL) and next (left) buttons over a preview, with an optional position label."""
    b = f'background:{P["card"]};color:{P["text"]};box-shadow:0 1px 4px rgba(0,0,0,.3),0 0 0 1px {rgba(P["text"], .2)}'
    pos = f'<span class="pos" style="background:{rgba(P["text"], .75)};color:{P["surface"]}">{label}</span>' if label else ''
    return f'<span class="arr nx" style="{b}"><svg width="30" height="30" viewBox="0 0 24 24"><polyline points="15,5 8,12 15,19" fill="none" stroke="currentColor" stroke-width="3.2" stroke-linecap="round" stroke-linejoin="round"/></svg></span><span class="arr pv" style="{b}"><svg width="30" height="30" viewBox="0 0 24 24"><polyline points="9,5 16,12 9,19" fill="none" stroke="currentColor" stroke-width="3.2" stroke-linecap="round" stroke-linejoin="round"/></svg></span>{pos}'


# 1 · Settings hub ---------------------------------------------------------------
def hub():
    P = DEFAULT
    cards = [("▦", "التصميمات", "63 تصميمًا للشاشة الرئيسية · الخلفية", True),
             ("◑", "الألوان", "ثيم الألوان · فاتح وداكن · استوديو الألوان", True),
             ("📖", s("ui_reading_settings", "القراءة"), "الخط · الحجم · أسلوب القراءة", False),
             ("♫", s("ui_psalms_settings", "مزامير الساعات"), "المزامير لكل ساعة", False),
             ("⏰", s("ui_prayer_schedule_settings", "التنبيهات"), "مواعيد الصلوات", False),
             ("⛪", s("ui_app_preferences", "صلوات السواعي"), "اللغة · البداية", False),
             ("☁", s("ui_backup_section", "النسخ الاحتياطي والمزامنة"), "Google Drive", False)]
    tiles = ''.join(f'''<div class="hc{' wide' if i == len(cards) - 1 else ''}" style="background:{P['card']};{'box-shadow:0 0 0 2px ' + rgba(P['accent'], .6) if new else ''}">
{'<span class="tag" style="background:' + P['accent'] + ';color:#fff">جديد</span>' if new else ''}
<span class="ic" style="background:{rgba(P['accent'], .14)};color:{P['accent']}">{ic}</span><b>{t}</b><small style="color:{rgba(P['text'], .7)}">{d}</small></div>'''
                    for i, (ic, t, d, new) in enumerate(cards))
    body = topbar(P, "الإعدادات", False, back=False) + f'<div class="hub">{tiles}</div>'
    return phone(P, body, "١ · الإعدادات: «المظهر» يصبح بطاقتين، «التصميمات» و«الألوان»")


# 2 · Designs page ---------------------------------------------------------------
LAYOUTS = ["TODAY", "IMMERSIVE", "DAY_CLOCK", "ICONOSTASIS", "COPTIC_ICON", "SYNAXARIUM",
           "CHURCH_DOME", "MANUSCRIPT", "SNOW_GLOBE"]


def layout_name(key):
    return s("ui_layout_" + key.lower(), key.title().replace("_", " "))


def designs():
    P = DEFAULT
    chips = ["الكل · 63", "يومية", "أيقونات وكنائس", "الوقت", "الأعياد والشتاء", "بسيطة"]
    chip_html = ''.join(f'<span class="chip" style="{"background:" + P["accent"] + ";color:#fff;border-color:" + P["accent"] if i == 0 else "border-color:" + rgba(P["text"], .3)}">{c}</span>' for i, c in enumerate(chips))
    grid = ''.join(f'''<div class="lt"><div class="lw" style="border-color:{P['accent'] if k == 'TODAY' else 'transparent'}">
<img src="{(shots / (k + '_light_arabic.png')).as_uri()}">{'<span class="ok" style="background:' + P['accent'] + '">✓</span>' if k == 'TODAY' else ''}</div>
<div class="ln" style="font-weight:{700 if k == 'TODAY' else 500}">{html.escape(layout_name(k))}</div></div>''' for k in LAYOUTS)
    shot = lambda m: (shots / f'TODAY_{m}_arabic.png').as_uri()
    hero = f'''<div class="card hero" style="background:{P['card']}">
<div class="pair">{arrows(P, '١ من ٦٣')}<div><img src="{shot('light')}"><small>فاتح</small></div><div><img src="{shot('dark')}"><small>داكن</small></div></div>
<div class="hi"><span class="cur" style="color:{P['accent']}">التصميم الحالي</span><b>{html.escape(layout_name('TODAY'))}</b>
<small style="color:{rgba(P['text'], .75)}">{html.escape(s('ui_layout_today_help', ''))}</small>
<span class="fs" style="border-color:{P['accent']};color:{P['accent']}">⛶ معاينة بملء الشاشة</span>
<small style="color:{rgba(P['text'], .6)}">الأسهم تنتقل للتصميم السابق أو التالي، ولمس أي تصميم بالأسفل يغيّر المعاينة فورًا.</small></div></div>'''
    body = topbar(P, "التصميمات", False) + hero + f'''
<div class="search" style="background:{P['card']};color:{rgba(P['text'], .6)}">⌕ ابحث عن تصميم…</div>
<div class="chips">{chip_html}</div>
<div class="card" style="background:{P['card']}"><div class="lgrid">{grid}</div></div>
<div class="card" style="background:{P['card']}"><div class="h">اختيار الخلفية</div><div class="bgs">{''.join('<i></i>' for _ in range(4))}</div></div>'''
    return phone(P, body, "٢ · التصميمات: معاينة كبيرة للتصميم المختار، ثم كل التصميمات")


# 3/4 · Colours page --------------------------------------------------------------
def mini_home(p):
    return f'''<div class="mp" style="background:{p['surface']};color:{p['text']}">
<div class="mb">أجبيتي</div><div class="mh" style="background:{p['card']}"><img src="{art('sext')}"><div><i style="color:{p['accent']}">الآن · 12:00</i><b>الساعة السادسة</b>
<span style="border-color:{p['accent']};color:{p['accent']}">صلِّ الآن</span></div></div>
<div class="mr">{''.join(f'<div style="background:{p["card"]};{"outline:1.5px solid " + p["accent"] if n == "sext" else ""}"><img src="{art(n)}"></div>' for n in ("prime", "terce", "sext"))}</div>
<div class="mn" style="border-top:1px solid {rgba(p['text'], .12)}"><u style="background:{rgba(p['accent'], .25)}"></u><u></u><u></u></div></div>'''


def mini_reader(p):
    lines = ''.join(f'<u style="background:{rgba(p["text"], .55)};width:{w}%"></u>' for w in (92, 85, 96, 70, 90, 80, 94, 60))
    return f'''<div class="mp" style="background:{p['surface']};color:{p['text']}">
<div class="mb">الساعة السادسة</div><div class="mt" style="color:{p['accent']}">المزمور الخامس عشر</div>
<div class="ml">{lines}</div><div class="mt" style="color:{p['accent']}">الإنجيل</div><div class="ml">{lines[:200]}</div>
<div class="mprog" style="background:{rgba(p['text'], .12)}"><i style="background:{p['accent']}"></i></div></div>'''


def swatch_card(t, mode, sel, P):
    p = t[mode]
    dots = ''.join(f'<i style="background:{p[k]}"></i>' for k in ("surface", "card", "accent", "text"))
    return f'''<div class="tc" style="border-color:{P['accent'] if sel else rgba(P['text'], .15)};background:{P['card']}">
<div class="tp" style="background:{p['surface']}"><div style="background:{p['card']}"><b style="background:{p['accent']}"></b><u style="background:{p['text']}"></u><u style="background:{p['text']};width:55%"></u></div></div>
{'<span class="ok" style="background:' + P['accent'] + '">✓</span>' if sel else ''}
<div class="tn" style="font-weight:{700 if sel else 500}">{t['name_ar']}</div><div class="dots">{dots}</div></div>'''


def colours(dark, sel, caption):
    mode = "dark" if dark else "light"
    P = themes[sel][mode] if sel is not None else (DEFAULT_DARK if dark else DEFAULT)
    preview = sel is not None
    p = P
    seg = lambda label, active: f'<span style="{"background:" + P["accent"] + ";color:" + on(P, dark) if active else ""}">{label}</span>'
    chips = ["الكل · 12", "كنسية", "المواسم", "ليلية", "وضوح عالٍ"]
    chip_html = ''.join(f'<span class="chip" style="{"background:" + P["accent"] + ";color:" + on(P, dark) + ";border-color:" + P["accent"] if i == 0 else "border-color:" + rgba(P["text"], .3)}">{c}</span>' for i, c in enumerate(chips))
    default_card = f'''<div class="tc" style="border-color:{P['accent'] if sel is None else rgba(P['text'], .15)};background:{P['card']}">
<div class="tp def" style="background:{rgba(P['text'], .06)}">▦<small>ألوان التصميم</small></div>
{'<span class="ok" style="background:' + P['accent'] + '">✓</span>' if sel is None else ''}<div class="tn">الافتراضي</div><div class="dots"><small>يتبع التصميم</small></div></div>'''
    cards = default_card + ''.join(swatch_card(t, mode, i == sel, P) for i, t in enumerate(themes[:5]))
    banner = f'<div class="banner" style="background:{P["accent"]};color:{on(P, dark)}">معاينة «{themes[sel]["name_ar"]}» — اضغط حفظ للاحتفاظ بها أو إلغاء للرجوع</div>' if preview else ''
    body = topbar(P, "الألوان", dark, preview) + banner + f'''
<div class="card dyn" style="background:{P['card']}"><span class="dic" style="color:{P['accent']}">◑</span><div><b>ألوان الهاتف (Material You)</b><small style="color:{rgba(P['text'], .7)}">تأخذ الألوان من خلفية الهاتف · أندرويد 12 وأحدث</small></div>
<span class="sw" style="background:{rgba(P['text'], .2)}"><i style="background:{P['card']};box-shadow:0 0 0 1px {rgba(P['text'], .3)}"></i></span></div>
<div class="card" style="background:{P['card']}"><div class="h">معاينة حيّة</div>
<div class="prev">{arrows(P, (themes[sel]['name_ar'] if sel is not None else 'الافتراضي') + (' · ١ من ١٢' if sel is not None else ''))}<div>{mini_home(p)}<small>الشاشة الرئيسية</small></div><div>{mini_reader(p)}<small>شاشة الصلاة</small></div></div></div>
<div class="seg" style="border-color:{rgba(P['text'], .4)}">{seg('◐ تلقائي', False)}{seg('☀ فاتح', not dark)}{seg('☾ داكن', dark)}</div>
<div class="card inten" style="background:{P['card']}"><div class="ir"><b>قوة اللون</b><span style="color:{P['accent']}">{'أقوى' if preview else 'عادي'}</span></div>
<div class="sl"><i style="background:{rgba(P['text'], .18)}"></i><i class="fill" style="background:{P['accent']};width:{68 if preview else 50}%"></i><i class="lim" style="background:{rgba(P['text'], .45)}"></i><i class="th" style="background:{P['accent']};right:{68 if preview else 50}%"></i></div>
<small style="color:{rgba(P['text'], .7)}">من هادئ إلى قوي. يتوقف عند العلامة حتى يبقى النص واضحًا.</small></div>
<div class="chips">{chip_html}</div>
<div class="tcw"><div class="tcs">{cards}</div>{arrows(P)}</div>'''
    return phone(P, body, caption)


frames = (hub() + designs()
          + colours(False, None, "٣ · الألوان: معاينة حيّة، فاتح/داكن، قوة اللون، والثيمات")
          + colours(True, 0, "٤ · لمس «أيقونة قبطية» مع «داكن»: يتلوّن كل شيء للمعاينة"))

doc = f'''<!doctype html><html dir="rtl" lang="ar"><meta charset="utf-8"><style>
*{{box-sizing:border-box;margin:0}} u{{text-decoration:none;display:block}} body{{font-family:"Segoe UI",Tahoma,sans-serif;background:#E9E4DB;padding:30px 34px;width:1840px;color:#2A2118}}
h1{{font-size:30px}} .sub{{font-size:15.5px;opacity:.75;margin:6px 0 22px}}
.row{{display:flex;gap:34px}} .col{{width:410px}} .cap{{font-size:14px;font-weight:700;margin-bottom:12px;min-height:38px}}
.phone{{width:410px;height:880px;border-radius:34px;padding:16px 12px 70px;box-shadow:0 0 0 7px #1d1b19,0 10px 26px rgba(0,0,0,.25);overflow:hidden;position:relative;display:flex;flex-direction:column;gap:10px}}
.top{{display:flex;justify-content:space-between;align-items:center;padding:0 6px}} .ttl{{font-size:22px;font-weight:600}} .ttl b{{font-weight:400;margin-left:10px}} .menu{{font-size:20px}}
.acts{{display:flex;gap:8px;align-items:center}} .pb{{border:1.5px solid;border-radius:18px;padding:5px 18px;font-size:13px}} .saved{{font-size:11.5px;margin-right:auto;opacity:.8}}
.banner{{border-radius:12px;padding:7px 10px;font-size:11.5px;font-weight:600}}
.card{{border-radius:18px;padding:12px 14px;position:relative}} .h{{font-size:15px;font-weight:700;margin-bottom:8px}}
.hub{{display:grid;grid-template-columns:1fr 1fr;gap:10px}} .hc{{border-radius:18px;padding:14px;display:flex;flex-direction:column;gap:6px;position:relative;min-height:128px}}
.hc.wide{{grid-column:span 2;min-height:0;flex-direction:row;align-items:center;gap:10px}} .hc b{{font-size:15px}} .hc small{{font-size:11px;line-height:1.45}}
.ic{{width:38px;height:38px;border-radius:12px;display:grid;place-items:center;font-size:19px}}
.tag{{position:absolute;left:10px;top:10px;font-size:10px;font-weight:700;padding:2px 8px;border-radius:10px}}
.search{{border-radius:22px;padding:9px 16px;font-size:13px}}
.chips{{display:flex;gap:6px;overflow:hidden;white-space:nowrap}} .chip{{border:1.5px solid;border-radius:16px;padding:4px 11px;font-size:11.5px;font-weight:600}}
.lgrid{{display:grid;grid-template-columns:repeat(3,1fr);gap:9px}} .lw{{border:2.5px solid;border-radius:12px;padding:2px;position:relative}}
.lw img{{width:100%;height:150px;object-fit:cover;object-position:top;border-radius:9px;display:block;box-shadow:0 0 0 1px rgba(0,0,0,.12)}}
.ln{{font-size:11px;text-align:center;margin-top:3px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}}
.ok{{position:absolute;top:-7px;left:-7px;width:20px;height:20px;border-radius:50%;color:#fff;font-size:12px;display:grid;place-items:center;font-weight:700}}
.bgs{{display:flex;gap:7px}} .bgs i{{flex:1;height:62px;border-radius:9px;background:linear-gradient(160deg,#c9a77a,#6d5236)}}
.dyn{{display:flex;align-items:center;gap:10px}} .dyn div{{flex:1;display:flex;flex-direction:column;gap:2px}} .dyn b{{font-size:14px}} .dyn small{{font-size:11px}} .dic{{font-size:24px}}
.sw{{width:46px;height:26px;border-radius:13px;padding:3px;display:flex}} .sw i{{width:20px;height:20px;border-radius:50%}}
.prev{{display:flex;gap:12px;justify-content:center}} .prev>div{{display:flex;flex-direction:column;align-items:center;gap:4px}} .prev small{{font-size:11px;opacity:.75}}
.mp{{width:150px;height:205px;border-radius:16px;padding:8px 7px;display:flex;flex-direction:column;gap:6px;box-shadow:0 0 0 3px #1d1b19;overflow:hidden;position:relative}}
.mb{{font-size:12px;font-weight:700}} .mh{{border-radius:9px;padding:5px;display:flex;gap:5px;align-items:center}} .mh img{{width:40px;height:40px;border-radius:7px;object-fit:cover}}
.mh div{{display:flex;flex-direction:column;gap:2px}} .mh i{{font-size:8px;font-style:normal;font-weight:700}} .mh b{{font-size:9.5px}} .mh span{{border:1px solid;border-radius:10px;font-size:7.5px;padding:1px 6px;align-self:flex-start}}
.mr{{display:flex;gap:4px}} .mr div{{flex:1;border-radius:7px;padding:4px;text-align:center}} .mr img{{width:30px;height:30px;border-radius:6px;object-fit:cover}}
.mn{{margin-top:auto;display:flex;justify-content:space-around;padding-top:6px}} .mn u{{width:22px;height:10px;border-radius:5px}}
.mt{{font-size:9.5px;font-weight:700}} .ml{{display:flex;flex-direction:column;gap:4px}} .ml u{{height:3px;border-radius:2px}}
.mprog{{margin-top:auto;height:4px;border-radius:2px}} .mprog i{{display:block;width:40%;height:100%;border-radius:2px}}
.seg{{display:flex;border:1.5px solid;border-radius:22px;padding:3px}} .seg span{{flex:1;text-align:center;border-radius:18px;padding:5px 0;font-size:12px;font-weight:600}}
.tcs{{display:flex;gap:8px;overflow:hidden}} .tc{{width:92px;flex:none;border:2.5px solid;border-radius:14px;padding:4px;position:relative;text-align:center}}
.tp{{height:64px;border-radius:9px;padding:6px 5px;box-shadow:0 0 0 1px rgba(0,0,0,.12)}} .tp div{{border-radius:5px;padding:4px;height:100%;display:flex;flex-direction:column;gap:3px}}
.tp b{{height:6px;width:60%;border-radius:3px}} .tp u{{height:3px;width:85%;border-radius:2px;opacity:.75}}
.tp.def{{display:flex;flex-direction:column;align-items:center;justify-content:center;font-size:20px;gap:3px}} .tp.def small{{font-size:9px}}
.tn{{font-size:11px;margin-top:4px;white-space:nowrap}} .dots{{display:flex;justify-content:center;gap:3px;margin-top:3px;min-height:12px}} .dots small{{font-size:9px;opacity:.7}}
.dots i{{width:11px;height:11px;border-radius:50%;box-shadow:0 0 0 1px rgba(0,0,0,.25)}}
.nav{{position:absolute;bottom:0;left:0;right:0;display:flex;justify-content:space-around;padding:8px 0 16px;font-size:11px}}
.nav span{{display:flex;flex-direction:column;align-items:center;gap:3px}} .nav em{{font-style:normal;padding:2px 16px;border-radius:14px;font-size:15px}}
.hero{{display:flex;gap:10px;padding:10px}} .pair{{display:flex;gap:5px}} .pair div{{display:flex;flex-direction:column;align-items:center;gap:2px}}
.pair img{{width:78px;height:170px;object-fit:cover;object-position:top;border-radius:9px;box-shadow:0 0 0 2px #1d1b19}} .pair small{{font-size:10px;opacity:.7}}
.hi{{flex:1;display:flex;flex-direction:column;gap:5px}} .hi b{{font-size:16px}} .hi small{{font-size:10.5px;line-height:1.5}} .cur{{font-size:10.5px;font-weight:700}}
.fs{{border:1.5px solid;border-radius:16px;padding:4px 10px;font-size:11.5px;font-weight:600;align-self:flex-start}}
.lgrid .lw img{{height:130px}}
.inten{{padding:9px 14px;display:flex;flex-direction:column;gap:6px}} .ir{{display:flex;justify-content:space-between;font-size:13px}} .ir span{{font-size:12px;font-weight:700}} .inten small{{font-size:10.5px}}
.sl{{position:relative;height:16px}} .sl i{{position:absolute;top:6px;right:0;left:0;height:4px;border-radius:2px}} .sl .fill{{left:auto}}
.sl .lim{{top:2px;height:12px;width:2px;left:14%;right:auto}} .sl .th{{top:0;width:16px;height:16px;border-radius:50%;left:auto;margin-right:-8px}}
.pair,.prev,.tcw{{position:relative}} .prev{{padding-bottom:18px}}
.arr{{position:absolute;top:50%;transform:translateY(-50%);width:58px;height:58px;border-radius:50%;display:grid;place-items:center;line-height:1;z-index:2;direction:ltr;unicode-bidi:isolate}}
.arr.nx{{left:-4px}} .arr.pv{{right:-4px}} .prev .arr.nx{{left:0}} .prev .arr.pv{{right:0}} .tcw .arr{{top:44px}}
.pair .arr{{top:46%}} .pos{{position:absolute;bottom:-2px;left:50%;transform:translateX(-50%);font-size:9.5px;font-weight:700;padding:1px 8px;border-radius:9px;white-space:nowrap;z-index:2}}
.pair .pos{{bottom:18px}}
.notes{{margin-top:26px;display:grid;grid-template-columns:repeat(4,1fr);gap:16px;font-size:13.5px;line-height:1.6}}
.notes div{{background:#FBF8F2;border-radius:16px;padding:12px 16px}} .notes b{{display:block;font-size:14.5px;margin-bottom:2px}}
</style><body><h1>المظهر مقسّم إلى صفحتين: «التصميمات» و«الألوان»</h1>
<p class="sub">التصميم يحدد شكل الشاشة الرئيسية، والألوان تحدد ألوان التطبيق كله. كل اختيار في صفحته، وأي تصميم يعمل مع أي ثيم ألوان.</p>
<div class="row">{frames}</div>
<div class="notes">
<div><b>الإعدادات</b>بطاقة «المظهر» تُستبدل ببطاقتين. تصبح البطاقات سبعًا، فتأخذ الأخيرة «النسخ الاحتياطي» عرض الصف كله.</div>
<div><b>التصميمات</b>بالأعلى معاينة كبيرة للتصميم المختار بنسختيه الفاتحة والداكنة، تتغير مع كل لمسة. تحتها شبكة بصور حقيقية للتصميمات الـ63 مع بحث وفلاتر، ثم اختيار الخلفية.</div>
<div><b>الألوان</b>«ألوان الهاتف» تأخذ الألوان من خلفية الهاتف (أندرويد 12+). فاتح / داكن / تلقائي ينتقل إلى هنا من صفحة التصميم. أسهم المعاينة تمرّ على الثيمات واحدًا واحدًا. «قوة اللون» تجعل الثيم أهدأ أو أقوى، وتتوقف عند حد يبقى فيه النص واضحًا.</div>
<div><b>الحفظ كباقي الإعدادات</b>بدل زر «تطبيق» في الصورة، يبقى «حفظ» و«إلغاء» بالأعلى. «الافتراضي» يرجع لألوان التصميم المختار، و«استوديو الألوان» يبقى أسفل الصفحة.</div>
</div></body></html>'''
out.write_text(doc, encoding="utf-8")
