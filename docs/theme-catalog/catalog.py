import json, sys, pathlib
root = pathlib.Path(sys.argv[1]); out = pathlib.Path(sys.argv[2])
# name_ar, name_en, idea, light (surface, card, accent, text), dark (surface, card, accent, text)
T = [
 ("أيقونة قبطية","Coptic Icon","Icon red and gold on parchment",
  ("F6EBD9","EFDDBF","8E1B1B","2E1A12"),("1A0F0C","2C1A14","E3B45A","F3E6D0")),
 ("القيامة","Resurrection","Bright white and Easter gold",
  ("FFFDF7","F6EEDC","8A6210","2A2416"),("14120C","262217","F0C75E","FAF3E1")),
 ("العذراء","Theotokos","Marian blue with soft silver",
  ("F1F5FB","DFE8F5","24508F","142238"),("0C1424","18233A","8FB4EA","E6EEFA")),
 ("النيل","Nile","Nile teal on papyrus",
  ("EEF5F2","DCEBE5","0F6E68","10302C"),("0B1A1A","16302E","5FC7B9","E2F2EE")),
 ("دير الصحراء","Desert Monastery","Sand walls and terracotta",
  ("F7EFE4","EBDCC6","9A3F18","3A2516"),("1B140E","2B2018","E59A62","F2E4D2")),
 ("الشعانين","Palm Sunday","Olive and palm green",
  ("F3F4EA","E3E7D0","4E5E18","23281A"),("12140C","22261A","B9CB6A","ECEFDC")),
 ("الصوم الكبير","Great Lent","Quiet violet of fasting",
  ("F4F1F7","E6DFEE","5B3A86","221A2E"),("110D18","211A2D","C3A6EE","EEE7F7")),
 ("أسبوع الآلام","Holy Week","Black and deep crimson",
  ("F4F1F1","E5DCDC","7A1022","1F1416"),("0E0B0C","1E1719","E2697C","EFE6E7")),
 ("الشهداء","Martyrs","Dusty rose and wine",
  ("FBF1F1","F1DEDE","8E2442","2D171D"),("180D11","2A1A20","EC8FA6","F6E5EA")),
 ("نصف الليل","Midnight","Starlight on deep navy",
  ("EEF0F6","DCE0EE","3B4A8C","161B33"),("070B1A","121A33","A9B8F0","E6E9F7")),
 ("الشمعة","Candlelight","Warm amber flame",
  ("FFF6EA","FBE6C7","9E4A0A","34200F"),("140D06","24180C","F2A54A","F8E9D4")),
 ("تباين عالٍ","High Contrast","Plain black and white, easiest to read",
  ("FFFFFF","EEEEEE","003F9E","000000"),("000000","141414","FFD60A","FFFFFF")),
]
def lum(h):
    c=[int(h[i:i+2],16)/255 for i in (0,2,4)]
    c=[x/12.92 if x<=0.03928 else ((x+0.055)/1.055)**2.4 for x in c]
    return 0.2126*c[0]+0.7152*c[1]+0.0722*c[2]
def con(a,b):
    x,y=sorted([lum(a),lum(b)],reverse=True); return (x+0.05)/(y+0.05)
def mix(h,t,k):
    a=[int(h[i:i+2],16) for i in (0,2,4)]; b=[int(t[i:i+2],16) for i in (0,2,4)]
    return ''.join('%02X'%round(x+(y-x)*k) for x,y in zip(a,b))
themes=[]; notes=[]
for ar,en,idea,L,D in T:
    t={"name_ar":ar,"name_en":en,"idea":idea}
    for mode,(s,c,a,tx) in (("light",L),("dark",D)):
        toward = "000000" if mode=="light" else "FFFFFF"
        a0=a
        while min(con(a,s),con(a,c))<4.5: a=mix(a,toward,0.08)
        if a!=a0: notes.append(f"{en} {mode}: accent {a0} -> {a}")
        assert min(con(tx,s),con(tx,c))>=7, (en,mode)
        t[mode]={"surface":"#"+s,"card":"#"+c,"accent":"#"+a,"text":"#"+tx,
                 "onAccent":"#"+("FFFFFF" if con("FFFFFF",a)>=con("000000",a) else "000000"),
                 "accentContrast":round(min(con(a,s),con(a,c)),1),"textContrast":round(min(con(tx,s),con(tx,c)),1)}
    themes.append(t)
(out/"themes.json").write_text(json.dumps(themes,ensure_ascii=False,indent=2),encoding="utf-8")
print("\n".join(notes) or "all accents pass")
