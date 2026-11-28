#!/usr/bin/env python3
"""Gera landing-v1-mobile.svg (390 px). Uso: python3 -I docs/design/landing/gerador_mobile.py"""
import base64, os, random, re, textwrap
from xml.sax.saxutils import escape

AQUI = os.path.dirname(os.path.abspath(__file__))
ICONES = os.path.join(AQUI, "..", "..", "icone", "exportado")
SAIDA = os.path.join(AQUI, "landing-v1-mobile.svg")

# Mascote do CTA final: troque aqui. Se o recorte sem fundo existir, ele é usado.
MASCOTE_RECORTE = "mascote-guara-recortado.png"
MASCOTE_FALLBACK = "icon-512.png"

W = 390
CX = W / 2
M = 20                      # margem lateral
CW = W - 2 * M              # largura útil
BG, PONTO, BORDA = "#FAF7F2", "#E7E1D8", "#E7E1D8"
TERRA, TERRA_ESC, INK, SEC, OK = "#C2410C", "#9A3412", "#1C1917", "#57534E", "#15803D"
FALANTES = ["#C2410C", "#0F766E", "#7C3AED", "#B45309", "#2563EB", "#BE185D"]
FONTE = "Inter, Helvetica, sans-serif"


def b64(nome):
    with open(os.path.join(ICONES, nome), "rb") as f:
        return "data:image/png;base64," + base64.b64encode(f.read()).decode()


out = []
def add(s): out.append(s)


def T(x, y, s, size=16, w=400, fill=INK, anchor="start", ls=0, lh=1.4, op=None, id=None):
    linhas = s.split("\n")
    a = f' id="{id}"' if id else ""
    o = f' opacity="{op}"' if op else ""
    l = f' letter-spacing="{ls}"' if ls else ""
    sp = "".join(f'<tspan x="{x}" y="{round(y + i * size * lh, 1)}">{escape(t)}</tspan>' for i, t in enumerate(linhas))
    add(f'<text{a} font-family="{FONTE}" font-size="{size}" font-weight="{w}" fill="{fill}" '
        f'text-anchor="{anchor}"{l}{o}>{sp}</text>')


def wrap(s, size, width):
    return textwrap.wrap(s, max(10, int(width / (size * 0.5))))


def P(x, y, s, size=16, width=300, lh=1.5, **kw):
    """Parágrafo com quebra automática aproximada; devolve a altura ocupada."""
    ls_ = wrap(s, size, width)
    T(x, y, "\n".join(ls_), size=size, lh=lh, **kw)
    return len(ls_) * size * lh


def R(x, y, w, h, rx=0, fill="#fff", stroke=None, sw=1, op=None, id=None, filt=None):
    a = f' id="{id}"' if id else ""
    st = f' stroke="{stroke}" stroke-width="{sw}"' if stroke else ""
    o = f' opacity="{op}"' if op is not None else ""
    f = f' filter="url(#{filt})"' if filt else ""
    add(f'<rect{a} x="{x}" y="{y}" width="{w}" height="{h}" rx="{rx}" fill="{fill}"{st}{o}{f}/>')


def C(cx, cy, r, fill, stroke=None, sw=1, op=None, id=None):
    a = f' id="{id}"' if id else ""
    st = f' stroke="{stroke}" stroke-width="{sw}"' if stroke else ""
    o = f' opacity="{op}"' if op is not None else ""
    add(f'<circle{a} cx="{cx}" cy="{cy}" r="{r}" fill="{fill}"{st}{o}/>')


def PATH(d, fill="none", stroke=None, sw=2, cap="round", op=None, id=None, dash=None):
    a = f' id="{id}"' if id else ""
    st = f' stroke="{stroke}" stroke-width="{sw}" stroke-linecap="{cap}" stroke-linejoin="round"' if stroke else ""
    o = f' opacity="{op}"' if op is not None else ""
    da = f' stroke-dasharray="{dash}"' if dash else ""
    add(f'<path{a} d="{d}" fill="{fill}"{st}{o}{da}/>')


def G(id, tr=None):
    t = f' transform="{tr}"' if tr else ""
    add(f'<g id="{id}"{t}>')


def E(): add("</g>")


def check(x, y, cor=OK, s=1.0, sw=2.4):
    PATH(f"M{x-5*s} {y} L{x-1.5*s} {y+3.5*s} L{x+5.5*s} {y-4*s}", stroke=cor, sw=sw)


def avatar(cx, cy, r, cor, letra):
    C(cx, cy, r, cor)
    T(cx, cy + r * 0.36, letra, size=round(r * 1.0), w=700, fill="#fff", anchor="middle")


def chip(id, x, y, w, h, texto, fill="#fff", cor=INK, stroke=BORDA, size=14, wt=600):
    G(id)
    R(x, y, w, h, h / 2, fill, stroke)
    T(x + w / 2, y + h / 2 + size * 0.35, texto, size=size, w=wt, fill=cor, anchor="middle")
    E()


def card(id, x, y, w, h, rot, corpo, sombra="fSombra", rx=20, fill="#fff"):
    cx, cy = x + w / 2, y + h / 2
    G(id, f"rotate({rot} {cx} {cy})" if rot else None)
    R(x, y + 12, w, h, rx, "#7C2D12", op=0.16, filt=sombra, id=id + "-sombra")
    R(x, y, w, h, rx, fill, BORDA, id=id + "-fundo")
    corpo(x, y, w, h)
    E()


def eyebrow(y, s, x=CX, anchor="middle"):
    T(x, y, s.upper(), size=13, w=700, fill=TERRA_ESC, anchor=anchor, ls=1.8)


def titulo(y, s, size=34, x=CX, anchor="middle", fill=INK):
    T(x, y, s, size=size, w=800, fill=fill, anchor=anchor, ls=-1.0, lh=1.15)
    return len(s.split("\n")) * size * 1.15


def seta_baixo(cx, y, h):
    PATH(f"M{cx} {y} V{y+h}", stroke=TERRA, sw=4, op=0.75, id="seta-linha")
    PATH(f"M{cx-11} {y+h-12} L{cx} {y+h} L{cx+11} {y+h-12}", stroke=TERRA, sw=4, op=0.75, id="seta-ponta")


def formulario(id, x, y, w, escuro=False):
    """Empilhado: campo (56) + botão de largura total (56). Devolve a altura."""
    G(id)
    R(x, y + 6, w, 56, 28, "#7C2D12", op=0.10, filt="fSombraP", id=id + "-sombra")
    R(x, y, w, 56, 28, "#fff", BORDA, 1.5, id=id + "-campo")
    PATH(f"M{x+24} {y+20} h20 v16 h-20 z M{x+24} {y+20} l10 8 l10 -8", stroke="#A8A29E", sw=1.8, id=id + "-icone-email")
    T(x + 58, y + 34, "seu@email.com", size=17, w=400, fill="#A8A29E", id=id + "-placeholder")
    by = y + 68
    if not escuro:
        R(x + 10, by + 14, w - 20, 56, 28, TERRA, op=0.4, filt="fBrilho", id=id + "-brilho")
    R(x, by, w, 56, 28, "#1C1917" if escuro else "url(#gBotao)", id=id + "-botao")
    cor = "#FAF7F2" if escuro else "#fff"
    T(x + w / 2 - 10, by + 34, "Entrar na lista", size=17, w=700, fill=cor, anchor="middle")
    x2 = x + w / 2 + 62
    PATH(f"M{x2} {by+28} h14 M{x2+8} {by+22} l6 6 l-6 6", stroke=cor, sw=2.4)
    E()
    return 124


# ---------------------------------------------------------------- hero (posições fixas)
HERO_Y, HERO_X, HERO_W = 88, 10, 370
C1_Y, C1_H = 700, 290
C2_Y, C2_H = 1010, 176
PLAT_Y = 1240
HERO_END = 1396
HERO_H = HERO_END - HERO_Y

R(0, 0, W, 10, 0, BG)  # placeholder substituído abaixo (mantém ordem); fundo real inserido no fim
out.clear()

# ============ HERO
G("secao-hero")
R(HERO_X, HERO_Y, HERO_W, HERO_H, 32, "url(#gHero)", BORDA, id="hero-painel")
d = []
for gy in range(106, HERO_END - 10, 26):
    for gx in range(26, 380, 26):
        d.append(f"M{gx-1.3} {gy}a1.3 1.3 0 1 0 2.6 0a1.3 1.3 0 1 0 -2.6 0")
add(f'<g id="grade-pontinhos" clip-path="url(#cHero)"><path d="{"".join(d)}" fill="{PONTO}" opacity="0.9"/></g>')
C(CX, 300, 230, "url(#gHalo)", id="hero-halo")
G("linhas-pontilhadas")
for i, (x2, y2) in enumerate([(30, 190), (360, 200), (40, 560), (350, 580)]):
    PATH(f"M{CX} 300 L{x2} {y2}", stroke="#D6A77E", sw=2, dash="1 9", op=0.7, id=f"linha-{i+1}")
E()

G("selo-beta")
R(CX - 125, 108, 250, 36, 18, "#fff", "#F3C9A8")
C(CX - 100, 126, 5, "#16A34A", id="selo-ponto")
T(CX + 10, 131, "Beta gratuito · vagas limitadas", size=13.5, w=600, fill=TERRA_ESC, anchor="middle")
E()

add(f'<text id="hero-titulo" font-family="{FONTE}" font-size="40" font-weight="800" letter-spacing="-1.4" text-anchor="middle">'
    f'<tspan x="{CX}" y="204" fill="{INK}">A reunião</tspan>'
    f'<tspan x="{CX}" y="250" fill="{INK}">acabou.</tspan>'
    f'<tspan x="{CX}" y="296" fill="{TERRA}">O resumo já</tspan>'
    f'<tspan x="{CX}" y="342" fill="{TERRA}">está pronto.</tspan></text>')
T(CX, 394, "Transcrição em português com quem\nfalou o quê, resumo, decisões e tarefas.\nSem bot entrando na sua call.",
  size=16, w=400, fill=SEC, anchor="middle", lh=1.5, id="hero-subtitulo")
formulario("formulario-lista", M, 474, CW)
T(CX, 628, "Sem cartão de crédito.\nAvisamos quando sua vaga abrir.", size=14, w=500, fill=SEC, anchor="middle", lh=1.45, id="hero-nota")


def corpo_transc(x, y, w, h):
    C(x + 28, y + 32, 5, "#EF4444")
    T(x + 44, y + 37, "Reunião de planejamento", size=14, w=700)
    chip("chip-duracao", x + w - 94, y + 18, 76, 28, "00:42:10", fill="#F5F0E8", cor=SEC, stroke="#F5F0E8", size=12)
    R(x + 20, y + 58, w - 40, 1, 0, BORDA)
    linhas = [("Ana", "00:12:04", "Fechamos o lançamento pra dia 15?", 0, "A"),
              ("Marcos", "00:12:11", "Dá, só revisar o contrato antes.", 1, "M"),
              ("Júlia", "00:12:19", "Fechado. Eu aviso o suporte hoje.", 2, "J"),
              ("Ana", "00:12:27", "Perfeito, então seguimos assim.", 0, "A")]
    for i, (n, t, tx, c, l) in enumerate(linhas):
        yy = y + 92 + i * 48
        avatar(x + 38, yy + 4, 14, FALANTES[c], l)
        T(x + 62, yy, n, size=13, w=700, fill=FALANTES[c])
        T(x + 62 + len(n) * 8 + 10, yy, t, size=12, w=500, fill="#A8A29E")
        T(x + 62, yy + 22, tx, size=14.5, w=400)
card("card-transcricao", 30, C1_Y, 330, C1_H, -2, corpo_transc)


def corpo_dec(x, y, w, h):
    R(x + 22, y + 22, 30, 30, 9, "#DCFCE7")
    check(x + 37, y + 38, OK, 0.9, 2.2)
    T(x + 64, y + 43, "Decisões", size=17, w=800)
    for i, s in enumerate(["Lançamento fica para o dia 15", "Contrato passa por revisão antes"]):
        yy = y + 96 + i * 40
        C(x + 34, yy - 5, 10, "#DCFCE7")
        check(x + 34, yy - 5, OK, 0.7, 2)
        T(x + 56, yy, s, size=15, w=500)
card("card-decisoes", 30, C2_Y, 330, C2_H, 2, corpo_dec)

T(CX, PLAT_Y, "FUNCIONA COM", size=12, w=700, fill="#A8A29E", anchor="middle", ls=1.6)
G("chips-plataformas")
for linha, itens in enumerate([[("Google Meet", 132), ("Teams", 98)], [("Zoom", 92), ("Arquivo de áudio", 168)]]):
    tot = sum(wd for _, wd in itens) + 12 * (len(itens) - 1)
    xs = CX - tot / 2
    yy = PLAT_Y + 18 + linha * 56
    for nome, wd in itens:
        R(xs, yy + 4, wd, 44, 22, "#7C2D12", op=0.1, filt="fSombraP")
        chip("chip-" + nome.lower().replace(" ", "-").replace("á", "a"), xs, yy, wd, 44, nome, size=14.5)
        xs += wd + 12
E()
E()  # secao-hero

# ============ MENU
G("secao-menu")
R(12, 18, 366, 60, 30, "#7C2D12", op=0.12, filt="fSombraP", id="menu-sombra")
R(12, 14, 366, 60, 30, "#fff", BORDA, id="menu-pilula")
logo = b64("icon-128.png")
add(f'<image id="logo-menu" x="24" y="24" width="40" height="40" href="{logo}"/>')
T(74, 52, "Ouvira", size=22, w=800, ls=-0.6, id="logo-nome")
G("botao-menu-hamburguer")
C(344, 44, 22, "#F5F0E8", id="menu-alvo-toque")
for k in range(3):
    R(334, 37 + k * 7, 20, 2.6, 1.3, INK, id=f"menu-barra-{k+1}")
E()
E()

# ============ ANTES -> DEPOIS
y = HERO_END
G("secao-antes-depois")
eyebrow(y + 80, "Antes e depois")
titulo(y + 128, "Uma hora\nde reunião.\nDois minutos\nde leitura.")
a_y = y + 128 + 3 * 39 + 90   # topo do card antes
A_H = 330


def corpo_antes(x, y, w, h):
    T(x + 24, y + 42, "Reunião de planejamento", size=17, w=800)
    T(x + 24, y + 64, "Gravação · 1 h 02 min", size=13, w=500, fill=SEC)
    rnd = random.Random(7)
    R(x + 24, y + 84, w - 48, 120, 14, "none", "#EFE8DC", 1.5)
    for i in range(33):
        hh = rnd.choice([8, 14, 22, 36, 54, 68, 30, 10, 46])
        R(x + 34 + i * 8.0, y + 144 - hh / 2, 4.4, hh, 2.2, "#A8A29E", op=0.85)
    T(x + 26, y + 226, "00:00", size=12, w=500, fill="#A8A29E")
    T(x + w - 26, y + 226, "1:02:14", size=12, w=500, fill="#A8A29E", anchor="end")
    for (nx, ny, rt, tx) in [(x + 24, y + 246, -3, "quem ia fazer\nisso mesmo?"), (x + 186, y + 252, 4, "ficou pra\nquando?")]:
        G("anotacao-solta", f"rotate({rt} {nx+70} {ny+31})")
        R(nx, ny, 140, 62, 6, "#FEF3C7", "#FDE68A")
        T(nx + 14, ny + 26, tx, size=14, w=600, fill="#78350F", lh=1.3)
        E()
card("card-antes", M, a_y, CW, A_H, -1.5, corpo_antes)
chip("selo-antes", M + 24, a_y - 18, 128, 36, "Antes · 1 h", fill="#fff", cor=SEC)
seta_baixo(CX, a_y + A_H + 26, 60)
d_y = a_y + A_H + 130
D_H = 480


def corpo_depois(x, y, w, h):
    avatar(x + 40, y + 42, 16, TERRA, "O")
    T(x + 66, y + 38, "Resumo da reunião", size=17, w=800)
    T(x + 66, y + 58, "Planejamento · 28 nov", size=13, w=500, fill=SEC)
    chip("selo-pronto", x + w - 94, y + 76, 70, 28, "Pronto", fill="#DCFCE7", cor=OK, stroke="#BBF7D0", size=13)
    T(x + 24, y + 98, "RESUMO", size=11.5, w=700, fill=TERRA_ESC, ls=1.4)
    T(x + 24, y + 126, "O time alinhou o lançamento para o\ndia 15. O contrato precisa de revisão\nantes, e o suporte será avisado.", size=14.5, w=400, lh=1.5)
    R(x + 24, y + 206, w - 48, 1, 0, BORDA)
    T(x + 24, y + 236, "DECISÕES", size=11.5, w=700, fill=TERRA_ESC, ls=1.4)
    for i, s in enumerate(["Lançamento no dia 15", "Revisão do contrato antes"]):
        C(x + 33, y + 262 + i * 32, 9, "#DCFCE7"); check(x + 33, y + 262 + i * 32, OK, 0.62, 2)
        T(x + 52, y + 267 + i * 32, s, size=15, w=500)
    R(x + 24, y + 334, w - 48, 1, 0, BORDA)
    T(x + 24, y + 364, "TAREFAS", size=11.5, w=700, fill=TERRA_ESC, ls=1.4)
    for i, (n, s, p, c) in enumerate([("Marcos", "revisar contrato", "sex", 1), ("Júlia", "avisar o suporte", "hoje", 2)]):
        yy = y + 392 + i * 36
        avatar(x + 34, yy, 10, FALANTES[c], n[0])
        T(x + 52, yy + 5, f"{n} · {s}", size=14.5, w=500)
        T(x + w - 24, yy + 5, p, size=13, w=700, fill=TERRA_ESC, anchor="end")
card("card-depois", M, d_y, CW, D_H, 1.5, corpo_depois)
chip("selo-depois", M + CW - 160, d_y - 18, 138, 36, "Depois · 2 min", fill="#DCFCE7", cor=OK, stroke="#BBF7D0")
E()
y = d_y + D_H + 90

# ============ COMO FUNCIONA
G("secao-como-funciona")
eyebrow(y, "Como funciona")
h_ = titulo(y + 48, "Três passos.\nNenhum bot na call.")
y = y + 48 + h_ + 10
passos = [("Grave ou envie", "Use a extensão do Chrome no Meet ou no Teams, ou envie o arquivo de áudio da reunião."),
          ("A Ouvira escuta", "Transcreve em português e separa quem falou, com horário em cada fala."),
          ("Receba o resumo", "Decisões e tarefas prontas, com aviso por e-mail quando terminar.")]
PH = 332
for i, (t, d_) in enumerate(passos):
    x, py = M, y + i * (PH + 20)
    G(f"passo-{i+1}")
    R(x, py + 12, CW, PH, 24, "#7C2D12", op=0.08, filt="fSombraP")
    R(x, py, CW, PH, 24, "#fff", BORDA)
    ty = py + 22
    R(x + 20, ty, CW - 40, 130, 16, "#FBF3EA")
    if i == 0:
        R(x + 40, ty + 18, 150, 90, 10, "#fff", BORDA)
        C(x + 56, ty + 34, 4, "#EF4444"); C(x + 70, ty + 34, 4, "#F59E0B"); C(x + 84, ty + 34, 4, "#16A34A")
        R(x + 56, ty + 52, 118, 42, 6, "#F3EBDF")
        R(x + 204, ty + 30, 96, 66, 12, "#fff", "#F3C9A8", 1.5)
        PATH(f"M{x+252} {ty+69} v-16 M{x+252} {ty+53} l-8 8 M{x+252} {ty+53} l8 8", stroke=TERRA, sw=3)
        R(x + 232, ty + 80, 40, 6, 3, "#FED7AA")
    elif i == 1:
        rnd = random.Random(3)
        for k in range(24):
            hh = rnd.choice([10, 20, 34, 50, 26, 14])
            R(x + 36 + k * 7.2, ty + 65 - hh / 2, 4, hh, 2, FALANTES[(k // 8) % 3], op=0.9)
        for k, c in enumerate([0, 1, 2]):
            R(x + 232, ty + 26 + k * 32, 70, 22, 11, FALANTES[c], op=0.16)
            C(x + 246, ty + 37 + k * 32, 6, FALANTES[c])
    else:
        R(x + 44, ty + 16, 262, 98, 12, "#fff", BORDA)
        T(x + 62, ty + 42, "Resumo da reunião", size=13, w=800)
        R(x + 62, ty + 54, 210, 6, 3, "#EFE8DC"); R(x + 62, ty + 68, 170, 6, 3, "#EFE8DC")
        C(x + 68, ty + 94, 7, "#DCFCE7"); check(x + 68, ty + 94, OK, 0.5, 1.8)
        R(x + 82, ty + 91, 100, 6, 3, "#EFE8DC")
    C(x + 44, py + 202, 22, TERRA)
    T(x + 44, py + 210, str(i + 1), size=22, w=800, fill="#fff", anchor="middle")
    T(x + 80, py + 210, t, size=22, w=800, ls=-0.5)
    P(x + 24, py + 256, d_, size=16, width=CW - 48, fill=SEC, w=400, lh=1.5)
    E()
y = y + 3 * (PH + 20) + 60
E()

# ============ RECURSOS
G("secao-recursos")
eyebrow(y, "Recursos")
h_ = titulo(y + 48, "Tudo o que você\nprecisaria anotar.")
y = y + 48 + h_ + 10


def card_rec(id, y, titulo_, texto, corpo, body_h):
    ls_ = wrap(texto, 16, CW - 48)
    oy = 82 + len(ls_) * 24 + 14
    h = oy + body_h + 26
    G(id)
    R(M, y + 10, CW, h, 24, "#7C2D12", op=0.07, filt="fSombraP")
    R(M, y, CW, h, 24, "#fff", BORDA)
    T(M + 24, y + 48, titulo_, size=22, w=800, ls=-0.5)
    T(M + 24, y + 82, "\n".join(ls_), size=16, fill=SEC, lh=1.5)
    corpo(M, y + oy, CW)
    E()
    return h + 20


def c_quem(x, y, w):
    for i, (n, c, tx) in enumerate([("Ana", 0, "Fechamos pra dia 15?"), ("Marcos", 1, "Dá, só falta o contrato."), ("Júlia", 2, "Eu aviso o suporte.")]):
        yy = y + i * 42
        R(x + 24, yy, w - 48, 34, 17, FALANTES[c], op=0.1)
        avatar(x + 42, yy + 17, 11, FALANTES[c], n[0])
        T(x + 62, yy + 22, n, size=13.5, w=700, fill=FALANTES[c])
        T(x + 62 + len(n) * 8 + 12, yy + 22, tx, size=13.5, w=400)
y += card_rec("recurso-falantes", y, "Quem falou o quê",
              "Cada fala tem nome, cor e horário. Você lê a conversa como ela aconteceu.", c_quem, 118)


def c_res(x, y, w):
    for i, (s, ic) in enumerate([("Resumo em poucas linhas", 0), ("Decisões com ✓", 1), ("Tarefas com dono e prazo", 2)]):
        yy = y + i * 40
        R(x + 24, yy, 28, 28, 8, ["#FFEDD5", "#DCFCE7", "#EDE9FE"][i])
        if ic == 1: check(x + 38, yy + 14, OK, 0.7, 2)
        elif ic == 0: PATH(f"M{x+31} {yy+9} h14 M{x+31} {yy+14} h14 M{x+31} {yy+19} h8", stroke=TERRA, sw=1.8)
        else: R(x + 32, yy + 8, 12, 12, 3, "none", "#7C3AED", 1.8)
        T(x + 64, yy + 20, s, size=15.5, w=600)
y += card_rec("recurso-resumo", y, "Resumo, decisões e tarefas",
              "O que importa, separado do que foi só conversa.", c_res, 108)


def c_ask(x, y, w):
    R(x + 24, y, 258, 38, 19, "#F5F0E8")
    T(x + 40, y + 24, "O que decidimos sobre o prazo?", size=14, w=500)
    R(x + 60, y + 52, w - 84, 102, 18, "#FFF1E6", "#FED7AA")
    T(x + 78, y + 80, "Lançamento no dia 15, com\nrevisão do contrato antes.", size=14.5, w=500, lh=1.4)
    chip("citacao", x + 78, y + 118, 190, 24, "Planejamento · 00:12:04", fill="#fff", cor=TERRA_ESC, stroke="#FED7AA", size=11.5, wt=700)
y += card_rec("recurso-perguntas", y, "Pergunte às suas reuniões",
              "Pergunte em português e receba a resposta com o trecho original.", c_ask, 154)


def c_link(x, y, w):
    R(x + 24, y, w - 48, 46, 23, "#F5F0E8")
    R(x + 40, y + 18, 14, 10, 5, "none", TERRA, 2.2); R(x + 49, y + 18, 14, 10, 5, "none", TERRA, 2.2)
    T(x + 74, y + 28, "ouvira.app/r/8fK2m", size=14, w=600, fill=SEC)
    R(x + 24, y + 58, 110, 44, 22, "url(#gBotao)")
    T(x + 79, y + 86, "Copiar", size=15, w=700, fill="#fff", anchor="middle")
y += card_rec("recurso-link", y, "Link para compartilhar", "Quem não tem conta lê o resumo.", c_link, 102)


def c_mod(x, y, w):
    pos = [(0, 0, 70), (82, 0, 56), (150, 0, 106), (0, 46, 62), (74, 46, 84)]
    for i, s in enumerate(["Daily", "1:1", "Entrevista", "Aula", "Cliente"]):
        px, py_, pw = pos[i]
        chip("modelo-" + str(i + 1), x + 24 + px, y + py_, pw, 36, s, fill=["#FFEDD5", "#CCFBF1", "#EDE9FE", "#FEF3C7", "#DBEAFE"][i], cor=INK, stroke="#E7E1D8", size=14)
y += card_rec("recurso-modelos", y, "Modelos por reunião", "Resumo sob medida para cada tipo.", c_mod, 82)
E()
y += 40

# ============ FEITA PARA O PORTUGUÊS
G("secao-portugues")
pt_top = y
idx_pt = len(out)
py0 = y + 70
eyebrow(py0, "Feita para o português", x=M + 4, anchor="start")
titulo(py0 + 48, "Entende o jeito\nque a gente fala.", x=M + 4, anchor="start")
hp = P(M + 4, py0 + 150, "Sotaques de cada canto do Brasil, gírias, termos de trabalho e palavras em inglês no meio da frase. A transcrição sai como foi dita.",
       size=16, width=CW - 8, fill=SEC)
ey = py0 + 150 + hp + 8
for i, (s, x, yy, wd) in enumerate([("Sotaques", M + 4, ey, 96), ("Gírias", M + 112, ey, 76), ("Termos de trabalho", M + 4, ey + 48, 168)]):
    chip("etiqueta-" + str(i + 1), x, yy, wd, 38, s, size=14)
cy0 = ey + 48 + 38 + 56
PT_H = 80 + 3 * 112 + 8


def corpo_pt(x, y, w, h):
    C(x + 28, y + 34, 5, "#EF4444")
    T(x + 44, y + 39, "Daily do time de produto", size=15, w=700)
    R(x + 24, y + 62, w - 48, 1, 0, BORDA)
    linhas = [("Bruna", 1, "00:03:12", ["Bora fechar a sprint hoje, gente.", ("O ", "OKR", " de vendas tá"), "no vermelho."]),
              ("Caio", 3, "00:03:20", ["Tô com o deploy travado, mas", ("", "daqui a pouco", " eu destravo,"), "fica tranquilo."]),
              ("Bruna", 1, "00:03:29", ["Beleza! Qualquer coisa", ("", "me dá um toque", " no Slack"), "que a gente resolve."])]
    for i, (n, c, t, ls_) in enumerate(linhas):
        yy = y + 106 + i * 112
        avatar(x + 38, yy - 2, 15, FALANTES[c], n[0])
        T(x + 64, yy - 4, n, size=14, w=700, fill=FALANTES[c])
        T(x + 64 + len(n) * 8.4 + 12, yy - 4, t, size=12, w=500, fill="#A8A29E")
        for k, ln in enumerate(ls_):
            ty = yy + 22 + k * 23
            if isinstance(ln, tuple):
                a_, hl, b_ = ln
                add(f'<text font-family="{FONTE}" font-size="15.5" fill="{INK}"><tspan x="{x+64}" y="{ty}">{escape(a_)}</tspan>'
                    f'<tspan font-weight="700" fill="{TERRA}" text-decoration="underline">{escape(hl)}</tspan><tspan>{escape(b_)}</tspan></text>')
            else:
                T(x + 64, ty, ln, size=15.5, w=400)
card("card-portugues", M, cy0, CW, PT_H, 0, corpo_pt)
chip("selo-pt", M + CW - 190, cy0 - 18, 170, 34, "Transcrito em PT-BR", fill=TERRA, cor="#fff", stroke=TERRA, size=13, wt=700)
pt_end = cy0 + PT_H + 60
out.insert(idx_pt, f'<rect id="faixa-portugues" x="0" y="{pt_top}" width="{W}" height="{pt_end - pt_top}" fill="#F4EDE2"/>')
E()
y = pt_end + 50

# ============ PRIVACIDADE
G("secao-privacidade")
priv_top = y
idx_pv = len(out)
G("icone-cadeado")
R(M + 24, y + 28, 64, 64, 18, TERRA)
R(M + 40, y + 54, 32, 26, 7, "#fff")
PATH(f"M{M+46} {y+54} v-7 a10 10 0 0 1 20 0 v7", stroke="#fff", sw=3.6)
C(M + 56, y + 67, 3.2, TERRA)
E()
T(M + 24, y + 150, "Sua reunião\né sua.", size=36, w=800, fill="#fff", ls=-1.1, lh=1.15, id="privacidade-titulo")
hp = P(M + 24, y + 238, "Tratamos o áudio como o que ele é: conversa privada. Tudo de acordo com a LGPD.", size=16, width=CW - 48, fill="#D6D3D1")
itens = [("O áudio é apagado", "Depois do processamento, o arquivo some dos nossos servidores."),
         ("Só no seu perfil", "Transcrição e resumo ficam com quem gravou, ninguém mais."),
         ("Sem treinar IA", "Nada do que você grava é usado para treinar modelos."),
         ("Conforme a LGPD", "Você pode exportar ou apagar seus dados quando quiser.")]
iy = y + 238 + hp + 14
for i, (t, d_) in enumerate(itens):
    G(f"privacidade-item-{i+1}")
    R(M + 16, iy, CW - 32, 124, 20, "#292524", "#3A3532")
    C(M + 52, iy + 38, 14, "#14532D")
    check(M + 52, iy + 39, "#4ADE80", 0.8, 2.4)
    T(M + 76, iy + 44, t, size=17, w=800, fill="#fff", ls=-0.2)
    P(M + 36, iy + 80, d_, size=15, width=CW - 72, fill="#D6D3D1", lh=1.45)
    E()
    iy += 136
priv_end = iy + 12
out.insert(idx_pv, f'<rect id="privacidade-painel" x="{M}" y="{priv_top}" width="{CW}" height="{priv_end - priv_top}" rx="32" fill="{INK}"/>')
E()
y = priv_end + 70

# ============ FAQ
G("secao-faq")
add(f'<image id="mascote-sentado-faq" x="{CX - 28}" y="{y - 20}" width="56" height="82" href="{b64("mascote-guara-sentado.png")}"/>')
y += 82
eyebrow(y, "Dúvidas")
h_ = titulo(y + 48, "Perguntas\nfrequentes")
y = y + 48 + h_ + 10
faq = [("É de graça?", "Sim, durante o beta. A capacidade é limitada, então as vagas entram aos poucos: deixe seu e-mail na lista de espera e avisamos quando abrir."),
       ("Precisa de bot na reunião?", None), ("Funciona com Zoom?", None), ("Quanto tempo leva?", None),
       ("Meus dados estão seguros?", None), ("Preciso avisar os\nparticipantes?", None)]
for i, (q, a) in enumerate(faq):
    G(f"faq-{i+1}")
    nq = len(q.split("\n"))
    aw = wrap(a, 15.5, CW - 48) if a else []
    h = (64 if nq == 1 else 84) + (len(aw) * 23 + 20 if a else 0)
    R(M, y, CW, h, 18, "#fff", "#F3C9A8" if a else BORDA, 1.5 if a else 1)
    qy = y + (38 if nq == 1 else 32)
    T(M + 20, qy, q, size=16, w=700, lh=1.3)
    C(M + CW - 38, y + 32, 16, "#FFEDD5" if a else "#F5F0E8")
    PATH(f"M{M+CW-46} {y+32} h16" + ("" if a else f" M{M+CW-38} {y+24} v16"), stroke=TERRA if a else SEC, sw=2.2)
    if a: T(M + 20, y + 72, "\n".join(aw), size=15.5, fill=SEC, lh=1.5)
    E()
    y += h + 12
E()
y += 50

# ============ CTA FINAL
G("secao-cta-final")
cta_top = y
CTA_H = 24 + 230 + 20 + 3 * 38 + 22 + 2 * 24 + 26 + 124 + 36
R(M, cta_top, CW, CTA_H, 36, "url(#gCta)", id="cta-painel")
C(CX, cta_top + 140, 150, "url(#gHaloCta)", id="cta-halo")
usa_recorte = os.path.exists(os.path.join(ICONES, MASCOTE_RECORTE))
arq = MASCOTE_RECORTE if usa_recorte else MASCOTE_FALLBACK
mx, my, ms = CX - 115, cta_top + 24, 230
clip = '' if usa_recorte else f' clip-path="url(#cMascote)"'
if not usa_recorte:
    out.append(f'<clipPath id="cMascote"><rect x="{mx}" y="{my}" width="{ms}" height="{ms}" rx="52"/></clipPath>')
add(f'<image id="mascote-lobo" x="{mx}" y="{my}" width="{ms}" height="{ms}"{clip} href="{b64(arq)}"/>')
ty = my + ms + 50
T(CX, ty, "Sua próxima\nreunião merece\num resumo.", size=34, w=800, fill="#fff", anchor="middle", ls=-1.0, lh=1.12, id="cta-titulo")
py_ = ty + 2 * 38 + 44
T(CX, py_, "Deixe seu e-mail e a gente avisa\nquando sua vaga abrir.", size=16, w=400, fill="#FFEDD5", anchor="middle", lh=1.5, id="cta-texto")
formulario("formulario-lista-final", M + 20, py_ + 24 + 24 + 8, CW - 40, escuro=True)
E()
y = cta_top + CTA_H + 40

# ============ RODAPÉ
G("secao-rodape")
R(M, y, CW, 1, 0, BORDA)
add(f'<image id="logo-rodape" x="{M}" y="{y+22}" width="36" height="36" href="{logo}"/>')
T(M + 46, y + 48, "Ouvira", size=20, w=800, ls=-0.5)
for k, (t, xx) in enumerate([("Privacidade", M), ("Termos", M + 130), ("Contato", M + 230)]):
    T(xx, y + 100, t, size=15, w=500, fill=SEC, id="rodape-link-" + t.lower())
T(M, y + 140, "Feito no Brasil", size=14, w=600, fill=SEC)
T(M + CW, y + 140, "© 2026 Ouvira", size=14, w=400, fill="#A8A29E", anchor="end")
E()
H_TOTAL = int(y + 190)

# ---------------------------------------------------------------- montagem
defs = f'''<defs>
<linearGradient id="gBotao" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#D9531A"/><stop offset="1" stop-color="#B53A08"/></linearGradient>
<linearGradient id="gHero" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#FFF1E6"/><stop offset="0.55" stop-color="#FCF6EE"/><stop offset="1" stop-color="#F7EEE3"/></linearGradient>
<linearGradient id="gCta" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#D9531A"/><stop offset="1" stop-color="#8F300A"/></linearGradient>
<radialGradient id="gHalo" cx="0.5" cy="0.5" r="0.5"><stop offset="0" stop-color="#FDBA74" stop-opacity="0.55"/><stop offset="1" stop-color="#FDBA74" stop-opacity="0"/></radialGradient>
<radialGradient id="gHaloCta" cx="0.5" cy="0.5" r="0.5"><stop offset="0" stop-color="#FFEDD5" stop-opacity="0.45"/><stop offset="1" stop-color="#FFEDD5" stop-opacity="0"/></radialGradient>
<filter id="fSombra" x="-30%" y="-30%" width="160%" height="170%"><feGaussianBlur stdDeviation="16"/></filter>
<filter id="fSombraP" x="-40%" y="-40%" width="180%" height="200%"><feGaussianBlur stdDeviation="8"/></filter>
<filter id="fBrilho" x="-40%" y="-80%" width="180%" height="280%"><feGaussianBlur stdDeviation="12"/></filter>
<clipPath id="cHero"><rect x="{HERO_X}" y="{HERO_Y}" width="{HERO_W}" height="{HERO_H}" rx="32"/></clipPath>
</defs>'''
cab = (f'<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink" width="{W}" height="{H_TOTAL}" viewBox="0 0 {W} {H_TOTAL}">\n'
       f'{defs}\n<rect id="fundo-pagina" x="0" y="0" width="{W}" height="{H_TOTAL}" fill="{BG}"/>')
corpo = "\n".join(out)
_vistos = {}
def _uniq(m):
    n = _vistos.get(m.group(1), 0) + 1
    _vistos[m.group(1)] = n
    return m.group(0) if n == 1 else f' id="{m.group(1)}-{n}"'
corpo = re.sub(r' id="([^"]+)"', _uniq, corpo)
with open(SAIDA, "w", encoding="utf-8") as f:
    f.write(cab + "\n" + corpo + "\n</svg>")
print("ok", SAIDA, "altura", H_TOTAL, "mascote", arq)
