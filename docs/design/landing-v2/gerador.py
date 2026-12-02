#!/usr/bin/env python3
"""Landing v2 · direções visuais (página "Landing v2" no FigCraft).

Uso: python3 -I docs/design/landing-v2/gerador.py
Saída (nesta pasta):
  direcoes/A.svg ... D.svg                   quadro de marca + hero e bento no computador (1440)
  direcoes/A-mobile.svg, ...                hero e bento no celular (390)
  quadro.svg                                as três direções lado a lado (vai para o FigCraft)
Os PNGs são renderizados a partir desses SVGs (ver LEIA-ME.md).

Regras do FigCraft: ids de gradiente/filtro/clipPath começam com g, f ou c; ids de camada
começam com a letra da direção ("a-", "b-", "c-") e nunca se repetem.
"""
import os
import textwrap
from xml.sax.saxutils import escape

# Bricolage Grotesque é variável (Google Fonts) e o FigCraft já a importou leve. Para o peso 800 aparecer igual no
# Chrome e no FigCraft, a direção D usa uma instância estática (fontes/BricolageGrotesque-ExtraBoldStatic.ttf,
# família "Bricolage Grotesque ExtraBold"), com a variável como reserva.
FONTE_PESADA = "Bricolage Grotesque ExtraBold"
AQUI = os.path.dirname(os.path.abspath(__file__))
DIR = os.path.join(AQUI, "direcoes")

# Símbolo "Fala e escuta" (docs/icone/marca/ouvira-simbolo-*.svg), em viewBox 512, separado em duas partes.
SIM_FALA = "M225.28 1.85A256 256 0 0 0 225.28 510.15Z"
SIM_ESCUTA = "M266.24 0.2A256 256 0 0 1 266.24 511.8L266.24 393.86A138.24 138.24 0 0 0 266.24 118.14Z"

# ---------------------------------------------------------------- direções
DIRECOES = {
    "A": dict(
        nome="Céu e navy", resumo="Claro e arejado: céu suave, navy profundo, acento azul vivo. Refs. Horizon Courts e Zenwood.",
        display="Urbanist", dw=500, dls=-1.6, ui="Inter",
        ink="#0E1A2B", sec="#4A5A70", bg="#F4F7FB", surface="#FFFFFF", line="#DCE4EE",
        accent="#2459E8", accent_soft="#E3ECFD", sky="#CFE0F2", sky2="#EAF2FB", soft="#EEF3F9",
        spk=["#2459E8", "#0F766E", "#7C3AED", "#B45309"],
        cores=[("Navy", "#0E1A2B", "Texto, CTA, card escuro"), ("Azul vivo", "#2459E8", "Acento, links, falante 1"),
               ("Céu", "#CFE0F2", "Fundo do hero"), ("Névoa", "#F4F7FB", "Fundo da página"),
               ("Ardósia", "#4A5A70", "Texto secundário"), ("Branco", "#FFFFFF", "Cards")],
    ),
    "B": dict(
        nome="Ardósia", resumo="Sério e editorial: ardósia azulada, cinza-pedra, serifa no título, acento esmeralda. Ref. Wander.",
        display="Instrument Serif", dw=400, dls=-1.0, ui="Geist",
        ink="#1F2933", sec="#52606D", bg="#F6F6F4", surface="#FFFFFF", line="#E2E1DC",
        accent="#0B6B4F", accent_soft="#DDEEE7", slate="#56667D", slate2="#3F4E64", stone="#E7E5E0", soft="#F0F0EC",
        spk=["#0B6B4F", "#2F5D8A", "#8A5A1F", "#7A3E6B"],
        cores=[("Grafite", "#1F2933", "Texto, CTA"), ("Ardósia", "#56667D", "Cards, hero"),
               ("Esmeralda", "#0B6B4F", "Acento, falante 1"), ("Pedra", "#E7E5E0", "Cards claros"),
               ("Papel", "#F6F6F4", "Fundo da página"), ("Cinza-texto", "#52606D", "Texto secundário")],
    ),
    "C": dict(
        nome="Tinta e papel", resumo="Ousado: quase-preto sobre branco puro, grotesca pesada, um só acento cobalto. Ref. Zenwood.",
        display="Bricolage Grotesque", dw=800, dls=-3.0, ui="Inter",
        ink="#0B0B0C", sec="#5C5C5F", bg="#FFFFFF", surface="#FFFFFF", line="#E4E4E1",
        accent="#1F3FD1", accent_soft="#E4E8FB", gray="#F2F2EF", soft="#F5F5F3",
        spk=["#1F3FD1", "#0F766E", "#B45309", "#BE185D"],
        cores=[("Tinta", "#0B0B0C", "Texto, card escuro"), ("Cobalto", "#1F3FD1", "CTA, acento, falante 1"),
               ("Papel", "#FFFFFF", "Fundo"), ("Cinza 1", "#F2F2EF", "Superfícies"),
               ("Cinza 2", "#E4E4E1", "Bordas"), ("Grafite", "#5C5C5F", "Texto secundário")],
    ),
    "D": dict(
        nome="A + C", resumo="O céu e o navy da A com a grotesca pesada, os cards flutuando e o menu em pílula da C. Um só azul vivo.",
        display=FONTE_PESADA, dw=800, dls=-3.0, ui="Inter",
        ink="#0E1A2B", sec="#4A5A70", bg="#F4F7FB", surface="#FFFFFF", line="#DCE4EE",
        accent="#2459E8", accent_soft="#E3ECFD", accent_claro="#8FB1F7", sky="#CFE0F2", sky2="#EAF2FB", soft="#EEF3F9",
        spk=["#2459E8", "#0F766E", "#7C3AED", "#B45309"],
        acentos=[("#2459E8", "Azul vivo"), ("#1F3FD1", "Cobalto")],
        cores=[("Navy", "#0E1A2B", "Texto, CTA, card escuro"), ("Azul vivo", "#2459E8", "Acento, card cheio"),
               ("Céu", "#CFE0F2", "Hero, cards de céu"), ("Névoa", "#F4F7FB", "Cards claros"),
               ("Ardósia", "#4A5A70", "Texto secundário"), ("Branco", "#FFFFFF", "Fundo, cards")],
    ),
}

# ---------------------------------------------------------------- textos reais da landing / do app
NAV = ["Como funciona", "Recursos", "Privacidade", "Dúvidas"]
H1 = ["A reunião acabou.", "O resumo já está pronto."]
SUB = "Transcrição em português com quem falou o quê, resumo, decisões e tarefas."
NOTA = "Sem cartão de crédito. Avisamos quando sua vaga abrir."
PLATAFORMAS = ["Google Meet", "Teams", "Zoom", "Arquivo de áudio"]
REUNIAO = "Planejamento do Projeto X"
META = "Terça, 24 de novembro · 1 h 12 min · 3 falantes"
FALAS = [("Bruna", "00:03:12", "Vamos revisar o prazo do Projeto X. Hoje a entrega está marcada para 12 de dezembro."),
         ("Caio", "00:03:20", "Acho difícil. A integração ainda depende da homologação do cliente."),
         ("Marcos", "00:03:29", "Então a gente move para 26 de dezembro e congela o escopo no dia 5.")]
PARTES = [(0, .08), (1, .05), (0, .07), (2, .06), (1, .10), (0, .05), (2, .09), (1, .06), (0, .12), (2, .07), (1, .08), (0, .09), (2, .08)]
PCT = [("Bruna", 46), ("Caio", 29), ("Marcos", 25)]
RESUMO = ["Homologação do cliente prevista para a próxima semana.", "Escopo congelado a partir de 5 de dezembro.",
          "Marcos avisa o cliente ainda hoje."]
DECISOES = ["Entrega movida de 12 para 26 de dezembro.", "Escopo congelado a partir de 5 de dezembro."]
TAREFAS = [("Confirmar nova data com o cliente", 2, "Hoje", True), ("Enviar ata para o time", 0, "Amanhã", False),
           ("Congelar escopo no backlog", 1, "5 dez", False), ("Revisar plano de testes", 0, "8 dez", False)]
NOMES = ["Bruna", "Caio", "Marcos"]
PERGUNTA = "O que decidimos sobre o prazo?"
RESPOSTA = "Entrega movida para 26 de dezembro, com o escopo congelado no dia 5."
PASSOS = [("Grave ou envie", "Use a extensão do Chrome no Meet ou no Teams, ou envie o arquivo de áudio da reunião."),
          ("A Ouvira escuta", "Transcreve em português e separa quem falou, com horário em cada fala."),
          ("Receba o resumo", "Decisões e tarefas prontas, com aviso por e-mail quando terminar.")]


# ---------------------------------------------------------------- contraste WCAG
def lum(h):
    h = h.lstrip("#")
    c = [int(h[i:i + 2], 16) / 255 for i in (0, 2, 4)]
    c = [x / 12.92 if x <= 0.03928 else ((x + 0.055) / 1.055) ** 2.4 for x in c]
    return 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2]


def contraste(a, b):
    la, lb = sorted((lum(a), lum(b)), reverse=True)
    return (la + 0.05) / (lb + 0.05)


def fmt(r):
    return f"{r:.1f}".replace(".", ",") + ":1"


# ---------------------------------------------------------------- SVG
class Doc:
    def __init__(self, pref):
        self.p, self.out, self.defs, self.n = pref, [], [], 0

    def id(self, nome):
        self.n += 1
        return f"{self.p}-{nome}-{self.n}"

    def add(self, s):
        self.out.append(s)


D = None  # documento atual
PAL = None  # direção atual


def fator(fonte, w):
    base = {"Inter": .56, "Geist": .55, "Urbanist": .52, "Bricolage Grotesque": .55, "Instrument Serif": .42, FONTE_PESADA: .41}.get(fonte, .56)
    return base + (w - 400) / 1000 * .12


def larg(s, size, fonte, w=400, ls=0):
    return len(s) * size * fator(fonte, w) + ls * len(s)


def T(x, y, s, size=16, w=400, fill=None, fonte=None, anchor="start", ls=0, lh=1.3, op=None, nome="texto"):
    fonte = fonte or PAL["ui"]
    fill = fill or PAL["ink"]
    linhas = s.split("\n") if isinstance(s, str) else s
    o = f' opacity="{op}"' if op is not None else ""
    l = f' letter-spacing="{ls}"' if ls else ""
    sp = "".join(f'<tspan x="{x}" y="{round(y + i * size * lh, 1)}">{escape(t)}</tspan>' for i, t in enumerate(linhas))
    fam = f"{fonte}, Bricolage Grotesque" if fonte == FONTE_PESADA else fonte
    D.add(f'<text id="{D.id(nome)}" font-family="{fam}" font-size="{size}" font-weight="{w}" fill="{fill}" '
          f'text-anchor="{anchor}"{l}{o}>{sp}</text>')
    return len(linhas)


def P(x, y, s, size, width, w=400, fill=None, fonte=None, lh=1.45, nome="paragrafo", **kw):
    fonte = fonte or PAL["ui"]
    n = max(8, int(width / (size * fator(fonte, w))))
    linhas = textwrap.wrap(s, n)
    T(x, y, linhas, size, w, fill, fonte, lh=lh, nome=nome, **kw)
    return len(linhas)


def R(x, y, w, h, rx=0, fill="#fff", stroke=None, sw=1, op=None, nome="ret", filt=None, extra=""):
    st = f' stroke="{stroke}" stroke-width="{sw}"' if stroke else ""
    o = f' opacity="{op}"' if op is not None else ""
    f = f' filter="url(#{filt})"' if filt else ""
    D.add(f'<rect id="{D.id(nome)}" x="{round(x, 1)}" y="{round(y, 1)}" width="{round(w, 1)}" height="{round(h, 1)}" '
          f'rx="{rx}" fill="{fill}"{st}{o}{f}{extra}/>')


def C(cx, cy, r, fill, stroke=None, sw=1, nome="circulo", op=None):
    st = f' stroke="{stroke}" stroke-width="{sw}"' if stroke else ""
    o = f' opacity="{op}"' if op is not None else ""
    D.add(f'<circle id="{D.id(nome)}" cx="{round(cx, 1)}" cy="{round(cy, 1)}" r="{r}" fill="{fill}"{st}{o}/>')


def E(cx, cy, rx, ry, fill, op=None, filt=None, nome="nuvem"):
    o = f' opacity="{op}"' if op is not None else ""
    f = f' filter="url(#{filt})"' if filt else ""
    D.add(f'<ellipse id="{D.id(nome)}" cx="{cx}" cy="{cy}" rx="{rx}" ry="{ry}" fill="{fill}"{o}{f}/>')


def PATH(d, fill="none", stroke=None, sw=2, nome="traco"):
    st = f' stroke="{stroke}" stroke-width="{sw}" stroke-linecap="round" stroke-linejoin="round"' if stroke else ""
    D.add(f'<path id="{D.id(nome)}" d="{d}" fill="{fill}"{st}/>')


def G(nome, transform=None, clip=None):
    t = f' transform="{transform}"' if transform else ""
    c = f' clip-path="url(#{clip})"' if clip else ""
    D.add(f'<g id="{D.id(nome)}"{t}{c}>')


def GE():
    D.add("</g>")


def simbolo(x, y, tam, fala, escuta=None, nome="simbolo"):
    s = tam / 512
    G(nome, f"translate({x} {y}) scale({round(s, 5)})")
    PATH(SIM_FALA, fill=fala, nome="simbolo-fala")
    PATH(SIM_ESCUTA, fill=escuta or fala, nome="simbolo-escuta")
    GE()


def logo(x, y, tam, cor, cor_escuta=None, cor_nome=None):
    """Símbolo + nome Ouvira na fonte de display da direção. `tam` = altura do símbolo; y = topo."""
    simbolo(x, y, tam, cor, cor_escuta, nome="logo-simbolo")
    fonte = PAL["display"]
    w = 400 if fonte == "Instrument Serif" else (800 if PAL["dw"] >= 800 else 600)
    size = tam * (1.25 if fonte == "Instrument Serif" else 1.05)
    T(x + tam * 1.32, y + tam * .82, "Ouvira", size, w, cor_nome or cor, fonte, ls=-tam * .03, nome="logo-nome")
    return tam * 1.32 + larg("Ouvira", size, fonte, w)


def pilula(x, y, s, size=14, h=36, fill=None, fg=None, stroke=None, w=500, fonte=None, padx=None, larg_fixa=None,
           anchor_dir=False, nome="pilula", seta=False):
    fonte = fonte or PAL["ui"]
    padx = padx if padx is not None else h * .5
    txt = s + (" ↗" if seta else "")
    lw = larg_fixa or larg(txt, size, fonte, w) + padx * 2
    if anchor_dir:
        x = x - lw
    R(x, y, lw, h, h / 2, fill or "none", stroke, 1.2, nome=nome)
    T(x + lw / 2, y + h / 2 + size * .36, txt, size, w, fg or PAL["ink"], fonte, "middle", nome=nome + "-texto")
    return lw


def defs_sombra(fid, dy=18, blur=24, op=.14, cor="#0E1A2B"):
    D.defs.append(f'<filter id="{fid}" x="-20%" y="-20%" width="140%" height="160%"><feDropShadow dx="0" dy="{dy}" '
                  f'stdDeviation="{blur / 2}" flood-color="{cor}" flood-opacity="{op}"/></filter>')


def defs_grad(gid, c1, c2, vert=True):
    a = 'x1="0" y1="0" x2="0" y2="1"' if vert else 'x1="0" y1="0" x2="1" y2="1"'
    D.defs.append(f'<linearGradient id="{gid}" {a}><stop offset="0" stop-color="{c1}"/><stop offset="1" stop-color="{c2}"/></linearGradient>')


def defs_clip(cid, x, y, w, h, rx):
    D.defs.append(f'<clipPath id="{cid}"><rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{rx}"/></clipPath>')


def defs_blur(fid, b=30):
    D.defs.append(f'<filter id="{fid}" x="-50%" y="-50%" width="200%" height="200%"><feGaussianBlur stdDeviation="{b}"/></filter>')


# ---------------------------------------------------------------- peças do produto (recriadas das telas do app)
def iniciais(i):
    return NOMES[i][:2].upper()


def avatar(cx, cy, r, i):
    C(cx, cy, r, PAL["spk"][i], nome="avatar")
    T(cx, cy + r * .36, iniciais(i), r * .9, 700, "#FFFFFF", anchor="middle", nome="avatar-iniciais")


def linha_tempo(x, y, w, h=12, legenda=True, cor_texto=None):
    """Barra de quem falou quando (cores spk) + legenda com %."""
    cx = x
    tot = sum(p for _, p in PARTES)
    G("linha-do-tempo")
    R(x, y, w, h, h / 2, PAL["line"], nome="linha-trilho")
    for i, (s, p) in enumerate(PARTES):
        pw = w * p / tot
        R(cx + (1 if i else 0), y, max(2, pw - 2), h, min(h / 2, 4), PAL["spk"][s], nome="linha-trecho")
        cx += pw
    if legenda:
        lx = x
        for i, (n, pct) in enumerate(PCT):
            C(lx + 5, y + h + 22, 5, PAL["spk"][i], nome="legenda-ponto")
            t = f"{n} {pct}%"
            T(lx + 16, y + h + 27, t, 13, 500, cor_texto or PAL["sec"], nome="legenda")
            lx += 16 + larg(t, 13, PAL["ui"], 500) + 22
    GE()


def fala(x, y, w, i, size=15, cor_texto=None):
    n, t, s = FALAS[i]
    spk = [0, 1, 2][i]
    avatar(x + 16, y + 6, 16, spk)
    T(x + 44, y + 11, n, size, 700, PAL["spk"][spk], nome="fala-nome")
    T(x + 44 + larg(n, size, PAL["ui"], 700) + 10, y + 11, t, size - 3, 500, PAL["sec"], nome="fala-hora")
    k = P(x + 44, y + 11 + size * 1.55, s, size, w - 44, 400, cor_texto or PAL["ink"], lh=1.45, nome="fala-texto")
    return 11 + size * 1.55 + (k - 1) * size * 1.45 + size * 1.4


def check(cx, cy, r, cor):
    C(cx, cy, r, cor, nome="check-fundo")
    PATH(f"M{cx - r * .45} {cy + r * .02}L{cx - r * .1} {cy + r * .38}L{cx + r * .5} {cy - r * .34}", stroke="#FFFFFF",
         sw=r * .28, nome="check")


def card_resumo(x, y, w, sombra=None, borda=True, titulo=True):
    """Card 'Resumo da reunião' com resumo e decisões."""
    nl = lambda t, ww, wt: len(textwrap.wrap(t, max(8, int(ww / (14 * fator(PAL["ui"], wt))))))
    h = (98 if titulo else 34) + sum(nl(t, w - 70, 400) * 20 + 8 for t in RESUMO) + 42 \
        + sum(nl(t, w - 76, 500) * 20 + 10 for t in DECISOES) + 14
    G("card-resumo")
    R(x, y, w, h, 22, PAL["surface"], PAL["line"] if borda else None, filt=sombra, nome="card-resumo-fundo")
    yy = y + 34
    if titulo:
        simbolo(x + 24, yy - 16, 20, PAL["ink"], PAL["accent"], nome="card-resumo-simbolo")
        T(x + 54, yy, "Resumo da reunião", 15, 700, nome="card-resumo-titulo")
        pilula(x + w - 20, yy - 19, "Pronta", 12, 26, PAL["accent_soft"], PAL["accent"], w=600, anchor_dir=True, nome="card-resumo-selo")
        T(x + 24, yy + 26, REUNIAO, 13, 500, PAL["sec"], nome="card-resumo-reuniao")
        yy += 64
    for s in RESUMO:
        C(x + 29, yy - 5, 3, PAL["ink"], nome="marcador")
        yy += P(x + 42, yy, s, 14, w - 70, 400, nome="resumo-item") * 20 + 8
    yy += 14
    T(x + 24, yy, "Decisões", 13, 700, PAL["sec"], ls=.3, nome="decisoes-titulo")
    yy += 28
    for s in DECISOES:
        check(x + 33, yy - 5, 9, PAL["accent"])
        yy += P(x + 52, yy, s, 14, w - 76, 500, nome="decisao") * 20 + 10
    GE()
    return h


def card_tarefas(x, y, w, sombra=None, borda=True, n=4):
    h = 70 + n * 52
    G("card-tarefas")
    R(x, y, w, h, 22, PAL["surface"], PAL["line"] if borda else None, filt=sombra, nome="card-tarefas-fundo")
    T(x + 24, y + 38, "Tarefas", 16, 700, nome="tarefas-titulo")
    pilula(x + 24 + larg("Tarefas", 16, PAL["ui"], 700) + 10, y + 22, "4", 12, 22, PAL["soft"], PAL["sec"], w=600, nome="tarefas-contagem")
    for k, (t, dono, prazo, feito) in enumerate(TAREFAS[:n]):
        yy = y + 62 + k * 52
        R(x + 16, yy, w - 32, 1, 0, PAL["line"], nome="tarefa-divisoria")
        if feito:
            check(x + 34, yy + 27, 9, PAL["accent"])
        else:
            R(x + 25, yy + 18, 18, 18, 6, "none", PAL["sec"], 1.5, nome="tarefa-caixa")
        maxc = int((w - 54 - 114) / (14 * fator(PAL["ui"], 500)))
        t = t if len(t) <= maxc else t[:maxc - 1].rstrip() + "…"
        T(x + 54, yy + 32, t, 14, 500, PAL["sec"] if feito else PAL["ink"], nome="tarefa")
        avatar(x + w - 96, yy + 27, 12, dono)
        pilula(x + w - 20, yy + 15, prazo, 11.5, 24, PAL["soft"], PAL["sec"], w=600, anchor_dir=True, padx=9, nome="tarefa-prazo")
    GE()
    return h


def pilula_meet(x, y, sombra=None):
    """Pílula da extensão sobre o Meet (docs/design/extensao/08-pilula-no-meet)."""
    w = 300
    G("pilula-extensao")
    R(x, y, w, 52, 26, "#FFFFFF", PAL["line"], filt=sombra, nome="pilula-fundo")
    C(x + 26, y + 26, 6, "#DC2626", nome="pilula-gravando")
    T(x + 42, y + 31, "Ouvira gravando", 14, 600, PAL["ink"], nome="pilula-rotulo")
    T(x + 160, y + 31, "12:48", 14, 500, PAL["sec"], nome="pilula-tempo")
    pilula(x + w - 8, y + 8, "Parar", 13, 36, PAL["ink"], "#FFFFFF", w=600, anchor_dir=True, padx=16, nome="pilula-parar")
    GE()


def tela_meet(x, y, w, h):
    """Janela escura de chamada com dois participantes e a pílula da extensão."""
    G("tela-meet")
    R(x, y, w, h, 20, "#1E2126", nome="meet-fundo")
    tw = (w - 36) / 2
    for k, i in enumerate((0, 1)):
        tx = x + 12 + k * (tw + 12)
        R(tx, y + 12, tw, h - 92, 14, "#2B2F36", nome="meet-quadro")
        avatar(tx + tw / 2, y + 12 + (h - 92) / 2, 30, i)
        T(tx + 12, y + h - 92, NOMES[i], 12, 500, "#E5E7EB", nome="meet-nome")
    pilula_meet(x + (w - 300) / 2, y + h - 66)
    GE()


def tela_app(x, y, s, sombra=None, menu=("Reuniões", "Tarefas", "Perguntar", "Conta")):
    """Tela da reunião no app (base 1200×760), escalada por `s`."""
    W, H = 1200, 760
    G("tela-app", f"translate({x} {y}) scale({s})")
    R(0, 0, W, H, 20, PAL["surface"], PAL["line"], 1.5, filt=sombra, nome="app-fundo")
    R(1, 1, 219, H - 2, 0, PAL["soft"], nome="app-menu")
    R(0, 0, 24, H, 0, "none", nome="app-menu-borda")
    simbolo(24, 26, 24, PAL["ink"], PAL["accent"], nome="app-simbolo")
    T(58, 45, "Ouvira", 19, 700, nome="app-nome")
    for k, it in enumerate(menu):
        yy = 92 + k * 44
        if k == 0:
            R(14, yy, 192, 36, 10, PAL["surface"], PAL["line"], nome="app-menu-ativo")
        T(30, yy + 23, it, 14, 600 if k == 0 else 500, PAL["ink"] if k == 0 else PAL["sec"], nome="app-menu-item")
        if it == "Tarefas":
            pilula(170, yy + 8, "4", 11, 20, PAL["accent"], "#FFFFFF", w=700, padx=7, nome="app-menu-badge")
    x0 = 252
    T(x0, 44, "Minhas reuniões  /  " + REUNIAO, 13, 500, PAL["sec"], nome="app-trilha")
    T(x0, 92, REUNIAO, 28, 700, ls=-.6, nome="app-titulo")
    pilula(x0 + larg(REUNIAO, 28, PAL["ui"], 700) + 4, 70, "Pronta", 12, 26, PAL["accent_soft"], PAL["accent"], w=600, nome="app-status")
    T(x0, 122, META, 13, 500, PAL["sec"], nome="app-meta")
    linha_tempo(x0, 146, 916, 12)
    T(x0, 230, "Resumo", 15, 700, nome="app-aba")
    R(x0, 242, 62, 2.5, 1, PAL["ink"], nome="app-aba-ativa")
    T(x0 + 96, 230, "Transcrição", 15, 500, PAL["sec"], nome="app-aba")
    T(x0 + 222, 230, "Tarefas 4", 15, 500, PAL["sec"], nome="app-aba")
    R(x0, 244, 916, 1, 0, PAL["line"], nome="app-abas-linha")
    yy = 276
    for i in range(3):
        yy += fala(x0, yy, 480, i) + 10
    R(780, 268, 388, 460, 16, PAL["soft"], nome="app-painel")
    T(804, 302, "Resumo", 16, 700, nome="app-painel-titulo")
    py = 334
    for s_ in RESUMO:
        C(809, py - 5, 3, PAL["ink"], nome="marcador")
        py += P(822, py, s_, 13.5, 320, nome="app-resumo") * 20 + 8
    py += 10
    T(804, py, "Decisões", 13, 700, PAL["sec"], nome="app-decisoes")
    py += 26
    for s_ in DECISOES:
        check(813, py - 5, 8.5, PAL["accent"])
        py += P(830, py, s_, 13.5, 310, 500, nome="app-decisao") * 20 + 10
    py += 8
    T(804, py, "Tarefas", 13, 700, PAL["sec"], nome="app-tarefas")
    py += 24
    for t, dono, prazo, feito in TAREFAS[:3]:
        R(804, py - 13, 15, 15, 5, "none", PAL["sec"], 1.4, nome="app-tarefa-caixa")
        T(830, py, t, 13.5, 500, nome="app-tarefa")
        avatar(1140, py - 5, 10, dono)
        py += 30
    GE()


def pergunta(x, y, w, escuro=False):
    fg = "#FFFFFF" if escuro else PAL["ink"]
    q = PERGUNTA
    qw = larg(q, 15, PAL["ui"], 500) + 36
    R(x + w - qw, y, qw, 44, 22, "#FFFFFF" if not escuro else "#FFFFFF", nome="pergunta-bolha")
    T(x + w - qw / 2, y + 27, q, 15, 500, PAL["ink"], anchor="middle", nome="pergunta")
    yy = y + 68
    simbolo(x, yy - 4, 26, fg, PAL.get("accent_claro", PAL["accent"]) if escuro else PAL["accent"], nome="resposta-simbolo")
    k = P(x + 40, yy + 14, RESPOSTA, 16, w - 40, 500, fg, nome="resposta")
    pilula(x + 40, yy + 14 + k * 23, REUNIAO + " · 00:03:29", 12, 26, "none", fg, "#FFFFFF" if escuro else PAL["line"],
           w=600, nome="resposta-trecho")


# ---------------------------------------------------------------- quadro de marca
def quadro_marca(oy):
    p = PAL
    G("quadro-marca", f"translate(0 {oy})")
    R(0, 0, 1440, 640, 0, p["bg"], nome="marca-fundo")
    T(64, 92, f"{D.p.upper()} · {p['nome']}", 52, p["dw"], p["ink"], p["display"], ls=p["dls"] * .6, nome="marca-titulo")
    T(64, 130, p["resumo"], 17, 400, p["sec"], nome="marca-resumo")
    # logos
    R(64, 168, 420, 170, 28, p["surface"], p["line"], nome="marca-logo-claro")
    logo(104, 225, 56, p["ink"], p["accent"])
    R(500, 168, 420, 170, 28, p["ink"], nome="marca-logo-escuro")
    logo(540, 225, 56, "#FFFFFF", p.get("accent_claro", "#FFFFFF"), "#FFFFFF")
    R(936, 168, 170, 170, 40, p["accent"], nome="marca-icone-app")
    simbolo(971, 203, 100, "#FFFFFF", nome="marca-icone-simbolo")
    R(1122, 168, 170, 170, 40, p["surface"], p["line"], nome="marca-icone-claro")
    simbolo(1157, 203, 100, p["ink"], p["accent"], nome="marca-icone-simbolo-claro")
    T(1308, 200, "Símbolo", 13, 700, p["ink"], nome="marca-rotulo")
    P(1308, 222, "“Fala e escuta”: forma mantida, só a cor muda.", 13, 110, 400, p["sec"], nome="marca-nota")
    # paleta
    T(64, 390, "Paleta", 15, 700, nome="marca-paleta-titulo")
    for i, (nome, hexa, uso) in enumerate(p["cores"]):
        cx = 64 + i * 140
        R(cx, 406, 124, 92, 18, hexa, p["line"], nome="marca-cor")
        par = "#FFFFFF" if contraste(hexa, "#FFFFFF") >= contraste(hexa, p["ink"]) else p["ink"]
        r = contraste(hexa, par)
        T(cx + 14, 486, "Aa", 18, 700, par, nome="marca-cor-amostra")
        T(cx, 522, nome, 13, 700, nome="marca-cor-nome")
        T(cx, 540, hexa, 13, 500, p["sec"], nome="marca-cor-hex")
        T(cx, 558, uso, 11.5, 400, p["sec"], nome="marca-cor-uso")
        nivel = "AAA" if r >= 7 else ("AA" if r >= 4.5 else ("AA grande" if r >= 3 else "só decorativo"))
        T(cx, 576, f"{'branco' if par == '#FFFFFF' else 'texto'} {fmt(r)} {nivel}", 11.5, 600,
          p["ink"], nome="marca-cor-contraste")
    # tipografia
    T(940, 390, "Tipografia (Google Fonts)", 15, 700, nome="marca-tipo-titulo")
    T(940, 470, "Aa", 76, p["dw"], p["ink"], p["display"], ls=p["dls"], nome="marca-tipo-display")
    T(1060, 432, p["display"], 17, 700, nome="marca-tipo-nome")
    T(1060, 454, "Títulos" + (f", peso {p['dw']}" if p["display"] != "Instrument Serif" else ", regular"), 13, 400, p["sec"], nome="marca-tipo-uso")
    T(1060, 484, p["ui"], 17, 700, p["ink"], p["ui"], nome="marca-tipo-nome-ui")
    T(1060, 506, "Texto e interface, 400–700", 13, 400, p["sec"], nome="marca-tipo-uso-ui")
    # botões
    bw = pilula(940, 540, "Entrar na lista", 15, 48, p["accent"] if D.p in "bc" else p["ink"], "#FFFFFF", w=600, nome="marca-botao")
    pilula(940 + bw + 12, 540, "Como funciona", 15, 48, "none", p["ink"], p["line"], w=600, nome="marca-botao-sec")
    GE()


# ---------------------------------------------------------------- direção A · Céu e navy
def nuvens(cx, cy, esc, fid):
    for dx, dy, rx, ry in ((0, 0, 120, 46), (-80, 18, 90, 34), (90, 14, 100, 38), (20, -26, 80, 40)):
        E(cx + dx * esc, cy + dy * esc, rx * esc, ry * esc, "#FFFFFF", .75, fid)


def desktop_A(oy):
    p = PAL
    defs_grad("gCeuA", "#B9D2EE", "#E6EFF9")
    defs_clip("cHeroA", 32, 100, 1376, 840, 44)
    defs_blur("fNuvemA", 18)
    defs_sombra("fSombraA", 24, 40, .16, p["ink"])
    defs_sombra("fSombraA2", 10, 20, .12, p["ink"])
    G("desktop", f"translate(0 {oy})")
    R(0, 0, 1440, 1800, 0, "#FFFFFF", nome="pagina")
    # nav
    logo(64, 34, 30, p["ink"], p["accent"])
    nx = 470
    for k, it in enumerate(NAV):
        nx += pilula(nx, 32, it, 15, 36, "none", p["ink"], p["line"] if k == 0 else None, 400, nome="nav-item") + 14
    pilula(1376, 30, "Entrar na lista", 15, 40, p["ink"], "#FFFFFF", w=500, anchor_dir=True, seta=True, nome="nav-cta")
    # hero
    G("hero", clip="cHeroA")
    R(32, 100, 1376, 840, 44, "url(#gCeuA)", nome="hero-ceu")
    nuvens(220, 210, 1.1, "fNuvemA")
    nuvens(1240, 330, .9, "fNuvemA")
    nuvens(1320, 150, .6, "fNuvemA")
    pw = larg("Para Google Meet, Teams, Zoom e arquivos de áudio", 14, p["ui"], 500) + 36
    pilula(720 - pw / 2, 156, "Para Google Meet, Teams, Zoom e arquivos de áudio", 14, 34, "#FFFFFF", p["ink"], w=500,
           nome="hero-tag")
    T(720, 262, H1[0], 76, 500, p["ink"], p["display"], "middle", p["dls"], nome="hero-titulo")
    T(720, 346, H1[1], 76, 500, p["ink"], p["display"], "middle", p["dls"], nome="hero-titulo")
    T(720, 404, SUB, 19, 400, p["sec"], anchor="middle", nome="hero-sub")
    R(470, 436, 500, 62, 31, "#FFFFFF", nome="hero-campo")
    T(498, 473, "seu@email.com", 16, 400, "#7A8799", nome="hero-campo-placeholder")
    pilula(962, 444, "Entrar na lista", 15, 46, p["ink"], "#FFFFFF", w=600, anchor_dir=True, nome="hero-botao")
    T(720, 528, NOTA, 13.5, 400, p["sec"], anchor="middle", nome="hero-nota")
    tela_app(200, 584, .867, "fSombraA")
    GE()
    card_tarefas(1050, 690, 330, "fSombraA2", n=3)
    pilula_meet(96, 780, "fSombraA2")
    # bento
    y = 1010
    pilula(64, y, "Recursos", 14, 32, "none", p["ink"], p["line"], 400, nome="secao-tag")
    T(640, y + 26, ["Cada fala tem nome, cor e horário. Você lê", "a conversa como ela aconteceu, e o que", "importa já vem separado."],
      32, 400, p["ink"], p["display"], ls=-.6, lh=1.25, nome="secao-titulo")
    y = 1170
    # card navy
    R(64, y, 432, 420, 32, p["ink"], nome="bento-escuro")
    simbolo(100, y + 38, 34, "#FFFFFF", "#8FB1F7", nome="bento-escuro-simbolo")
    T(100, y + 200, ["O áudio é apagado", "depois do processamento."], 30, 500, "#FFFFFF", p["display"], ls=-.5, lh=1.2,
      nome="bento-escuro-titulo")
    P(100, y + 290, "Transcrição e resumo ficam só no seu perfil. Nada é usado para treinar modelos.", 16, 340, 400,
      "#A9B6C8", nome="bento-escuro-texto")
    R(100, y + 352, 52, 30, 15, p["accent"], nome="bento-chave")
    C(137, y + 367, 11, "#FFFFFF", nome="bento-chave-botao")
    T(166, y + 373, "Áudio apagado após o processamento", 14, 500, "#A9B6C8", nome="bento-chave-rotulo")
    # card céu com o resumo
    R(520, y, 432, 420, 32, "url(#gCeuA)", nome="bento-ceu")
    nuvens(640, y + 60, .6, "fNuvemA")
    hr = card_resumo(552, y + 34, 368, "fSombraA2", borda=False)
    pilula(552, y + 34 + hr + 14, "Resumo, decisões e tarefas", 14, 34, "#FFFFFF", p["ink"], w=500, nome="bento-ceu-rotulo")
    # card dado
    R(976, y, 400, 420, 32, p["bg"], nome="bento-dado")
    T(1008, y + 92, "1 h 12 min", 60, 500, p["ink"], p["display"], ls=-2, nome="bento-dado-numero")
    T(1008, y + 128, REUNIAO, 16, 600, nome="bento-dado-rotulo")
    T(1008, y + 152, "3 falantes, cada um com sua cor.", 14, 400, p["sec"], nome="bento-dado-sub")
    for k, (n, pct) in enumerate(PCT):
        yy = y + 236 + k * 44
        T(1008, yy + 5, n, 14, 500, nome="bento-dado-nome")
        for d in range(12):
            C(1092 + d * 18, yy, 6.5, p["spk"][k] if d < round(pct / 4) else p["line"], nome="bento-dado-ponto")
        T(1344, yy + 5, f"{pct}%", 14, 600, anchor="end", nome="bento-dado-pct")
    linha_tempo(1008, y + 366, 336, 10, legenda=False)
    # faixa de fatos
    T(720, 1676, "Do jeito que a Ouvira trabalha", 22, 400, p["ink"], p["display"], "middle", nome="fatos-titulo")
    for k, (n, t) in enumerate((("pt-BR", "Transcrição feita para o português"), ("6 cores", "para separar quem fala"),
                                ("0", "arquivos de áudio guardados"), ("1 e-mail", "quando o resumo fica pronto"))):
        cx = 250 + k * 314
        T(cx, 1748, n, 44, 500, p["ink"], p["display"], "middle", -1, nome="fatos-numero")
        T(cx, 1778, t, 14, 400, p["sec"], anchor="middle", nome="fatos-rotulo")
    GE()
    return 1800


# ---------------------------------------------------------------- direção B · Ardósia
def desktop_B(oy):
    p = PAL
    p["accent_claro"] = "#7FD1B0"
    defs_grad("gArdosiaB", p["slate"], p["slate2"])
    defs_clip("cHeroB", 32, 96, 1376, 800, 36)
    defs_sombra("fSombraB", 24, 44, .28, "#111827")
    defs_sombra("fSombraB2", 10, 20, .12, "#111827")
    G("desktop", f"translate(0 {oy})")
    R(0, 0, 1440, 1860, 0, p["bg"], nome="pagina")
    logo(64, 30, 30, p["ink"], p["accent"])
    nx = 260
    for it in NAV:
        T(nx, 52, it, 15, 500, p["ink"], nome="nav-item")
        nx += larg(it, 15, p["ui"], 500) + 34
    T(1190, 52, "Entrar", 15, 500, p["ink"], anchor="end", nome="nav-entrar")
    pilula(1376, 28, "Entrar na lista", 15, 44, p["ink"], "#FFFFFF", w=500, anchor_dir=True, nome="nav-cta")
    G("hero", clip="cHeroB")
    R(32, 96, 1376, 800, 36, "url(#gArdosiaB)", nome="hero-ardosia")
    T(64, 400, "Ouvira", 330, 400, "#FFFFFF", p["display"], ls=-8, op=.96, nome="hero-palavra")
    tela_app(780, 250, .62, "fSombraB")
    card_resumo(700, 560, 360, "fSombraB", borda=False)
    T(80, 520, H1, 54, 400, "#FFFFFF", p["display"], ls=-.6, lh=1.08, nome="hero-titulo")
    P(80, 650, SUB, 18, 470, 400, "#DCE3EC", nome="hero-sub")
    bw = pilula(80, 714, "Entrar na lista", 15, 50, "#FFFFFF", p["ink"], w=600, nome="hero-botao")
    pilula(80 + bw + 12, 714, "Como funciona", 15, 50, "none", "#FFFFFF", "#FFFFFF", w=500, nome="hero-botao-sec")
    T(80, 810, NOTA, 13.5, 400, "#C6D0DC", nome="hero-nota")
    GE()
    # seção editorial
    y = 980
    T(64, y + 40, ["O que importa, separado", "do que foi só conversa."], 52, 400, p["ink"], p["display"], ls=-.8, lh=1.08, nome="secao-titulo")
    P(64, y + 170, "Cada fala tem nome, cor e horário. No fim, você recebe o resumo, as decisões e as tarefas com dono e prazo.",
      17, 520, 400, p["sec"], nome="secao-texto")
    for k, (t, d) in enumerate((("Quem falou o quê", "Cada fala tem nome, cor e horário."),
                                ("Pergunte às suas reuniões", "Resposta em português, com o trecho original."),
                                ("Link para compartilhar", "Quem não tem conta lê o resumo."))):
        yy = y + k * 104
        R(760, yy, 616, 92, 22, p["slate"], nome="lista-card")
        R(776, yy + 14, 64, 64, 16, p["slate2"], nome="lista-miniatura")
        if k == 0:
            for j, s in enumerate((0, 1, 2, 0)):
                R(788, yy + 30 + j * 9, [40, 26, 34, 18][j], 5, 2.5, p["spk"][s] if s else "#7FD1B0", nome="mini-fala")
        elif k == 1:
            R(788, yy + 30, 40, 16, 8, "#FFFFFF", nome="mini-pergunta")
            R(788, yy + 52, 30, 6, 3, "#C6D0DC", nome="mini-resposta")
        else:
            R(786, yy + 38, 44, 16, 8, "none", "#FFFFFF", 2, nome="mini-link")
        T(860, yy + 40, t, 19, 600, "#FFFFFF", nome="lista-titulo")
        T(860, yy + 66, d, 14.5, 400, "#DCE3EC", nome="lista-texto")
    # bento
    y = 1330
    R(64, y, 560, 400, 28, p["slate"], nome="bento-ardosia")
    T(100, y + 60, "Resumo, decisões e tarefas", 30, 400, "#FFFFFF", p["display"], ls=-.3, nome="bento-titulo")
    T(100, y + 90, "Prontos quando a reunião termina.", 15, 400, "#DCE3EC", nome="bento-texto")
    G("bento-recorte")
    card_tarefas(100, y + 124, 488, borda=False, n=3)
    GE()
    R(648, y, 352, 400, 28, "#1E2126", nome="bento-meet")
    tela_meet(664, y + 16, 320, 300)
    T(680, y + 360, "Grave pelo Chrome, no Meet ou no Teams.", 15, 500, "#E5E7EB", nome="bento-meet-texto")
    R(1024, y, 352, 400, 28, p["stone"], nome="bento-pedra")
    T(1056, y + 60, "Pergunte", 30, 400, p["ink"], p["display"], nome="bento-pedra-titulo")
    T(1056, y + 88, "às suas reuniões.", 15, 400, p["sec"], nome="bento-pedra-texto")
    pergunta(1056, y + 150, 288)
    # passos 1-2-3
    y = 1810
    T(64, y - 8, "Fácil como 1, 2, 3.", 30, 400, p["ink"], p["display"], nome="passos-titulo")
    for k, (t, d) in enumerate(PASSOS):
        x = 420 + k * 330
        C(x + 16, y - 18, 16, "none", p["ink"], 1.5, nome="passo-numero-anel")
        T(x + 16, y - 12, str(k + 1), 15, 600, anchor="middle", nome="passo-numero")
        T(x + 44, y - 12, t, 17, 600, nome="passo-titulo")
    GE()
    return 1860


# ---------------------------------------------------------------- direção C · Tinta e papel
def desktop_C(oy):
    p = PAL
    p["accent_claro"] = "#8EA2FF"
    defs_sombra("fSombraC", 28, 50, .18, "#000000")
    defs_sombra("fSombraC2", 4, 0, 1, "#0B0B0C")
    G("desktop", f"translate(0 {oy})")
    R(0, 0, 1440, 2030, 0, p["bg"], nome="pagina")
    R(0, 0, 1440, 1000, 0, p["gray"], nome="hero-fundo")
    # nav flutuante
    R(40, 26, 236, 44, 22, "#FFFFFF", p["line"], nome="nav-selo")
    C(64, 48, 6, "#16A34A", nome="nav-selo-ponto")
    T(80, 53, "Lista de espera aberta", 14.5, 500, nome="nav-selo-texto")
    nw = 70 + sum(larg(it, 15.5, p["ui"], 600) + 28 for it in NAV)
    nx = 720 - nw / 2
    R(nx, 20, nw, 56, 28, "#FFFFFF", p["line"], nome="nav-pilula")
    C(nx + 30, 48, 20, p["ink"], nome="nav-simbolo-fundo")
    simbolo(nx + 18, 36, 24, "#FFFFFF", nome="nav-simbolo")
    xx = nx + 66
    for it in NAV:
        T(xx, 54, it, 15.5, 600, nome="nav-item")
        xx += larg(it, 15.5, p["ui"], 600) + 28
    pilula(1400, 26, "Entrar na lista", 14.5, 44, "#FFFFFF", p["ink"], p["line"], w=600, anchor_dir=True, nome="nav-cta")
    T(720, 250, H1[0], 92, 800, p["ink"], p["display"], "middle", -3.5, nome="hero-titulo")
    T(720, 346, H1[1], 92, 800, p["ink"], p["display"], "middle", -3.5, nome="hero-titulo")
    T(720, 412, SUB, 20, 400, p["ink"], anchor="middle", nome="hero-sub")
    R(484, 446, 300, 60, 30, "#FFFFFF", p["line"], nome="hero-campo")
    T(510, 482, "seu@email.com", 16, 400, "#8A8A8D", nome="hero-campo-placeholder")
    pilula(796, 446, "Entrar na lista", 17, 60, p["accent"], "#FFFFFF", w=600, padx=34, nome="hero-botao")
    T(720, 538, NOTA, 13.5, 400, p["sec"], anchor="middle", nome="hero-nota")
    # produtos empilhados e inclinados
    G("hero-pilha", "rotate(-3 720 820)")
    tela_app(300, 610, .7, "fSombraC")
    GE()
    G("hero-pilha-resumo", "rotate(-7 300 800)")
    card_resumo(120, 650, 360, "fSombraC")
    GE()
    G("hero-pilha-tarefas", "rotate(6 1200 800)")
    card_tarefas(1000, 640, 360, "fSombraC")
    GE()
    pilula_meet(570, 930, "fSombraC")
    # bento
    y = 1230
    pilula(64, y, "Recursos", 14, 32, "none", p["ink"], p["ink"], 600, nome="secao-tag")
    T(64, y + 104, ["Feito para quem passa", "o dia em reunião."], 64, 800, p["ink"], p["display"], ls=-2.4, lh=1.02, nome="secao-titulo")
    P(940, y + 76, "Pergunte em português, veja quem falou o quê e compartilhe o resumo com quem não estava lá.", 18, 430, 400,
      p["sec"], nome="secao-texto")
    y = 1430
    R(64, y, 760, 340, 32, p["ink"], nome="bento-preto")
    T(104, y + 64, "Pergunte às suas reuniões", 34, 800, "#FFFFFF", p["display"], ls=-1, nome="bento-preto-titulo")
    T(104, y + 96, "Receba a resposta com o trecho original.", 16, 400, "#B5B5B8", nome="bento-preto-texto")
    pergunta(104, y + 140, 600, escuro=True)
    R(848, y, 528, 340, 32, p["accent"], nome="bento-cobalto")
    simbolo(888, y + 40, 40, "#FFFFFF", nome="bento-cobalto-simbolo")
    T(888, y + 200, ["O áudio é apagado", "depois do processamento."], 34, 800, "#FFFFFF", p["display"], ls=-1, lh=1.08,
      nome="bento-cobalto-titulo")
    T(888, y + 290, "Nada do que você grava é usado para treinar modelos.", 15.5, 400, "#DDE3FF", nome="bento-cobalto-texto")
    y = 1794
    R(64, y, 760, 200, 32, p["gray"], nome="bento-cinza")
    T(104, y + 56, "Quem falou o quê", 26, 800, p["ink"], p["display"], ls=-.6, nome="bento-cinza-titulo")
    T(104, y + 84, "Cada fala tem nome, cor e horário.", 15, 400, p["sec"], nome="bento-cinza-texto")
    linha_tempo(104, y + 120, 680, 14)
    R(848, y, 528, 200, 32, "#FFFFFF", p["ink"], 2, nome="bento-link")
    T(888, y + 56, "Link para compartilhar", 26, 800, p["ink"], p["display"], ls=-.6, nome="bento-link-titulo")
    R(888, y + 92, 448, 52, 26, p["gray"], nome="bento-link-campo")
    T(912, y + 124, "ouvira.app/r/8fK2m", 15, 600, p["sec"], nome="bento-link-url")
    pilula(1330, y + 98, "Copiar", 14, 40, p["accent"], "#FFFFFF", w=600, anchor_dir=True, nome="bento-link-botao")
    GE()
    return 2030


# ---------------------------------------------------------------- direção D · A + C
# Provas só com fatos do produto (docs/ouvira.md, MeetingPipeline.MAX_DURATION_SEC = 2 h, áudio apagado no fim
# do pipeline). Nada de Perguntar, Compartilhar nem extensão: só o MVP (v0.1).
MENU_MVP = ("Reuniões", "Conta")
PROVAS = [("lingua", "Português", "Transcrição, resumo e tarefas feitos para reuniões em português do Brasil."),
          ("relogio", "Até 2 h", "Por reunião, num arquivo só. Quem falou o quê do começo ao fim."),
          ("apagado", "Áudio apagado", "Some assim que o processamento termina. Fica só o texto, no seu perfil."),
          ("arquivo", "Qualquer gravação", "Do Meet, do Teams, do Zoom ou um áudio do celular. É só enviar o arquivo.")]
ETAPAS = [("Transcrevendo em português", True), ("Separando quem falou", True), ("Escrevendo resumo e tarefas", False),
          ("Apagando o áudio", False)]


def icone(tipo, x, y, tam=48, fundo=None, cor=None):
    """Ícones simples desenhados em vetor (caixa tam×tam, topo-esquerdo em x, y)."""
    fundo, cor = fundo or PAL["accent_soft"], cor or PAL["accent"]
    G("icone-" + tipo)
    R(x, y, tam, tam, tam * .32, fundo, nome="icone-fundo")
    cx, cy, u = x + tam / 2, y + tam / 2, tam / 48
    if tipo == "lingua":
        R(cx - 14 * u, cy - 11 * u, 28 * u, 20 * u, 7 * u, "none", cor, 2.4 * u, nome="icone-balao")
        PATH(f"M{cx - 6 * u} {cy + 9 * u}L{cx - 9 * u} {cy + 15 * u}L{cx} {cy + 9 * u}", stroke=cor, sw=2.4 * u, nome="icone-balao-ponta")
        T(cx, cy + 4 * u, "pt", 12 * u, 800, cor, anchor="middle", nome="icone-pt")
    elif tipo == "relogio":
        C(cx, cy, 14 * u, "none", cor, 2.4 * u, nome="icone-relogio")
        PATH(f"M{cx} {cy - 8 * u}L{cx} {cy}L{cx + 6 * u} {cy + 4 * u}", stroke=cor, sw=2.4 * u, nome="icone-ponteiros")
    elif tipo == "apagado":
        for k, hh in enumerate((8, 16, 22, 14, 8)):
            R(cx - 13 * u + k * 6 * u, cy - hh / 2 * u, 3 * u, hh * u, 1.5 * u, cor, op=.45, nome="icone-onda")
        PATH(f"M{cx - 15 * u} {cy + 13 * u}L{cx + 15 * u} {cy - 13 * u}", stroke=cor, sw=2.8 * u, nome="icone-risco")
    elif tipo == "arquivo":
        PATH(f"M{cx - 10 * u} {cy - 14 * u}H{cx + 4 * u}L{cx + 11 * u} {cy - 7 * u}V{cy + 14 * u}H{cx - 10 * u}Z",
             stroke=cor, sw=2.4 * u, nome="icone-arquivo")
        PATH(f"M{cx - 4 * u} {cy + 6 * u}V{cy - 4 * u}M{cx - 8 * u} {cy}L{cx - 4 * u} {cy - 4 * u}L{cx} {cy}",
             stroke=cor, sw=2.4 * u, nome="icone-seta")
    GE()


def quadro_marca_D(oy):
    p = PAL
    G("quadro-marca", f"translate(0 {oy})")
    R(0, 0, 1440, 920, 0, p["bg"], nome="marca-fundo")
    T(64, 96, "D · A + C", 56, 800, p["ink"], p["display"], ls=-2, nome="marca-titulo")
    T(64, 134, p["resumo"], 17, 400, p["sec"], nome="marca-resumo")
    R(64, 172, 420, 150, 28, p["surface"], p["line"], nome="marca-logo-claro")
    logo(104, 219, 56, p["ink"], p["accent"])
    R(500, 172, 420, 150, 28, p["ink"], nome="marca-logo-escuro")
    logo(540, 219, 56, "#FFFFFF", p["accent_claro"], "#FFFFFF")
    R(936, 172, 150, 150, 36, p["accent"], nome="marca-icone-app")
    simbolo(966, 202, 90, "#FFFFFF", nome="marca-icone-simbolo")
    R(1102, 172, 150, 150, 36, p["surface"], p["line"], nome="marca-icone-claro")
    simbolo(1132, 202, 90, p["ink"], p["accent"], nome="marca-icone-simbolo-claro")
    T(1272, 204, "Símbolo", 13, 700, p["ink"], nome="marca-rotulo")
    P(1272, 226, "“Fala e escuta”: forma mantida, só a cor muda.", 13, 110, 400, p["sec"], nome="marca-nota")
    # as duas opções de acento
    T(64, 378, "Acento: um só azul vivo, duas opções", 15, 700, nome="marca-acento-titulo")
    motivos = {"#2459E8": "Mais luminoso e com 3,0:1 contra o navy: as duas metades do símbolo e o botão azul "
                          "não se confundem com o navy, que é a cor de ação.",
               "#1F3FD1": "Mais denso (AAA com branco), mas só 2,2:1 contra o navy: no símbolo a metade azul "
                          "quase some e o card cheio fica pesado no céu claro."}
    for i, (hexa, nome) in enumerate(p["acentos"]):
        x, y = 64 + i * 664, 396
        escolhida = hexa == p["accent"]
        R(x, y, 648, 250, 28, p["surface"], p["ink"] if escolhida else p["line"], 2 if escolhida else 1, nome="marca-acento-painel")
        R(x + 28, y + 28, 112, 112, 24, hexa, nome="marca-acento-cor")
        T(x + 28, y + 166, nome, 14, 700, nome="marca-acento-nome")
        T(x + 28, y + 186, hexa, 13, 500, p["sec"], nome="marca-acento-hex")
        simbolo(x + 168, y + 28, 112, p["ink"], hexa, nome="marca-acento-simbolo")
        pilula(x + 312, y + 36, "Entrar na lista", 15, 48, hexa, "#FFFFFF", w=600, nome="marca-acento-botao")
        pilula(x + 620, y + 24, "Usada no layout" if escolhida else "Alternativa", 12, 26,
               p["ink"] if escolhida else p["soft"], "#FFFFFF" if escolhida else p["sec"], w=600, anchor_dir=True,
               nome="marca-acento-selo")
        for k, (rot, a, b) in enumerate((("Branco sobre o azul", "#FFFFFF", hexa), ("Azul sobre névoa", hexa, p["bg"]),
                                         ("Azul × navy (símbolo)", hexa, p["ink"]))):
            r = contraste(a, b)
            nivel = ("AAA" if r >= 7 else "AA" if r >= 4.5 else "AA grande" if r >= 3 else "baixo") if k < 2 else \
                ("separa bem" if r >= 3 else "pouca separação")
            T(x + 312, y + 112 + k * 22, f"{rot}: {fmt(r)} {nivel}", 13, 600 if k == 0 else 500,
              p["ink"] if k == 0 else p["sec"], nome="marca-acento-contraste")
        P(x + 28, y + 222, motivos.get(hexa, ""), 12.5, 600, 400, p["sec"], lh=1.35, nome="marca-acento-motivo")
    # paleta
    T(64, 700, "Paleta", 15, 700, nome="marca-paleta-titulo")
    for i, (nome, hexa, uso) in enumerate(p["cores"]):
        cx = 64 + i * 140
        R(cx, 716, 124, 92, 18, hexa, p["line"], nome="marca-cor")
        par = "#FFFFFF" if contraste(hexa, "#FFFFFF") >= contraste(hexa, p["ink"]) else p["ink"]
        r = contraste(hexa, par)
        T(cx + 14, 796, "Aa", 18, 700, par, nome="marca-cor-amostra")
        T(cx, 832, nome, 13, 700, nome="marca-cor-nome")
        T(cx, 850, hexa, 13, 500, p["sec"], nome="marca-cor-hex")
        T(cx, 868, uso, 11.5, 400, p["sec"], nome="marca-cor-uso")
        nivel = "AAA" if r >= 7 else ("AA" if r >= 4.5 else "AA grande")
        T(cx, 886, f"{'branco' if par == '#FFFFFF' else 'texto'} {fmt(r)} {nivel}", 11.5, 600, p["ink"], nome="marca-cor-contraste")
    # tipografia + botões
    T(940, 700, "Tipografia (Google Fonts)", 15, 700, nome="marca-tipo-titulo")
    T(940, 782, "Aa", 76, 800, p["ink"], p["display"], ls=-3, nome="marca-tipo-display")
    T(1060, 742, "Bricolage Grotesque", 17, 700, nome="marca-tipo-nome")
    T(1060, 764, "Títulos, peso 800 (instância estática)", 13, 400, p["sec"], nome="marca-tipo-uso")
    T(1060, 794, "Inter", 17, 700, nome="marca-tipo-nome-ui")
    T(1060, 816, "Texto e interface, 400–700", 13, 400, p["sec"], nome="marca-tipo-uso-ui")
    bw = pilula(940, 846, "Entrar na lista", 15, 48, p["ink"], "#FFFFFF", w=600, nome="marca-botao")
    pilula(940 + bw + 12, 846, "Como funciona", 15, 48, "none", p["ink"], p["line"], w=600, nome="marca-botao-sec")
    GE()


def nav_pilula_D(cx, y, itens, size=15.5):
    p = PAL
    nw = 74 + sum(larg(it, size, p["ui"], 500) + 30 for it in itens)
    nx = cx - nw / 2
    R(nx, y, nw, 58, 29, "#FFFFFF", filt="fSombraD3", nome="nav-pilula")
    C(nx + 31, y + 29, 21, p["ink"], nome="nav-simbolo-fundo")
    simbolo(nx + 19, y + 17, 24, "#FFFFFF", p["accent_claro"], nome="nav-simbolo")
    xx = nx + 68
    for it in itens:
        T(xx, y + 35, it, size, 500, nome="nav-item")
        xx += larg(it, size, p["ui"], 500) + 30


def selo_lista(x, y, size=14.5, h=46):
    w = larg("Lista de espera aberta", size, PAL["ui"], 600) + 58
    R(x, y, w, h, h / 2, "#FFFFFF", filt="fSombraD3", nome="nav-selo")
    C(x + 24, y + h / 2, 5.5, "#16A34A", nome="nav-selo-ponto")
    C(x + 24, y + h / 2, 10, "#16A34A", op=.18, nome="nav-selo-halo")
    T(x + 40, y + h / 2 + size * .36, "Lista de espera aberta", size, 600, nome="nav-selo-texto")
    return w


def desktop_D(oy):
    p = PAL
    defs_grad("gCeuD", "#B9D2EE", "#EAF2FB")
    defs_grad("gCeuD2", "#CFE0F2", "#F1F6FC")
    defs_clip("cHeroD", 24, 16, 1392, 960, 44)
    defs_clip("cBentoD", 848, 1900, 528, 400, 32)
    defs_blur("fNuvemD", 18)
    defs_sombra("fSombraD", 30, 50, .18, p["ink"])
    defs_sombra("fSombraD2", 14, 26, .14, p["ink"])
    defs_sombra("fSombraD3", 6, 16, .10, p["ink"])
    H = 2860
    G("desktop", f"translate(0 {oy})")
    R(0, 0, 1440, H, 0, "#FFFFFF", nome="pagina")
    # hero de céu
    G("hero", clip="cHeroD")
    R(24, 16, 1392, 960, 44, "url(#gCeuD)", nome="hero-ceu")
    nuvens(210, 250, 1.2, "fNuvemD")
    nuvens(1250, 360, 1.0, "fNuvemD")
    nuvens(1330, 160, .6, "fNuvemD")
    nuvens(140, 640, .8, "fNuvemD")
    nuvens(1300, 760, .9, "fNuvemD")
    GE()
    # menu em pílula flutuante (C)
    selo_lista(48, 44)
    nav_pilula_D(720, 38, NAV)
    pilula(1392, 44, "Entrar na lista", 15, 46, p["ink"], "#FFFFFF", w=600, anchor_dir=True, seta=True, nome="nav-cta")
    # título pesado (C) em navy (A)
    T(720, 252, H1[0], 92, 800, p["ink"], p["display"], "middle", -3.5, nome="hero-titulo")
    T(720, 350, H1[1], 92, 800, p["ink"], p["display"], "middle", -3.5, nome="hero-titulo")
    T(720, 414, SUB, 20, 400, p["sec"], anchor="middle", nome="hero-sub")
    R(470, 448, 500, 64, 32, "#FFFFFF", filt="fSombraD3", nome="hero-campo")
    T(500, 486, "seu@email.com", 16, 400, "#7A8799", nome="hero-campo-placeholder")
    pilula(962, 456, "Entrar na lista", 16, 48, p["ink"], "#FFFFFF", w=600, anchor_dir=True, nome="hero-botao")
    T(720, 546, NOTA, 13.5, 400, p["sec"], anchor="middle", nome="hero-nota")
    # produto real, inclinado e flutuando (C)
    G("hero-app", "rotate(-2 720 900)")
    tela_app(280, 612, .733, "fSombraD", menu=MENU_MVP)
    GE()
    G("hero-resumo", "rotate(-6 260 860)")
    card_resumo(92, 690, 350, "fSombraD2", borda=False)
    GE()
    G("hero-tarefas", "rotate(5 1190 820)")
    card_tarefas(1010, 676, 350, "fSombraD2", borda=False)
    GE()
    # provas: só fatos do produto
    y = 1250
    T(64, y, "Fatos, não promessas.", 44, 800, p["ink"], p["display"], ls=-1.6, nome="provas-titulo")
    T(1376, y, "Tudo aqui já vale para a primeira versão.", 16, 400, p["sec"], anchor="end", nome="provas-sub")
    for k, (ic, tit, txt) in enumerate(PROVAS):
        x = 64 + k * 334
        R(x, y + 40, 310, 236, 28, p["bg"], nome="prova-card")
        icone(ic, x + 28, y + 68)
        T(x + 28, y + 166, tit, 30, 800, p["ink"], p["display"], ls=-1, nome="prova-titulo")
        P(x + 28, y + 198, txt, 14.5, 254, 400, p["sec"], lh=1.45, nome="prova-texto")
    # bento
    y = 1650
    pilula(64, y, "Recursos", 14, 32, "none", p["ink"], p["ink"], 600, nome="secao-tag")
    T(64, y + 110, ["Feito para quem passa", "o dia em reunião."], 64, 800, p["ink"], p["display"], ls=-2.4, lh=1.02, nome="secao-titulo")
    P(940, y + 82, "Envie a gravação e receba a conversa separada por falante, com resumo, decisões e tarefas.", 18, 430,
      400, p["sec"], nome="secao-texto")
    y = 1900
    # (a) céu com a linha do tempo de quem falou (A)
    R(64, y, 760, 400, 32, "url(#gCeuD2)", nome="bento-ceu")
    T(104, y + 62, "Quem falou o quê", 32, 800, p["ink"], p["display"], ls=-1, nome="bento-ceu-titulo")
    T(104, y + 92, "Cada fala tem nome, cor e horário. Dá para renomear os falantes.", 15.5, 400, p["sec"], nome="bento-ceu-texto")
    R(104, y + 122, 680, 246, 22, "#FFFFFF", filt="fSombraD3", nome="bento-ceu-painel")
    linha_tempo(128, y + 148, 632, 12)
    yy = y + 216
    for i in range(2):
        yy += fala(128, yy, 620, i, 14) + 4
    # (b) card de cor cheia, azul vivo (C)
    R(848, y, 528, 400, 32, p["accent"], nome="bento-azul")
    G("bento-azul-recorte", clip="cBentoD")
    T(888, y + 66, ["Tarefas com", "dono e prazo."], 36, 800, "#FFFFFF", p["display"], ls=-1.2, lh=1.05, nome="bento-azul-titulo")
    G("bento-azul-tarefas", "rotate(-4 1110 2170)")
    card_tarefas(900, y + 156, 430, "fSombraD", borda=False, n=3)
    GE()
    GE()
    # (c) navy com o resumo flutuando
    y = 2324
    R(64, y, 620, 460, 32, p["ink"], nome="bento-navy")
    simbolo(104, y + 40, 34, "#FFFFFF", p["accent_claro"], nome="bento-navy-simbolo")
    T(104, y + 150, ["Resumo e", "decisões."], 36, 800, "#FFFFFF", p["display"], ls=-1.2, lh=1.05, nome="bento-navy-titulo")
    P(104, y + 246, "Escritos a partir da transcrição. Tudo editável antes de mandar para o time.", 15.5, 200, 400,
      "#C3CEDC", nome="bento-navy-texto")
    G("bento-navy-resumo", "rotate(3 500 2560)")
    card_resumo(330, y + 34, 318, "fSombraD", borda=False)
    GE()
    # (d) do arquivo ao resumo: etapas reais do pipeline
    R(708, y, 668, 460, 32, p["bg"], nome="bento-etapas")
    T(748, y + 62, "Do arquivo ao resumo", 32, 800, p["ink"], p["display"], ls=-1, nome="bento-etapas-titulo")
    T(748, y + 92, "Envie e feche a aba. A Ouvira processa uma reunião por vez.", 15.5, 400, p["sec"], nome="bento-etapas-texto")
    G("bento-etapas-cartao")
    R(748, y + 126, 588, 296, 22, "#FFFFFF", filt="fSombraD3", nome="etapas-fundo")
    icone("arquivo", 772, y + 150, 44)
    T(830, y + 170, "planejamento-projeto-x.m4a", 15, 600, nome="etapas-arquivo")
    T(830, y + 190, "1 h 12 min · enviado agora", 13, 500, p["sec"], nome="etapas-arquivo-meta")
    pilula(1312, y + 158, "Processando", 12, 26, p["accent_soft"], p["accent"], w=600, anchor_dir=True, nome="etapas-status")
    R(772, y + 214, 540, 1, 0, p["line"], nome="etapas-divisoria")
    for k, (t, feito) in enumerate(ETAPAS):
        ey = y + 252 + k * 42
        if feito:
            check(785, ey - 5, 10, p["accent"])
        elif k == 2:
            C(785, ey - 5, 10, "none", p["line"], 2.4, nome="etapa-anel")
            PATH(f"M785 {ey - 15}A10 10 0 0 1 795 {ey - 5}", stroke=p["accent"], sw=2.4, nome="etapa-progresso")
        else:
            C(785, ey - 5, 10, "none", p["line"], 2, nome="etapa-pendente")
        T(808, ey, t, 15, 600 if k == 2 else 500, p["ink"] if feito or k == 2 else p["sec"], nome="etapa")
    GE()
    GE()
    return H


def mobile_D(oy):
    p = PAL
    W = 390
    defs_grad("gCeuDm", "#B9D2EE", "#EAF2FB")
    defs_grad("gCeuDm2", "#CFE0F2", "#F1F6FC")
    defs_clip("cHeroDm", 8, 8, W - 16, 790, 30)
    defs_clip("cAzulDm", 16, 0, W - 32, 9999, 26)
    defs_blur("fNuvemDm", 12)
    defs_sombra("fSombraDm", 16, 30, .18, p["ink"])
    defs_sombra("fSombraD3m", 6, 16, .10, p["ink"])
    G("celular", f"translate(0 {oy})")
    R(0, 0, W, 9999, 0, "#FFFFFF", nome="celular-fundo")
    i_fundo = len(D.out) - 1
    G("celular-hero", clip="cHeroDm")
    R(8, 8, W - 16, 790, 30, "url(#gCeuDm)", nome="celular-hero-ceu")
    nuvens(70, 110, .5, "fNuvemDm")
    nuvens(340, 250, .45, "fNuvemDm")
    nuvens(60, 560, .45, "fNuvemDm")
    GE()
    selo_lista(20, 24, 13, 40)
    R(W - 64, 24, 44, 40, 20, "#FFFFFF", filt="fSombraD3", nome="celular-menu")
    for k in range(2):
        R(W - 52, 39 + k * 8, 20, 2, 1, p["ink"], nome="celular-menu-linha")
    T(W / 2, 148, ["A reunião", "acabou. O resumo", "já está pronto."], 44, 800, p["ink"], p["display"], "middle", -1.8,
      lh=1.02, nome="celular-titulo")
    T(W / 2, 302, ["Transcrição em português com quem falou", "o quê, resumo, decisões e tarefas."], 15, 400, p["sec"],
      anchor="middle", lh=1.45, nome="celular-sub")
    R(28, 350, W - 56, 52, 26, "#FFFFFF", filt="fSombraD3m", nome="celular-campo")
    T(50, 382, "seu@email.com", 15, 400, "#7A8799", nome="celular-campo-placeholder")
    pilula(28, 412, "Entrar na lista", 16, 52, p["ink"], "#FFFFFF", w=600, larg_fixa=W - 56, nome="celular-botao")
    T(W / 2, 492, NOTA, 12, 400, p["sec"], anchor="middle", nome="celular-nota")
    G("celular-produto", "rotate(-3 195 740)")
    hr = card_resumo(34, 534, W - 68, "fSombraDm", borda=False)
    GE()
    # provas 2×2
    y = 534 + hr + 90
    T(16, y, "Fatos, não promessas.", 28, 800, p["ink"], p["display"], ls=-1, nome="celular-provas-titulo")
    for k, (ic, tit, txt) in enumerate(PROVAS):
        x, yy = 16 + (k % 2) * 183, y + 24 + (k // 2) * 232
        R(x, yy, 175, 220, 24, p["bg"], nome="celular-prova")
        icone(ic, x + 18, yy + 18, 40)
        P(x + 18, yy + 94, tit, 21, 140, 800, p["ink"], p["display"], lh=1.05, ls=-.6, nome="celular-prova-titulo")
        nt = len(textwrap.wrap(tit, max(8, int(140 / (21 * fator(p["display"], 800))))))
        P(x + 18, yy + 100 + nt * 22, txt, 13, 145, 400, p["sec"], lh=1.4, nome="celular-prova-texto")
    y += 24 + 2 * 232 + 50
    pilula(16, y, "Recursos", 13, 30, "none", p["ink"], p["ink"], 600, nome="celular-secao-tag")
    T(16, y + 76, ["Feito para quem passa", "o dia em reunião."], 30, 800, p["ink"], p["display"], ls=-1, lh=1.08,
      nome="celular-secao-titulo")
    y += 130
    R(16, y, W - 32, 330, 26, "url(#gCeuDm2)", nome="celular-bento-ceu")
    T(36, y + 46, "Quem falou o quê", 24, 800, p["ink"], p["display"], ls=-.6, nome="celular-bento-ceu-titulo")
    T(36, y + 72, "Cada fala tem nome, cor e horário.", 14, 400, p["sec"], nome="celular-bento-ceu-texto")
    R(32, y + 96, W - 64, 214, 18, "#FFFFFF", filt="fSombraD3", nome="celular-bento-ceu-painel")
    linha_tempo(48, y + 118, W - 96, 10)
    fala(48, y + 180, W - 100, 0, 13)
    y += 346
    D.defs[-4] = D.defs[-4].replace('y="0"', f'y="{y}"').replace('height="9999"', 'height="360"')
    R(16, y, W - 32, 360, 26, p["accent"], nome="celular-bento-azul")
    G("celular-bento-azul-recorte", clip="cAzulDm")
    T(36, y + 52, ["Tarefas com", "dono e prazo."], 28, 800, "#FFFFFF", p["display"], ls=-.8, lh=1.05, nome="celular-bento-azul-titulo")
    G("celular-bento-azul-tarefas", f"rotate(-4 195 {y + 240})")
    card_tarefas(34, y + 124, W - 68, "fSombraDm", borda=False, n=3)
    GE()
    GE()
    H = round(y + 360 + 40)
    D.out = [o.replace("url(#fSombraD3)", "url(#fSombraD3m)") for o in D.out]
    D.out[i_fundo] = D.out[i_fundo].replace('height="9999"', f'height="{H}"')
    GE()
    return H


# ---------------------------------------------------------------- celular (390)
def mobile(oy):
    p, d = PAL, D.p[0]
    W = 390
    H = 1720
    G("celular", f"translate(0 {oy})")
    if d == "a":
        defs_grad("gCeuAm", "#B9D2EE", "#E6EFF9")
        defs_blur("fNuvemAm", 12)
    if d == "b":
        defs_grad("gArdosiaBm", p["slate"], p["slate2"])
    defs_sombra(f"fSombra{d.upper()}m", 14, 26, .18, "#0E1A2B")
    sh = f"fSombra{d.upper()}m"
    R(0, 0, W, 9999, 0, p["bg"] if d != "a" else "#FFFFFF", nome="celular-fundo")
    i_fundo = len(D.out) - 1
    if d == "c":
        R(0, 0, W, 9998, 0, p["gray"], nome="celular-hero-fundo")
        i_cinza = len(D.out) - 1
    logo(16, 22, 24, p["ink"], p["accent"])
    R(W - 60, 16, 44, 36, 18, "none", p["line"] if d != "c" else p["ink"], nome="celular-menu")
    for k in range(2):
        R(W - 48, 29 + k * 8, 20, 2, 1, p["ink"], nome="celular-menu-linha")
    hy = 72
    fg, fs = p["ink"], p["sec"]
    if d in "ab":
        defs_clip(f"cHero{d.upper()}m", 8, hy, W - 16, 700, 28)
        G("celular-hero", clip=f"cHero{d.upper()}m")
        R(8, hy, W - 16, 700, 28, "url(#gCeuAm)" if d == "a" else "url(#gArdosiaBm)", nome="celular-hero-fundo")
        if d == "a":
            nuvens(80, hy + 80, .5, "fNuvemAm")
            nuvens(330, hy + 170, .4, "fNuvemAm")
        else:
            fg, fs = "#FFFFFF", "#DCE3EC"
            T(18, hy + 150, "Ouvira", 132, 400, "#FFFFFF", p["display"], ls=-3, op=.96, nome="celular-palavra")
    if d == "b":
        T(28, hy + 236, H1, 36, 400, fg, p["display"], lh=1.08, nome="celular-titulo")
        ty = hy + 330
    else:
        size = 40 if d == "a" else 42
        wt = 500 if d == "a" else 800
        T(W / 2, hy + 90, ["A reunião", "acabou. O resumo", "já está pronto."], size, wt, fg, p["display"], "middle",
          -1 if d == "a" else -1.6, lh=1.08, nome="celular-titulo")
        ty = hy + 250
    anc = "start" if d == "b" else "middle"
    tx = 28 if d == "b" else W / 2
    k = P(tx if d == "b" else 40, ty, SUB, 16, 320, 400, fs, nome="celular-sub") if d == "b" else \
        T(tx, ty, ["Transcrição em português com quem falou", "o quê, resumo, decisões e tarefas."], 15, 400, fs, anchor=anc,
          lh=1.45, nome="celular-sub")
    by = ty + (k * 23 + 26 if d == "b" else 52)
    R(28, by, W - 56, 52, 26, "#FFFFFF", p["line"], nome="celular-campo")
    T(50, by + 32, "seu@email.com", 15, 400, "#7A8799", nome="celular-campo-placeholder")
    cta = p["accent"] if d == "c" else (p["ink"] if d == "a" else "#FFFFFF")
    pilula(28, by + 62, "Entrar na lista", 16, 52, cta, p["ink"] if d == "b" else "#FFFFFF", w=600, larg_fixa=W - 56, nome="celular-botao")
    T(W / 2, by + 140, NOTA, 12, 400, fs, anchor="middle", nome="celular-nota")
    G("celular-produto", "rotate(-3 195 640)" if d == "c" else None)
    hr = card_resumo(28, by + 176, W - 56, sh, borda=d == "c")
    GE()
    if d in "ab":
        GE()
    if d == "c":
        pilula_meet(45, by + 176 + hr - 20, sh)
    # bento empilhado
    y = 820 if d != "c" else by + 176 + hr + 90
    if d == "c":
        D.out[i_cinza] = D.out[i_cinza].replace('height="9998"', f'height="{y - 40}"')
    pilula(16, y, "Recursos", 13, 30, "none", p["ink"], p["line"] if d != "c" else p["ink"], 500, nome="celular-secao-tag")
    titulo = {"a": ["Você lê a conversa como", "ela aconteceu."], "b": ["O que importa, separado", "do que foi só conversa."],
              "c": ["Feito para quem passa", "o dia em reunião."]}[d]
    T(16, y + 76, titulo, 30 if d != "b" else 32, p["dw"] if d != "a" else 500, p["ink"], p["display"],
      ls=-1 if d == "c" else -.4, lh=1.1, nome="celular-secao-titulo")
    y += 136
    dark = {"a": p["ink"], "b": p.get("slate", p["ink"]), "c": p["ink"]}[d]
    R(16, y, W - 32, 236, 26, dark, nome="celular-bento-1")
    T(40, y + 50, "Quem falou o quê", 24, p["dw"] if d != "a" else 500, "#FFFFFF", p["display"], ls=-.4, nome="celular-bento-1-titulo")
    T(40, y + 78, "Cada fala tem nome, cor e horário.", 14, 400, "#C9D2DE", nome="celular-bento-1-texto")
    R(40, y + 104, W - 80, 104, 16, "#FFFFFF", nome="celular-bento-1-fala")
    fala(52, y + 116, W - 104, 0, 13)
    y += 252
    seg = {"a": p.get("sky"), "b": p.get("stone"), "c": p["accent"]}[d]
    R(16, y, W - 32, 214, 26, seg, nome="celular-bento-2")
    cor2 = "#FFFFFF" if d == "c" else p["ink"]
    simbolo(40, y + 28, 30, cor2, "#FFFFFF" if d == "c" else p["accent"], nome="celular-bento-2-simbolo")
    T(40, y + 120, ["O áudio é apagado depois", "do processamento."], 22, p["dw"] if d != "a" else 500, cor2, p["display"],
      ls=-.4, lh=1.15, nome="celular-bento-2-titulo")
    T(40, y + 184, "Nada é usado para treinar modelos.", 14, 400, "#DDE3FF" if d == "c" else p["sec"], nome="celular-bento-2-texto")
    y += 230
    card_tarefas(16, y, W - 32, None, n=3)
    y += 276
    T(16, y, "Fácil como 1, 2, 3.", 22, p["dw"] if d != "a" else 500,
      p["ink"], p["display"], ls=-.4, nome="celular-passos-titulo")
    for k, (t, _) in enumerate(PASSOS):
        yy = y + 38 + k * 44
        C(32, yy + 2, 15, "none", p["ink"], 1.5, nome="celular-passo-anel")
        T(32, yy + 7, str(k + 1), 14, 600, anchor="middle", nome="celular-passo-n")
        T(60, yy + 7, t, 16, 600, nome="celular-passo")
    H = round(y + 38 + 3 * 44 + 30)
    D.out[i_fundo] = D.out[i_fundo].replace('height="9999"', f'height="{H}"')
    GE()
    return H


# ---------------------------------------------------------------- montagem
def svg(doc, w, h):
    return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" viewBox="0 0 {w} {h}">\n'
            f'<defs>{"".join(doc.defs)}</defs>\n' + "\n".join(doc.out) + "\n</svg>\n")


def gerar(letra, pref, so=None):
    """Retorna (doc_desktop_com_marca, h, doc_mobile, hm)."""
    global D, PAL
    PAL = dict(DIRECOES[letra])
    D = Doc(pref)
    if letra == "D":
        quadro_marca_D(0)
        h = 920 + desktop_D(920)
    else:
        quadro_marca(0)
        h = 640 + {"A": desktop_A, "B": desktop_B, "C": desktop_C}[letra](640)
    dd = D
    D = Doc(pref + "m")
    hm = mobile_D(0) if letra == "D" else mobile(0)
    return dd, h, D, hm


def relatorio(letra):
    p = DIRECOES[letra]
    pares = [("texto / fundo", p["ink"], p["bg"]), ("secundário / fundo", p["sec"], p["bg"]),
             ("secundário / branco", p["sec"], "#FFFFFF"), ("branco / acento", "#FFFFFF", p["accent"]),
             ("acento / fundo", p["accent"], p["bg"]), ("branco / escuro", "#FFFFFF", p["ink"])]
    if letra == "D":
        for hexa, _ in p["acentos"]:
            pares += [(f"branco / {hexa}", "#FFFFFF", hexa), (f"{hexa} / névoa", hexa, p["bg"])]
    if letra == "B":
        pares += [("branco / ardósia", "#FFFFFF", p["slate"]), ("#DCE3EC / ardósia", "#DCE3EC", p["slate"])]
    for i, c in enumerate(p["spk"]):
        pares.append((f"falante {i + 1} / branco", c, "#FFFFFF"))
    linhas = []
    for nome, a, b in pares:
        r = contraste(a, b)
        linhas.append(f"  {letra} {nome:24s} {a} sobre {b}: {fmt(r):>7s} {'OK' if r >= 4.5 else 'FALHA'}")
    return linhas


def main():
    os.makedirs(DIR, exist_ok=True)
    col = []
    for letra in "ABCD":
        dd, h, dm, hm = gerar(letra, letra.lower())
        with open(os.path.join(DIR, f"{letra}.svg"), "w") as f:
            f.write(svg(dd, 1440, h))
        with open(os.path.join(DIR, f"{letra}-mobile.svg"), "w") as f:
            f.write(svg(dm, 390, hm))
        col.append((letra, dd, h, dm, hm))
        print("\n".join(relatorio(letra)))
    # quadro com as três lado a lado (desktop + celular de cada direção)
    gap, cw = 200, 1440 + 80 + 390
    W = len(col) * cw + 2 * gap + 160
    H = max(h for _, _, h, _, _ in col) + 200
    partes, defs = [f'<rect id="q-fundo" width="{W}" height="{H}" fill="#E9EBEE"/>'], []
    for i, (letra, dd, h, dm, hm) in enumerate(col):
        x0 = 80 + i * (cw + gap)
        partes.append(f'<text id="q-rotulo-{letra}" x="{x0}" y="110" font-family="Inter" font-size="44" font-weight="800" '
                      f'fill="#111827">Direção {letra} · {escape(DIRECOES[letra]["nome"])}</text>')
        partes.append(f'<g id="q-{letra}-computador" transform="translate({x0} 160)">' + "\n".join(dd.out) + "</g>")
        partes.append(f'<g id="q-{letra}-celular" transform="translate({x0 + 1520} 800)">' + "\n".join(dm.out) + "</g>")
        defs += dd.defs + dm.defs
    with open(os.path.join(AQUI, "quadro.svg"), "w") as f:
        f.write(f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}">\n'
                f'<defs>{"".join(defs)}</defs>\n' + "\n".join(partes) + "\n</svg>\n")
    print("ok:", DIR)


if __name__ == "__main__":
    main()
