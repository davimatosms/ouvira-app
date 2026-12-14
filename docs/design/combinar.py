"""Junta as telas (SVGs) de uma feature num quadro só, lado a lado e rotuladas, para colar numa página do FigCraft.

Uso: python3 -I docs/design/combinar.py <pasta> "<Título>" [colunas]
Saída: <pasta>/quadro.svg

Cada tela vira um <svg> aninhado (o FigCraft importa como quadro) com os ids prefixados, para não colidirem.
Ids de gradiente, filtro e clipPath continuam começando com g, f ou c (gBotao vira gT0Botao).
"""
import os
import re
import sys

pasta, titulo = sys.argv[1], sys.argv[2]
colunas = int(sys.argv[3]) if len(sys.argv) > 3 else 4
arquivos = sorted(f for f in os.listdir(pasta) if f.endswith(".svg") and f != "quadro.svg")

GAP, PAD, ROT, TOPO = 80, 120, 56, 200
telas = []
for i, nome in enumerate(arquivos):
    s = open(os.path.join(pasta, nome), encoding="utf-8").read()
    tag = re.search(r"<svg\b[^>]*>", s)
    w = float(re.search(r'\bwidth="([\d.]+)', tag.group(0)).group(1))
    h = float(re.search(r'\bheight="([\d.]+)', tag.group(0)).group(1))
    vb = re.search(r'viewBox="([^"]+)"', tag.group(0))
    vb = vb.group(1) if vb else f"0 0 {w:g} {h:g}"
    corpo = s[tag.end():s.rfind("</svg>")]
    p = f"t{i}-"
    # Gradiente, filtro e clipPath mantêm a letra g, f ou c na frente (regra do FigCraft no CLAUDE.md):
    # gBotao vira gT0Botao; as outras camadas ganham o prefixo t0-.
    defs = set(re.findall(r'<(?:linearGradient|radialGradient|filter|clipPath)\b[^>]*\bid="([^"]+)"', corpo))
    novo = lambda x: f"{x[0]}T{i}{x[1:]}" if x in defs and x[0] in "gfc" else p + x
    corpo = re.sub(r'\bid="([^"]+)"', lambda m: f'id="{novo(m.group(1))}"', corpo)
    corpo = re.sub(r"url\(#([^)]+)\)", lambda m: f"url(#{novo(m.group(1))})", corpo)
    corpo = re.sub(r'(xlink:href|href)="#([^"]+)"', lambda m: f'{m.group(1)}="#{novo(m.group(2))}"', corpo)
    telas.append((nome[:-4], w, h, vb, corpo))

# grade: colunas com largura da tela mais larga da coluna, linhas com a altura da mais alta
linhas = [telas[i:i + colunas] for i in range(0, len(telas), colunas)]
larg_col = [max((l[c][1] for l in linhas if c < len(l)), default=0) for c in range(colunas)]
W = PAD * 2 + sum(larg_col) + GAP * (colunas - 1)
partes, y = [], TOPO
for linha in linhas:
    alt = max(t[2] for t in linha)
    x = PAD
    for c, (nome, w, h, vb, corpo) in enumerate(linha):
        partes.append(f'<text id="rotulo-{nome}" x="{x}" y="{y + 32}" font-family="Inter, Helvetica, sans-serif" '
                      f'font-size="28" font-weight="600" fill="#4A5A70">{nome}</text>')
        partes.append(f'<svg id="{nome}" x="{x}" y="{y + ROT}" width="{w:g}" height="{h:g}" viewBox="{vb}">{corpo}</svg>')
        x += larg_col[c] + GAP
    y += ROT + alt + GAP
H = y + PAD - GAP

svg = (f'<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink" '
       f'width="{W:g}" height="{H:g}" viewBox="0 0 {W:g} {H:g}">\n'
       f'<rect id="quadro-fundo" width="{W:g}" height="{H:g}" fill="#E8EEF5"/>\n'
       f'<text id="quadro-titulo" x="{PAD}" y="130" font-family="Inter, Helvetica, sans-serif" font-size="64" '
       f'font-weight="800" fill="#0E1A2B" letter-spacing="-1.5">{titulo}</text>\n'
       + "\n".join(partes) + "\n</svg>\n")
saida = os.path.join(pasta, "quadro.svg")
open(saida, "w", encoding="utf-8").write(svg)
print(saida, f"{W:g}x{H:g}", len(telas), "telas")
