"""Gera a instância estática Bricolage Grotesque ExtraBold (wght 800, opsz 96) a partir da fonte variável.
Uso (precisa de fonttools, só para este passo): python3 instanciar.py "BricolageGrotesque[opsz,wdth,wght].ttf" saida.ttf
"""
import sys
from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont
f = TTFont(sys.argv[1])
print([ (a.axisTag,a.minValue,a.defaultValue,a.maxValue) for a in f["fvar"].axes])
inst = instantiateVariableFont(f, {"wght": 800, "opsz": 96, "wdth": 100}, updateFontNames=False)
fam = "Bricolage Grotesque ExtraBold"
n = inst["name"]
for rec in list(n.names):
    if rec.nameID in (1,2,3,4,6,16,17,21,22,25): n.removeNames(nameID=rec.nameID)
for pid,eid,lid in ((3,1,0x409),(1,0,0)):
    n.setName(fam,1,pid,eid,lid); n.setName("ExtraBold",2,pid,eid,lid)
    n.setName(fam+" ExtraBold",3,pid,eid,lid); n.setName(fam,4,pid,eid,lid)
    n.setName("BricolageGrotesque-ExtraBoldStatic",6,pid,eid,lid)
inst["OS/2"].usWeightClass = 800
inst["OS/2"].fsSelection = (inst["OS/2"].fsSelection & ~0b1100001) | 0
inst["head"].macStyle = 0
inst.save(sys.argv[2])
