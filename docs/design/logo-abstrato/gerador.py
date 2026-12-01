"""Gera o quadro de conceitos de logo abstrato da Ouvira (página "09 · Logo" no FigCraft).

Uso: python3 -I docs/design/logo-abstrato/gerador.py [--marca] [--teste PASTA]
Saída: docs/design/logo-abstrato/logo.svg (conceitos) e marca-final.svg (marca escolhida).
Com --marca, grava os SVGs finais em docs/icone/marca/.
Os PNGs de lá saem do FigCraft (file.export com size), importando os SVGs: o qlmanage
preenche o fundo de branco e perde a transparência dos cantos do squircle.
Com --teste, grava também um SVG quadrado por conceito em PASTA (para conferir no qlmanage).

Cada símbolo é desenhado numa caixa de 100 x 100 unidades e só usa paths sólidos, numa cor.
"""
import math
import os
import re
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
PRETO, TERRA, FUNDO = "#1C1917", "#C2410C", "#FAF7F2"
CINZA, BORDA, BRANCO = "#57534E", "#E7E1D8", "#FFFFFF"
FONTE = 'font-family="Inter, Helvetica, sans-serif"'


# ---------------------------------------------------------------- geometria
# Um símbolo é uma lista de "subpaths"; cada subpath é uma lista de comandos em
# coordenadas da caixa 100x100: ("M", x, y), ("L", x, y), ("A", r, grande, sentido, x, y), ("Z",).

def pol(r, ang, cx=50.0, cy=50.0):
    a = math.radians(ang)
    return cx + r * math.cos(a), cy + r * math.sin(a)


def circulo(cx, cy, r, horario=True):
    s = 1 if horario else 0
    return [("M", cx - r, cy), ("A", r, 0, s, cx + r, cy), ("A", r, 0, s, cx - r, cy), ("Z",)]


def girar(simbolo, graus):
    """Gira o símbolo em torno do centro da caixa."""
    a = math.radians(graus)
    c, sn = math.cos(a), math.sin(a)

    def p(x, y):
        return 50 + (x - 50) * c - (y - 50) * sn, 50 + (x - 50) * sn + (y - 50) * c
    out = []
    for sub in simbolo:
        novo = []
        for k in sub:
            if k[0] in "ML":
                novo.append((k[0], *p(k[1], k[2])))
            elif k[0] == "A":
                novo.append(("A", k[1], k[2], k[3], *p(k[4], k[5])))
            else:
                novo.append(k)
        out.append(novo)
    return out


# ---------------------------------------------------------------- conceitos

def eco():
    """Um canal reto atravessa o anel até o ponto: o som chegando a quem ouve."""
    R, r, h = 46, 29, 9
    xo, xi = math.sqrt(R * R - h * h), math.sqrt(r * r - h * h)
    anel = [("M", 50 + xo, 50 - h), ("A", R, 1, 0, 50 + xo, 50 + h),
            ("L", 50 + xi, 50 + h), ("A", r, 1, 1, 50 + xi, 50 - h), ("Z",)]
    return girar([anel, circulo(50, 50, 9)], -45)


def atencao():
    """Um O com um ponto encaixado na borda: algo novo foi dito e foi notado."""
    R, r, ang, pr, folga = 44, 28, -45, 11, 5
    d, q = (R + r) / 2, pr + folga
    cx, cy = pol(d, ang)

    def cruza(rr):  # meio-ângulo em que o círculo de folga corta o círculo de raio rr
        return math.degrees(math.acos((d * d + rr * rr - q * q) / (2 * d * rr)))
    aO, aI = cruza(R), cruza(r)
    anel = [("M", *pol(R, ang + aO)), ("A", R, 1, 1, *pol(R, ang - aO)),
            ("A", q, 0, 1, *pol(r, ang - aI)), ("A", r, 1, 0, *pol(r, ang + aI)),
            ("A", q, 0, 1, *pol(R, ang + aO)), ("Z",)]
    return [anel, circulo(cx, cy, pr)]


def dialogo():
    """Duas metades de um círculo, desalinhadas: uma fala, a outra responde."""
    R, d, g = 41, 8, 5
    t = (50 - d, 50 - g / 2)
    b = (50 + d, 50 + g / 2)
    return [
        [("M", t[0] - R, t[1]), ("A", R, 0, 1, t[0] + R, t[1]), ("Z",)],
        [("M", b[0] + R, b[1]), ("A", R, 0, 1, b[0] - R, b[1]), ("Z",)],
    ]


def fala_escuta():
    """Meio círculo cheio (quem fala) e meio círculo aberto (quem escuta)."""
    R, r, g = 46, 28, 3
    yo, yi = math.sqrt(R * R - g * g), math.sqrt(r * r - g * g)
    cheio = [("M", 50 - g, 50 - yo), ("A", R, 0, 0, 50 - g, 50 + yo), ("Z",)]
    aberto = [("M", 50 + g, 50 - yo), ("A", R, 0, 1, 50 + g, 50 + yo),
              ("L", 50 + g, 50 + yi), ("A", r, 0, 0, 50 + g, 50 - yi), ("Z",)]
    return [cheio, aberto]


def voz():
    """Metade do círculo é sólida; a outra se desfaz em barras, como uma onda sonora."""
    R = 46

    def h(x):
        return math.sqrt(max(R * R - (x - 50) ** 2, 0))
    sub = [[("M", 50, 50 - R), ("A", R, 0, 0, 50, 50 + R), ("Z",)]]
    for a, b in [(56, 66), (72, 81), (87, 93)]:
        sub.append([("M", a, 50 - h(a)), ("A", R, 0, 1, b, 50 - h(b)),
                    ("L", b, 50 + h(b)), ("A", R, 0, 1, a, 50 + h(a)), ("Z",)])
    return sub


def transcricao():
    """Metade de cima é voz (sólida), a de baixo vira linhas de texto."""
    R = 46

    def xl(y):
        return 50 - math.sqrt(R * R - (y - 50) ** 2)

    def xr(y):
        return 50 + math.sqrt(R * R - (y - 50) ** 2)

    topo = 45
    sub = [[("M", xl(topo), topo), ("A", R, 0, 1, xr(topo), topo), ("Z",)]]
    for a, b, corte in [(53, 62, None), (70, 79, 66)]:
        cmds = [("M", xl(a), a)]
        if corte is None:
            cmds += [("L", xr(a), a), ("A", R, 0, 1, xr(b), b)]
        else:
            cmds += [("L", corte, a), ("L", corte, b)]
        cmds += [("L", xl(b), b), ("A", R, 0, 1, xl(a), a), ("Z",)]
        sub.append(cmds)
    return sub


CONCEITOS = [
    ("eco", "Eco", eco, "Um canal reto atravessa o anel até o ponto: o som chegando a quem ouve."),
    ("atencao", "Atenção", atencao, "Um O com um ponto encaixado na borda: algo novo foi dito e foi notado."),
    ("dialogo", "Diálogo", dialogo, "Duas metades de um círculo, desalinhadas: uma fala, a outra responde."),
    ("fala-escuta", "Fala e escuta", fala_escuta, "Meio círculo cheio, quem fala; meio círculo aberto, quem escuta."),
    ("voz", "Voz", voz, "Metade do círculo é sólida; a outra se desfaz em barras de onda sonora."),
    ("transcricao", "Transcrição", transcricao, "Em cima a voz, sólida; embaixo ela vira linhas de texto."),
]


# ---------------------------------------------------------------- saída SVG

def num(v):
    s = f"{v:.2f}".rstrip("0").rstrip(".")
    return "0" if s == "-0" else s


def caminho(simbolo, x, y, lado):
    """Converte o símbolo (caixa 100x100) para um path em (x, y) com o lado dado."""
    k = lado / 100.0
    P = lambda px, py: f"{num(x + px * k)} {num(y + py * k)}"
    out = []
    for sub in simbolo:
        for c in sub:
            if c[0] == "M":
                out.append("M" + P(c[1], c[2]))
            elif c[0] == "L":
                out.append("L" + P(c[1], c[2]))
            elif c[0] == "A":
                out.append(f"A{num(c[1] * k)} {num(c[1] * k)} 0 {c[2]} {c[3]} " + P(c[4], c[5]))
            else:
                out.append("Z")
    return "".join(out)


def path(id_, simbolo, x, y, lado, cor):
    return f'<path id="{id_}" d="{caminho(simbolo, x, y, lado)}" fill="{cor}" fill-rule="evenodd"/>'


def texto(id_, x, y, s, tam, peso, cor, extra=""):
    return f'<text id="{id_}" x="{num(x)}" y="{num(y)}" {FONTE} font-size="{tam}" font-weight="{peso}" fill="{cor}" {extra}>{s}</text>'


def squircle(x, y, l):
    """Superelipse (n=5) como path, para o ícone de app."""
    n, pts = 5.0, []
    k = max(96, min(720, int(l * 0.7)))
    for i in range(k):
        t = 2 * math.pi * i / k
        c, s = math.cos(t), math.sin(t)
        px = abs(c) ** (2 / n) * (1 if c >= 0 else -1)
        py = abs(s) ** (2 / n) * (1 if s >= 0 else -1)
        pts.append((x + l / 2 + px * l / 2, y + l / 2 + py * l / 2))
    return "M" + "L".join(f"{num(a)} {num(b)}" for a, b in pts) + "Z"


def icone(id_, simb, x, y, l):
    m = l * 0.2
    return (f'<g id="{id_}"><path id="{id_}-fundo" d="{squircle(x, y, l)}" fill="{TERRA}"/>'
            + path(f"{id_}-simbolo", simb, x + m, y + m, l - 2 * m, FUNDO) + "</g>")


def card(chave, nome, fn, frase, x, y, w, h, i):
    simb = fn()
    p = [f'<g id="{chave}">',
         f'<rect id="{chave}-card" x="{x}" y="{y}" width="{w}" height="{h}" rx="28" fill="{BRANCO}" stroke="{BORDA}" stroke-width="2"/>',
         texto(f"{chave}-numero", x + 40, y + 58, f"{i:02d}", 15, 600, TERRA, 'letter-spacing="1"'),
         texto(f"{chave}-nome", x + 76, y + 58, nome, 24, 700, PRETO, 'letter-spacing="-0.4"'),
         texto(f"{chave}-ideia", x + 40, y + 90, frase, 15, 400, CINZA)]
    # símbolo grande em preto
    p.append(path(f"{chave}-preto", simb, x + 56, y + 134, 232, PRETO))
    # coluna da direita
    cx = x + 360
    p.append(path(f"{chave}-terracota", simb, cx, y + 134, 96, TERRA))
    p.append(icone(f"{chave}-icone", simb, cx + 128, y + 166, 32))
    p.append(path(f"{chave}-16", simb, cx + 180, y + 174, 16, PRETO))
    p.append(texto(f"{chave}-rotulo-icone", cx + 128, y + 222, "32 px · 16 px", 12, 400, CINZA))
    # logotipo
    ly = y + 286
    p.append(path(f"{chave}-logo-simbolo", simb, cx, ly, 44, PRETO))
    p.append(texto(f"{chave}-logo-nome", cx + 58, ly + 37, "Ouvira", 40, 600, PRETO, 'letter-spacing="-1"'))
    p.append("</g>")
    return "".join(p)


def quadro():
    W, M, G = 1440, 80, 32
    cw, ch = (W - 2 * M - G) // 2, 400
    H = 230 + 3 * ch + 2 * G + 90
    p = [f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}">',
         f'<rect id="fundo" width="{W}" height="{H}" fill="{FUNDO}"/>',
         texto("titulo", M, 120, "Ouvira · Logo (conceitos)", 52, 800, PRETO, 'letter-spacing="-1.5"'),
         texto("subtitulo", M, 162, "Marcas abstratas: um círculo e um único gesto ligado a ouvir. Uma cor, formas sólidas, legível em 16 px.", 19, 400, CINZA)]
    for i, (chave, nome, fn, frase) in enumerate(CONCEITOS):
        col, lin = i % 2, i // 2
        p.append(card(chave, nome, fn, frase, M + col * (cw + G), 220 + lin * (ch + G), cw, ch, i + 1))
    p.append("</svg>")
    return "\n".join(p)


def teste(pasta):
    os.makedirs(pasta, exist_ok=True)
    for chave, nome, fn, _ in CONCEITOS:
        s = fn()
        svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="800" height="800" viewBox="0 0 800 800">'
               f'<rect width="800" height="800" fill="{FUNDO}"/>'
               + path("a", s, 60, 60, 480, PRETO) + path("b", s, 600, 60, 140, TERRA)
               + icone("c", s, 600, 260, 64) + icone("d", s, 600, 360, 32)
               + path("e", s, 600, 420, 16, PRETO) + path("h", s, 640, 420, 24, PRETO)
               + path("i", s, 60, 640, 64, PRETO)
               + texto("j", 140, 690, "Ouvira", 56, 600, PRETO, 'letter-spacing="-1.4"') + "</svg>")
        with open(os.path.join(pasta, f"{chave}.svg"), "w") as f:
            f.write(svg)


# ================================================================ marca final
# Conceito 04 "Fala e escuta", refinado. Caixa 100x100, círculo base R = 50.
#   anel: furo concêntrico r = 27 (espessura 0,46R);  fresta: 8 (0,16R);
#   eixo da fresta 2 à esquerda do centro (0,04R): a metade cheia fica menor
#   e compensa o peso óptico do anel aberto. Pontas retas, paralelas à fresta.
# Variantes pequenas, desenhadas na grade de pixels:
#   32 px: fresta de 2 px entre x = 14 e 16, furo r = 8 px;
#   16 px: fresta de 2 px entre x = 7 e 9, furo r = 3,5 px.
MARCA = dict(r=27.0, fresta=8.0, desloc=-2.0)
MARCA_32 = dict(r=25.0, fresta=6.25, desloc=-3.125)
MARCA_16 = dict(r=21.875, fresta=12.5, desloc=0.0)

# "Ouvira" em Inter SemiBold (600), corpo 100, letter-spacing -2%, em curvas
# (exportado do FigCraft com o texto convertido). Linha de base em y = 96.877.
NOME_D = "M38.477 97.854Q28.906 97.854 21.362 93.41Q13.818 88.967 9.424 80.617Q5.029 72.268 5.029 60.549Q5.029 48.781 9.424 40.407Q13.818 32.033 21.362 27.59Q28.906 23.146 38.477 23.146Q47.998 23.146 55.542 27.59Q63.086 32.033 67.456 40.407Q71.826 48.781 71.826 60.549Q71.826 72.316 67.456 80.642Q63.086 88.967 55.542 93.41Q47.998 97.854 38.477 97.854ZM38.477 86.184Q47.363 86.184 53.027 79.592Q58.691 73 58.691 60.549Q58.691 48.049 53.027 41.433Q47.363 34.816 38.477 34.816Q29.541 34.816 23.828 41.433Q18.115 48.049 18.115 60.549Q18.115 72.951 23.828 79.567Q29.541 86.184 38.477 86.184ZM100.295 97.561Q91.848 97.561 86.721 92.189Q81.594 86.818 81.594 77.004L81.594 42.287L94.289 42.287L94.289 75.051Q94.289 80.52 97.146 83.645Q100.002 86.77 104.982 86.77Q110.061 86.77 113.332 83.498Q116.604 80.227 116.604 74.27L116.604 42.287L129.348 42.287L129.348 96.877L117.287 96.877L117.189 85.939Q112.307 97.561 100.295 97.561ZM156.303 96.877L135.99 42.287L149.564 42.287L159.525 71.975Q160.746 75.588 161.698 79.25Q162.65 82.912 163.578 86.623Q164.457 82.912 165.385 79.25Q166.313 75.588 167.533 71.975L177.445 42.287L190.922 42.287L170.512 96.877ZM197.516 96.877L197.516 42.287L210.211 42.287L210.211 96.877ZM203.863 34.572Q200.836 34.572 198.663 32.546Q196.49 30.52 196.49 27.59Q196.49 24.709 198.663 22.683Q200.836 20.656 203.863 20.656Q206.939 20.656 209.112 22.683Q211.285 24.709 211.285 27.59Q211.285 30.52 209.112 32.546Q206.939 34.572 203.863 34.572ZM221.688 96.877L221.688 42.287L233.992 42.287L233.992 51.418L234.578 51.418Q236.043 46.682 239.705 44.118Q243.367 41.555 248.055 41.555Q250.496 41.555 252.693 41.896L252.693 53.566Q251.912 53.371 250.154 53.151Q248.396 52.932 246.688 52.932Q241.365 52.932 237.874 56.228Q234.383 59.523 234.383 64.748L234.383 96.877ZM273.691 98Q268.516 98 264.365 96.12Q260.215 94.24 257.822 90.578Q255.43 86.916 255.43 81.545Q255.43 75.393 258.433 71.999Q261.436 68.605 266.196 67.067Q270.957 65.529 276.23 64.992Q283.359 64.211 286.533 63.552Q289.707 62.893 289.707 60.061L289.707 59.816Q289.707 55.813 287.266 53.591Q284.824 51.369 280.186 51.369Q275.4 51.369 272.568 53.469Q269.736 55.568 268.76 58.254L256.992 55.861Q259.385 48.635 265.659 45.119Q271.934 41.604 280.137 41.604Q283.994 41.604 287.925 42.507Q291.855 43.41 295.127 45.534Q298.398 47.658 300.4 51.296Q302.402 54.934 302.402 60.402L302.402 96.877L290.244 96.877L290.244 89.357L289.756 89.357Q287.949 92.873 283.994 95.437Q280.039 98 273.691 98ZM276.963 88.576Q282.822 88.576 286.313 85.207Q289.805 81.838 289.805 77.297L289.805 70.852Q288.926 71.535 286.68 72.048Q284.434 72.561 281.919 72.927Q279.404 73.293 277.744 73.537Q273.447 74.123 270.591 75.881Q267.734 77.639 267.734 81.398Q267.734 84.914 270.322 86.745Q272.91 88.576 276.963 88.576Z"
NOME_BASE, NOME_X0, NOME_X1 = 96.877, 5.029, 302.402
CAP, XH = 0.727, 0.546          # altura das maiúsculas e x-height do Inter, em em
LOGO = dict(simbolo=0.9, espaco=0.28)  # diâmetro do símbolo e espaço, em em do texto


def marca(r=27.0, fresta=8.0, desloc=-2.0, R=50.0):
    c = 50 + desloc
    x0, x1 = c - fresta / 2, c + fresta / 2
    y0 = math.sqrt(R * R - (x0 - 50) ** 2)
    y1 = math.sqrt(R * R - (x1 - 50) ** 2)
    yi = math.sqrt(r * r - (x1 - 50) ** 2)
    cheio = [("M", x0, 50 - y0), ("A", R, 1 if x0 > 50 else 0, 0, x0, 50 + y0), ("Z",)]
    aberto = [("M", x1, 50 - y1), ("A", R, 1 if x1 < 50 else 0, 1, x1, 50 + y1),
              ("L", x1, 50 + yi), ("A", r, 1 if x1 < 50 else 0, 0, x1, 50 - yi), ("Z",)]
    return [cheio, aberto]


def marca_para(lado):
    """Escolhe a variante certa para o tamanho final em px."""
    if lado <= 20:
        return marca(**MARCA_16)
    if lado <= 40:
        return marca(**MARCA_32)
    return marca(**MARCA)


def nome_d(x, base, tam):
    """Path do nome com a tinta do O começando em x e a linha de base em `base`."""
    k = tam / 100.0
    toks = re.findall(r"[MLQZ]|-?\d*\.?\d+", NOME_D)
    out, par = [], []
    for t in toks:
        if t in "MLQZ":
            out.append(t)
            continue
        par.append(float(t))
        if len(par) == 2:
            out.append(f"{num(x + (par[0] - NOME_X0) * k)} {num(base + (par[1] - NOME_BASE) * k)}")
            par = []
    return re.sub(r" ?([MLQZ]) ?", r"\1", " ".join(out))


def logotipo(id_, x, y, tam, cor_simbolo, cor_nome=None):
    """Logotipo horizontal. (x, y) é o canto superior esquerdo; tam é o corpo do texto.
    O símbolo tem 0,9 em de diâmetro e fica centrado na altura das maiúsculas."""
    cor_nome = cor_nome or cor_simbolo
    D = LOGO["simbolo"] * tam
    base = y + D / 2 + CAP * tam / 2
    xt = x + D + LOGO["espaco"] * tam
    return (f'<g id="{id_}">' + path(f"{id_}-simbolo", marca_para(D), x, y, D, cor_simbolo)
            + f'<path id="{id_}-nome" d="{nome_d(xt, base, tam)}" fill="{cor_nome}"/></g>')


def logo_largura(tam):
    return (LOGO["simbolo"] + LOGO["espaco"]) * tam + (NOME_X1 - NOME_X0) * tam / 100


def icone_app(id_, x, y, l, fundo, cor, contorno=False):
    m = l * 0.22
    c = f' stroke="{BORDA}" stroke-width="2"' if contorno else ""
    return (f'<g id="{id_}"><path id="{id_}-fundo" d="{squircle(x, y, l)}" fill="{fundo}"{c}/>'
            + path(f"{id_}-simbolo", marca_para(l - 2 * m), x + m, y + m, l - 2 * m, cor) + "</g>")


ICONES = [("claro", FUNDO, TERRA, "Off-white com símbolo terracota"),
          ("terracota", TERRA, FUNDO, "Terracota com símbolo off-white"),
          ("escuro", PRETO, FUNDO, "Preto com símbolo off-white")]


def svg(w, h, corpo, fundo=None):
    f = f'<rect id="fundo" width="{num(w)}" height="{num(h)}" fill="{fundo}"/>' if fundo else ""
    return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{num(w)}" height="{num(h)}" '
            f'viewBox="0 0 {num(w)} {num(h)}">{f}{corpo}</svg>\n')


def arquivos_finais(pasta):
    """Grava os SVGs finais da marca em `pasta` (docs/icone/marca)."""
    os.makedirs(pasta, exist_ok=True)
    cores = [("preto", PRETO), ("terracota", TERRA), ("branco", "#FFFFFF")]
    arqs = {}
    for nome, cor in cores:
        arqs[f"ouvira-simbolo-{nome}.svg"] = svg(512, 512, path("simbolo", marca(**MARCA), 0, 0, 512, cor))
        T = 100
        arqs[f"ouvira-logo-{nome}.svg"] = svg(logo_largura(T), LOGO["simbolo"] * T, logotipo("logo", 0, 0, T, cor))
    for nome, fundo, cor, _ in ICONES:
        arqs[f"ouvira-app-icone-{nome}.svg"] = svg(1024, 1024, icone_app("icone", 0, 0, 1024, fundo, cor))
    arqs["favicon.svg"] = svg(32, 32, path("favicon", marca(**MARCA_32), 0, 0, 32, TERRA))
    arqs["favicon-16.svg"] = svg(16, 16, path("favicon", marca(**MARCA_16), 0, 0, 16, TERRA))
    for nome, conteudo in arqs.items():
        with open(os.path.join(pasta, nome), "w") as f:
            f.write(conteudo)
    return sorted(arqs)


# ---------------------------------------------------------------- quadro final

def cota_h(id_, x0, x1, y, rotulo, cor=TERRA, acima=True):
    ty = y - 10 if acima else y + 22
    return (f'<g id="{id_}"><path id="{id_}-linha" d="M{num(x0)} {num(y)}H{num(x1)}M{num(x0)} {num(y - 7)}V{num(y + 7)}'
            f'M{num(x1)} {num(y - 7)}V{num(y + 7)}" stroke="{cor}" stroke-width="1.5" fill="none"/>'
            + texto(f"{id_}-rotulo", (x0 + x1) / 2, ty, rotulo, 14, 600, cor, 'text-anchor="middle"') + "</g>")


def caixa(id_, x, y, w, h, cor=BRANCO, borda=True):
    b = f' stroke="{BORDA}" stroke-width="2"' if borda else ""
    return f'<rect id="{id_}" x="{num(x)}" y="{num(y)}" width="{num(w)}" height="{num(h)}" rx="28" fill="{cor}"{b}/>'


def quadro_final():
    W, M = 1440, 80
    p = []
    add = p.append
    add(texto("titulo", M, 120, "Ouvira · Marca final", 52, 800, PRETO, 'letter-spacing="-1.5"'))
    add(texto("subtitulo", M, 162, "Conceito 04, Fala e escuta: meio círculo cheio (quem fala) e meio círculo aberto (quem escuta).", 19, 400, CINZA))

    # --- construção
    y = 220
    add('<g id="construcao">')
    add(caixa("construcao-card", M, y, W - 2 * M, 560))
    add(texto("construcao-titulo", M + 48, y + 64, "Construção", 24, 700, PRETO))
    L = 340
    sx, sy = M + 140, y + 116
    k = L / 100
    cx, cy = sx + 50 * k, sy + 50 * k
    add(f'<circle id="construcao-base" cx="{num(cx)}" cy="{num(cy)}" r="{num(50 * k)}" fill="none" stroke="{BORDA}" stroke-width="2"/>')
    add(path("construcao-simbolo", marca(**MARCA), sx, sy, L, PRETO))
    add(f'<circle id="construcao-furo-guia" cx="{num(cx)}" cy="{num(cy)}" r="{num(27 * k)}" fill="none" stroke="{TERRA}" stroke-width="1.5" stroke-dasharray="6 6"/>')
    add(f'<path id="construcao-eixo" d="M{num(cx)} {num(sy - 24)}V{num(sy + L + 24)}M{num(sx - 24)} {num(cy)}H{num(sx + L + 24)}" stroke="{TERRA}" stroke-width="1" stroke-dasharray="3 5" fill="none"/>')
    fx0, fx1 = sx + (50 + MARCA["desloc"] - MARCA["fresta"] / 2) * k, sx + (50 + MARCA["desloc"] + MARCA["fresta"] / 2) * k
    add(cota_h("cota-fresta", fx0, fx1, sy - 34, "fresta 0,16R"))
    add(cota_h("cota-anel", cx + 27 * k, cx + 50 * k, sy + L + 34, "anel 0,46R", acima=False))
    add(cota_h("cota-raio", sx, cx, sy + L + 34, "R", CINZA, acima=False))
    tx = M + 620
    linhas = [
        ("Círculo base", "Raio R. Tudo deriva dele."),
        ("Anel aberto", "Furo concêntrico de 0,54R: o anel tem 0,46R de espessura."),
        ("Fresta", "0,16R de largura; as pontas do anel são retas, paralelas a ela."),
        ("Peso óptico", "O eixo da fresta fica 0,04R à esquerda do centro: a metade cheia"),
        ("", "encolhe um pouco e as duas metades pesam igual."),
        ("16 e 32 px", "Variantes na grade de pixels, com fresta de 2 px e furo menor."),
        ("Cores", "Uma cor por vez: preto #1C1917, terracota #C2410C ou branco."),
    ]
    yy = y + 150
    for i, (a, b) in enumerate(linhas):
        if a:
            add(texto(f"construcao-item-{i}", tx, yy, a, 17, 700, PRETO))
        add(texto(f"construcao-texto-{i}", tx + 150, yy, b, 16, 400, CINZA))
        yy += 34 if a or i + 1 == len(linhas) else 34
    add(texto("construcao-nota", tx, y + 470, "Inspirado no espírito de glifo do Grok/xAI, sem corte diagonal: o gesto aqui é a fresta vertical.", 14, 400, CINZA))
    add("</g>")

    # --- símbolo nas 3 cores
    y = 812
    cw = (W - 2 * M - 64) / 3
    add('<g id="cores">')
    for i, (nome, fundo, cor, borda) in enumerate([("preto", BRANCO, PRETO, True), ("terracota", FUNDO, TERRA, True), ("branco", PRETO, "#FFFFFF", False)]):
        x = M + i * (cw + 32)
        add(caixa(f"cor-{nome}-card", x, y, cw, 280, fundo, borda))
        add(path(f"cor-{nome}-simbolo", marca(**MARCA), x + cw / 2 - 90, y + 40, 180, cor))
        add(texto(f"cor-{nome}-rotulo", x + 32, y + 256, nome.capitalize(), 14, 600, CINZA if fundo != PRETO else "#A8A29E"))
    add("</g>")

    # --- logotipo
    y = 1124
    add('<g id="logotipos">')
    for i, (nome, fundo, cor, borda) in enumerate([("preto", BRANCO, PRETO, True), ("terracota", FUNDO, TERRA, True), ("branco", PRETO, "#FFFFFF", False)]):
        x = M + i * (cw + 32)
        add(caixa(f"logo-{nome}-card", x, y, cw, 200, fundo, borda))
        T = 56
        add(logotipo(f"logo-{nome}", x + (cw - logo_largura(T)) / 2, y + 100 - T / 2, T, cor))
    add(texto("logo-regra", M, y + 236, "Logotipo: símbolo com 0,9 em de diâmetro (1,24x a altura das maiúsculas), centrado nelas; espaço de 0,28 em; Inter 600 com letter-spacing -2%.", 15, 400, CINZA))
    add("</g>")

    # --- ícones de app e tamanhos pequenos
    y = 1400
    add('<g id="icones">')
    add(caixa("icones-card", M, y, 820, 340))
    add(texto("icones-titulo", M + 48, y + 60, "Ícone de app", 24, 700, PRETO))
    for i, (nome, fundo, cor, rot) in enumerate(ICONES):
        x = M + 48 + i * 252
        add(icone_app(f"icone-{nome}", x, y + 96, 180, fundo, cor, fundo == FUNDO))
        add(texto(f"icone-{nome}-rotulo", x, y + 310, rot, 14, 400, CINZA))
    add("</g>")
    add('<g id="pequenos">')
    x0 = M + 852
    add(caixa("pequenos-card", x0, y, W - M - x0, 340))
    add(texto("pequenos-titulo", x0 + 40, y + 60, "Tamanhos pequenos", 24, 700, PRETO))
    xx = x0 + 40
    for t in (64, 48, 32, 24, 16):
        add(path(f"pequeno-{t}", marca_para(t), xx, y + 100 + (64 - t), t, PRETO))
        add(path(f"pequeno-{t}-terracota", marca_para(t), xx, y + 196 + (64 - t), t, TERRA))
        add(texto(f"pequeno-{t}-rotulo", xx, y + 290, f"{t} px", 13, 400, CINZA))
        xx += t + 30
    add(texto("pequenos-nota", x0 + 40, y + 318, "32 e 16 px usam as variantes com fresta de 2 px.", 13, 400, CINZA))
    add("</g>")

    # --- mockup do navegador
    y = 1772
    add('<g id="mockup">')
    add(caixa("mockup-card", M, y, W - 2 * M, 300))
    add(texto("mockup-titulo", M + 48, y + 60, "No navegador", 24, 700, PRETO))
    bx, by, bw = M + 48, y + 90, W - 2 * M - 96
    add(f'<rect id="mockup-janela" x="{num(bx)}" y="{num(by)}" width="{num(bw)}" height="176" rx="14" fill="#EAE4DA"/>')
    for i, c in enumerate(("#E0B4A8", "#E5CFA0", "#B9CDA9")):
        add(f'<circle id="mockup-semaforo-{i}" cx="{num(bx + 22 + i * 20)}" cy="{num(by + 22)}" r="6" fill="{c}"/>')
    # aba ativa
    ax = bx + 90
    add(f'<path id="mockup-aba" d="M{num(ax)} {num(by + 44)}V{num(by + 18)}Q{num(ax)} {num(by + 8)} {num(ax + 10)} {num(by + 8)}H{num(ax + 230)}Q{num(ax + 240)} {num(by + 8)} {num(ax + 240)} {num(by + 18)}V{num(by + 44)}Z" fill="{BRANCO}"/>')
    add(path("mockup-favicon", marca(**MARCA_16), ax + 14, by + 18, 16, TERRA))
    add(texto("mockup-aba-titulo", ax + 40, by + 31, "Ouvira · Reuniões", 13, 500, PRETO))
    add(texto("mockup-aba-fechar", ax + 218, by + 31, "×", 14, 400, CINZA))
    # aba escura (favicon em fundo escuro)
    ax2 = ax + 250
    add(f'<path id="mockup-aba-escura" d="M{num(ax2)} {num(by + 44)}V{num(by + 18)}Q{num(ax2)} {num(by + 8)} {num(ax2 + 10)} {num(by + 8)}H{num(ax2 + 230)}Q{num(ax2 + 240)} {num(by + 8)} {num(ax2 + 240)} {num(by + 18)}V{num(by + 44)}Z" fill="#292524"/>')
    add(path("mockup-favicon-escuro", marca(**MARCA_16), ax2 + 14, by + 18, 16, TERRA))
    add(texto("mockup-aba-escura-titulo", ax2 + 40, by + 31, "Ouvira · tema escuro", 13, 500, "#E7E5E4"))
    # barra de endereço
    add(f'<rect id="mockup-barra" x="{num(bx)}" y="{num(by + 44)}" width="{num(bw)}" height="48" fill="{BRANCO}"/>')
    add(f'<rect id="mockup-endereco" x="{num(bx + 96)}" y="{num(by + 52)}" width="{num(bw - 260)}" height="32" rx="16" fill="#F3EFE9"/>')
    add(texto("mockup-url", bx + 120, by + 73, "ouvira.app/reunioes", 14, 400, CINZA))
    ex = bx + bw - 140
    add(f'<rect id="mockup-ext-outra" x="{num(ex)}" y="{num(by + 60)}" width="16" height="16" rx="4" fill="#D6D3D1"/>')
    add(path("mockup-extensao", marca(**MARCA_16), ex + 34, by + 60, 16, TERRA))
    add(f'<rect id="mockup-ext-destaque" x="{num(ex + 26)}" y="{num(by + 52)}" width="32" height="32" rx="8" fill="none" stroke="{TERRA}" stroke-width="1.5" stroke-dasharray="3 3"/>')
    add(f'<circle id="mockup-perfil" cx="{num(bx + bw - 24)}" cy="{num(by + 68)}" r="11" fill="#D6D3D1"/>')
    # conteúdo
    add(f'<rect id="mockup-conteudo" x="{num(bx)}" y="{num(by + 92)}" width="{num(bw)}" height="84" fill="{FUNDO}"/>')
    add(logotipo("mockup-logo", bx + 32, by + 116, 28, TERRA, PRETO))
    for i, w in enumerate((420, 300)):
        add(f'<rect id="mockup-linha-{i}" x="{num(bx + 300)}" y="{num(by + 118 + i * 20)}" width="{w}" height="10" rx="5" fill="#E7E1D8"/>')
    add("</g>")

    H = 2132
    return svg(W, H, "".join(p), FUNDO)


if __name__ == "__main__":
    with open(os.path.join(AQUI, "logo.svg"), "w") as f:
        f.write(quadro())
    with open(os.path.join(AQUI, "marca-final.svg"), "w") as f:
        f.write(quadro_final())
    if "--marca" in sys.argv:
        destino = os.path.join(AQUI, "..", "..", "icone", "marca")
        arquivos_finais(destino)
    if "--teste" in sys.argv:
        teste(sys.argv[sys.argv.index("--teste") + 1])
