#!/usr/bin/env python3
"""Gera landing-v1-desktop.svg (1440 px). Uso: python3 -I docs/design/landing/gerador.py"""
import base64, os, random, textwrap
from xml.sax.saxutils import escape

AQUI = os.path.dirname(os.path.abspath(__file__))
ICONES = os.path.join(AQUI, "..", "..", "icone", "exportado")
SAIDA = os.path.join(AQUI, "landing-v1-desktop.svg")

W = 1440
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
    sp = "".join(
        f'<tspan x="{x}" y="{round(y + i * size * lh, 1)}">{escape(t)}</tspan>' for i, t in enumerate(linhas))
    add(f'<text{a} font-family="{FONTE}" font-size="{size}" font-weight="{w}" fill="{fill}" '
        f'text-anchor="{anchor}"{l}{o}>{sp}</text>')


def P(x, y, s, size=16, width=400, **kw):
    """Parágrafo com quebra automática aproximada."""
    n = max(10, int(width / (size * 0.5)))
    T(x, y, "\n".join(textwrap.wrap(s, n)), size=size, **kw)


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
    R(x, y + 14, w, h, rx, "#7C2D12", op=0.16, filt=sombra, id=id + "-sombra")
    R(x, y, w, h, rx, fill, BORDA, id=id + "-fundo")
    corpo(x, y, w, h)
    E()


def eyebrow(y, s, x=720, anchor="middle"):
    T(x, y, s.upper(), size=13, w=700, fill=TERRA_ESC, anchor=anchor, ls=1.8)


def titulo(y, s, size=48, x=720, anchor="middle", fill=INK):
    T(x, y, s, size=size, w=800, fill=fill, anchor=anchor, ls=-1.4, lh=1.15)


def formulario(id, x, y, escuro=False, brilho=True, w=570):
    h = 64
    G(id)
    if brilho:
        R(x + w - 190, y + 18, 176, h - 8, 28, TERRA, op=0.4, filt="fBrilho", id=id + "-brilho")
    R(x, y + 8, w, h, 32, "#7C2D12", op=0.10, filt="fSombraP", id=id + "-sombra")
    R(x, y, w, h, 32, "#fff", BORDA, 1.5, id=id + "-campo")
    PATH(f"M{x+30} {y+24} h20 v16 h-20 z M{x+30} {y+24} l10 8 l10 -8", stroke="#A8A29E", sw=1.8, id=id + "-icone-email")
    T(x + 64, y + h / 2 + 6, "seu@email.com", size=18, w=400, fill="#A8A29E", id=id + "-placeholder")
    bx, bw = x + w - 196, 188
    R(bx, y + 8, bw, h - 16, 24, "#1C1917" if escuro else "url(#gBotao)", id=id + "-botao")
    T(bx + bw / 2 - 10, y + h / 2 + 6, "Entrar na lista", size=17, w=700, fill="#FAF7F2" if escuro else "#fff", anchor="middle")
    cor = "#FAF7F2" if escuro else "#fff"
    x2 = bx + bw - 28
    PATH(f"M{x2} {y+h/2} h14 M{x2+8} {y+h/2-6} l6 6 l-6 6", stroke=cor, sw=2.4)
    E()


def botao(id, cx, y, w, h, texto, fill="url(#gBotao)", cor="#fff", brilho=True):
    G(id)
    if brilho:
        R(cx - w / 2 + 8, y + 16, w - 16, h, h / 2, TERRA, op=0.4, filt="fBrilho", id=id + "-brilho")
    R(cx - w / 2, y, w, h, h / 2, fill, id=id + "-fundo")
    T(cx - 10, y + h / 2 + 6, texto, size=18, w=700, fill=cor, anchor="middle")
    x2 = cx + w / 2 - 34
    PATH(f"M{x2} {y+h/2} H{x2+14} M{x2+8} {y+h/2-6} L{x2+14} {y+h/2} L{x2+8} {y+h/2+6}", stroke=cor, sw=2.4)
    E()


# ---------------------------------------------------------------- conteúdo
H_TOTAL = 5990
add(f'<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink" width="{W}" height="{H_TOTAL}" viewBox="0 0 {W} {H_TOTAL}">')
add(f'''<defs>
<linearGradient id="gBotao" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#D9531A"/><stop offset="1" stop-color="#B53A08"/></linearGradient>
<linearGradient id="gHero" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#FFF1E6"/><stop offset="0.55" stop-color="#FCF6EE"/><stop offset="1" stop-color="#F7EEE3"/></linearGradient>
<linearGradient id="gCta" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#D9531A"/><stop offset="1" stop-color="#8F300A"/></linearGradient>
<radialGradient id="gHalo" cx="0.5" cy="0.5" r="0.5"><stop offset="0" stop-color="#FDBA74" stop-opacity="0.55"/><stop offset="1" stop-color="#FDBA74" stop-opacity="0"/></radialGradient>
<radialGradient id="gHaloCta" cx="0.5" cy="0.5" r="0.5"><stop offset="0" stop-color="#FFEDD5" stop-opacity="0.45"/><stop offset="1" stop-color="#FFEDD5" stop-opacity="0"/></radialGradient>
<linearGradient id="gFade" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#FAF7F2" stop-opacity="0"/><stop offset="1" stop-color="#FAF7F2" stop-opacity="1"/></linearGradient>
<filter id="fSombra" x="-30%" y="-30%" width="160%" height="170%"><feGaussianBlur stdDeviation="20"/></filter>
<filter id="fSombraP" x="-40%" y="-40%" width="180%" height="200%"><feGaussianBlur stdDeviation="9"/></filter>
<filter id="fBrilho" x="-40%" y="-80%" width="180%" height="280%"><feGaussianBlur stdDeviation="14"/></filter>
<clipPath id="cHero"><rect x="20" y="112" width="1400" height="820" rx="36"/></clipPath>
</defs>''')
R(0, 0, W, H_TOTAL, 0, BG, id="fundo-pagina")

# ============ 2. HERO (desenhado antes do menu)
G("secao-hero")
R(20, 112, 1400, 820, 36, "url(#gHero)", BORDA, id="hero-painel")
# grade de pontinhos (um único path)
d = []
for gy in range(130, 932, 26):
    for gx in range(40, 1420, 26):
        d.append(f"M{gx-1.3} {gy}a1.3 1.3 0 1 0 2.6 0a1.3 1.3 0 1 0 -2.6 0")
add(f'<g id="grade-pontinhos" clip-path="url(#cHero)"><path d="{"".join(d)}" fill="{PONTO}" opacity="0.9"/></g>')
C(720, 300, 330, "url(#gHalo)", id="hero-halo")
# linhas pontilhadas saindo do centro
G("linhas-pontilhadas")
for i, (x2, y2) in enumerate([(170, 215), (1270, 215), (330, 520), (1110, 520), (720, 140), (480, 800), (960, 800)]):
    PATH(f"M720 330 L{x2} {y2}", stroke="#D6A77E", sw=2.2, dash="1 9", op=0.8, id=f"linha-{i+1}")
E()

# selo
G("selo-beta")
R(560, 160, 320, 38, 19, "#fff", "#F3C9A8")
C(584, 179, 5, "#16A34A", id="selo-ponto")
T(730, 184.5, "Beta gratuito · vagas limitadas", size=14, w=600, fill=TERRA_ESC, anchor="middle")
E()

# título
add(f'<text id="hero-titulo" font-family="{FONTE}" font-size="78" font-weight="800" letter-spacing="-2.6" text-anchor="middle">'
    f'<tspan x="720" y="290" fill="{INK}">A reunião acabou.</tspan>'
    f'<tspan x="720" y="378" fill="{TERRA}">O resumo já está pronto.</tspan></text>')
T(720, 436, "Transcrição em português com quem falou o quê, resumo, decisões e tarefas.\nSem bot entrando na sua call.",
  size=21, w=400, fill=SEC, anchor="middle", lh=1.5, id="hero-subtitulo")
formulario("formulario-lista", 460, 516, w=520)
T(720, 626, "Sem cartão de crédito. Avisamos quando sua vaga abrir.", size=14, w=500, fill=SEC, anchor="middle", id="hero-nota")

# --- card transcrição
def corpo_transc(x, y, w, h):
    C(x + 28, y + 30, 5, "#EF4444")
    T(x + 44, y + 35, "Reunião de planejamento", size=14, w=700)
    chip("chip-duracao", x + w - 112, y + 16, 92, 28, "00:42:10", fill="#F5F0E8", cor=SEC, stroke="#F5F0E8", size=12)
    R(x + 20, y + 56, w - 40, 1, 0, BORDA)
    linhas = [("Ana", "00:12:04", "Fechamos o lançamento pra dia 15?", 0, "A"),
              ("Marcos", "00:12:11", "Dá, só preciso revisar o contrato antes.", 1, "M"),
              ("Júlia", "00:12:19", "Fechado. Eu aviso o suporte hoje.", 2, "J"),
              ("Ana", "00:12:27", "Perfeito, então seguimos assim.", 0, "A")]
    for i, (n, t, tx, c, l) in enumerate(linhas):
        yy = y + 90 + i * 62
        avatar(x + 38, yy + 4, 14, FALANTES[c], l)
        T(x + 62, yy, n, size=13, w=700, fill=FALANTES[c])
        T(x + 62 + len(n) * 8 + 10, yy, t, size=12, w=500, fill="#A8A29E")
        T(x + 62, yy + 22, tx, size=14.5, w=400)
card("card-transcricao", 38, 536, 420, 312, -3, corpo_transc)

# --- card decisões
def corpo_dec(x, y, w, h):
    R(x + 22, y + 22, 30, 30, 9, "#DCFCE7")
    check(x + 37, y + 38, OK, 0.9, 2.2)
    T(x + 64, y + 43, "Decisões", size=17, w=800)
    for i, s in enumerate(["Lançamento fica para o dia 15", "Contrato passa por revisão antes"]):
        yy = y + 90 + i * 40
        C(x + 34, yy - 5, 10, "#DCFCE7")
        check(x + 34, yy - 5, OK, 0.7, 2)
        T(x + 56, yy, s, size=15, w=500)
card("card-decisoes", 992, 540, 410, 176, 3, corpo_dec)

# --- card tarefas
def corpo_tar(x, y, w, h):
    R(x + 22, y + 22, 30, 30, 9, "#FFEDD5")
    R(x + 31, y + 31, 12, 12, 3, "none", TERRA, 2)
    T(x + 64, y + 43, "Tarefas", size=17, w=800)
    for i, (n, l, t, c, p) in enumerate([("Marcos", "revisar contrato", "sex", 1, "M"), ("Júlia", "avisar o suporte", "hoje", 2, "J")]):
        yy = y + 92 + i * 42
        avatar(x + 36, yy - 5, 13, FALANTES[c], p)
        T(x + 58, yy, n, size=15, w=700, fill=FALANTES[c])
        T(x + 58 + len(n) * 8.6 + 8, yy, "· " + l, size=15, w=400, fill=SEC)
        chip("chip-prazo-" + str(i + 1), x + w - 78, yy - 24, 56, 28, t, fill="#FFEDD5", cor=TERRA_ESC, stroke="#FED7AA", size=13)
card("card-tarefas", 1012, 740, 390, 176, -2, corpo_tar)

# --- card upload (topo esquerdo)
def corpo_up(x, y, w, h):
    R(x + 18, y + 20, 36, 44, 8, "#FFEDD5")
    PATH(f"M{x+27} {y+36} v14 M{x+36} {y+31} v24 M{x+45} {y+39} v8", stroke=TERRA, sw=3)
    T(x + 68, y + 34, "reuniao-planejamento.m4a", size=13.5, w=700)
    T(x + 68, y + 54, "processando…  68%", size=12.5, w=500, fill=SEC)
    R(x + 68, y + 68, w - 90, 8, 4, "#F0E9DF")
    R(x + 68, y + 68, (w - 90) * 0.68, 8, 4, TERRA)
card("card-upload", 54, 146, 300, 100, -3, corpo_up, sombra="fSombraP", rx=18)

# --- card resumo pronto (topo direito)
def corpo_pronto(x, y, w, h):
    C(x + 38, y + 50, 20, "#DCFCE7")
    check(x + 38, y + 51, OK, 1.1, 2.8)
    T(x + 70, y + 44, "Resumo pronto", size=16, w=800)
    T(x + 70, y + 66, "2 min de leitura · 3 tarefas", size=13, w=500, fill=SEC)
card("card-pronto", 1086, 146, 300, 100, 3, corpo_pronto, sombra="fSombraP", rx=18)

# --- plataformas
T(720, 822, "FUNCIONA COM", size=12, w=700, fill="#A8A29E", anchor="middle", ls=1.6)
G("chips-plataformas")
xs = 456
for nome, wd, ic in [("Google Meet", 132, 0), ("Teams", 98, 1), ("Zoom", 92, 2), ("Arquivo de áudio", 168, 3)]:
    R(xs, 842 + 4, wd, 44, 22, "#7C2D12", op=0.1, filt="fSombraP")
    chip("chip-" + nome.lower().replace(" ", "-").replace("á", "a"), xs, 842, wd, 44, nome, size=14.5)
    xs += wd + 14
E()
E()  # secao-hero

# ============ 1. MENU
G("secao-menu")
R(200, 32, 1040, 66, 33, "#7C2D12", op=0.12, filt="fSombraP", id="menu-sombra")
R(200, 28, 1040, 66, 33, "#fff", BORDA, id="menu-pilula")
add(f'<image id="logo-menu" x="222" y="40" width="42" height="42" href="{b64("icon-128.png")}"/>')
T(274, 67, "Ouvira", size=22, w=800, ls=-0.6, id="logo-nome")
for i, (s, x) in enumerate([("Como funciona", 520), ("Recursos", 662), ("Privacidade", 764), ("Dúvidas", 876)]):
    T(x, 66, s, size=15, w=500, fill=SEC, id=f"menu-link-{i+1}")
G("botao-menu")
R(1034, 40, 190, 42, 21, "url(#gBotao)")
T(1129, 66, "Entrar na lista", size=15, w=700, fill="#fff", anchor="middle")
E()
E()

# ============ 3. ANTES -> DEPOIS
G("secao-antes-depois")
eyebrow(1030, "Antes e depois")
titulo(1100, "Uma hora de reunião.\nDois minutos de leitura.", 50)

def corpo_antes(x, y, w, h):
    T(x + 28, y + 44, "Reunião de planejamento", size=17, w=800)
    T(x + 28, y + 66, "Gravação · 1 h 02 min", size=13, w=500, fill=SEC)
    rnd = random.Random(7)
    for i in range(52):
        hh = rnd.choice([8, 14, 22, 36, 54, 68, 30, 10, 46])
        R(x + 30 + i * 8.6, y + 170 - hh / 2, 4.6, hh, 2.3, "#A8A29E", op=0.85)
    R(x + 28, y + 100, w - 56, 140, 14, "none", "#EFE8DC", 1.5)
    T(x + 30, y + 266, "00:00", size=12, w=500, fill="#A8A29E")
    T(x + w - 30, y + 266, "1:02:14", size=12, w=500, fill="#A8A29E", anchor="end")
    # anotações soltas
    for (nx, ny, rt, tx) in [(x + 30, y + 296, -3, "quem ia fazer\nisso mesmo?"), (x + 190, y + 322, 4, "ficou pra\nquando?"), (x + 322, y + 292, -4, "já decidimos\nisso?")]:
        G("anotacao-solta", f"rotate({rt} {nx+60} {ny+30})")
        R(nx, ny, 130, 62, 6, "#FEF3C7", "#FDE68A")
        T(nx + 14, ny + 26, tx, size=14, w=600, fill="#78350F", lh=1.3)
        E()
card("card-antes", 150, 1240, 500, 440, -2, corpo_antes)
chip("selo-antes", 190, 1214, 128, 36, "Antes · 1 h", fill="#fff", cor=SEC)

def corpo_depois(x, y, w, h):
    avatar(x + 42, y + 42, 16, TERRA, "O")
    T(x + 68, y + 38, "Resumo da reunião", size=17, w=800)
    T(x + 68, y + 58, "Planejamento · 28 nov", size=13, w=500, fill=SEC)
    chip("selo-pronto", x + w - 108, y + 26, 82, 28, "Pronto", fill="#DCFCE7", cor=OK, stroke="#BBF7D0", size=13)
    T(x + 30, y + 108, "RESUMO", size=11.5, w=700, fill=TERRA_ESC, ls=1.4)
    T(x + 30, y + 132, "O time alinhou o lançamento para o dia 15. O contrato\nprecisa de revisão antes, e o suporte será avisado.", size=14, w=400, fill=INK, lh=1.5)
    R(x + 30, y + 186, w - 60, 1, 0, BORDA)
    T(x + 30, y + 216, "DECISÕES", size=11.5, w=700, fill=TERRA_ESC, ls=1.4)
    for i, s in enumerate(["Lançamento no dia 15", "Revisão do contrato antes"]):
        C(x + 38, y + 242 + i * 30, 9, "#DCFCE7"); check(x + 38, y + 242 + i * 30, OK, 0.62, 2)
        T(x + 58, y + 247 + i * 30, s, size=14.5, w=500)
    R(x + 30, y + 312, w - 60, 1, 0, BORDA)
    T(x + 30, y + 342, "TAREFAS", size=11.5, w=700, fill=TERRA_ESC, ls=1.4)
    for i, (n, s, p, c) in enumerate([("Marcos", "revisar contrato", "sex", 1), ("Júlia", "avisar o suporte", "hoje", 2)]):
        yy = y + 368 + i * 30
        avatar(x + 40, yy, 10, FALANTES[c], n[0])
        T(x + 58, yy + 5, f"{n} · {s}", size=14.5, w=500)
        T(x + w - 30, yy + 5, p, size=13, w=700, fill=TERRA_ESC, anchor="end")
card("card-depois", 790, 1240, 500, 450, 2, corpo_depois)
chip("selo-depois", 1140, 1214, 138, 36, "Depois · 2 min", fill="#DCFCE7", cor=OK, stroke="#BBF7D0")
# seta curva
PATH("M668 1500 C 705 1400, 745 1400, 778 1462", stroke=TERRA, sw=4, op=0.75, id="seta-curva")
PATH("M761 1450 L779 1466 L756 1470", stroke=TERRA, sw=4, op=0.75, id="seta-ponta")
E()

# ============ 4. COMO FUNCIONA
G("secao-como-funciona")
eyebrow(1870, "Como funciona")
titulo(1940, "Três passos. Nenhum bot na call.", 48)
passos = [("Grave ou envie", "Use a extensão do Chrome no Meet ou no Teams, ou envie o arquivo de áudio da reunião."),
          ("A Ouvira escuta", "Transcreve em português e separa quem falou, com horário em cada fala."),
          ("Receba o resumo", "Decisões e tarefas prontas, com aviso por e-mail quando terminar.")]
for i, (t, d_) in enumerate(passos):
    x = 100 + i * 424
    G(f"passo-{i+1}")
    R(x, 2000 + 12, 392, 330, 24, "#7C2D12", op=0.08, filt="fSombraP")
    R(x, 2000, 392, 330, 24, "#fff", BORDA)
    # miniatura
    R(x + 24, 2024, 344, 130, 16, "#FBF3EA")
    if i == 0:
        R(x + 56, 2044, 160, 90, 10, "#fff", BORDA)
        C(x + 72, 2060, 4, "#EF4444"); C(x + 86, 2060, 4, "#F59E0B"); C(x + 100, 2060, 4, "#16A34A")
        R(x + 72, 2078, 128, 42, 6, "#F3EBDF")
        R(x + 236, 2056, 104, 66, 12, "#fff", "#F3C9A8", 1.5)
        PATH(f"M{x+262} {2095} v-16 M{x+262} {2079} l-8 8 M{x+262} {2079} l8 8", stroke=TERRA, sw=3)
        R(x + 256, 2106, 44, 6, 3, "#FED7AA")
    elif i == 1:
        rnd = random.Random(3)
        for k in range(30):
            hh = rnd.choice([10, 20, 34, 50, 26, 14])
            R(x + 40 + k * 7.2, 2089 - hh / 2, 4, hh, 2, FALANTES[(k // 8) % 3 if k < 24 else 1], op=0.9)
        for k, c in enumerate([0, 1, 2]):
            R(x + 280, 2050 + k * 30, 70, 22, 11, FALANTES[c], op=0.16)
            C(x + 294, 2061 + k * 30, 6, FALANTES[c])
    else:
        R(x + 56, 2040, 280, 98, 12, "#fff", BORDA)
        T(x + 74, 2066, "Resumo da reunião", size=13, w=800)
        R(x + 74, 2078, 220, 6, 3, "#EFE8DC"); R(x + 74, 2092, 180, 6, 3, "#EFE8DC")
        C(x + 80, 2118, 7, "#DCFCE7"); check(x + 80, 2118, OK, 0.5, 1.8)
        R(x + 94, 2115, 100, 6, 3, "#EFE8DC")
    C(x + 44, 2200, 22, TERRA)
    T(x + 44, 2208, str(i + 1), size=22, w=800, fill="#fff", anchor="middle")
    T(x + 82, 2208, t, size=24, w=800, ls=-0.5)
    P(x + 28, 2250, d_, size=16, width=340, fill=SEC, w=400, lh=1.5)
    E()
E()

# ============ 5. RECURSOS
G("secao-recursos")
eyebrow(2470, "Recursos")
titulo(2540, "Tudo o que você precisaria anotar.", 48)

def card_rec(id, x, y, w, h, titulo_, texto, corpo=None):
    def c(x, y, w, h):
        T(x + 28, y + 50, titulo_, size=22, w=800, ls=-0.5)
        P(x + 28, y + 80, texto, size=15, width=w - 56, fill=SEC, lh=1.5)
        if corpo: corpo(x, y, w, h)
    G(id)
    R(x, y + 10, w, h, 24, "#7C2D12", op=0.07, filt="fSombraP")
    R(x, y, w, h, 24, "#fff", BORDA)
    c(x, y, w, h)
    E()

def c_quem(x, y, w, h):
    for i, (n, c, tx) in enumerate([("Ana", 0, "Fechamos pra dia 15?"), ("Marcos", 1, "Dá, só falta o contrato."), ("Júlia", 2, "Eu aviso o suporte.")]):
        yy = y + 140 + i * 42
        R(x + 28, yy - 8, w - 56, 34, 17, FALANTES[c], op=0.1)
        avatar(x + 46, yy + 9, 11, FALANTES[c], n[0])
        T(x + 66, yy + 14, n, size=13.5, w=700, fill=FALANTES[c])
        T(x + 66 + len(n) * 8 + 14, yy + 14, tx, size=13.5, w=400)
card_rec("recurso-falantes", 100, 2610, 660, 290, "Quem falou o quê",
         "Cada fala tem nome, cor e horário. Você lê a conversa como ela aconteceu.", c_quem)

def c_res(x, y, w, h):
    for i, (s, ic) in enumerate([("Resumo em poucas linhas", 0), ("Decisões com ✓", 1), ("Tarefas com dono e prazo", 2)]):
        yy = y + 140 + i * 38
        R(x + 28, yy - 6, 26, 26, 8, ["#FFEDD5", "#DCFCE7", "#EDE9FE"][i])
        if ic == 1: check(x + 41, yy + 8, OK, 0.7, 2)
        elif ic == 0: PATH(f"M{x+34} {yy+3} h14 M{x+34} {yy+8} h14 M{x+34} {yy+13} h8", stroke=TERRA, sw=1.8)
        else: R(x + 35, yy + 2, 12, 12, 3, "none", "#7C3AED", 1.8)
        T(x + 66, yy + 13, s, size=15, w=600)
card_rec("recurso-resumo", 780, 2610, 560, 290, "Resumo, decisões e tarefas",
         "O que importa, separado do que foi só conversa.", c_res)

def c_ask(x, y, w, h):
    R(x + 28, y + 140, 300, 38, 19, "#F5F0E8")
    T(x + 46, y + 164, "O que decidimos sobre o prazo?", size=14, w=500)
    R(x + 120, y + 190, w - 148, 94, 18, "#FFF1E6", "#FED7AA")
    T(x + 140, y + 216, "Lançamento no dia 15, com revisão do\ncontrato antes.", size=14, w=500, fill=INK, lh=1.4)
    chip("citacao", x + 140, y + 252, 170, 20, "Planejamento · 00:12:04", fill="#fff", cor=TERRA_ESC, stroke="#FED7AA", size=11, wt=700)
card_rec("recurso-perguntas", 100, 2920, 510, 340, "Pergunte às suas reuniões",
         "Pergunte em português e receba a resposta com o trecho original.", c_ask)

def c_link(x, y, w, h):
    R(x + 28, y + 164, w - 56, 44, 22, "#F5F0E8")
    R(x + 44, y + 185, 14, 10, 5, "none", TERRA, 2.2); R(x + 53, y + 185, 14, 10, 5, "none", TERRA, 2.2)
    T(x + 76, y + 191, "ouvira.app/r/8fK2m", size=13.5, w=600, fill=SEC)
    R(x + 28, y + 224, 96, 34, 17, "url(#gBotao)")
    T(x + 76, y + 246, "Copiar", size=13.5, w=700, fill="#fff", anchor="middle")
card_rec("recurso-link", 630, 2920, 345, 340, "Link para compartilhar",
         "Quem não tem conta lê o resumo.", c_link)

def c_mod(x, y, w, h):
    for i, s in enumerate(["Daily", "1:1", "Entrevista", "Aula", "Cliente"]):
        cx = x + 28 + [0, 74, 136, 262, 192][i] if False else None
    pos = [(0, 0, 70), (82, 0, 56), (0, 44, 106), (118, 44, 62), (0, 88, 84)]
    for i, s in enumerate(["Daily", "1:1", "Entrevista", "Aula", "Cliente"]):
        px, py, pw = pos[i]
        chip("modelo-" + str(i + 1), x + 28 + px, y + 150 + py, pw, 34, s, fill=["#FFEDD5", "#CCFBF1", "#EDE9FE", "#FEF3C7", "#DBEAFE"][i], cor=INK, stroke="#E7E1D8", size=13.5)
card_rec("recurso-modelos", 995, 2920, 345, 340, "Modelos por reunião",
         "Resumo sob medida para cada tipo.", c_mod)
E()

# ============ 6. FEITA PARA O PORTUGUÊS
G("secao-portugues")
R(0, 3380, W, 560, 0, "#F4EDE2", id="faixa-portugues")
eyebrow(3470, "Feita para o português", x=100, anchor="start")
titulo(3540, "Entende o jeito\nque a gente fala.", 50, x=100, anchor="start")
P(100, 3680, "Sotaques de cada canto do Brasil, gírias, termos de trabalho e palavras em inglês no meio da frase. A transcrição sai como foi dita.", size=18, width=470, fill=SEC, lh=1.55)
for i, (s, x) in enumerate([("Sotaques", 100), ("Gírias", 206), ("Termos de trabalho", 292)]):
    wd = [96, 76, 168][i]
    chip("etiqueta-" + str(i + 1), x, 3800, wd, 38, s, size=14)

def corpo_pt(x, y, w, h):
    C(x + 30, y + 34, 5, "#EF4444")
    T(x + 46, y + 39, "Daily do time de produto", size=15, w=700)
    R(x + 24, y + 62, w - 48, 1, 0, BORDA)
    linhas = [("Bruna", 1, "00:03:12", [("Bora ", INK), ("fechar", INK), (" a sprint hoje, gente. O ", INK)], "OKR", " de vendas tá no vermelho."),
              ("Caio", 3, "00:03:20", [("Tô com o deploy travado, mas ", INK)], "daqui a pouco", " eu destravo, fica tranquilo."),
              ("Bruna", 1, "00:03:29", [("Beleza! Qualquer coisa ", INK)], "me dá um toque", " no Slack que a gente resolve.")]
    for i, (n, c, t, ini, hl, fim) in enumerate(linhas):
        yy = y + 106 + i * 86
        avatar(x + 42, yy - 2, 16, FALANTES[c], n[0])
        T(x + 70, yy - 4, n, size=14, w=700, fill=FALANTES[c])
        T(x + 70 + len(n) * 8.4 + 12, yy - 4, t, size=12, w=500, fill="#A8A29E")
        ini_t = "".join(s for s, _ in ini)
        add(f'<text font-family="{FONTE}" font-size="15.5" fill="{INK}"><tspan x="{x+70}" y="{yy+22}">{escape(ini_t)}</tspan>'
            f'<tspan font-weight="700" fill="{TERRA}" text-decoration="underline">{escape(hl)}</tspan><tspan>{escape(fim)}</tspan></text>')
card("card-portugues", 700, 3412, 640, 340, 0, corpo_pt, sombra="fSombra")
chip("selo-pt", 1130, 3396, 190, 34, "Transcrito em PT-BR", fill=TERRA, cor="#fff", stroke=TERRA, size=13.5, wt=700)
E()

# ============ 7. PRIVACIDADE
G("secao-privacidade")
R(100, 4040, 1240, 440, 36, INK, id="privacidade-painel")
# cadeado
G("icone-cadeado")
R(152, 4096, 72, 72, 20, TERRA)
R(170, 4124, 36, 28, 7, "#fff")
PATH("M176 4124 v-8 a12 12 0 0 1 24 0 v8", stroke="#fff", sw=4)
C(188, 4138, 3.5, TERRA)
E()
T(152, 4232, "Sua reunião é sua.", size=46, w=800, fill="#fff", ls=-1.4, lh=1.15, id="privacidade-titulo")
P(152, 4278, "Tratamos o áudio como o que ele é: conversa privada. Tudo de acordo com a LGPD.", size=18, width=380, fill="#D6D3D1", lh=1.55)
itens = [("O áudio é apagado", "Depois do processamento, o arquivo some dos nossos servidores."),
         ("Só no seu perfil", "Transcrição e resumo ficam com quem gravou, ninguém mais."),
         ("Sem treinar IA", "Nada do que você grava é usado para treinar modelos."),
         ("Conforme a LGPD", "Você pode exportar ou apagar seus dados quando quiser.")]
for i, (t, d_) in enumerate(itens):
    x, y = 680 + (i % 2) * 330, 4100 + (i // 2) * 176
    G(f"privacidade-item-{i+1}")
    R(x, y, 306, 150, 20, "#292524", "#3A3532")
    C(x + 36, y + 38, 14, "#14532D")
    check(x + 36, y + 39, "#4ADE80", 0.8, 2.4)
    T(x + 60, y + 44, t, size=16.5, w=800, fill="#fff", ls=-0.2)
    P(x + 24, y + 80, d_, size=14.5, width=262, fill="#D6D3D1", lh=1.5)
    E()
E()

# ============ 8. FAQ
G("secao-faq")
add(f'<image id="mascote-sentado-faq" x="100" y="4770" width="190" height="278" href="{b64("mascote-guara-sentado.png")}"/>')
eyebrow(4590, "Dúvidas")
titulo(4660, "Perguntas frequentes", 48)
faq = [("É de graça?", "Sim, durante o beta. A capacidade é limitada, então as vagas entram aos poucos: deixe seu e-mail na lista de espera e avisamos quando abrir."),
       ("Precisa de bot na reunião?", None), ("Funciona com Zoom?", None), ("Quanto tempo leva?", None),
       ("Meus dados estão seguros?", None), ("Preciso avisar os participantes?", None)]
y = 4730
for i, (q, a) in enumerate(faq):
    G(f"faq-{i+1}")
    h = 118 if a else 68
    R(330, y, 780, h, 18, "#fff", "#F3C9A8" if a else BORDA, 1.5 if a else 1)
    T(362, y + 41, q, size=18, w=700)
    C(1070, y + 34, 15, "#FFEDD5" if a else "#F5F0E8")
    PATH(f"M1062 {y+34} h16" + ("" if a else f" M1070 {y+26} v16"), stroke=TERRA if a else SEC, sw=2.2)
    if a: P(362, y + 76, a, size=15.5, width=680, fill=SEC, lh=1.5)
    E()
    y += h + 14
E()

# ============ 9. CTA FINAL
G("secao-cta-final")
R(100, 5400, 1240, 420, 40, "url(#gCta)", id="cta-painel")
# recorte (proporção ~0,92) sem tile: orelhas passam do topo do painel, pescoço rente à borda de baixo
add(f'<image id="mascote-lobo" x="130" y="5310" width="460" height="510" preserveAspectRatio="xMidYMax meet" href="{b64("mascote-guara-recortado.png")}"/>')
T(620, 5548, "Sua próxima reunião\nmerece um resumo.", size=52, w=800, fill="#fff", ls=-1.6, lh=1.12, id="cta-titulo")
P(620, 5660, "Deixe seu e-mail e a gente avisa quando sua vaga abrir.", size=18, width=600, fill="#FFEDD5")
formulario("formulario-lista-final", 620, 5694, escuro=True, brilho=False)
E()

# ============ 10. RODAPÉ
G("secao-rodape")
R(100, 5880, 1240, 1, 0, BORDA)
H_FOOT = 5880
add(f'<image id="logo-rodape" x="100" y="{H_FOOT+22}" width="34" height="34" href="{b64("icon-128.png")}"/>')
T(144, H_FOOT + 46, "Ouvira", size=19, w=800, ls=-0.5)
T(720, H_FOOT + 45, "Feito no Brasil", size=14, w=600, fill=SEC, anchor="middle")
for _x, _t in [(1340, "Contato"), (1262, "Termos"), (1176, "Privacidade")]:
    T(_x, H_FOOT + 45, _t, size=14, w=500, fill=SEC, anchor="end", id="rodape-link-" + _t.lower())
T(100, H_FOOT + 84, "© 2026 Ouvira", size=13, w=400, fill="#A8A29E")
E()

add("</svg>")
import re
_vistos = {}
def _uniq(m):
    n = _vistos.get(m.group(1), 0) + 1
    _vistos[m.group(1)] = n
    return m.group(0) if n == 1 else f' id="{m.group(1)}-{n}"'
conteudo = re.sub(r' id="([^"]+)"', _uniq, "\n".join(out))
with open(SAIDA, "w", encoding="utf-8") as f:
    f.write(conteudo)
print("ok", SAIDA, "altura", H_TOTAL)
