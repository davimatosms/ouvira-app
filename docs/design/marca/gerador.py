"""Gera o quadro da marca da Ouvira (página "00 · Marca" no FigCraft).

Uso: python3 -I docs/design/marca/gerador.py
Saída: docs/design/marca/marca.svg
"""
import os
import re

RAIZ = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
MARCA = os.path.join(RAIZ, "icone", "marca")


def svg_inline(nome, id_, x, y, w, h):
    """Insere um SVG de icone/marca/ inline (so paths), com ids unicos."""
    with open(os.path.join(MARCA, nome)) as f:
        s = f.read()
    vb = [float(v) for v in re.search(r'viewBox="([^"]+)"', s).group(1).split()]
    corpo = re.search(r"<svg[^>]*>(.*)</svg>", s, re.S).group(1)
    corpo = re.sub(r' id="[^"]*"', "", corpo)
    corpo = corpo.replace("<g>", "").replace("</g>", "")
    k = min(w / vb[2], h / vb[3])
    dx = x + (w - vb[2] * k) / 2
    dy = y + (h - vb[3] * k) / 2
    return f'<g id="{id_}" transform="translate({dx:.2f} {dy:.2f}) scale({k:.5f})">{corpo}</g>'


W, H = 1440, 1500
FONTE = 'font-family="Inter, Helvetica, sans-serif"'
partes = []
add = partes.append


def texto(id_, x, y, s, tam=16, peso=400, cor="#1C1917", extra=""):
    add(f'<text id="{id_}" x="{x}" y="{y}" {FONTE} font-size="{tam}" font-weight="{peso}" fill="{cor}" {extra}>{s}</text>')


add(f'<rect id="fundo" width="{W}" height="{H}" fill="#FAF7F2"/>')
texto("titulo", 96, 130, "Ouvira · Marca", 56, 800, extra='letter-spacing="-1.5"')
texto("subtitulo", 96, 172, "Símbolo \"Fala e escuta\", logo, ícone de app, cores e uso. Fonte da verdade: docs/ouvira.md, seção 7.", 20, 400, "#57534E")

# Simbolo
add('<g id="simbolo-principal">')
add('<rect id="simbolo-card" x="96" y="230" width="560" height="560" rx="40" fill="#FFFFFF" stroke="#E7E1D8" stroke-width="2"/>')
add(svg_inline("ouvira-simbolo-terracota.svg", "simbolo", 186, 320, 380, 380))
add("</g>")
texto("simbolo-legenda", 96, 830, "Fala e escuta: metade cheia (quem fala)", 18, 400, "#57534E")
texto("simbolo-legenda-2", 96, 858, "e metade em anel aberto (quem escuta).", 18, 400, "#57534E")

# Logotipo
add('<g id="logo-com-nome">')
add('<rect id="assinatura-card" x="720" y="230" width="624" height="200" rx="32" fill="#FFFFFF" stroke="#E7E1D8" stroke-width="2"/>')
add(svg_inline("ouvira-logo-terracota.svg", "logo-terracota", 768, 280, 528, 100))
add("</g>")
add('<g id="logo-fundo-escuro">')
add('<rect id="assinatura-escura" x="720" y="456" width="624" height="200" rx="32" fill="#1C1917"/>')
add(svg_inline("ouvira-logo-branco.svg", "logo-branco", 768, 506, 528, 100))
add("</g>")

# Icones de app
texto("icones-titulo", 720, 712, "Ícone de app", 22, 700)
for i, (arq, rot) in enumerate([("terracota", "Terracota"), ("claro", "Clara"), ("escuro", "Escura")]):
    ix = 720 + i * 152
    if arq == "claro":
        add(f'<rect id="app-icone-claro-borda" x="{ix + 1}" y="729" width="118" height="118" rx="27" fill="none" stroke="#E7E1D8" stroke-width="2"/>')
    add(svg_inline(f"ouvira-app-icone-{arq}.svg", f"app-icone-{arq}", ix, 728, 120, 120))
    texto(f"app-icone-{arq}-rotulo", ix, 872, rot, 14, 400, "#57534E")

# Tamanhos pequenos
texto("tamanhos-titulo", 1176, 712, "Favicon", 22, 700)
add(svg_inline("favicon.svg", "favicon-32", 1176, 760, 32, 32))
texto("favicon-32-rotulo", 1176, 872, "32 px", 14, 400, "#57534E")
add(svg_inline("favicon-16.svg", "favicon-16", 1240, 768, 16, 16))
texto("favicon-16-rotulo", 1240, 872, "16 px", 14, 400, "#57534E")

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
    "✓ Arquivos em docs/icone/marca/ (regerar: docs/design/logo-abstrato/gerador.py --marca).",
    "✓ Em 32 e 16 px use as variantes de favicon (fresta de 2 px).",
    "✕ Não distorcer, girar, mudar a fresta nem usar sobre fundos com muita textura.",
]
for i, r in enumerate(regras):
    texto(f"regra-{i + 1}", 96, 1330 + i * 34, r, 18, 400, "#1C1917" if r.startswith("✓") else "#9A3412")

svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}">\n'
       + "\n".join(partes) + "\n</svg>\n")
saida = os.path.join(os.path.dirname(__file__), "marca.svg")
with open(saida, "w") as f:
    f.write(svg)
print(saida)
