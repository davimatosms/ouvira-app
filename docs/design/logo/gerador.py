"""Gera o logo plano da Ouvira (lobo-guará correndo) e a página "09 · Logo" do FigCraft.

Uso: python3 -I docs/design/logo/gerador.py
Saída: docs/design/logo/logo.svg (quadro) e docs/icone/ouvira-logo-{preto,terracota}.svg
Estilo: silhueta sólida de uma cor, sem 3D, gradiente ou sombra.
"""
import os

AQUI = os.path.dirname(os.path.abspath(__file__))
ICONE = os.path.join(AQUI, "..", "..", "icone")
PRETO, TERRA, CLARO = "#1C1917", "#C2410C", "#FAF7F2"

# Um único path com curvas Bézier e pontas afiadas. Caixa do desenho: x 10..238, y -14..140;
# lobo() desloca para a origem, então a caixa vira LARG x ALT.
LOBO = (
    "M10 38 C32 32 54 42 70 54 C98 56 122 46 144 42 C156 40 162 34 165 26 "
    "C159 12 158 0 160 -14 C170 -2 177 10 180 22 C181 8 185 -4 191 -14 C196 0 197 14 195 27 "
    "C201 29 206 31 210 34 C218 39 227 43 237 47 C228 51 216 53 204 54 "
    "C192 55 182 62 178 72 "
    "C192 82 205 98 212 114 C216 120 224 124 234 126 C222 128 214 126 207 120 C198 102 186 88 168 83 "
    "C174 98 182 114 186 128 C190 134 198 136 206 138 C194 140 186 138 180 132 C174 116 166 100 158 85 "
    "C140 79 124 74 110 73 "
    "C112 86 106 96 96 102 C86 108 76 114 68 120 C62 126 54 132 46 136 C40 138 34 138 26 138 "
    "C34 134 40 132 44 129 C52 123 57 116 62 112 C72 104 80 98 84 92 "
    "C76 100 66 106 56 110 C46 114 38 118 30 120 C24 122 18 122 10 121 "
    "C18 117 24 115 28 113 C38 109 48 104 54 100 C62 94 64 84 64 74 "
    "C46 70 26 58 10 38 Z "
    "M205 38 a2.6 2.6 0 1 0 0.01 0 Z"
)
LARG, ALT = 228, 154


def lobo(id_, x, y, s, cor, fundo=None):
    return (f'<g id="{id_}" transform="translate({x} {y}) scale({s}) translate(-10 14)">'
            f'<path id="{id_}-silhueta" d="{LOBO}" fill="{cor}" fill-rule="evenodd"/></g>')


def icone(id_, x, y, lado, fundo, cor):
    s = lado * 0.74 / LARG  # o lobo ocupa ~74% da largura
    ox = x + (lado - LARG * s) / 2
    oy = y + (lado - ALT * s) / 2
    return (f'<g id="{id_}"><rect id="{id_}-fundo" x="{x}" y="{y}" width="{lado}" height="{lado}" '
            f'rx="{lado * 0.23:.1f}" fill="{fundo}"' + (' stroke="#E2DCD2" stroke-width="2"' if fundo == CLARO else '') + '/>' + lobo(id_ + "-lobo", ox, oy, s, cor, fundo) + "</g>")


FONTE = 'font-family="Inter, Helvetica Neue, Arial, sans-serif" font-weight="600" letter-spacing="-4"'


def logotipo(id_, x, y, cor, fundo, s=1.0):
    return (f'<g id="{id_}">' + lobo(id_ + "-lobo", x, y, s, cor, fundo) +
            f'<text id="{id_}-nome" x="{x + 250 * s:.0f}" y="{y + 128 * s:.0f}" {FONTE} '
            f'font-size="{104 * s:.0f}" fill="{cor}">Ouvira</text></g>')


def texto(id_, x, y, s, tam, peso=400, cor="#57534E"):
    return (f'<text id="{id_}" x="{x}" y="{y}" font-family="Inter, Helvetica, sans-serif" '
            f'font-size="{tam}" font-weight="{peso}" fill="{cor}">{s}</text>')


W, H = 1440, 1640
q = [f'<rect id="fundo" width="{W}" height="{H}" fill="#EFEAE2"/>',
     texto("titulo", 96, 120, "Ouvira · Logo", 52, 800, PRETO),
     texto("subtitulo", 96, 160, "Lobo-guará correndo, silhueta plana de uma cor. As orelhas grandes contam o que o app faz: ouvir.", 20),
     # versão preta
     f'<rect id="painel-preto" x="96" y="210" width="1248" height="380" rx="24" fill="{CLARO}"/>',
     logotipo("logo-preto", 388, 308, PRETO, CLARO, 1.2),
     texto("rotulo-preto", 128, 562, "Preta · #1C1917 sobre #FAF7F2", 16),
     # versão terracota
     f'<rect id="painel-terracota" x="96" y="620" width="1248" height="380" rx="24" fill="{CLARO}"/>',
     logotipo("logo-terracota", 388, 718, TERRA, CLARO, 1.2),
     texto("rotulo-terracota", 128, 972, "Terracota · #C2410C sobre #FAF7F2", 16),
     # ícones de app
     f'<rect id="painel-icones" x="96" y="1030" width="1248" height="520" rx="24" fill="{CLARO}"/>',
     icone("icone-preto", 160, 1100, 240, CLARO, PRETO),
     icone("icone-preto-invertido", 440, 1100, 240, PRETO, CLARO),
     icone("icone-terracota", 720, 1100, 240, CLARO, TERRA),
     icone("icone-terracota-invertido", 1000, 1100, 240, TERRA, CLARO),
     texto("rotulo-icones", 128, 1520, "Ícone de app · tamanhos de teste: 64, 48, 32 e 16 px", 16)]
x = 560
for lado in (64, 48, 32, 16):
    q.append(icone(f"icone-{lado}", x, 1420 - lado, lado, PRETO, CLARO))
    q.append(icone(f"icone-{lado}-terracota", x, 1436, lado, TERRA, CLARO))
    x += lado + 40
svg = f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {W} {H}" width="{W}" height="{H}">' + "".join(q) + "</svg>"
open(os.path.join(AQUI, "logo.svg"), "w").write(svg)


def solo(nome, cor):
    s = f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 600 180" width="600" height="180">{logotipo("logo", 12, 13, cor, CLARO)}</svg>'
    open(os.path.join(ICONE, f"ouvira-logo-{nome}.svg"), "w").write(s)
    s = f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" width="512" height="512">{icone("icone", 0, 0, 512, CLARO, cor)}</svg>'
    open(os.path.join(ICONE, f"ouvira-icone-plano-{nome}.svg"), "w").write(s)


solo("preto", PRETO)
solo("terracota", TERRA)
print("ok")
