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


W, H = 1440, 1720
FONTE = 'font-family="Inter, Helvetica, sans-serif"'
TITULO = 'font-family="Bricolage Grotesque, Inter, Helvetica, sans-serif"'
NAVY, AZUL, NEVOA, ARDOSIA, LINHA = "#0E1A2B", "#2459E8", "#F4F7FB", "#4A5A70", "#DCE4EE"
partes = []
add = partes.append


def texto(id_, x, y, s, tam=16, peso=400, cor=NAVY, extra="", fonte=FONTE):
    add(f'<text id="{id_}" x="{x}" y="{y}" {fonte} font-size="{tam}" font-weight="{peso}" fill="{cor}" {extra}>{s}</text>')


add(f'<rect id="fundo" width="{W}" height="{H}" fill="{NEVOA}"/>')
texto("titulo", 96, 130, "Ouvira · Marca", 56, 800, extra='letter-spacing="-2"', fonte=TITULO)
texto("subtitulo", 96, 172, "Paleta D (navy, azul vivo, céu, névoa, ardósia e branco). Símbolo, logo, ícones, cores e uso. Fonte: docs/ouvira.md, seção 7.", 20, 400, ARDOSIA)

# Simbolo
add('<g id="simbolo-principal">')
add(f'<rect id="simbolo-card" x="96" y="230" width="560" height="560" rx="40" fill="#FFFFFF" stroke="{LINHA}" stroke-width="2"/>')
add(svg_inline("ouvira-simbolo-d.svg", "simbolo", 186, 320, 380, 380))
add("</g>")
texto("simbolo-legenda", 96, 830, "Fala e escuta: metade cheia em navy (quem fala)", 18, 400, ARDOSIA)
texto("simbolo-legenda-2", 96, 858, "e anel aberto em azul vivo (quem escuta).", 18, 400, ARDOSIA)

# Logotipo
add('<g id="logo-com-nome">')
add(f'<rect id="assinatura-card" x="720" y="230" width="624" height="200" rx="32" fill="#FFFFFF" stroke="{LINHA}" stroke-width="2"/>')
add(svg_inline("ouvira-logo-d.svg", "logo-navy-azul", 768, 280, 528, 100))
add("</g>")
add('<g id="logo-fundo-escuro">')
add(f'<rect id="assinatura-escura" x="720" y="456" width="624" height="200" rx="32" fill="{NAVY}"/>')
add(svg_inline("ouvira-logo-d-branco.svg", "logo-branco", 768, 506, 528, 100))
add("</g>")

# Icones de app
texto("icones-titulo", 720, 712, "Ícone de app", 22, 700)
for i, (arq, rot) in enumerate([("d", "Navy (oficial)"), ("d-claro", "Clara")]):
    ix = 720 + i * 152
    if arq == "d-claro":
        add(f'<rect id="app-icone-claro-borda" x="{ix + 1}" y="729" width="118" height="118" rx="27" fill="none" stroke="{LINHA}" stroke-width="2"/>')
    add(svg_inline(f"ouvira-app-icone-{arq}.svg", f"app-icone-{arq}", ix, 728, 120, 120))
    texto(f"app-icone-{arq}-rotulo", ix, 872, rot, 14, 400, ARDOSIA)

# Tamanhos pequenos
texto("tamanhos-titulo", 1100, 712, "Favicon", 22, 700)
add(svg_inline("favicon-d.svg", "favicon-32", 1100, 760, 32, 32))
texto("favicon-32-rotulo", 1100, 872, "32 px", 14, 400, ARDOSIA)
add(svg_inline("favicon-16-d.svg", "favicon-16", 1164, 768, 16, 16))
texto("favicon-16-rotulo", 1164, 872, "16 px", 14, 400, ARDOSIA)
add(f'<rect id="favicon-escuro-fundo" x="1220" y="752" width="64" height="48" rx="10" fill="#202124"/>')
add(svg_inline("favicon-d.svg", "favicon-escuro", 1236, 760, 32, 32).replace(f'fill="{NAVY}"', 'fill="#FFFFFF"', 1))
texto("favicon-escuro-rotulo", 1220, 872, "Aba escura", 14, 400, ARDOSIA)

# Paleta
texto("paleta-titulo", 96, 930, "Cores", 22, 700)
cores = [("Navy · texto", "#0E1A2B"), ("Azul vivo · ação", "#2459E8"), ("Azul · hover", "#1D4ED0"), ("Céu", "#CFE0F2"),
         ("Névoa · fundo", "#F4F7FB"), ("Ardósia · texto 2", "#4A5A70"), ("Linha", "#DCE4EE"), ("Branco", "#FFFFFF")]
for i, (nome, hexa) in enumerate(cores):
    cx = 96 + i * 156
    add(f'<rect id="cor-{i + 1}" x="{cx}" y="956" width="132" height="96" rx="16" fill="{hexa}" stroke="{LINHA}" stroke-width="2"/>')
    texto(f"cor-{i + 1}-nome", cx, 1080, nome, 14, 600)
    texto(f"cor-{i + 1}-hex", cx, 1100, hexa, 14, 400, ARDOSIA)

texto("estados-titulo", 96, 1160, "Estados (texto sobre o fundo suave passa AA)", 22, 700)
estados = [("Pronta", "#15803D", "#DCFCE7", "4,6:1"), ("Processando", "#B45309", "#FEF3C7", "4,5:1"),
           ("Falhou", "#B91C1C", "#FEE2E2", "5,3:1"), ("Na fila", "#4A5A70", "#E8EEF5", "6,0:1")]
for i, (nome, cor, bg, cr) in enumerate(estados):
    cx = 96 + i * 220
    add(f'<rect id="estado-{i + 1}" x="{cx}" y="1184" width="132" height="32" rx="16" fill="{bg}"/>')
    texto(f"estado-{i + 1}-nome", cx + 66, 1205, nome, 14, 600, cor, 'text-anchor="middle"')
    texto(f"estado-{i + 1}-contraste", cx + 144, 1205, cr, 14, 400, ARDOSIA)

texto("falantes-titulo", 96, 1280, "Cores dos falantes (distintas entre si e do azul de ação; ≥ 4,9:1 no branco)", 22, 700)
for i, hexa in enumerate(["#0F766E", "#86198F", "#A16207", "#C2410C", "#4D7C0F", "#BE185D"]):
    cx = 96 + i * 196
    add(f'<circle id="falante-{i + 1}" cx="{cx + 24}" cy="1330" r="24" fill="{hexa}"/>')
    texto(f"falante-{i + 1}-rotulo", cx + 60, 1326, f"Falante {i + 1}", 16, 600, hexa)
    texto(f"falante-{i + 1}-hex", cx + 60, 1346, hexa, 13, 400, ARDOSIA)

# Regras de uso
texto("regras-titulo", 96, 1420, "Uso", 22, 700)
regras = [
    "✓ Fundo névoa (#F4F7FB), branco ou navy (#0E1A2B); deixe respiro em volta do ícone.",
    "✓ Títulos de tela em Bricolage Grotesque 800; texto corrido e interface em Inter.",
    "✓ Arquivos em docs/icone/marca/*-d.svg (regerar: python3 -I docs/icone/gerador/icones_d.py).",
    "✓ Em 32 e 16 px use as variantes de favicon (fresta maior). Em abas escuras a fala vira branca.",
    "✕ Não usar o azul de ação como cor de falante, nem distorcer, girar ou mudar a fresta.",
]
for i, r in enumerate(regras):
    texto(f"regra-{i + 1}", 96, 1460 + i * 34, r, 18, 400, NAVY if r.startswith("✓") else "#B91C1C")

svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}">\n'
       + "\n".join(partes) + "\n</svg>\n")
saida = os.path.join(os.path.dirname(__file__), "marca.svg")
with open(saida, "w") as f:
    f.write(svg)
print(saida)
