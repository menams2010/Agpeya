import json, sys, pathlib, html
root=pathlib.Path(sys.argv[1]).resolve(); out=pathlib.Path(sys.argv[2]).resolve()
themes=json.loads((out/"themes.json").read_text(encoding="utf-8"))
img=lambda n:(root/f"app/src/main/res/drawable-nodpi/prayer_{n}_art.webp").as_uri()
def rgba(h,a):
    h=h.lstrip('#'); return f"rgba({int(h[0:2],16)},{int(h[2:4],16)},{int(h[4:6],16)},{a})"
def phone(p,label):
    s,c,a,t=p["surface"],p["card"],p["accent"],p["text"]
    chip=lambda n,title,time,now: f'''<div class="chip" style="background:{c};{'border:2px solid '+a if now else 'border:2px solid transparent'}">
      <img src="{img(n)}"><div class="ct" style="color:{t}">{title}</div><div class="cm" style="color:{a if now else t}">{time}</div></div>'''
    return f'''<div class="pw"><div class="ml">{label}</div><div class="phone" style="background:{s};color:{t}">
  <div class="bar"><span class="app">أجبيتى</span><span class="menu" style="color:{t}">☰</span></div>
  <div class="date" style="background:{c}"><div class="d1">الأربعاء، 9 ديسمبر</div><div class="d2">صلوات السواعي اليومية</div></div>
  <div class="hour" style="background:{c}">
    <img src="{img('sext')}">
    <div class="hi"><div class="now" style="color:{a}">الآن · 12:00</div><div class="ht">صلاة الساعة السادسة</div>
    <div class="btn" style="border-color:{a};color:{a}">ابدأ الصلاة</div></div></div>
  <div class="row">{chip('prime','باكر','06:00 ✓',False)}{chip('terce','الثالثة','09:00 ✓',False)}{chip('sext','السادسة','الآن',True)}</div>
  <div class="nav" style="border-top:1px solid {rgba(t,0.12)}">
    <div class="ni"><span class="pill" style="background:{rgba(a,0.18)};color:{a}">☀</span><span>الصلوات</span></div>
    <div class="ni"><span class="pill">▦</span><span>اللقاءات</span></div>
    <div class="ni"><span class="pill">⚙</span><span>الإعدادات</span></div></div>
</div>
<div class="sw">{''.join(f'<div class="s"><i style="background:{p[k]}"></i><b>{n}</b><code>{p[k]}</code></div>' for k,n in (("surface","خلفية"),("card","بطاقة"),("accent","تمييز"),("text","نص")))}</div>
<div class="cr">تباين النص {p["textContrast"]}:1 · التمييز {p["accentContrast"]}:1</div></div>'''
cards=''.join(f'''<section><header><span class="num">{i+1}</span><div><h2>{html.escape(t["name_ar"])}</h2>
<p>{html.escape(t["name_en"])} — {html.escape(t["idea"])}</p></div></header>
<div class="pair">{phone(t["light"],"فاتح · Light")}{phone(t["dark"],"داكن · Dark")}</div></section>''' for i,t in enumerate(themes))
doc=f'''<!doctype html><html dir="rtl" lang="ar"><meta charset="utf-8"><style>
*{{box-sizing:border-box;margin:0}} body{{font-family:"Segoe UI","Noto Naskh Arabic",Tahoma,sans-serif;background:#ECE7DE;padding:36px 40px;width:1500px;color:#2A2118}}
h1{{font-size:34px}} .sub{{font-size:17px;opacity:.75;margin:6px 0 26px}}
.grid{{display:grid;grid-template-columns:repeat(3,1fr);gap:22px}}
section{{background:#FBF8F2;border-radius:22px;padding:18px 18px 14px;box-shadow:0 1px 3px rgba(0,0,0,.08)}}
header{{display:flex;gap:12px;align-items:center;margin-bottom:12px}}
.num{{width:34px;height:34px;border-radius:50%;background:#2A2118;color:#fff;display:grid;place-items:center;font-weight:700}}
h2{{font-size:22px}} header p{{font-size:13px;opacity:.7;direction:ltr;text-align:right}}
.pair{{display:flex;gap:12px}} .pw{{flex:1}} .ml{{font-size:12px;font-weight:600;opacity:.6;margin-bottom:5px}}
.phone{{border-radius:20px;padding:10px 9px 0;height:330px;display:flex;flex-direction:column;gap:7px;box-shadow:0 0 0 1px rgba(0,0,0,.12);overflow:hidden}}
.bar{{display:flex;justify-content:space-between;align-items:center;padding:2px 3px}} .app{{font-size:17px;font-weight:700}} .menu{{font-size:15px}}
.date{{border-radius:12px;padding:7px 9px}} .d1{{font-size:9px;opacity:.75}} .d2{{font-size:13px;font-weight:700}}
.hour{{border-radius:12px;padding:8px;display:flex;gap:8px;align-items:center}}
.hour img{{width:54px;height:54px;border-radius:9px;object-fit:cover}} .hi{{flex:1}}
.now{{font-size:10px;font-weight:700}} .ht{{font-size:12px;font-weight:700;margin:2px 0 5px}}
.btn{{display:inline-block;border:1.5px solid;border-radius:20px;padding:2px 10px;font-size:9.5px;font-weight:600}}
.row{{display:flex;gap:5px}} .chip{{flex:1;border-radius:10px;padding:6px 3px;text-align:center}}
.chip img{{width:34px;height:34px;border-radius:7px;object-fit:cover}} .ct{{font-size:9px;font-weight:600}} .cm{{font-size:9px;font-weight:700}}
.nav{{margin-top:auto;display:flex;justify-content:space-around;padding:6px 0 9px}}
.ni{{display:flex;flex-direction:column;align-items:center;font-size:8.5px;gap:2px}} .pill{{padding:1px 12px;border-radius:12px;font-size:12px}}
.sw{{display:grid;grid-template-columns:1fr 1fr;gap:3px 6px;margin-top:8px}}
.s{{display:flex;align-items:center;gap:4px;font-size:10px}} .s i{{width:13px;height:13px;border-radius:4px;box-shadow:0 0 0 1px rgba(0,0,0,.2)}}
.s b{{font-weight:600}} .s code{{font-family:Consolas,monospace;font-size:10px;direction:ltr;margin-right:auto}}
.cr{{font-size:9.5px;opacity:.6;margin-top:4px}}
</style><body><h1>كتالوج الثيمات المقترحة · Suggested theme catalog</h1>
<p class="sub">12 ثيمًا، كلٌّ بنسخة فاتحة وداكنة. كل الألوان تحقق تباين WCAG AA على الأقل (النص 7:1 أو أكثر، ولون التمييز 4.5:1 أو أكثر على الخلفية والبطاقة).</p>
<div class="grid">{cards}</div></body></html>'''
(out/"catalog.html").write_text(doc,encoding="utf-8")
