"""Gera o quadro da marca da Ouvira (página "00 · Marca" no FigCraft).

Uso: python3 -I docs/design/marca/gerador.py
Saída: docs/design/marca/marca.svg
"""
import base64
import os

RAIZ = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
EXP = os.path.join(RAIZ, "icone", "exportado")


def b64(nome):
    with open(os.path.join(EXP, nome), "rb") as f:
        return "data:image/png;base64," + base64.b64encode(f.read()).decode()


W, H = 1440, 1500
FONTE = 'font-family="Inter, Helvetica, sans-serif"'
partes = []
add = partes.append


def texto(id_, x, y, s, tam=16, peso=400, cor="#1C1917", extra=""):
    add(f'<text id="{id_}" x="{x}" y="{y}" {FONTE} font-size="{tam}" font-weight="{peso}" fill="{cor}" {extra}>{s}</text>')


add(f'<rect id="fundo" width="{W}" height="{H}" fill="#FAF7F2"/>')
texto("titulo", 96, 130, "Ouvira · Marca", 56, 800, extra='letter-spacing="-1.5"')
texto("subtitulo", 96, 172, "Mascote, logo, cores e uso. Fonte da verdade: docs/ouvira.md, seção 7.", 20, 400, "#57534E")

# Logo principal
add('<g id="logo-principal">')
add('<rect id="logo-card" x="96" y="230" width="560" height="560" rx="40" fill="#FFFFFF" stroke="#E7E1D8" stroke-width="2"/>')
add(f'<image id="logo" x="156" y="290" width="440" height="440" href="{b64("icon-512.png")}"/>')
add("</g>")
texto("logo-legenda", 96, 830, "Lobo-guará: brasileiro, orelhas enormes (escuta tudo), já nas cores da marca.", 18, 400, "#57534E")

# Logo com nome
add('<g id="logo-com-nome">')
add('<rect id="assinatura-card" x="720" y="230" width="624" height="200" rx="32" fill="#FFFFFF" stroke="#E7E1D8" stroke-width="2"/>')
add(f'<image id="assinatura-icone" x="768" y="270" width="120" height="120" href="{b64("icon-128.png")}"/>')
texto("assinatura-nome", 912, 352, "Ouvira", 72, 800, extra='letter-spacing="-2"')
add("</g>")
add('<g id="logo-fundo-escuro">')
add('<rect id="assinatura-escura" x="720" y="456" width="624" height="200" rx="32" fill="#1C1917"/>')
add(f'<image id="assinatura-icone-escuro" x="768" y="496" width="120" height="120" href="{b64("icon-128.png")}"/>')
texto("assinatura-nome-escuro", 912, 578, "Ouvira", 72, 800, "#FAF7F2", 'letter-spacing="-2"')
add("</g>")

# Tamanhos
texto("tamanhos-titulo", 720, 712, "Tamanhos", 22, 700)
x = 720
for tam, arq in [(128, "icon-128.png"), (64, "icon-128.png"), (48, "icon-48.png"), (32, "icon-32.png"), (16, "icon-16.png")]:
    add(f'<image id="tamanho-{tam}" x="{x}" y="{740 + (128 - tam)}" width="{tam}" height="{tam}" href="{b64(arq)}"/>')
    texto(f"tamanho-{tam}-rotulo", x, 900, f"{tam} px", 14, 400, "#57534E")
    x += tam + 48

# Paleta
texto("paleta-titulo", 96, 930, "Cores", 22, 700)
cores = [("Primária", "#C2410C"), ("Primária escura", "#9A3412"), ("Fundo", "#FAF7F2"), ("Superfície", "#FFFFFF"),
         ("Texto", "#1C1917"), ("Texto secundário", "#57534E"), ("Borda", "#E7E1D8"), ("Sucesso", "#15803D")]
for i, (nome, hexa) in enumerate(cores):
    cx = 96 + i * 156
    add(f'<rect id="cor-{i + 1}" x="{cx}" y="956" width="132" height="96" rx="16" fill="{hexa}" stroke="#E7E1D8" stroke-width="2"/>')
    texto(f"cor-{i + 1}-nome", cx, 1080, nome, 14, 600)
    texto(f"cor-{i + 1}-hex", cx, 1100, hexa, 14, 400, "#57534E")

texto("falantes-titulo", 96, 1160, "Cores dos falantes", 22, 700)
for i, hexa in enumerate(["#C2410C", "#0F766E", "#7C3AED", "#B45309", "#2563EB", "#BE185D"]):
    cx = 96 + i * 156
    add(f'<circle id="falante-{i + 1}" cx="{cx + 24}" cy="1210" r="24" fill="{hexa}"/>')
    texto(f"falante-{i + 1}-rotulo", cx + 60, 1216, f"Falante {i + 1}", 16, 600, hexa)

# Regras de uso
texto("regras-titulo", 96, 1290, "Uso", 22, 700)
regras = [
    "✓ Fundo claro (#FAF7F2) ou escuro (#1C1917); deixe respiro em volta do ícone.",
    "✓ Favicon e extensão: arquivos em docs/icone/exportado/ (16 a 512 px, maskable e apple-touch).",
    "✕ Não distorcer, girar, recolorir o guará nem colocar sobre fundos com muita textura.",
    "✕ O mascote aparece no máximo 2 vezes por tela (ex.: hero e CTA final, ou estados vazios).",
]
for i, r in enumerate(regras):
    texto(f"regra-{i + 1}", 96, 1330 + i * 34, r, 18, 400, "#1C1917" if r.startswith("✓") else "#9A3412")

svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}">\n'
       + "\n".join(partes) + "\n</svg>\n")
saida = os.path.join(os.path.dirname(__file__), "marca.svg")
with open(saida, "w") as f:
    f.write(svg)
print(saida)
