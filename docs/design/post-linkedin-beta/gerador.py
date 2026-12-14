#!/usr/bin/env python3
"""Post do LinkedIn · beta grátis aberto, 5 vagas (página "14 · Post LinkedIn beta" no FigCraft).

Uso: python3 -I docs/design/post-linkedin-beta/gerador.py
Saída (nesta pasta): post-4x5-1080x1350.svg
O PNG é renderizado com o Chrome (ver renderizar.sh). Só Paleta D e cores de falante da seção 7 de docs/ouvira.md.
ids de gradiente/filtro/clipPath começam com g, f, c e nunca repetem o id de uma camada.
"""
import os
from xml.sax.saxutils import escape

AQUI = os.path.dirname(os.path.abspath(__file__))
NAVY, AZUL, CEU, NEVOA, ARD, BRANCO = "#0E1A2B", "#2459E8", "#CFE0F2", "#F4F7FB", "#4A5A70", "#FFFFFF"
LINHA, CEU2, AZUL_SOFT, OK, OK_SOFT = "#DCE4EE", "#EAF2FB", "#E3ECFD", "#15803D", "#DCFCE7"
F1, F2 = "#0F766E", "#86198F"  # falantes 1 e 2 (nunca azul)
DISPLAY = "Bricolage Grotesque ExtraBold"
UI = "Inter"
W, H = 1080, 1350

# Logo completo (docs/icone/marca/ouvira-logo-d.svg), viewBox 415.37 x 90
LOGO_NOME = ("M151.45 82.33Q141.88 82.33 134.33 77.88Q126.79 73.44 122.39 65.09Q118 56.74 118 45.02Q118 33.25 122.39 24.88Q126.79 16.51 134.33 12.06Q141.88 7.62 151.45 7.62Q160.97 7.62 168.51 12.06Q176.06 16.51 180.43 24.88Q184.8 33.25 184.8 45.02Q184.8 56.79 180.43 65.11Q176.06 73.44 168.51 77.88Q160.97 82.33 151.45 82.33ZM151.45 70.66Q160.33 70.66 166 64.06Q171.66 57.47 171.66 45.02Q171.66 32.52 166 25.91Q160.33 19.29 151.45 19.29Q142.51 19.29 136.8 25.91Q131.09 32.52 131.09 45.02Q131.09 57.42 136.8 64.04Q142.51 70.66 151.45 70.66ZM213.27 82.03Q204.82 82.03 199.69 76.66Q194.56 71.29 194.56 61.48L194.56 26.76L207.26 26.76L207.26 59.52Q207.26 64.99 210.12 68.12Q212.97 71.24 217.95 71.24Q223.03 71.24 226.3 67.97Q229.57 64.7 229.57 58.74L229.57 26.76L242.32 26.76L242.32 81.35L230.26 81.35L230.16 70.41Q225.28 82.03 213.27 82.03ZM269.27 81.35L248.96 26.76L262.53 26.76L272.5 56.45Q273.72 60.06 274.67 63.72Q275.62 67.39 276.55 71.1Q277.43 67.39 278.36 63.72Q279.28 60.06 280.5 56.45L290.42 26.76L303.89 26.76L283.48 81.35ZM310.49 81.35L310.49 26.76L323.18 26.76L323.18 81.35ZM316.83 19.05Q313.81 19.05 311.63 17.02Q309.46 14.99 309.46 12.06Q309.46 9.18 311.63 7.16Q313.81 5.13 316.83 5.13Q319.91 5.13 322.08 7.16Q324.26 9.18 324.26 12.06Q324.26 14.99 322.08 17.02Q319.91 19.05 316.83 19.05ZM334.66 81.35L334.66 26.76L346.96 26.76L346.96 35.89L347.55 35.89Q349.01 31.16 352.68 28.59Q356.34 26.03 361.03 26.03Q363.47 26.03 365.66 26.37L365.66 38.04Q364.88 37.84 363.12 37.62Q361.37 37.41 359.66 37.41Q354.34 37.41 350.85 40.7Q347.35 44 347.35 49.22L347.35 81.35ZM386.66 82.47Q381.49 82.47 377.34 80.59Q373.19 78.71 370.79 75.05Q368.4 71.39 368.4 66.02Q368.4 59.87 371.4 56.47Q374.41 53.08 379.17 51.54Q383.93 50 389.2 49.47Q396.33 48.68 399.5 48.02Q402.68 47.37 402.68 44.53L402.68 44.29Q402.68 40.29 400.24 38.06Q397.8 35.84 393.16 35.84Q388.37 35.84 385.54 37.94Q382.71 40.04 381.73 42.73L369.96 40.33Q372.36 33.11 378.63 29.59Q384.91 26.08 393.11 26.08Q396.97 26.08 400.9 26.98Q404.83 27.88 408.1 30.01Q411.37 32.13 413.37 35.77Q415.37 39.41 415.37 44.88L415.37 81.35L403.22 81.35L403.22 73.83L402.73 73.83Q400.92 77.35 396.97 79.91Q393.01 82.47 386.66 82.47ZM389.93 73.05Q395.79 73.05 399.28 69.68Q402.78 66.31 402.78 61.77L402.78 55.33Q401.9 56.01 399.65 56.52Q397.41 57.03 394.89 57.4Q392.38 57.77 390.72 58.01Q386.42 58.6 383.56 60.35Q380.7 62.11 380.7 65.87Q380.7 69.39 383.29 71.22Q385.88 73.05 389.93 73.05Z")
LOGO_FALA = "M39.6 0.33A45 45 0 0 0 39.6 89.67Z"
LOGO_ESCUTA = "M46.8 0.04A45 45 0 0 1 46.8 89.96L46.8 69.23A24.3 24.3 0 0 0 46.8 20.77Z"

p = []


def t(x, y, s, size, peso=400, cor=NAVY, fam=UI, anchor="start", ls=0, id=None):
    a = f' text-anchor="{anchor}"' if anchor != "start" else ""
    l = f' letter-spacing="{ls}"' if ls else ""
    p.append(f'<text id="{id}" x="{x}" y="{y}" font-family="{fam}" font-size="{size}" font-weight="{peso}" fill="{cor}"{a}{l}>{escape(s)}</text>')


def rect(id, x, y, w, h, r, fill, extra=""):
    p.append(f'<rect id="{id}" x="{x}" y="{y}" width="{w}" height="{h}" rx="{r}" fill="{fill}"{extra}/>')


# fundo: névoa com céu em degradê no topo e nuvens suaves
p.append(f'''<defs>
<linearGradient id="gceu" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="{CEU}"/><stop offset="1" stop-color="{NEVOA}"/></linearGradient>
<filter id="fsombra" x="-10%" y="-10%" width="120%" height="125%"><feDropShadow dx="0" dy="18" stdDeviation="22" flood-color="{NAVY}" flood-opacity="0.16"/></filter>
<clipPath id="cfundo"><rect x="0" y="0" width="{W}" height="{H}"/></clipPath>
</defs>''')
rect("fundo", 0, 0, W, H, 0, NEVOA)
rect("fundo-ceu", 0, 0, W, 760, 0, "url(#gceu)")
p.append(f'<g id="nuvens" clip-path="url(#cfundo)" fill="{BRANCO}" fill-opacity="0.55">'
         '<ellipse id="nuvem-1" cx="930" cy="190" rx="190" ry="46"/><ellipse id="nuvem-2" cx="1010" cy="226" rx="140" ry="38"/>'
         '<ellipse id="nuvem-3" cx="980" cy="560" rx="170" ry="40"/></g>')

# logo
p.append(f'<g id="logo" transform="translate(72 64) scale(0.78)"><path id="logo-fala" d="{LOGO_FALA}" fill="{NAVY}"/>'
         f'<path id="logo-escuta" d="{LOGO_ESCUTA}" fill="{AZUL}"/><path id="logo-nome" d="{LOGO_NOME}" fill="{NAVY}"/></g>')

# selo
rect("selo-fundo", 72, 168, 372, 48, 24, BRANCO, f' stroke="{LINHA}" stroke-width="2"')
p.append(f'<circle id="selo-ponto" cx="102" cy="192" r="8" fill="{AZUL}"/>')
t(122, 199, "BETA GRÁTIS · SEM CARTÃO", 20, 700, NAVY, ls=1.2, id="selo-texto")

# título
t(72, 318, "Beta grátis do", 96, 800, NAVY, DISPLAY, ls=-2, id="titulo-1")
t(72, 418, "Ouvira aberto", 96, 800, NAVY, DISPLAY, ls=-2, id="titulo-2")

# 5 vagas
t(72, 590, "5", 190, 800, AZUL, DISPLAY, ls=-6, id="vagas-numero")
t(216, 590, "vagas", 120, 800, AZUL, DISPLAY, ls=-4, id="vagas-texto")

# descrição
t(72, 664, "Transcrição e resumo de reuniões em português:", 31, 500, ARD, id="desc-1")
t(72, 706, "quem falou o quê, decisões, tarefas e respostas.", 31, 500, ARD, id="desc-2")

# card da reunião pronta
cx, cy, cw, ch = 72, 752, 936, 392
rect("card", cx, cy, cw, ch, 32, BRANCO, f' stroke="{LINHA}" stroke-width="2" filter="url(#fsombra)"')
t(cx + 36, cy + 58, "Reunião de planejamento", 26, 700, NAVY, id="card-titulo")
rect("card-chip", cx + cw - 36 - 112, cy + 30, 112, 38, 19, OK_SOFT)
t(cx + cw - 36 - 56, cy + 56, "Pronta", 20, 700, OK, anchor="middle", id="card-chip-texto")
p.append(f'<line id="card-linha" x1="{cx+36}" y1="{cy+88}" x2="{cx+cw-36}" y2="{cy+88}" stroke="{LINHA}" stroke-width="2"/>')

# esquerda: transcrição
lx = cx + 36
t(lx, cy + 134, "TRANSCRIÇÃO", 17, 700, ARD, ls=1.4, id="tr-rotulo")
def fala(i, y, cor, nome, l1, l2):
    p.append(f'<circle id="fala{i}-ponto" cx="{lx+8}" cy="{y-7}" r="8" fill="{cor}"/>')
    t(lx + 26, y, nome, 22, 700, cor, id=f"fala{i}-nome")
    t(lx, y + 36, l1, 22, 400, NAVY, id=f"fala{i}-l1")
    t(lx, y + 64, l2, 22, 400, NAVY, id=f"fala{i}-l2")
fala(1, cy + 182, F1, "Falante 1", "Fechamos o escopo na sexta.", "Quem cuida do contrato?")
fala(2, cy + 296, F2, "Falante 2", "Eu cuido e envio até terça.", "Aprovamos o orçamento?")

# divisória vertical
p.append(f'<line id="card-divisoria" x1="{cx+456}" y1="{cy+112}" x2="{cx+456}" y2="{cy+ch-32}" stroke="{LINHA}" stroke-width="2"/>')

# direita: resumo e tarefas
rx = cx + 490
t(rx, cy + 134, "RESUMO", 17, 700, ARD, ls=1.4, id="res-rotulo")
t(rx, cy + 172, "Escopo fechado, orçamento", 22, 400, NAVY, id="res-l1")
t(rx, cy + 200, "aprovado e prazos definidos.", 22, 400, NAVY, id="res-l2")
t(rx, cy + 262, "TAREFAS", 17, 700, ARD, ls=1.4, id="tar-rotulo")
for i, (y, txt) in enumerate([(cy + 304, "Enviar contrato · terça"), (cy + 346, "Revisar o orçamento")]):
    rect(f"tar{i}-caixa", rx, y - 22, 28, 28, 8, AZUL_SOFT, f' stroke="{AZUL}" stroke-width="2"')
    t(rx + 44, y, txt, 22, 500, NAVY, id=f"tar{i}-texto")

# CTA
rect("cta-fundo", 72, 1176, 936, 110, 30, NAVY)
t(124, 1224, "Entre na lista de espera", 26, 500, CEU, id="cta-rotulo")
t(124, 1264, "ouvira.matosstudio.tech", 40, 800, BRANCO, DISPLAY, ls=-0.5, id="cta-link")
rect("cta-botao", 776, 1206, 196, 50, 25, AZUL)
t(874, 1240, "Quero uma vaga", 20, 700, BRANCO, anchor="middle", id="cta-botao-texto")

svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}">\n' + "\n".join(p) + "\n</svg>\n")
open(os.path.join(AQUI, "post-4x5-1080x1350.svg"), "w", encoding="utf-8").write(svg)
print("ok")


# ---------------------------------------------------------------- variante 16:9 (X / Twitter), 1600x900
p.clear()
W, H = 1600, 900
p.append(f'''<defs>
<linearGradient id="gceu" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="{CEU}"/><stop offset="1" stop-color="{NEVOA}"/></linearGradient>
<filter id="fsombra" x="-10%" y="-10%" width="120%" height="125%"><feDropShadow dx="0" dy="14" stdDeviation="18" flood-color="{NAVY}" flood-opacity="0.16"/></filter>
<clipPath id="cfundo"><rect x="0" y="0" width="{W}" height="{H}"/></clipPath>
</defs>''')
rect("fundo", 0, 0, W, H, 0, NEVOA)
rect("fundo-ceu", 0, 0, W, 520, 0, "url(#gceu)")
p.append(f'<g id="nuvens" clip-path="url(#cfundo)" fill="{BRANCO}" fill-opacity="0.55">'
         '<ellipse id="nuvem-1" cx="720" cy="120" rx="190" ry="40"/><ellipse id="nuvem-2" cx="800" cy="156" rx="140" ry="32"/>'
         '<ellipse id="nuvem-3" cx="1500" cy="800" rx="170" ry="36"/></g>')
p.append(f'<g id="logo" transform="translate(80 56) scale(0.7)"><path id="logo-fala" d="{LOGO_FALA}" fill="{NAVY}"/>'
         f'<path id="logo-escuta" d="{LOGO_ESCUTA}" fill="{AZUL}"/><path id="logo-nome" d="{LOGO_NOME}" fill="{NAVY}"/></g>')
rect("selo-fundo", 80, 150, 372, 48, 24, BRANCO, f' stroke="{LINHA}" stroke-width="2"')
p.append(f'<circle id="selo-ponto" cx="110" cy="174" r="8" fill="{AZUL}"/>')
t(130, 181, "BETA GRÁTIS · SEM CARTÃO", 20, 700, NAVY, ls=1.2, id="selo-texto")
t(80, 292, "Beta grátis do", 84, 800, NAVY, DISPLAY, ls=-2, id="titulo-1")
t(80, 380, "Ouvira aberto", 84, 800, NAVY, DISPLAY, ls=-2, id="titulo-2")
t(80, 540, "5", 170, 800, AZUL, DISPLAY, ls=-6, id="vagas-numero")
t(210, 540, "vagas", 108, 800, AZUL, DISPLAY, ls=-4, id="vagas-texto")
t(80, 604, "Transcrição e resumo de reuniões em português:", 28, 500, ARD, id="desc-1")
t(80, 642, "quem falou o quê, decisões, tarefas e respostas.", 28, 500, ARD, id="desc-2")

cx, cy, cw, ch = 870, 48, 650, 636
rect("card", cx, cy, cw, ch, 28, BRANCO, f' stroke="{LINHA}" stroke-width="2" filter="url(#fsombra)"')
t(cx + 34, cy + 56, "Reunião de planejamento", 26, 700, NAVY, id="card-titulo")
rect("card-chip", cx + cw - 34 - 112, cy + 28, 112, 38, 19, OK_SOFT)
t(cx + cw - 34 - 56, cy + 54, "Pronta", 20, 700, OK, anchor="middle", id="card-chip-texto")
p.append(f'<line id="card-linha" x1="{cx+34}" y1="{cy+86}" x2="{cx+cw-34}" y2="{cy+86}" stroke="{LINHA}" stroke-width="2"/>')
lx = cx + 34
t(lx, cy + 126, "TRANSCRIÇÃO", 17, 700, ARD, ls=1.4, id="tr-rotulo")
fala(1, cy + 166, F1, "Falante 1", "Fechamos o escopo na sexta.", "Quem cuida do contrato?")
fala(2, cy + 266, F2, "Falante 2", "Eu cuido e envio até terça.", "Aprovamos o orçamento?")
p.append(f'<line id="card-linha2" x1="{cx+34}" y1="{cy+356}" x2="{cx+cw-34}" y2="{cy+356}" stroke="{LINHA}" stroke-width="2"/>')
t(lx, cy + 396, "RESUMO", 17, 700, ARD, ls=1.4, id="res-rotulo")
t(lx, cy + 432, "Escopo fechado, orçamento aprovado e prazos definidos.", 22, 400, NAVY, id="res-l1")
t(lx, cy + 488, "TAREFAS", 17, 700, ARD, ls=1.4, id="tar-rotulo")
for i, (y, txt) in enumerate([(cy + 534, "Enviar contrato · terça"), (cy + 582, "Revisar o orçamento")]):
    rect(f"tar{i}-caixa", lx, y - 22, 28, 28, 8, AZUL_SOFT, f' stroke="{AZUL}" stroke-width="2"')
    t(lx + 44, y, txt, 22, 500, NAVY, id=f"tar{i}-texto")

rect("cta-fundo", 80, 718, 1440, 118, 30, NAVY)
t(128, 768, "Entre na lista de espera", 26, 500, CEU, id="cta-rotulo")
t(128, 814, "ouvira.matosstudio.tech", 46, 800, BRANCO, DISPLAY, ls=-0.5, id="cta-link")
rect("cta-botao", 1264, 749, 216, 56, 28, AZUL)
t(1372, 784, "Quero uma vaga", 22, 700, BRANCO, anchor="middle", id="cta-botao-texto")

svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}">\n' + "\n".join(p) + "\n</svg>\n")
open(os.path.join(AQUI, "post-16x9-1600x900.svg"), "w", encoding="utf-8").write(svg)
print("ok 16x9")
