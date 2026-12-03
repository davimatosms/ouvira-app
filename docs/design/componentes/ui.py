"""Biblioteca de componentes de UI da Ouvira (trechos de SVG em string).

Uso: sys.path.insert(0, "docs/design/componentes"); import ui
Convenções: x, y = canto superior esquerdo (exceto txt, onde y = linha de base).
Todas as funções devolvem strings SVG; nada é escrito em disco no import.
Coloque ui.defs() uma única vez dentro de <defs> do SVG final.
"""
import itertools
import math
from xml.sax.saxutils import escape

FONTE = "Inter, Helvetica, sans-serif"
FONTE_TITULO = "Bricolage Grotesque, Inter, Helvetica, sans-serif"  # títulos de tela (800, 22 px ou mais)

# ----------------------------------------------------------------- tokens
COR = {
    # Paleta D (docs/ouvira.md, seção 7; igual a web/app/globals.css). Nomes mantidos por compatibilidade.
    "primaria": "#2459E8", "primaria_escura": "#1D4ED0", "primaria_suave": "#E3ECFD",
    "primaria_borda": "#BBD3F9", "pessego": "#8FB1F7",
    "fundo": "#F4F7FB", "superficie": "#FFFFFF", "neutro_bg": "#E8EEF5", "hover_bg": "#EEF3F9",
    "texto": "#0E1A2B", "texto_sec": "#4A5A70", "texto_mudo": "#5E6E85",
    "borda": "#DCE4EE", "borda_forte": "#C9D3E0",
    "sucesso": "#15803D", "sucesso_bg": "#DCFCE7",
    "erro": "#B91C1C", "erro_bg": "#FEE2E2",
    "aviso": "#B45309", "aviso_bg": "#FEF3C7",
    "info": "#2459E8", "info_bg": "#E3ECFD",
    "desabilitado_bg": "#E8EEF5", "desabilitado_txt": "#8FA0B5",
    "escuro": "#0E1A2B", "sombra": "#0E1A2B",
    "ceu": "#CFE0F2", "ceu_2": "#EAF2FB",
}
# spk-1..6: distintas entre si (ΔE2000 ≥ 16) e do azul de ação; todas ≥ 4,9:1 no branco
FALANTES = ["#0F766E", "#86198F", "#A16207", "#C2410C", "#4D7C0F", "#BE185D"]
FALANTES_BG = ["#CCFBF1", "#FAE8FF", "#FEF9C3", "#FFEDD5", "#ECFCCB", "#FCE7F3"]
RAIO = {"xs": 6, "sm": 8, "md": 12, "lg": 16, "xl": 20, "xxl": 28, "pill": 999}
# tamanho em px, peso padrão
FONTE_TAM = {"micro": (12, 500), "pequeno": (13, 400), "corpo": (15, 400), "base": (16, 400),
             "h4": (18, 700), "h3": (22, 700), "h2": (28, 800), "h1": (40, 800), "display": (56, 800)}
ESPACO = {"1": 4, "2": 8, "3": 12, "4": 16, "5": 24, "6": 32, "7": 48, "8": 64}
# nível: (deslocamento y, opacidade, id do filtro)
SOMBRAS = {"p": (4, 0.10, "fSombraP"), "m": (10, 0.14, "fSombra"), "g": (24, 0.22, "fSombraG")}
ALTURA = {"botao_sm": 32, "botao_md": 40, "botao_lg": 48, "campo": 66, "campo_com_msg": 84,
          "item_reuniao": 76, "item_tarefa": 56, "barra_topo": 64, "status": 28, "chip": 32,
          "toast": 56, "tab": 40}

_cont = itertools.count(1)


def reiniciar_ids(n=1):
    """Reinicia o contador de ids automáticos (só use ao começar um SVG novo)."""
    global _cont
    _cont = itertools.count(n)


def _id(nome, id=None):
    return id or f"{nome}-{next(_cont)}"


# ----------------------------------------------------------------- base
def defs():
    """Devolve os gradientes e filtros compartilhados; coloque dentro de <defs> uma vez."""
    return (
        '<linearGradient id="gBotao" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#2459E8"/><stop offset="1" stop-color="#2459E8"/></linearGradient>'
        '<linearGradient id="gBotaoHover" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#1D4ED0"/><stop offset="1" stop-color="#1D4ED0"/></linearGradient>'
        '<linearGradient id="gBotaoPerigo" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#B91C1C"/><stop offset="1" stop-color="#B91C1C"/></linearGradient>'
        '<linearGradient id="gProgresso" x1="0" y1="0" x2="1" y2="0"><stop offset="0" stop-color="#2459E8"/><stop offset="1" stop-color="#2459E8"/></linearGradient>'
        '<radialGradient id="gHalo" cx="0.5" cy="0.5" r="0.5"><stop offset="0" stop-color="#8FB1F7" stop-opacity="0.45"/><stop offset="1" stop-color="#8FB1F7" stop-opacity="0"/></radialGradient>'
        '<filter id="fSombraP" x="-40%" y="-40%" width="180%" height="200%"><feGaussianBlur stdDeviation="5"/></filter>'
        '<filter id="fSombra" x="-30%" y="-30%" width="160%" height="170%"><feGaussianBlur stdDeviation="12"/></filter>'
        '<filter id="fSombraG" x="-30%" y="-30%" width="160%" height="170%"><feGaussianBlur stdDeviation="24"/></filter>'
        '<filter id="fBrilho" x="-40%" y="-80%" width="180%" height="280%"><feGaussianBlur stdDeviation="10"/></filter>'
    )


# ----------------------------------------------------------------- marca "Fala e escuta" (paleta D)
# Geometria de docs/design/logo-abstrato/gerador.py (círculo de raio 256 em caixa 512): fala cheia à esquerda, escuta em anel à direita.
FALA = "M225.28 1.85A256 256 0 0 0 225.28 510.15Z"
ESCUTA = "M266.24 0.2A256 256 0 0 1 266.24 511.8L266.24 393.86A138.24 138.24 0 0 0 266.24 118.14Z"
SIMBOLO = FALA + ESCUTA


def simbolo(x, y, tam, id=None, fala=None, escuta=None):
    """Símbolo da marca (tam = lado da caixa). Padrão: fala em navy e escuta em azul; sobre navy use fala="#FFFFFF"."""
    id = _id("simbolo", id)
    t = f'transform="translate({round(x, 2)} {round(y, 2)}) scale({round(tam / 512, 5)})"'
    return (f'<g id="{id}"><path id="{id}-fala" {t} d="{FALA}" fill="{fala or COR["texto"]}"/>'
            f'<path id="{id}-escuta" {t} d="{ESCUTA}" fill="{escuta or COR["primaria"]}"/></g>')


def icone_app(x, y, tam, id=None):
    """Ícone de app: squircle navy com fala branca e escuta azul (símbolo a 56% da largura)."""
    id = _id("icone-app", id)
    return grupo(id, retangulo(x, y, tam, tam, round(tam * 0.28), COR["escuro"], id=id + "-fundo"),
                 simbolo(x + tam * 0.22, y + tam * 0.22, tam * 0.56, id + "-simbolo", fala="#FFFFFF"))


def marca_icone(x, y, tam, id=None):
    """Ícone da marca em tamanho tam: 16 px solto (navy + azul); a partir de 32 px, squircle navy."""
    return simbolo(x, y, tam, id) if tam <= 16 else icone_app(x, y, tam, id)


def ilustracao(x, y, w, h, id=None):
    """Ilustração de estado vazio: símbolo da marca sobre um halo, centrado na caixa w x h."""
    id = _id("ilustracao", id)
    lado = round(min(w, h) * 0.72)
    return grupo(id, circulo(x + w / 2, y + h / 2, min(w, h) * 0.62, "url(#gHalo)", id=id + "-halo"),
                 simbolo(x + (w - lado) / 2, y + (h - lado) / 2, lado, id + "-simbolo"))


_ESTREITOS = set("iljtfIr.,;:!|'`()[]/ ")
_LARGOS = set("mwMW@")


def larg_texto(s, tam=15, peso=400):
    """Largura aproximada (px) de um texto em Inter, para dimensionar chips e botões."""
    k = 1.0 + max(0, peso - 400) / 1600
    total = 0.0
    for c in str(s):
        if c in _LARGOS:
            total += 0.86
        elif c in _ESTREITOS:
            total += 0.30
        elif c.isupper():
            total += 0.64
        else:
            total += 0.545
    return total * tam * k


def quebrar(s, tam, larg, peso=400):
    """Quebra um texto em linhas (lista) que cabem em larg px."""
    linhas, atual = [], ""
    for palavra in str(s).split():
        teste = (atual + " " + palavra).strip()
        if atual and larg_texto(teste, tam, peso) > larg:
            linhas.append(atual)
            atual = palavra
        else:
            atual = teste
    if atual:
        linhas.append(atual)
    return linhas or [""]


def txt(x, y, s, tam=15, peso=400, cor=None, ancora="start", lh=1.4, id=None, ls=0, op=None, deco=None):
    """<text> Inter com quebras manuais (\\n); y é a linha de base da primeira linha."""
    cor = cor or COR["texto"]
    linhas = str(s).split("\n")
    extra = (f' letter-spacing="{ls}"' if ls else "") + (f' opacity="{op}"' if op is not None else "") \
        + (f' text-decoration="{deco}"' if deco else "")
    ts = "".join(f'<tspan x="{x}" y="{round(y + i * tam * lh, 1)}">{escape(l)}</tspan>' for i, l in enumerate(linhas))
    ident = f' id="{id}"' if id else ""
    fam = FONTE_TITULO if (peso >= 800 and tam >= 22 and id and "titulo" in id) else FONTE
    return (f'<text{ident} font-family="{fam}" font-size="{tam}" font-weight="{peso}" fill="{cor}" '
            f'text-anchor="{ancora}"{extra}>{ts}</text>')


def retangulo(x, y, w, h, rx=0, fill="#FFFFFF", stroke=None, sw=1, op=None, filtro=None, dash=None, id=None):
    """<rect> genérico com preenchimento, contorno, opacidade, filtro e tracejado opcionais."""
    rx = min(rx, h / 2, w / 2)
    a = (f' id="{id}"' if id else "") + (f' stroke="{stroke}" stroke-width="{sw}"' if stroke else "") \
        + (f' stroke-dasharray="{dash}"' if dash else "") + (f' opacity="{op}"' if op is not None else "") \
        + (f' filter="url(#{filtro})"' if filtro else "")
    return f'<rect{a} x="{x}" y="{y}" width="{w}" height="{h}" rx="{rx}" fill="{fill}"/>'


def circulo(cx, cy, r, fill, stroke=None, sw=1, op=None, id=None):
    """<circle> genérico."""
    a = (f' id="{id}"' if id else "") + (f' stroke="{stroke}" stroke-width="{sw}"' if stroke else "") \
        + (f' opacity="{op}"' if op is not None else "")
    return f'<circle{a} cx="{cx}" cy="{cy}" r="{r}" fill="{fill}"/>'


def caminho(d, stroke=None, sw=2, fill="none", op=None, id=None, dash=None):
    """<path> com pontas arredondadas."""
    a = (f' id="{id}"' if id else "") + (f' stroke="{stroke}" stroke-width="{sw}" stroke-linecap="round" stroke-linejoin="round"' if stroke else "") \
        + (f' stroke-dasharray="{dash}"' if dash else "") + (f' opacity="{op}"' if op is not None else "")
    return f'<path{a} d="{d}" fill="{fill}"/>'


def grupo(id, *partes, transform=None):
    """Agrupa trechos em <g id=...> (ids de camada legíveis)."""
    t = f' transform="{transform}"' if transform else ""
    return f'<g id="{id}"{t}>' + "".join(partes) + "</g>"


def sombra(x, y, w, h, rx=16, nivel="m", id=None):
    """Sombra macia (retângulo borrado) nos níveis 'p', 'm' ou 'g'; desenhe antes do card."""
    dy, op, filtro = SOMBRAS[nivel]
    return retangulo(x + 2, y + dy, w - 4, h, rx, COR["sombra"], op=op, filtro=filtro, id=id)


def divisor(x, y, w, id=None):
    """Linha horizontal fina na cor de borda."""
    return f'<rect id="{_id("divisor", id)}" x="{x}" y="{y}" width="{w}" height="1" fill="{COR["borda"]}"/>'


def scrim(x, y, w, h, id=None):
    """Véu escuro translúcido para trás de modais."""
    return retangulo(x, y, w, h, 0, COR["escuro"], op=0.45, id=_id("scrim", id))


# ----------------------------------------------------------------- ícones
def _engrenagem():
    pts = []
    for k in range(8):
        a = k * 45
        for r, da in ((7.2, -13), (9.8, -8), (9.8, 8), (7.2, 13)):
            ang = math.radians(a + da - 90)
            pts.append((12 + r * math.cos(ang), 12 + r * math.sin(ang)))
    d = "M" + " L".join(f"{px:.2f} {py:.2f}" for px, py in pts) + " Z"
    return d + " M12 9a3 3 0 1 0 0 6a3 3 0 1 0 0-6z"


_ICONES = {
    "upload": "M12 16V4 M7 9l5-5 5 5 M4 15v4a1 1 0 0 0 1 1h14a1 1 0 0 0 1-1v-4",
    "check": "M5 12.5l4.5 4.5L19 7.5",
    "mais": "M12 5v14 M5 12h14",
    "x": "M6 6l12 12 M18 6L6 18",
    "busca": "M11 5a6 6 0 1 0 0 12a6 6 0 1 0 0-12z M16 16l4 4",
    "compartilhar": "M15.7 6.3L8.3 10.7 M8.3 13.3l7.4 4.4 M18 2.5a2.5 2.5 0 1 0 0 5a2.5 2.5 0 1 0 0-5z "
                    "M6 9.5a2.5 2.5 0 1 0 0 5a2.5 2.5 0 1 0 0-5z M18 16.5a2.5 2.5 0 1 0 0 5a2.5 2.5 0 1 0 0-5z",
    "lapis": "M4 20l4-1L19.5 7.5a2.1 2.1 0 0 0-3-3L5 16z M14.5 6.5l3 3",
    "lixeira": "M4 7h16 M9 7V4h6v3 M6 7l1 13h10l1-13 M10 11v5 M14 11v5",
    "microfone": "M12 3a3 3 0 0 0-3 3v6a3 3 0 0 0 6 0V6a3 3 0 0 0-3-3z M5 11a7 7 0 0 0 14 0 M12 18v3",
    "play": "M8 5l11 7-11 7z",
    "chevron": "M9 6l6 6-6 6",
    "chevron_baixo": "M6 9l6 6 6-6",
    "menu": "M4 7h16 M4 12h16 M4 17h16",
    "sair": "M10 4H5a1 1 0 0 0-1 1v14a1 1 0 0 0 1 1h5 M15 8l4 4-4 4 M19 12H9",
    "engrenagem": None,
    "cadeado": "M7 11h10a1 1 0 0 1 1 1v7a1 1 0 0 1-1 1H7a1 1 0 0 1-1-1v-7a1 1 0 0 1 1-1z M8.5 11V8a3.5 3.5 0 0 1 7 0v3",
    "alerta": "M12 4l9 16H3z M12 10v4 M12 17h.01",
    "info": "M12 3a9 9 0 1 0 0 18a9 9 0 1 0 0-18z M12 11v5 M12 8h.01",
    "balao": "M5 5h14a1 1 0 0 1 1 1v9a1 1 0 0 1-1 1H10l-4 4v-4H5a1 1 0 0 1-1-1V6a1 1 0 0 1 1-1z",
    "lista": "M8 6h12 M8 12h12 M8 18h12 M4 6h.01 M4 12h.01 M4 18h.01",
    "tarefas": "M5 4h14a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1z M8 12.5l3 3 5-6",
    "link": "M10 14a4 4 0 0 0 5.7 0l3-3a4 4 0 0 0-5.7-5.7l-1 1 M14 10a4 4 0 0 0-5.7 0l-3 3a4 4 0 0 0 5.7 5.7l1-1",
    "relogio": "M12 3a9 9 0 1 0 0 18a9 9 0 1 0 0-18z M12 7v5l3 2",
    "flag": "M6 21V4 M6 5h11l-2 4 2 4H6",
    "usuario": "M12 4a4 4 0 1 0 0 8a4 4 0 1 0 0-8z M4 20a8 8 0 0 1 16 0",
}
ICONES = sorted(_ICONES)


def icone(nome, x, y, tam=20, cor=None, sw=1.8, id=None):
    """Ícone de traço (grade 24) em x,y com tamanho tam: upload, check, mais, x, busca, compartilhar, lapis, lixeira, microfone, play, chevron, chevron_baixo, menu, sair, engrenagem, cadeado, alerta, info, balao, lista, tarefas, link, relogio, flag, usuario."""
    cor = cor or COR["texto"]
    d = _engrenagem() if nome == "engrenagem" else _ICONES[nome]
    k = tam / 24
    fill = cor if nome == "play" else "none"
    return (f'<path id="{_id("icone-" + nome.replace("_", "-"), id)}" transform="translate({x} {y}) scale({round(k, 4)})" d="{d}" '
            f'fill="{fill}" stroke="{cor}" stroke-width="{round(sw / k, 3)}" stroke-linecap="round" stroke-linejoin="round"/>')


# ----------------------------------------------------------------- botões
_TAM_BOTAO = {"sm": (32, 13, 14, 14), "md": (40, 15, 18, 16), "lg": (48, 16, 24, 18)}


def botao_larg(texto, tamanho="md", icone=None):
    """Largura natural (px) de um botao com esse texto, tamanho e ícone."""
    h, fs, pad, ic = _TAM_BOTAO[tamanho]
    if not texto:
        return h
    return round(pad * 2 + larg_texto(texto, fs, 600) + (ic + 8 if icone else 0))


def botao(x, y, texto, variante="primario", tamanho="md", icone=None, estado="normal", w=None, id=None):
    """Botão pílula: variante primario|secundario|fantasma|perigo; estado normal|hover|foco|desabilitado."""
    h, fs, pad, ic = _TAM_BOTAO[tamanho]
    id = _id("botao", id)
    w = w or botao_larg(texto, tamanho, icone)
    des = estado == "desabilitado"
    hov = estado == "hover"
    p = []
    cheio = variante in ("primario", "perigo")
    if cheio and not des:
        cor_b = COR["primaria"] if variante == "primario" else COR["erro"]
        p.append(retangulo(x + 8, y + h * 0.45, w - 16, h, h / 2, cor_b, op=0.5 if hov else 0.32, filtro="fBrilho", id=id + "-brilho"))
    if variante == "secundario" and not des:
        p.append(retangulo(x + 2, y + 3, w - 4, h, h / 2, COR["sombra"], op=0.08, filtro="fSombraP", id=id + "-sombra"))
    if des:
        fundo, borda, cor = COR["desabilitado_bg"], None, COR["desabilitado_txt"]
    elif variante == "primario":
        fundo, borda, cor = ("url(#gBotaoHover)" if hov else "url(#gBotao)"), None, "#FFFFFF"
    elif variante == "perigo":
        fundo, borda, cor = "url(#gBotaoPerigo)", None, "#FFFFFF"
    elif variante == "secundario":
        fundo, borda, cor = (COR["fundo"] if hov else "#FFFFFF"), (COR["borda_forte"] if hov else COR["borda"]), COR["texto"]
    else:
        fundo, borda, cor = (COR["hover_bg"] if hov else "none"), None, COR["primaria_escura"]
    if estado == "foco":
        p.append(retangulo(x - 3, y - 3, w + 6, h + 6, (h + 6) / 2, "none", COR["primaria"], 2, op=0.45, id=id + "-foco"))
    p.append(retangulo(x, y, w, h, h / 2, fundo, borda, 1.5 if borda else 1, id=id + "-fundo"))
    if texto:
        cw = larg_texto(texto, fs, 600) + (ic + 8 if icone else 0)
        x0 = x + (w - cw) / 2
        if icone:
            p.append(icone_(icone, x0, y + (h - ic) / 2, ic, cor, 2, id + "-icone"))
            x0 += ic + 8
        p.append(txt(round(x0, 1), y + h / 2 + fs * 0.35, texto, fs, 600, cor, id=id + "-texto"))
    elif icone:
        p.append(icone_(icone, x + (w - ic) / 2, y + (h - ic) / 2, ic, cor, 2, id + "-icone"))
    return grupo(id, *p)


def icone_(nome, x, y, tam, cor, sw, id):
    return icone(nome, round(x, 1), round(y, 1), tam, cor, sw, id)


def botao_icone(x, y, nome, variante="secundario", tamanho="md", estado="normal", id=None):
    """Botão quadrado redondo só com ícone (usa botao com texto vazio)."""
    return botao(x, y, "", variante, tamanho, nome, estado, id=id)


# ----------------------------------------------------------------- campos
def campo(x, y, w, rotulo, placeholder, estado="normal", valor=None, icone=None, mensagem=None, id=None):
    """Campo de texto com rótulo (66 px de altura; 84 com mensagem): estado normal|foco|erro|desabilitado, valor opcional."""
    id = _id("campo", id)
    foco, erro, des = estado == "foco", estado == "erro", estado == "desabilitado"
    by, bh = y + 22, 44
    p = [txt(x, y + 13, rotulo, 13, 600, COR["texto_sec"] if not des else COR["desabilitado_txt"], id=id + "-rotulo")]
    if foco:
        p.append(retangulo(x - 3, by - 3, w + 6, bh + 6, 15, "none", COR["primaria"], 3, op=0.2, id=id + "-halo"))
    borda = COR["primaria"] if foco else COR["erro"] if erro else COR["borda"]
    fundo = COR["desabilitado_bg"] if des else "#FFFFFF"
    p.append(retangulo(x, by, w, bh, 12, fundo, borda, 2 if (foco or erro) else 1.5, id=id + "-caixa"))
    tx = x + 14
    if icone:
        p.append(icone_(icone, x + 14, by + 12, 20, COR["texto_mudo"], 1.8, id + "-icone"))
        tx = x + 44
    shown = valor if valor else placeholder
    cor = COR["desabilitado_txt"] if des else (COR["texto"] if valor else COR["texto_mudo"])
    p.append(txt(tx, by + 28, shown, 15, 400, cor, id=id + "-valor"))
    if foco:
        cx = tx + (larg_texto(valor, 15) + 2 if valor else 0)
        p.append(f'<rect id="{id}-cursor" x="{round(cx, 1)}" y="{by + 12}" width="1.6" height="20" rx="0.8" fill="{COR["primaria"]}"/>')
    if mensagem:
        if erro:
            p.append(icone_("alerta", x, by + bh + 7, 16, COR["erro"], 1.8, id + "-msg-icone"))
            p.append(txt(x + 22, by + bh + 20, mensagem, 13, 500, COR["erro"], id=id + "-mensagem"))
        else:
            p.append(txt(x, by + bh + 20, mensagem, 13, 400, COR["texto_sec"], id=id + "-ajuda"))
    return grupo(id, *p)


def busca(x, y, w, placeholder="Buscar reuniões", valor=None, estado="normal", id=None):
    """Campo de busca em pílula (40 px), com lupa; estado normal|foco."""
    id = _id("busca", id)
    foco = estado == "foco"
    p = []
    if foco:
        p.append(retangulo(x - 3, y - 3, w + 6, 46, 23, "none", COR["primaria"], 3, op=0.2, id=id + "-halo"))
    p.append(retangulo(x, y, w, 40, 20, "#FFFFFF", COR["primaria"] if foco else COR["borda"], 2 if foco else 1.5, id=id + "-caixa"))
    p.append(icone_("busca", x + 14, y + 10, 20, COR["texto_mudo"], 1.8, id + "-icone"))
    p.append(txt(x + 42, y + 25.5, valor or placeholder, 15, 400, COR["texto"] if valor else COR["texto_mudo"], id=id + "-valor"))
    return grupo(id, *p)


# ----------------------------------------------------------------- cards
def card(x, y, w, h, rx=20, sombra_nivel="p", fill="#FFFFFF", borda=None, id=None):
    """Card branco com borda #DCE4EE e sombra macia (sombra_nivel None desliga); desenhe o conteúdo depois."""
    id = _id("card", id)
    p = []
    if sombra_nivel:
        p.append(sombra(x, y, w, h, rx, sombra_nivel, id + "-sombra"))
    p.append(retangulo(x, y, w, h, rx, fill, borda or COR["borda"], 1.5, id=id + "-fundo"))
    return grupo(id, *p)


# ----------------------------------------------------------------- avatar, falante, chip, status
def _cor_f(i):
    return FALANTES[i % 6]


def avatar(x, y, tam, iniciais, cor_idx=0, id=None):
    """Avatar circular com iniciais, na cor do falante cor_idx (x,y = canto; tam = diâmetro)."""
    id = _id("avatar", id)
    r = tam / 2
    p = [circulo(x + r, y + r, r, _cor_f(cor_idx), id=id + "-fundo")]
    if cor_idx >= 6:
        p.append(circulo(x + r, y + r, r - 2.5, "none", "#FFFFFF", 1.5, op=0.9, id=id + "-marca-extra"))
    p.append(txt(x + r, y + r + tam * 0.18, iniciais[:2].upper(), round(tam * 0.4, 1), 700, "#FFFFFF", "middle", id=id + "-iniciais"))
    return grupo(id, *p)


def falante_larg(nome, editavel=False):
    """Largura (px) da pílula de falante."""
    return round(34 + larg_texto(nome, 14, 600) + (26 if editavel else 6))


def falante(x, y, nome, cor_idx=0, estado="normal", editavel=True, id=None):
    """Pílula de falante com ponto colorido (28 px); estado normal|hover|editando (editando mostra campo inline com cursor)."""
    id = _id("falante", id)
    cor, bg = _cor_f(cor_idx), FALANTES_BG[cor_idx % 6]
    ed = estado == "editando"
    hov = estado == "hover"
    w = falante_larg(nome, editavel and not ed) + (14 if ed else 0)
    p = []
    if ed:
        p.append(retangulo(x - 3, y - 3, w + 6, 34, 17, "none", cor, 3, op=0.2, id=id + "-halo"))
    p.append(retangulo(x, y, w, 28, 14, "#FFFFFF" if ed else bg, cor if (ed or hov) else "none", 1.5 if ed else 1, id=id + "-fundo"))
    p.append(circulo(x + 14, y + 14, 5, cor, id=id + "-ponto"))
    if cor_idx >= 6:
        p.append(circulo(x + 14, y + 14, 2, "#FFFFFF", id=id + "-ponto-extra"))
    p.append(txt(x + 27, y + 19, nome, 14, 600, cor, id=id + "-nome"))
    if ed:
        cx = x + 27 + larg_texto(nome, 14, 600) + 2
        p.append(f'<rect id="{id}-cursor" x="{round(cx, 1)}" y="{y + 7}" width="1.6" height="14" rx="0.8" fill="{cor}"/>')
    elif editavel:
        p.append(icone_("lapis", x + w - 22, y + 7, 14, cor, 2, id + "-lapis"))
    return grupo(id, *p)


def chip_larg(texto, icone=None, removivel=False):
    """Largura (px) de um chip."""
    return round(28 + larg_texto(texto, 14, 600) + (22 if icone else 0) + (22 if removivel else 0))


def chip(x, y, texto, selecionado=False, icone=None, removivel=False, id=None):
    """Chip de filtro/etiqueta (32 px); selecionado=True usa tom azul suave."""
    id = _id("chip", id)
    w = chip_larg(texto, icone, removivel)
    fundo = COR["primaria_suave"] if selecionado else "#FFFFFF"
    borda = COR["primaria_borda"] if selecionado else COR["borda"]
    cor = COR["primaria_escura"] if selecionado else COR["texto"]
    p = [retangulo(x, y, w, 32, 16, fundo, borda, 1.5, id=id + "-fundo")]
    x0 = x + 14
    if icone:
        p.append(icone_(icone, x0, y + 8, 16, cor, 2, id + "-icone"))
        x0 += 22
    p.append(txt(x0, y + 21, texto, 14, 600, cor, id=id + "-texto"))
    if removivel:
        p.append(icone_("x", x + w - 26, y + 9, 14, cor, 2.2, id + "-remover"))
    return grupo(id, *p)


_STATUS = {
    "fila": ("Na fila", "neutro_bg", "texto_sec", "relogio"),
    "processando": ("Processando", "aviso_bg", "aviso", None),
    "pronta": ("Pronta", "sucesso_bg", "sucesso", "check"),
    "erro": ("Erro", "erro_bg", "erro", "alerta"),
}


def status_larg(tipo):
    """Largura (px) do selo de status."""
    return round(38 + larg_texto(_STATUS[tipo][0], 13, 600))


def status(x, y, tipo="pronta", id=None):
    """Selo de status (28 px): fila|processando|pronta|erro, com ícone e rótulo em PT-BR."""
    id = _id("status-" + tipo, id)
    rot, bg, fg, ic = _STATUS[tipo]
    fg, bg = COR[fg], COR[bg]
    w = status_larg(tipo)
    p = [retangulo(x, y, w, 28, 14, bg, id=id + "-fundo")]
    cx, cy = x + 17, y + 14
    if tipo == "processando":
        p.append(circulo(cx, cy, 5.5, "none", fg, 2, op=0.25, id=id + "-trilho"))
        p.append(caminho(f"M{cx + 5.5} {cy} A5.5 5.5 0 1 1 {cx} {cy - 5.5}", fg, 2, id=id + "-giro"))
    else:
        p.append(icone_(ic, cx - 7, cy - 7, 14, fg, 2.2, id + "-icone"))
    p.append(txt(x + 30, y + 18.5, rot, 13, 600, fg, id=id + "-rotulo"))
    return grupo(id, *p)


# ----------------------------------------------------------------- transcrição, tarefas, decisões
def turno_h(w, texto):
    """Altura (px) de um turno_transcricao com essa largura e texto."""
    return 30 + 24 * len(quebrar(texto, 15, w - 56)) + 14


def turno_transcricao(x, y, w, nome, cor_idx, tempo, texto, destaque=False, id=None):
    """Turno de fala: avatar, nome colorido, tempo e texto com quebra automática; destaque marca o trecho ativo."""
    id = _id("turno", id)
    linhas = quebrar(texto, 15, w - 56)
    h = turno_h(w, texto)
    cor = _cor_f(cor_idx)
    p = []
    if destaque:
        p.append(retangulo(x, y, w, h - 6, 14, FALANTES_BG[cor_idx % 6], op=0.55, id=id + "-destaque"))
        p.append(retangulo(x, y + 8, 4, h - 22, 2, cor, id=id + "-barra"))
    ini = "".join(pt[0] for pt in nome.split()[:2]) or "?"
    p.append(avatar(x + 14, y + 2, 32, ini, cor_idx, id + "-avatar"))
    p.append(txt(x + 56, y + 14, nome, 14, 700, cor, id=id + "-nome"))
    p.append(txt(x + 56 + larg_texto(nome, 14, 700) + 10, y + 14, tempo, 12, 500, COR["texto_mudo"], id=id + "-tempo"))
    p.append(txt(x + 56, y + 40, "\n".join(linhas), 15, 400, COR["texto"], lh=1.6, id=id + "-texto"))
    return grupo(id, *p)


def checkbox(x, y, rotulo=None, marcado=False, desabilitado=False, id=None):
    """Checkbox 20 px com rótulo à direita; marcado True|False|'indeterminado'."""
    id = _id("checkbox", id)
    p = []
    if desabilitado:
        p.append(retangulo(x, y, 20, 20, 6, COR["desabilitado_bg"], COR["borda"], 1.5, id=id + "-caixa"))
        if marcado:
            p.append(icone_("check", x + 3, y + 3, 14, COR["desabilitado_txt"], 2.6, id + "-check"))
    elif marcado:
        p.append(retangulo(x, y, 20, 20, 6, "url(#gBotao)", id=id + "-caixa"))
        if marcado == "indeterminado":
            p.append(f'<rect id="{id}-traco" x="{x + 5}" y="{y + 9}" width="10" height="2.4" rx="1.2" fill="#FFFFFF"/>')
        else:
            p.append(icone_("check", x + 3, y + 3, 14, "#FFFFFF", 2.6, id + "-check"))
    else:
        p.append(retangulo(x, y, 20, 20, 6, "#FFFFFF", COR["borda_forte"], 2, id=id + "-caixa"))
    if rotulo:
        p.append(txt(x + 30, y + 15, rotulo, 15, 400, COR["desabilitado_txt"] if desabilitado else COR["texto"], id=id + "-rotulo"))
    return grupo(id, *p)


def radio(x, y, rotulo=None, marcado=False, desabilitado=False, id=None):
    """Botão de rádio 20 px com rótulo à direita."""
    id = _id("radio", id)
    borda = COR["borda"] if desabilitado else (COR["primaria"] if marcado else COR["borda_forte"])
    p = [circulo(x + 10, y + 10, 9, COR["desabilitado_bg"] if desabilitado else "#FFFFFF", borda, 2, id=id + "-anel")]
    if marcado:
        p.append(circulo(x + 10, y + 10, 4.5, COR["desabilitado_txt"] if desabilitado else COR["primaria"], id=id + "-ponto"))
    if rotulo:
        p.append(txt(x + 30, y + 15, rotulo, 15, 400, COR["desabilitado_txt"] if desabilitado else COR["texto"], id=id + "-rotulo"))
    return grupo(id, *p)


def item_tarefa(x, y, w, texto, responsavel="DM", prazo=None, feito=False, cor_idx=0, id=None):
    """Linha de tarefa (56 px): checkbox, texto (riscado se feito), prazo e avatar do responsável."""
    id = _id("tarefa", id)
    p = [retangulo(x, y, w, 56, 16, "#FFFFFF", COR["borda"], 1.5, id=id + "-fundo")]
    p.append(checkbox(x + 18, y + 18, None, bool(feito), id=id + "-check"))
    cor = COR["texto_mudo"] if feito else COR["texto"]
    tx = x + 54
    p.append(txt(tx, y + 33, texto, 15, 500, cor, id=id + "-texto"))
    if feito:
        p.append(f'<rect id="{id}-risco" x="{tx}" y="{y + 28}" width="{round(larg_texto(texto, 15, 500), 1)}" height="1.6" fill="{COR["texto_mudo"]}"/>')
    ax = x + w - 18 - 28
    p.append(avatar(ax, y + 14, 28, responsavel, cor_idx, id + "-avatar"))
    if prazo:
        pw = round(24 + larg_texto(prazo, 13, 600))
        px = ax - 12 - pw
        p.append(retangulo(px, y + 14, pw, 28, 14, COR["neutro_bg"], id=id + "-prazo-fundo"))
        p.append(icone_("relogio", px + 8, y + 21, 14, COR["texto_sec"], 2, id + "-prazo-icone"))
        p.append(txt(px + 26, y + 33, prazo, 13, 600, COR["texto_sec"], id=id + "-prazo"))
    return grupo(id, *p)


def decisao_h(w, texto):
    """Altura (px) de um item_decisao."""
    return 36 + 24 * len(quebrar(texto, 15, w - 140)) + 12


def item_decisao(x, y, w, texto, origem="12:40", id=None):
    """Item de decisão: ícone de bandeira em quadrado azul suave, texto quebrado e marca de tempo na transcrição."""
    id = _id("decisao", id)
    h = decisao_h(w, texto)
    linhas = quebrar(texto, 15, w - 140)
    p = [retangulo(x, y, w, h, 16, "#FFFFFF", COR["borda"], 1.5, id=id + "-fundo"),
         retangulo(x + 16, y + 16, 32, 32, 10, COR["primaria_suave"], id=id + "-icone-fundo"),
         icone_("flag", x + 23, y + 23, 18, COR["primaria"], 2, id + "-icone"),
         txt(x + 62, y + 30, "\n".join(linhas), 15, 500, COR["texto"], lh=1.6, id=id + "-texto")]
    tw = round(26 + larg_texto(origem, 13, 600))
    p.append(retangulo(x + w - 16 - tw, y + 16, tw, 26, 13, COR["neutro_bg"], id=id + "-origem-fundo"))
    p.append(icone_("play", x + w - 16 - tw + 8, y + 23, 12, COR["texto_sec"], 1.4, id + "-origem-icone"))
    p.append(txt(x + w - 16 - tw + 24, y + 34, origem, 13, 600, COR["texto_sec"], id=id + "-origem"))
    return grupo(id, *p)


def item_reuniao(x, y, w, titulo, meta, estado="pronta", falantes=(0, 1, 2), hover=False, id=None):
    """Linha de reunião (76 px): ícone, título, metadados, pilha de avatares, status e chevron."""
    id = _id("reuniao", id)
    p = []
    if hover:
        p.append(sombra(x, y, w, 76, 16, "p", id + "-sombra"))
    p.append(retangulo(x, y, w, 76, 16, "#FFFFFF", COR["primaria_borda"] if hover else COR["borda"], 1.5, id=id + "-fundo"))
    p.append(retangulo(x + 18, y + 18, 40, 40, 12, COR["primaria_suave"], id=id + "-icone-fundo"))
    p.append(icone_("microfone", x + 28, y + 28, 20, COR["primaria"], 1.8, id + "-icone"))
    p.append(txt(x + 74, y + 34, titulo, 16, 600, COR["texto"], id=id + "-titulo"))
    p.append(txt(x + 74, y + 56, meta, 13, 400, COR["texto_sec"], id=id + "-meta"))
    cx = x + w - 18
    p.append(icone_("chevron", cx - 20, y + 28, 20, COR["texto_mudo"], 2, id + "-chevron"))
    cx -= 20 + 16
    sw_ = status_larg(estado)
    p.append(status(cx - sw_, y + 24, estado, id + "-status"))
    cx -= sw_ + 24
    n = len(falantes)
    if n:
        ini = "ABCDEFGHIJ"
        x0 = cx - (28 + (n - 1) * 22)
        for k, ci in enumerate(falantes):
            p.append(avatar(x0 + k * 22, y + 24, 28, ini[k % 10], ci, f"{id}-falante-{k + 1}"))
            p.append(circulo(x0 + k * 22 + 14, y + 38, 15, "none", "#FFFFFF", 2, id=f"{id}-falante-{k + 1}-anel"))
    return grupo(id, *p)


# ----------------------------------------------------------------- navegação
_MENU_PADRAO = (("Minhas reuniões", "lista"), ("Perguntar", "balao"), ("Tarefas", "tarefas"), ("Configurações", "engrenagem"))


def menu_lateral(x, y, w, h, itens=_MENU_PADRAO, ativo=0, usuario="Davi Matos", email="davi@exemplo.com", id=None):
    """Menu lateral: logo, botão Nova reunião, itens com ícone (ativo destacado) e usuário com sair no rodapé."""
    id = _id("menu-lateral", id)
    p = [retangulo(x, y, w, h, 0, "#FFFFFF", id=id + "-fundo"),
         f'<rect id="{id}-divisor" x="{x + w - 1}" y="{y}" width="1" height="{h}" fill="{COR["borda"]}"/>',
         simbolo(x + 20, y + 20, 36, id + "-logo"),
         txt(x + 66, y + 46, "Ouvira", 22, 800, COR["texto"], ls=-0.6, id=id + "-nome")]
    p.append(botao(x + 20, y + 80, "Nova reunião", "primario", "md", "mais", w=w - 40, id=id + "-nova"))
    iy = y + 140
    for i, (rot, ic) in enumerate(itens):
        on = i == ativo
        if on:
            p.append(retangulo(x + 12, iy, w - 24, 44, 12, COR["primaria_suave"], id=f"{id}-item-{i + 1}-ativo"))
        cor = COR["primaria_escura"] if on else COR["texto_sec"]
        p.append(icone_(ic, x + 28, iy + 12, 20, cor, 1.9, f"{id}-item-{i + 1}-icone"))
        p.append(txt(x + 60, iy + 28, rot, 15, 600 if on else 500, cor, id=f"{id}-item-{i + 1}-texto"))
        iy += 50
    p.append(divisor(x + 20, y + h - 84, w - 40, id + "-divisor-usuario"))
    ini = "".join(pt[0] for pt in usuario.split()[:2])
    p.append(avatar(x + 20, y + h - 62, 40, ini, 0, id + "-avatar"))
    p.append(txt(x + 70, y + h - 46, usuario, 14, 600, COR["texto"], id=id + "-usuario"))
    p.append(txt(x + 70, y + h - 28, email, 12, 400, COR["texto_sec"], id=id + "-email"))
    p.append(icone_("sair", x + w - 40, y + h - 52, 20, COR["texto_mudo"], 1.9, id + "-sair"))
    return grupo(id, *p)


def barra_topo(x, y, w, titulo, busca_placeholder="Buscar nas reuniões", acao="Compartilhar", iniciais="DM", id=None):
    """Barra de topo (64 px): título, busca em pílula, botão de ação com ícone e avatar."""
    id = _id("barra-topo", id)
    p = [retangulo(x, y, w, 64, 0, COR["fundo"], id=id + "-fundo"),
         f'<rect id="{id}-divisor" x="{x}" y="{y + 63}" width="{w}" height="1" fill="{COR["borda"]}"/>',
         txt(x + 28, y + 40, titulo, 20, 800, COR["texto"], ls=-0.4, id=id + "-titulo")]
    ax = x + w - 28 - 36
    p.append(avatar(ax, y + 14, 36, iniciais, 0, id + "-avatar"))
    cx = ax - 16
    if acao:
        bw = botao_larg(acao, "md", "compartilhar")
        cx -= bw
        p.append(botao(cx, y + 12, acao, "primario", "md", "compartilhar", id=id + "-acao"))
        cx -= 16
    if busca_placeholder:
        p.append(busca(cx - 300, y + 12, 300, busca_placeholder, id=id + "-busca"))
    return grupo(id, *p)


def tabs_larg(itens, estilo="sublinhado"):
    """Largura (px) total ocupada por tabs."""
    tot = 0
    for it in itens:
        rot, n = (it, None) if isinstance(it, str) else it
        tot += larg_texto(rot, 15, 600) + (30 if n is not None else 0) + (32 if estilo == "segmentado" else 28)
    return round(tot)


def tabs(x, y, itens, ativo=0, estilo="sublinhado", w=None, id=None):
    """Abas: itens como texto ou (texto, contagem); estilo sublinhado (40 px) ou segmentado (40 px, pílula)."""
    id = _id("tabs", id)
    p = []
    seg = estilo == "segmentado"
    if seg:
        p.append(retangulo(x, y, tabs_larg(itens, estilo) + 8, 40, 20, COR["neutro_bg"], id=id + "-trilho"))
    elif w:
        p.append(f'<rect id="{id}-linha" x="{x}" y="{y + 38}" width="{w}" height="1.5" fill="{COR["borda"]}"/>')
    cx = x + (4 if seg else 0)
    for i, it in enumerate(itens):
        rot, n = (it, None) if isinstance(it, str) else it
        on = i == ativo
        tw = larg_texto(rot, 15, 600)
        iw = tw + (30 if n is not None else 0) + (32 if seg else 28)
        if seg and on:
            p.append(retangulo(cx, y + 4, iw, 32, 16, "#FFFFFF", COR["borda"], 1, id=f"{id}-item-{i + 1}-ativo"))
        tx = cx + (16 if seg else 0)
        cor = (COR["texto"] if seg else COR["primaria_escura"]) if on else COR["texto_sec"]
        p.append(txt(tx, y + 25, rot, 15, 600, cor, id=f"{id}-item-{i + 1}-texto"))
        if n is not None:
            p.append(retangulo(tx + tw + 8, y + 10, 22, 20, 10, COR["primaria_suave"] if on else COR["neutro_bg"], id=f"{id}-item-{i + 1}-contagem-fundo"))
            p.append(txt(tx + tw + 19, y + 24.5, str(n), 12, 700, COR["primaria_escura"] if on else COR["texto_sec"], "middle", id=f"{id}-item-{i + 1}-contagem"))
        if on and not seg:
            p.append(retangulo(cx, y + 36, iw - 28, 3, 1.5, COR["primaria"], id=f"{id}-item-{i + 1}-sublinhado"))
        cx += iw if seg else iw
    return grupo(id, *p)


def dropdown(x, y, w, rotulo, valor, aberto=False, opcoes=(), selecionado=0, id=None):
    """Seletor com rótulo (66 px fechado); aberto=True desenha o menu de opcoes com o item selecionado marcado."""
    id = _id("dropdown", id)
    by = y + 22
    p = [txt(x, y + 13, rotulo, 13, 600, COR["texto_sec"], id=id + "-rotulo")]
    if aberto:
        p.append(retangulo(x - 3, by - 3, w + 6, 50, 15, "none", COR["primaria"], 3, op=0.2, id=id + "-halo"))
    p.append(retangulo(x, by, w, 44, 12, "#FFFFFF", COR["primaria"] if aberto else COR["borda"], 2 if aberto else 1.5, id=id + "-caixa"))
    p.append(txt(x + 14, by + 28, valor, 15, 400, COR["texto"], id=id + "-valor"))
    p.append(icone_("chevron_baixo", x + w - 34, by + 12, 20, COR["texto_sec"], 2, id + "-seta"))
    if aberto and opcoes:
        my, mh = by + 52, 12 + 40 * len(opcoes)
        p.append(sombra(x, my, w, mh, 14, "m", id + "-menu-sombra"))
        p.append(retangulo(x, my, w, mh, 14, "#FFFFFF", COR["borda"], 1.5, id=id + "-menu"))
        for i, op in enumerate(opcoes):
            oy = my + 6 + 40 * i
            on = i == selecionado
            if on:
                p.append(retangulo(x + 6, oy, w - 12, 40, 10, COR["primaria_suave"], id=f"{id}-opcao-{i + 1}-ativa"))
            p.append(txt(x + 20, oy + 25, op, 15, 600 if on else 400, COR["primaria_escura"] if on else COR["texto"], id=f"{id}-opcao-{i + 1}"))
            if on:
                p.append(icone_("check", x + w - 38, oy + 11, 18, COR["primaria"], 2.2, f"{id}-opcao-{i + 1}-check"))
    return grupo(id, *p)


def toggle(x, y, ligado=False, rotulo=None, desabilitado=False, id=None):
    """Interruptor 44x24 com rótulo à direita."""
    id = _id("toggle", id)
    if desabilitado:
        fundo = COR["desabilitado_bg"]
    else:
        fundo = "url(#gBotao)" if ligado else COR["borda_forte"]
    kx = x + 34 if ligado else x + 12
    p = [retangulo(x, y, 44, 24, 12, fundo, id=id + "-trilho"),
         circulo(kx, y + 13, 10, COR["sombra"], op=0.18, id=id + "-botao-sombra"),
         circulo(kx, y + 12, 10, "#FFFFFF" if not desabilitado else "#EEF3F9", id=id + "-botao")]
    if rotulo:
        p.append(txt(x + 56, y + 17, rotulo, 15, 400, COR["desabilitado_txt"] if desabilitado else COR["texto"], id=id + "-rotulo"))
    return grupo(id, *p)


# ----------------------------------------------------------------- progresso, upload
def barra_progresso(x, y, w, pct=0, rotulo=None, indeterminado=False, id=None):
    """Barra de progresso de 8 px com rótulo e % opcionais (indeterminado mostra um trecho deslocado); ocupa 24 px com rótulo."""
    id = _id("progresso", id)
    p = []
    by = y
    if rotulo:
        p.append(txt(x, y + 12, rotulo, 13, 600, COR["texto_sec"], id=id + "-rotulo"))
        if not indeterminado:
            p.append(txt(x + w, y + 12, f"{int(pct)}%", 13, 700, COR["texto"], "end", id=id + "-pct"))
        by = y + 22
    p.append(retangulo(x, by, w, 8, 4, COR["neutro_bg"], id=id + "-trilho"))
    if indeterminado:
        p.append(retangulo(x + w * 0.3, by, w * 0.35, 8, 4, "url(#gProgresso)", id=id + "-preenchido"))
    elif pct > 0:
        p.append(retangulo(x, by, max(8, w * pct / 100), 8, 4, COR["sucesso"] if pct >= 100 else "url(#gProgresso)", id=id + "-preenchido"))
    return grupo(id, *p)


def etapas(x, y, w, nomes, atual=0, id=None):
    """Indicador de etapas do processamento (56 px): concluídas em verde, atual em azul, futuras em cinza."""
    id = _id("etapas", id)
    n = len(nomes)
    passo = (w - 24) / (n - 1) if n > 1 else 0
    p = []
    for i, nome in enumerate(nomes):
        cx = x + 12 + i * passo
        if i < n - 1:
            p.append(f'<rect id="{id}-linha-{i + 1}" x="{round(cx + 16, 1)}" y="{y + 11}" width="{round(passo - 32, 1)}" height="2.4" rx="1.2" fill="{COR["sucesso"] if i < atual else COR["borda"]}"/>')
        if i < atual:
            p.append(circulo(cx, y + 12, 12, COR["sucesso"], id=f"{id}-etapa-{i + 1}"))
            p.append(icone_("check", cx - 7, y + 5, 14, "#FFFFFF", 2.6, f"{id}-etapa-{i + 1}-check"))
        elif i == atual:
            p.append(circulo(cx, y + 12, 17, COR["primaria"], op=0.18, id=f"{id}-etapa-{i + 1}-halo"))
            p.append(circulo(cx, y + 12, 12, COR["primaria"], id=f"{id}-etapa-{i + 1}"))
            p.append(circulo(cx, y + 12, 4, "#FFFFFF", id=f"{id}-etapa-{i + 1}-ponto"))
        else:
            p.append(circulo(cx, y + 12, 12, "#FFFFFF", COR["borda_forte"], 2, id=f"{id}-etapa-{i + 1}"))
        p.append(txt(cx, y + 50, nome, 13, 600 if i <= atual else 500, COR["texto"] if i <= atual else COR["texto_mudo"], "middle", id=f"{id}-etapa-{i + 1}-nome"))
    return grupo(id, *p)


def upload_area(x, y, w, h, estado="normal", titulo="Arraste o áudio aqui", sub="MP3, WAV, M4A ou MP4 · até 2 horas", id=None):
    """Área de upload tracejada; estado normal|hover|arrastando|enviando (enviando mostra arquivo com barra de progresso)."""
    id = _id("upload", id)
    ativo = estado in ("hover", "arrastando")
    cx = x + w / 2
    p = [retangulo(x, y, w, h, 24, COR["primaria_suave"] if ativo else "#FFFFFF",
                   COR["primaria"] if ativo else COR["borda_forte"], 2, dash=None if estado == "arrastando" else "8 7", id=id + "-fundo")]
    if estado == "enviando":
        p.append(retangulo(x + 28, y + h / 2 - 34, 48, 48, 14, COR["primaria_suave"], id=id + "-arquivo-fundo"))
        p.append(icone_("microfone", x + 40, y + h / 2 - 22, 24, COR["primaria"], 1.8, id + "-arquivo-icone"))
        p.append(txt(x + 92, y + h / 2 - 14, "reuniao-de-produto.m4a", 15, 600, COR["texto"], id=id + "-arquivo-nome"))
        p.append(txt(x + 92, y + h / 2 + 6, "38 MB de 62 MB", 13, 400, COR["texto_sec"], id=id + "-arquivo-tamanho"))
        p.append(barra_progresso(x + 28, y + h / 2 + 26, w - 56, 61, "Enviando…", id=id + "-progresso"))
        return grupo(id, *p)
    top = y + h / 2 - 78
    p.append(circulo(cx, top + 28, 28, "#FFFFFF" if ativo else COR["primaria_suave"], COR["primaria_borda"] if ativo else None, 1.5, id=id + "-icone-fundo"))
    p.append(icone_("upload", cx - 14, top + 14, 28, COR["primaria"], 2, id + "-icone"))
    p.append(txt(cx, top + 82, "Solte para enviar" if estado == "arrastando" else titulo, 18, 700, COR["texto"], "middle", id=id + "-titulo"))
    p.append(txt(cx, top + 106, sub, 13, 400, COR["texto_sec"], "middle", id=id + "-sub"))
    if estado != "arrastando":
        bw = botao_larg("Escolher arquivo", "md", "upload")
        p.append(botao(cx - bw / 2, top + 126, "Escolher arquivo", "secundario", "md", "upload", "hover" if estado == "hover" else "normal", id=id + "-botao"))
    return grupo(id, *p)


# ----------------------------------------------------------------- feedback
_TOAST = {"sucesso": ("sucesso", "check"), "erro": ("erro", "x"), "info": ("info", "info"), "aviso": ("aviso", "alerta")}


def toast(x, y, tipo, texto, detalhe=None, acao=None, w=None, id=None):
    """Toast escuro (56 px; 72 com detalhe): tipo sucesso|erro|info|aviso, texto, detalhe e ação opcionais."""
    id = _id("toast", id)
    h = 72 if detalhe else 56
    if not w:
        w = 28 + 28 + 14 + max(larg_texto(texto, 15, 600), larg_texto(detalhe or "", 13)) + 24 \
            + (larg_texto(acao, 14, 700) + 24 if acao else 0) + 40
        w = round(w)
    cor = COR[_TOAST[tipo][0]]
    p = [sombra(x, y, w, h, 18, "m", id + "-sombra"),
         retangulo(x, y, w, h, 18, COR["escuro"], id=id + "-fundo"),
         circulo(x + 28, y + h / 2, 14, cor, id=id + "-icone-fundo"),
         icone_(_TOAST[tipo][1], x + 21, y + h / 2 - 7, 14, "#FFFFFF", 2.4, id + "-icone")]
    if detalhe:
        p.append(txt(x + 54, y + 29, texto, 15, 600, "#FFFFFF", id=id + "-texto"))
        p.append(txt(x + 54, y + 49, detalhe, 13, 400, "#C3CEDC", id=id + "-detalhe"))
    else:
        p.append(txt(x + 54, y + h / 2 + 5, texto, 15, 600, "#FFFFFF", id=id + "-texto"))
    fx = x + w - 18
    p.append(icone_("x", fx - 16, y + h / 2 - 8, 16, "#C3CEDC", 2, id + "-fechar"))
    if acao:
        p.append(txt(fx - 16 - 18, y + h / 2 + 5, acao, 14, 700, COR["pessego"], "end", id=id + "-acao"))
    return grupo(id, *p)


def modal(x, y, w, h, titulo, texto, botoes=("Cancelar", "Confirmar"), perigo=False, icone=None, id=None):
    """Janela modal (card xxl com sombra grande): título, texto quebrado, fechar e botões à direita; perigo troca o primário por vermelho."""
    id = _id("modal", id)
    off = 64 if icone else 0
    p = [sombra(x, y, w, h, 28, "g", id + "-sombra"),
         retangulo(x, y, w, h, 28, "#FFFFFF", COR["borda"], 1.5, id=id + "-fundo")]
    if icone:
        p.append(circulo(x + 28 + 22, y + 28 + 22, 22, COR["erro_bg"] if perigo else COR["primaria_suave"], id=id + "-icone-fundo"))
        p.append(icone_(icone, x + 28 + 11, y + 28 + 11, 22, COR["erro"] if perigo else COR["primaria"], 2, id + "-icone"))
    p.append(txt(x + 28 + off, y + 28 + (28 if not icone else 20), titulo, 22, 800, COR["texto"], ls=-0.4, id=id + "-titulo"))
    ty = y + 28 + (28 if not icone else 20) + 30
    linhas = quebrar(texto, 15, w - 56 - off - 24)
    p.append(txt(x + 28 + off, ty, "\n".join(linhas), 15, 400, COR["texto_sec"], lh=1.55, id=id + "-texto"))
    p.append(icone_("x", x + w - 28 - 20, y + 28, 20, COR["texto_mudo"], 2, id + "-fechar"))
    by = y + h - 28 - 40
    bx = x + w - 28
    for i, rot in enumerate(reversed(botoes)):
        prim = i == 0
        var = ("perigo" if perigo else "primario") if prim else "secundario"
        bw = botao_larg(rot, "md")
        bx -= bw
        p.append(botao(bx, by, rot, var, "md", id=f"{id}-botao-{len(botoes) - i}"))
        bx -= 12
    return grupo(id, *p)


_TOAST_APP = {"sucesso": ("sucesso", "check", "Sucesso"), "aviso": ("aviso", "alerta", "Aviso"), "erro": ("erro", "x", "Erro")}


def toast_app_h(texto, sub=None, w=380, acao=None):
    ls_ = quebrar(texto, 15, w - 16 - 40 - 12 - 40 - (larg_texto(acao, 13, 700) + 44 if acao else 0), 700)
    return max(72, 32 + 20 * len(ls_) + (18 if sub else 0)), ls_


def toast_app(x, y, tom, texto, sub=None, acao=None, w=380, id=None):
    """Toast do app (AppProvider): card branco 380 px, ícone em círculo no tom (sucesso|aviso|erro), texto 15/700,
    detalhe 13 opcional, botão "Abrir" opcional e fechar. Cores: sucesso/aviso/erro e *_bg dos tokens."""
    id = _id("toast-app", id)
    h, ls_ = toast_app_h(texto, sub, w, acao)
    cor, ic, _ = _TOAST_APP[tom]
    p = [card(x, y, w, h, 16, "m", id=id + "-fundo"),
         circulo(x + 36, y + h / 2, 20, COR[cor + "_bg"], id=id + "-icone-fundo"),
         icone_(ic, x + 26, y + h / 2 - 10, 20, COR[cor], 2.2, id + "-icone"),
         txt(x + 68, y + (h - 20 * len(ls_) - (18 if sub else 0)) / 2 + 15, "\n".join(ls_), 15, 700, COR["texto"], lh=1.35, id=id + "-texto"),
         icone_("x", x + w - 34, y + h / 2 - 9, 18, COR["texto_mudo"], 2, id + "-fechar")]
    if sub:
        p.append(txt(x + 68, y + (h + 20 * len(ls_) - 18) / 2 + 14, sub, 13, 400, COR["texto_mudo"], id=id + "-sub"))
    if acao:
        bw = round(larg_texto(acao, 13, 700) + 32)
        bx = x + w - 48 - bw
        p.append(retangulo(bx, y + h / 2 - 16, bw, 32, 16, COR["primaria"], id=id + "-acao-fundo"))
        p.append(txt(bx + bw / 2, y + h / 2 + 4.5, acao, 13, 700, "#FFFFFF", "middle", id=id + "-acao"))
    return grupo(id, *p)


def tooltip(x, y, texto, seta="baixo", id=None):
    """Tooltip escuro (32 px) com seta central 'baixo' ou 'cima'; x,y = canto do balão."""
    id = _id("tooltip", id)
    w = round(larg_texto(texto, 13, 600) + 26)
    cx = x + w / 2
    if seta == "baixo":
        tri = f"M{cx - 6} {y + 32} L{cx + 6} {y + 32} L{cx} {y + 39} Z"
    else:
        tri = f"M{cx - 6} {y} L{cx + 6} {y} L{cx} {y - 7} Z"
    return grupo(id, retangulo(x, y, w, 32, 9, COR["escuro"], id=id + "-fundo"),
                 caminho(tri, COR["escuro"], 1, COR["escuro"], id=id + "-seta"),
                 txt(x + w / 2, y + 21, texto, 13, 600, "#FFFFFF", "middle", id=id + "-texto"))


# ----------------------------------------------------------------- estados vazios, chat
def estado_vazio(x, y, w, h, titulo, texto, acao=None, variante="vazio", id=None, pose=None):
    """Card de estado vazio com o símbolo da marca (pose busto|sentado só muda a altura da ilustração; padrão: sentado em "vazio", busto nos demais): variante vazio|ouvindo (ondas sonoras, barra indeterminada)|erro (selo de alerta)."""
    id = _id("estado-vazio", id)
    cx = x + w / 2
    pose = pose or ("sentado" if variante == "vazio" else "busto")
    mw = 112 if pose == "sentado" else 150
    mh = round(mw * (1.465 if pose == "sentado" else 1.081))
    my = y + 30
    p = [card(x, y, w, h, 28, "p", id=id + "-card"),
         ilustracao(cx - mw / 2, my, mw, mh, id + "-simbolo")]
    if variante == "ouvindo":
        for k, (dx, r) in enumerate(((98, 1), (122, 2), (146, 3))):
            op = 1 - k * 0.28
            p.append(caminho(f"M{cx - dx + 0} {my + 70 - 14 - k * 6} Q{cx - dx - 14} {my + 70} {cx - dx} {my + 70 + 14 + k * 6}", COR["primaria"], 4, op=op, id=f"{id}-onda-esq-{k + 1}"))
            p.append(caminho(f"M{cx + dx} {my + 70 - 14 - k * 6} Q{cx + dx + 14} {my + 70} {cx + dx} {my + 70 + 14 + k * 6}", COR["primaria"], 4, op=op, id=f"{id}-onda-dir-{k + 1}"))
    if variante == "erro":
        p.append(circulo(cx + 62, my + 118, 20, COR["erro"], "#FFFFFF", 3, id=id + "-selo"))
        p.append(icone_("alerta", cx + 52, my + 108, 20, "#FFFFFF", 2.2, id + "-selo-icone"))
    ty = my + mh + 38
    p.append(txt(cx, ty, titulo, 22, 800, COR["texto"], "middle", ls=-0.4, id=id + "-titulo"))
    linhas = quebrar(texto, 15, min(w - 80, 420))
    p.append(txt(cx, ty + 30, "\n".join(linhas), 15, 400, COR["texto_sec"], "middle", lh=1.5, id=id + "-texto"))
    fim = ty + 30 + 22.5 * len(linhas)
    if variante == "ouvindo":
        p.append(barra_progresso(cx - 120, fim + 14, 240, 0, indeterminado=True, id=id + "-progresso"))
    elif acao:
        bw = botao_larg(acao, "lg", "mais")
        p.append(botao(cx - bw / 2, fim + 16, acao, "primario", "lg", "mais" if variante == "vazio" else None, id=id + "-acao"))
    return grupo(id, *p)


def bolha_chat_h(w, texto, autor="ouvira", citacoes=()):
    """Altura (px) de uma bolha_chat."""
    larg = min(w * 0.78, 520)
    n = len(quebrar(texto, 15, larg - 40))
    return 24 + 24 * n + (44 if citacoes else 0) + 4


def bolha_chat(x, y, w, texto, autor="ouvira", citacoes=(), id=None):
    """Bolha do chat Perguntar: autor usuario (azul, à direita) ou ouvira (branca, com o ícone da marca e citações)."""
    id = _id("bolha", id)
    larg = min(w * 0.78, 520)
    linhas = quebrar(texto, 15, larg - 40)
    h = 24 + 24 * len(linhas)
    p = []
    if autor == "usuario":
        bw = round(min(larg, max(larg_texto(l, 15) for l in linhas) + 40))
        bx = x + w - bw
        p.append(retangulo(bx, y, bw, h, 20, "url(#gBotao)", id=id + "-fundo"))
        p.append(txt(bx + 20, y + 28, "\n".join(linhas), 15, 500, "#FFFFFF", lh=1.6, id=id + "-texto"))
        return grupo(id, *p)
    p.append(icone_app(x, y, 32, id + "-avatar"))
    bx = x + 44
    bw = round(min(larg, max(larg_texto(l, 15) for l in linhas) + 40))
    p.append(retangulo(bx, y, bw, h, 20, "#FFFFFF", COR["borda"], 1.5, id=id + "-fundo"))
    p.append(txt(bx + 20, y + 28, "\n".join(linhas), 15, 400, COR["texto"], lh=1.6, id=id + "-texto"))
    cx = bx
    for i, c in enumerate(citacoes):
        cw = round(30 + larg_texto(c, 12, 600))
        p.append(retangulo(cx, y + h + 10, cw, 26, 13, COR["primaria_suave"], COR["primaria_borda"], 1, id=f"{id}-citacao-{i + 1}-fundo"))
        p.append(icone_("play", cx + 10, y + h + 17, 12, COR["primaria"], 1.4, f"{id}-citacao-{i + 1}-icone"))
        p.append(txt(cx + 25, y + h + 27.5, c, 12, 600, COR["primaria_escura"], id=f"{id}-citacao-{i + 1}"))
        cx += cw + 8
    return grupo(id, *p)
