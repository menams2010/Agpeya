import json, sys, pathlib
out=pathlib.Path(sys.argv[1]).resolve()
themes=json.loads((out/"themes.json").read_text(encoding="utf-8"))
default={"surface":"#F3EEE6","card":"#FBF8F2","accent":"#7D5A26","text":"#2A1F16"}
def rgba(h,a):
    h=h.lstrip('#'); return f"rgba({int(h[0:2],16)},{int(h[2:4],16)},{int(h[4:6],16)},{a})"
def mini(p):
    return f'''<div class="mini" style="background:{p['surface']}"><i style="background:{p['card']}"><b style="background:{p['accent']}"></b><u style="background:{p['text']}"></u><u style="background:{p['text']};width:55%"></u></i>
<i style="background:{p['card']};height:16px"><u style="background:{p['text']};width:70%"></u></i></div>'''
def tile(t,sel,P,name):
    return f'''<div class="tile"><div class="tw" style="border-color:{P['accent'] if sel else 'transparent'}">
<div class="split">{mini(t['dark'])}{mini(t['light'])}</div>{'<span class="ok" style="background:'+P['accent']+'">✓</span>' if sel else ''}</div>
<div class="tn" style="color:{P['text']};font-weight:{700 if sel else 500}">{name}</div></div>'''
def phone(P, mode, sel, caption, preview):
    dark = mode=="dark"
    tiles = f'''<div class="tile"><div class="tw" style="border-color:{P['accent'] if sel is None else 'transparent'}"><div class="split def" style="background:{P['surface']};color:{P['text']}">▦<small>ألوان التصميم</small></div>
{'<span class="ok" style="background:'+P['accent']+'">✓</span>' if sel is None else ''}</div><div class="tn" style="color:{P['text']}">الافتراضي</div></div>'''
    tiles += ''.join(tile(t, i==sel, P, t['name_ar']) for i,t in enumerate(themes))
    seg = lambda label,on: f'<span style="{"background:"+P["accent"]+";color:"+("#000" if dark else "#fff") if on else ""}">{label}</span>'
    btn = lambda label,on: f'<span class="pb" style="border-color:{rgba(P["text"],.25)};color:{P["text"] if on else rgba(P["text"],.35)};{"background:"+P["accent"]+";color:"+("#000" if dark else "#fff")+";border-color:"+P["accent"] if on and label=="حفظ" else ""}">{label}</span>'
    banner = f'<div class="banner" style="background:{P["accent"]};color:{"#000" if dark else "#fff"}">معاينة «{themes[sel]["name_ar"]}» — اضغط حفظ للاحتفاظ بها أو إلغاء للرجوع</div>' if preview else ''
    return f'''<div class="col"><div class="cap">{caption}</div><div class="phone" style="background:{P['surface']};color:{P['text']}">
<div class="top"><span class="ttl"><b>→</b> الإعدادات</span><span class="menu">☰</span></div>
<div class="acts">{btn('حفظ',preview)}{btn('إلغاء',preview)}<span class="saved">الإعدادات المحفوظة</span></div>
<div class="full" style="border-color:{rgba(P['text'],.3)}">معاينة بملء الشاشة</div>{banner}
<div class="card hdr" style="background:{P['card']}">المظهر</div>
<div class="card" style="background:{P['card']}"><div class="h">تصميم التطبيق</div>
<div class="seg" style="border-color:{rgba(P['text'],.4)}">{seg('◐ تلقائي',False)}{seg('☀ فاتح',not dark)}{seg('☾ داكن',dark)}</div>
<div class="lays">{''.join(f'<div class="lay" style="background:{rgba(P["text"],.06)};border-color:{P["accent"] if i==1 else rgba(P["text"],.15)}"></div>' for i in range(4))}</div>
<div class="small" style="color:{rgba(P['text'],.7)}">الشبكة · <b>اليوم أولًا</b> · الصور الكاملة · كتاب</div></div>
<div class="card new" style="background:{P['card']};box-shadow:0 0 0 2px {rgba(P['accent'],.55)}"><span class="newtag" style="background:{P['accent']};color:{'#000' if dark else '#fff'}">جديد</span>
<div class="h">ثيم الألوان</div><div class="small" style="color:{rgba(P['text'],.7)}">يلوّن التطبيق كله بأي تصميم. يتبع اختيار فاتح / داكن بالأعلى.</div>
<div class="tiles">{tiles}</div></div>
<div class="card" style="background:{P['card']}"><div class="h">اختيار الخلفية</div><div class="bgs">{''.join('<i></i>' for _ in range(4))}</div></div>
<div class="nav" style="background:{P['surface']};border-top:1px solid {rgba(P['text'],.1)}"><span><em>☀</em>الصلوات</span><span><em>▦</em>لقاءات الصلاة</span><span><em style="background:{rgba(P['accent'],.18)}">⚙</em>الإعدادات</span></div>
</div></div>'''
coptic=0
frames = phone(default,"light",None,"١ · صفحة المظهر: بطاقة «ثيم الألوان» الجديدة تحت تصميم التطبيق",False)
frames += phone(themes[coptic]["light"],"light",coptic,"٢ · لمس «أيقونة قبطية»: يتلوّن التطبيق كله فورًا للمعاينة",True)
frames += phone(themes[coptic]["dark"],"dark",coptic,"٣ · مع «داكن» بالأعلى: النسخة الداكنة من نفس الثيم",True)
doc=f'''<!doctype html><html dir="rtl" lang="ar"><meta charset="utf-8"><style>
*{{box-sizing:border-box;margin:0}} body{{font-family:"Segoe UI",Tahoma,sans-serif;background:#E9E4DB;padding:30px 34px;width:1360px;color:#2A2118}}
h1{{font-size:28px}} .sub{{font-size:15px;opacity:.75;margin:6px 0 22px}}
.row{{display:flex;gap:34px}} .col{{width:410px}} .cap{{font-size:14px;font-weight:700;margin-bottom:10px;min-height:38px}}
.phone{{width:410px;height:860px;border-radius:34px;padding:16px 12px 0;box-shadow:0 0 0 7px #1d1b19,0 10px 26px rgba(0,0,0,.25);overflow:hidden;position:relative;display:flex;flex-direction:column;gap:9px}}
.top{{display:flex;justify-content:space-between;align-items:center;padding:0 6px}} .ttl{{font-size:22px;font-weight:600}} .ttl b{{font-weight:400;margin-left:10px}} .menu{{font-size:20px}}
.acts{{display:flex;gap:8px;align-items:center;flex-direction:row}} .pb{{border:1.5px solid;border-radius:18px;padding:5px 18px;font-size:13px}} .saved{{font-size:11.5px;margin-right:auto;opacity:.8}}
.full{{border:1.5px solid;border-radius:18px;text-align:center;padding:6px;font-size:13px}}
.banner{{border-radius:12px;padding:7px 10px;font-size:11.5px;font-weight:600}}
.card{{border-radius:18px;padding:12px 14px;position:relative}} .hdr{{font-size:20px;font-weight:700;padding:10px 14px}}
.h{{font-size:15px;font-weight:700;margin-bottom:6px}} .small{{font-size:11px;line-height:1.5}}
.seg{{display:flex;border:1.5px solid;border-radius:22px;padding:3px;margin:4px 0 8px}} .seg span{{flex:1;text-align:center;border-radius:18px;padding:5px 0;font-size:12px;font-weight:600}}
.lays{{display:flex;gap:7px;margin-bottom:6px}} .lay{{flex:1;height:70px;border-radius:9px;border:2px solid}}
.new .newtag{{position:absolute;left:12px;top:12px;font-size:10px;font-weight:700;padding:2px 8px;border-radius:10px}}
.tiles{{display:flex;gap:9px;margin-top:9px;overflow:hidden}} .tile{{width:84px;flex:none;text-align:center}}
.tw{{border:2.5px solid;border-radius:14px;padding:3px;position:relative}}
.split{{display:flex;height:92px;border-radius:10px;overflow:hidden;box-shadow:0 0 0 1px rgba(0,0,0,.12)}}
.def{{flex-direction:column;align-items:center;justify-content:center;font-size:22px;gap:4px}} .def small{{font-size:9.5px}}
.mini{{flex:1;padding:6px 4px;display:flex;flex-direction:column;gap:4px}}
.mini i{{display:flex;flex-direction:column;gap:3px;border-radius:5px;padding:4px;height:46px}} .mini b{{height:5px;width:60%;border-radius:3px}} .mini u{{height:3px;width:85%;border-radius:2px;opacity:.75;text-decoration:none}}
.ok{{position:absolute;top:-7px;left:-7px;width:20px;height:20px;border-radius:50%;color:#fff;font-size:12px;display:grid;place-items:center;font-weight:700}}
.tn{{font-size:11px;margin-top:4px;white-space:nowrap}}
.bgs{{display:flex;gap:7px}} .bgs i{{flex:1;height:70px;border-radius:9px;background:linear-gradient(160deg,#c9a77a,#6d5236)}}
.nav{{position:absolute;bottom:0;left:0;right:0;display:flex;justify-content:space-around;padding:8px 0 16px;font-size:11px}}
.nav span{{display:flex;flex-direction:column;align-items:center;gap:3px}} .nav em{{font-style:normal;padding:2px 16px;border-radius:14px;font-size:15px}}
.notes{{margin-top:24px;display:grid;grid-template-columns:repeat(3,1fr);gap:16px;font-size:13.5px;line-height:1.6}}
.notes div{{background:#FBF8F2;border-radius:16px;padding:12px 16px}} .notes b{{display:block;font-size:14.5px;margin-bottom:2px}}
</style><body><h1>كيف يظهر «ثيم الألوان» داخل التطبيق</h1>
<p class="sub">الإعدادات ← المظهر. بطاقة جديدة تحت «تصميم التطبيق» فيها الثيمات الـ12 في صف يمرّر أفقيًا؛ كل مربع يعرض نصفه فاتحًا ونصفه داكنًا.</p>
<div class="row">{frames}</div>
<div class="notes"><div><b>الاختيار</b>لمسة على ثيم تلوّن التطبيق كله للمعاينة، وتنشط أزرار «حفظ» و«إلغاء» بالأعلى كباقي الإعدادات.</div>
<div><b>فاتح / داكن / تلقائي</b>الاختيار الموجود بالأعلى يحدد أي نسخة من الثيم تظهر، و«تلقائي» يتبع وضع الهاتف.</div>
<div><b>مع باقي الإعدادات</b>«الافتراضي» يرجع لألوان التصميم المختار. تغيير لون يدويًا بعد ذلك يبقى ممكنًا ويصبح الثيم «مخصصًا».</div></div>
</body></html>'''
(out/"picker.html").write_text(doc,encoding="utf-8")
