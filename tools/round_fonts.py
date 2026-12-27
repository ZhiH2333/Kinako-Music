"""Run from repository root with fonttools and Chiron GoRound TC v1.012 static TTFs.
Pass the paths to 400R.ttf and 700B.ttf in that order. OFL retained in app assets.
"""
from pathlib import Path
import sys
from fontTools import subset
from fontTools.ttLib import TTFont

main = Path("app/src/main")
ui = set("".join(p.read_text() for p in main.rglob("*") if p.suffix in (".kt", ".xml")))
ui.update("嘅喺嘢唔咗啲佢哋嚟嘆攞咁啱嗰揀聽緊㗎喎畀睇返喇愛樂歌詞简体繁體廣東話潮汐来信遠岸遠方之間")
for a, b in ((32,127), (160,384), (0x2000,0x2070), (0x3000,0x3040), (0xff01,0xff60)):
    ui.update(map(chr, range(a,b)))
for enc, first, last in [('gb2312',0xb0a1,0xf7fe), ('big5',0xa440,0xc67e)]:
    for code in range(first,last+1):
        try:
            ui.update(code.to_bytes(2,'big').decode(enc))
        except UnicodeDecodeError:
            pass
assert len(sys.argv)==3
for src, style, suffix in zip(sys.argv[1:], ('Regular','Bold'), ('_regular','')):
    font = TTFont(src)
    options = subset.Options()
    options.name_IDs += [13,14]
    options.hinting = False
    options.layout_features = ['kern','liga','mark','mkmk']
    sub = subset.Subsetter(options=options)
    sub.populate(text=''.join(sorted(ui)))
    sub.subset(font)
    for n in font['name'].names:
        names = {1:'Kinako Round',3:'Kinako Round '+style+' UI',4:'Kinako Round '+style,6:'KinakoRound-'+style,16:'Kinako Round'}
        if n.nameID in names:
            n.string=names[n.nameID].encode(n.getEncoding())
    dest = main / ('res/font/kinako_round'+suffix+'.ttf')
    font.save(dest)
    print(style,len(font.getBestCmap()),dest.stat().st_size)
