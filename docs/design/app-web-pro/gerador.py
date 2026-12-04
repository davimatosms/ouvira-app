"""App web da Ouvira, versão profissional: 9 telas em 1440x900 (densas, bordas de 1 px, raios de 6 a 8 px).

Uso: python3 -I docs/design/app-web-pro/gerador.py
Só usa a Paleta D e os tokens de docs/design/componentes/ui.py. Falantes nunca em azul.
"""
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.normpath(os.path.join(AQUI, "..", "componentes")))
import ui  # noqa: E402

C = ui.COR
W, H = 1440, 900
SB, TOP = 232, 52
FT = ui.FONTE_TITULO


# ------------------------------------------------------------ primitivas
def T(x, y, s, tam=13, peso=400, cor=None, anc="start", ls=0):
    return ui.txt(x, y, s, tam, peso, cor or C["texto"], anc, ls=ls)


def TT(x, y, s, tam=22, cor=None):
    """Título de tela: Bricolage Grotesque 800."""
    return (f'<text font-family="{FT}" font-size="{tam}" font-weight="800" fill="{cor or C["texto"]}" '
            f'letter-spacing="-0.3"><tspan x="{x}" y="{y}">{s}</tspan></text>')


def R(x, y, w, h, rx=0, fill="#FFFFFF", stroke=None, dash=None):
    return ui.retangulo(x, y, w, h, rx, fill, stroke, 1, dash=dash)


def I(nome, x, y, tam=16, cor=None):
    return ui.icone(nome, x, y, tam, cor or C["texto_sec"], 1.5)


def LN(x, y, w, cor=None):
    return R(x, y, w, 1, 0, cor or C["borda"])


def card(x, y, w, h, fill="#FFFFFF"):
    return R(x + .5, y + .5, w - 1, h - 1, 8, fill, C["borda"])


def btn(x, y, label, kind="sec", icon=None, h=32):
    tam = 13
    lw = ui.larg_texto(label, tam, 500)
    w = round(lw + 28 + (22 if icon else 0))
    if kind == "pri":
        out = R(x, y, w, h, 6, C["primaria"])
        fg = "#FFFFFF"
    elif kind == "perigo":
        out = R(x + .5, y + .5, w - 1, h - 1, 6, "#FFFFFF", C["erro"])
        fg = C["erro"]
    else:
        out = R(x + .5, y + .5, w - 1, h - 1, 6, "#FFFFFF", C["borda_forte"])
        fg = C["texto"]
    tx = x + 14
    if icon:
        out += I(icon, x + 12, y + (h - 16) / 2, 16, fg)
        tx = x + 34
    out += T(tx, y + h / 2 + 4.5, label, tam, 500, fg)
    return out, w


def pill(x, y, label, tipo):
    cores = {"ok": (C["sucesso"], C["sucesso_bg"]), "warn": (C["aviso"], C["aviso_bg"]),
             "err": (C["erro"], C["erro_bg"]), "mut": (C["texto_sec"], C["neutro_bg"])}
    fg, bg = cores[tipo]
    w = round(ui.larg_texto(label, 12, 500) + 24)
    return (R(x, y, w, 22, 4, bg) + ui.circulo(x + 10, y + 11, 3, fg) + T(x + 18, y + 15.5, label, 12, 500, fg)), w


def avatar(x, y, d, ini, idx, borda=True):
    s = ui.circulo(x + d / 2, y + d / 2, d / 2, ui.FALANTES[idx], "#FFFFFF" if borda else None, 1.5)
    return s + T(x + d / 2, y + d / 2 + d * 0.17, ini, round(d * 0.4), 600, "#FFFFFF", "middle")


def checkbox(x, y, marcado=False):
    if marcado:
        return R(x, y, 14, 14, 3, C["primaria"]) + I("check", x + 1.5, y + 1.5, 11, "#FFFFFF")
    return R(x + .5, y + .5, 13, 13, 3, "#FFFFFF", C["borda_forte"])


def dropdown(x, y, label, w=None):
    w = w or round(ui.larg_texto(label, 13) + 44)
    return R(x + .5, y + .5, w - 1, 31, 6, "#FFFFFF", C["borda_forte"]) + T(x + 12, y + 20.5, label, 13, 400, C["texto_sec"]) + \
        I("chevron_baixo", x + w - 24, y + 8, 16, C["texto_mudo"]), w


def kbd(x, y, s):
    w = round(ui.larg_texto(s, 11, 500) + 12)
    return R(x + .5, y + .5, w - 1, 19, 4, "#FFFFFF", C["borda"]) + T(x + w / 2, y + 14, s, 11, 500, C["texto_mudo"], "middle"), w


# ------------------------------------------------------------ casca
MENU = [("lista", "Reuniões"), ("tarefas", "Tarefas"), ("balao", "Perguntar"), ("usuario", "Conta e uso")]


def casca(ativo, busca="Buscar reuniões, falas e tarefas"):
    p = [R(0, 0, W, H, 0, C["fundo"])]
    # sidebar
    p.append(R(0, 0, SB, H, 0, "#FFFFFF") + R(SB - 1, 0, 1, H, 0, C["borda"]))
    p.append(ui.simbolo(20, 17, 20, "logo-simbolo") + TT(46, 33, "Ouvira", 18))
    p.append(T(20, 76, "MENU", 11, 600, C["texto_mudo"], ls=0.8))
    for i, (ic, nome) in enumerate(MENU):
        y = 88 + i * 34
        on = i == ativo
        if on:
            p.append(R(12, y, SB - 24, 30, 6, C["primaria_suave"]))
        cor = C["primaria"] if on else C["texto_sec"]
        p.append(I(ic, 22, y + 7, 16, cor) + T(48, y + 19.5, nome, 13, 600 if on else 500, C["primaria"] if on else C["texto"]))
    # uso + usuário
    p.append(LN(0, H - 132, SB - 1))
    p.append(T(20, H - 108, "Uso em dezembro", 12, 500, C["texto_sec"]) + T(SB - 20, H - 108, "312 / 600 min", 12, 500, C["texto"], "end"))
    p.append(R(20, H - 96, SB - 40, 4, 2, C["neutro_bg"]) + R(20, H - 96, round((SB - 40) * 0.52), 4, 2, C["primaria"]))
    p.append(LN(0, H - 72, SB - 1))
    p.append(ui.circulo(36, H - 36, 14, C["ceu"]) + T(36, H - 31.5, "DM", 11, 700, C["texto"], "middle"))
    p.append(T(58, H - 40, "Davi Matos", 13, 600) + T(58, H - 24, "davi@exemplo.com", 12, 400, C["texto_mudo"]))
    # topo
    p.append(R(SB, 0, W - SB, TOP, 0, "#FFFFFF") + R(SB, TOP - 1, W - SB, 1, 0, C["borda"]))
    p.append(R(SB + 24.5, 10.5, 380, 31, 6, C["fundo"], C["borda"]) + I("busca", SB + 36, 18, 16, C["texto_mudo"]) +
             T(SB + 60, 30.5, busca, 13, 400, C["texto_mudo"]) + kbd(SB + 24 + 380 - 46, 16, "⌘K")[0])
    b, bw = btn(0, 0, "Enviar áudio", "pri", "upload")
    p.append(f'<g transform="translate({W - 24 - bw} 10)">{b}</g>')
    return p


def salvar(nome, partes):
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}">\n'
           f'<rect id="fundo-pagina" width="{W}" height="{H}" fill="{C["fundo"]}"/>\n'
           + "\n".join(partes).replace("<text ", '<text font-variant-numeric="tabular-nums" ') + "\n</svg>\n")
    open(os.path.join(AQUI, nome), "w", encoding="utf-8").write(svg)
    print(nome, round(len(svg) / 1024), "KB")


def cabecalho(titulo, sub=None, acoes=""):
    p = [TT(SB + 28, 96, titulo, 22)]
    if sub:
        p.append(T(SB + 28 + ui.larg_texto(titulo, 22, 800) + 12, 95, sub, 13, 400, C["texto_mudo"]))
    p.append(acoes)
    return p


# ------------------------------------------------------------ 01 entrar
def tela_entrar():
    p = [R(0, 0, W, H, 0, "#FFFFFF")]
    p.append(R(800, 0, 640, H, 0, C["escuro"]))
    p.append(ui.simbolo(120, 80, 24, "entrar-simbolo") + TT(154, 99, "Ouvira", 20))
    x = 120
    p.append(TT(x, 300, "Entrar na Ouvira", 28))
    p.append(T(x, 330, "Use sua conta Google ou receba um código de 6 dígitos por e-mail.", 14, 400, C["texto_sec"]))
    p.append(R(x + .5, 358.5, 559, 39, 6, "#FFFFFF", C["borda_forte"]) + ui.circulo(x + 210, 378, 9, C["neutro_bg"]) +
             T(x + 210, 382, "G", 12, 700, C["texto"], "middle") + T(x + 232, 383, "Continuar com Google", 14, 500))
    p.append(LN(x, 432, 240) + T(x + 280, 436, "ou", 12, 500, C["texto_mudo"], "middle") + LN(x + 320, 432, 240))
    p.append(T(x, 470, "E-mail", 13, 600) + R(x + .5, 480.5, 559, 39, 6, "#FFFFFF", C["borda_forte"]) +
             T(x + 14, 505, "voce@empresa.com.br", 14, 400, C["texto_mudo"]))
    p.append(R(x, 536, 560, 40, 6, C["primaria"]) + T(x + 280, 561, "Enviar código por e-mail", 14, 600, "#FFFFFF", "middle"))
    p.append(T(x, 612, "Ao entrar, você aceita os Termos de Uso e a Política de Privacidade.", 12, 400, C["texto_mudo"]))
    p.append(T(x, H - 56, "O áudio é apagado depois do processamento. Os dados ficam no perfil de quem gravou.", 12, 400, C["texto_mudo"]))
    # painel navy
    xs = 880
    p.append(T(xs, 300, "Reuniões em PT-BR, com falantes separados.", 24, 600, "#FFFFFF"))
    itens = [("Transcrição por falante", "Texto com tempos e nomes editáveis, pronto para revisão."),
             ("Resumo, decisões e tarefas", "Extraídos de cada reunião com origem no minuto exato."),
             ("Perguntas sobre o histórico", "Respostas com citação da reunião e do minuto.")]
    for i, (a, b) in enumerate(itens):
        y = 372 + i * 76
        p.append(I("check", xs, y - 14, 18, "#8FB1F7") + T(xs + 30, y, a, 15, 600, "#FFFFFF") + T(xs + 30, y + 22, b, 13, 400, C["ceu"]))
    return p


# ------------------------------------------------------------ 02 reuniões
LISTA = [
    ("Planejamento Q1 – Produto", "03 dez 2026, 14:00", "47:12", 4, "ok", "Pronta"),
    ("Alinhamento semanal de vendas", "03 dez 2026, 09:30", "32:48", 5, "ok", "Pronta"),
    ("Retrospectiva da sprint 24", "02 dez 2026, 16:00", "58:03", 6, "warn", "Processando"),
    ("Entrevista com cliente – Atlas Logística", "02 dez 2026, 11:15", "41:27", 2, "ok", "Pronta"),
    ("Revisão de orçamento 2027", "01 dez 2026, 15:00", "1:12:09", 3, "ok", "Pronta"),
    ("Daily de engenharia", "01 dez 2026, 09:00", "14:36", 5, "ok", "Pronta"),
    ("Onboarding de novos analistas", "30 nov 2026, 10:00", "1:05:44", 4, "err", "Falhou"),
    ("Kickoff do projeto Aurora", "28 nov 2026, 14:30", "53:20", 5, "ok", "Pronta"),
    ("Comitê de riscos", "27 nov 2026, 16:00", "38:55", 3, "ok", "Pronta"),
    ("Planejamento de contratações", "26 nov 2026, 11:00", "44:10", 4, "mut", "Na fila"),
    ("1:1 Marina e Rafael", "25 nov 2026, 15:30", "28:02", 2, "ok", "Pronta"),
    ("Apresentação de resultados do T3", "24 nov 2026, 10:00", "1:21:37", 6, "ok", "Pronta"),
]
INI = ["MA", "RC", "BL", "TN", "JP", "CS"]


def tela_reunioes():
    p = casca(0)
    p += cabecalho("Reuniões", "48 no total")
    x0, w = SB + 28, W - SB - 56
    # filtros
    y = 118
    for i, (lab, n) in enumerate([("Todas", 48), ("Prontas", 43), ("Processando", 2), ("Falhas", 1)]):
        t = f"{lab}  {n}"
        cw = round(ui.larg_texto(t, 13, 500) + 24)
        if i == 0:
            p.append(R(x0, y, cw, 30, 6, C["primaria_suave"], ) + T(x0 + 12, y + 19.5, t, 13, 600, C["primaria"]))
        else:
            p.append(T(x0 + 12, y + 19.5, t, 13, 500, C["texto_sec"]))
        x0 += cw + 4
    d1, w1 = dropdown(W - 28 - 120 - 8 - 150 - 8 - 150, y - 1, "Período: 30 dias", 150)
    d2, w2 = dropdown(W - 28 - 120 - 8 - 150, y - 1, "Falante: todos", 150)
    d3, w3 = dropdown(W - 28 - 120, y - 1, "Ordenar: data", 120)
    p += [d1, d2, d3]
    # tabela
    ty = 164
    x0 = SB + 28
    p.append(card(x0, ty, w, 40 + 12 * 48 + 44))
    cols = {"tit": x0 + 44, "data": x0 + 520, "dur": x0 + 700, "fal": x0 + 810, "st": x0 + 960}
    p.append(R(x0 + 1, ty + 1, w - 2, 36, 7, C["fundo"]) + R(x0 + 1, ty + 30, w - 2, 7, 0, C["fundo"]) + LN(x0, ty + 37, w))
    p.append(checkbox(x0 + 16, ty + 12))
    for k, lab in (("tit", "Título"), ("data", "Data"), ("dur", "Duração"), ("fal", "Falantes"), ("st", "Status")):
        p.append(T(cols[k], ty + 23, lab, 12, 600, C["texto_mudo"], ls=0.2))
    for i, (tit, dt, dur, nf, tp, st) in enumerate(LISTA):
        ry = ty + 38 + i * 48
        if i == 0:
            p.append(R(x0 + 1, ry, w - 2, 48, 0, "#F8FAFD"))
        p.append(checkbox(x0 + 16, ry + 17))
        p.append(I("lista", cols["tit"] - 2, ry + 15, 16, C["texto_mudo"]) if False else "")
        p.append(T(cols["tit"], ry + 29, tit, 14, 500))
        p.append(T(cols["data"], ry + 29, dt, 13, 400, C["texto_sec"]))
        p.append(T(cols["dur"], ry + 29, dur, 13, 400, C["texto_sec"]))
        for j in range(min(nf, 4)):
            p.append(avatar(cols["fal"] + j * 18, ry + 12, 24, INI[j], j))
        if nf > 4:
            p.append(T(cols["fal"] + 4 * 18 + 30, ry + 29, f"+{nf - 4}", 12, 500, C["texto_mudo"]))
        s, _ = pill(cols["st"], ry + 13, st, tp)
        p.append(s)
        p.append(I("mais", x0 + w - 36, ry + 16, 16, C["texto_mudo"]) if False else T(x0 + w - 28, ry + 29, "···", 14, 600, C["texto_mudo"], "middle"))
        p.append(LN(x0, ry + 47, w))
    fy = ty + 38 + 12 * 48
    p.append(T(x0 + 16, fy + 27, "1–12 de 48 reuniões", 12, 400, C["texto_mudo"]))
    b1, w1 = btn(0, 0, "Anterior", "sec", h=28)
    b2, w2 = btn(0, 0, "Próxima", "sec", h=28)
    p.append(f'<g transform="translate({x0 + w - 16 - w2} {fy + 8})">{b2}</g><g transform="translate({x0 + w - 24 - w1 - w2} {fy + 8})">{b1}</g>')
    return p


def tela_vazio():
    p = casca(0)
    p += cabecalho("Reuniões", "0 no total")
    x0, w = SB + 28, W - SB - 56
    p.append(card(x0, 118, w, 520))
    cx = x0 + w / 2
    p.append(ui.simbolo(cx - 14, 270, 28, "vazio-simbolo"))
    p.append(T(cx, 346, "Nenhuma reunião ainda", 16, 600, anc="middle"))
    p.append(T(cx, 372, "Envie um arquivo de áudio ou vídeo para gerar a transcrição, o resumo e as tarefas.", 13, 400, C["texto_sec"], "middle"))
    b1, w1 = btn(0, 0, "Enviar áudio", "pri", "upload", 36)
    b2, w2 = btn(0, 0, "Instalar extensão", "sec", None, 36)
    tot = w1 + 8 + w2
    p.append(f'<g transform="translate({cx - tot / 2} 400)">{b1}</g><g transform="translate({cx - tot / 2 + w1 + 8} 400)">{b2}</g>')
    p.append(T(cx, 462, "Formatos aceitos: MP3, M4A, WAV, MP4 e WEBM, até 200 MB.", 12, 400, C["texto_mudo"], "middle"))
    return p


# ------------------------------------------------------------ 04 enviar áudio
def tela_enviar():
    p = tela_reunioes()
    p.append(ui.scrim(0, 0, W, H, "scrim-modal"))
    mw, mh = 600, 612
    mx, my = (W - mw) // 2, 144
    p.append(R(mx, my, mw, mh, 8, "#FFFFFF", C["borda"]))
    p.append(TT(mx + 24, my + 38, "Enviar áudio", 20) + I("x", mx + mw - 40, my + 20, 18, C["texto_mudo"]) + LN(mx, my + 60, mw))
    p.append(R(mx + 24.5, my + 80.5, mw - 49, 119, 8, C["fundo"], C["borda_forte"], dash="4 4"))
    p.append(I("upload", mx + mw / 2 - 11, my + 98, 22, C["texto_sec"]))
    p.append(T(mx + mw / 2, my + 146, "Arraste os arquivos aqui ou selecione do computador", 14, 500, anc="middle"))
    p.append(T(mx + mw / 2, my + 168, "MP3, M4A, WAV, MP4 ou WEBM · até 200 MB por arquivo", 12, 400, C["texto_mudo"], "middle"))
    p.append(T(mx + 24, my + 230, "Fila de envio", 13, 600) + T(mx + mw - 24, my + 230, "3 arquivos", 12, 400, C["texto_mudo"], "end"))
    itens = [("planejamento-q1.m4a", "47:12 · 38,4 MB", "up", 64), ("retro-sprint-24.mp3", "58:03 · 52,1 MB", "ok", 100),
             ("gravacao-teams.avi", "Formato não aceito", "err", 0)]
    for i, (nome, meta, st, pct) in enumerate(itens):
        y = my + 246 + i * 62
        p.append(R(mx + 24.5, y + .5, mw - 49, 53, 6, "#FFFFFF", C["borda"]))
        p.append(I("microfone", mx + 38, y + 17, 18, C["texto_sec"]))
        p.append(T(mx + 66, y + 24, nome, 13, 500) + T(mx + 66, y + 42, meta, 12, 400, C["erro"] if st == "err" else C["texto_mudo"]))
        if st == "up":
            p.append(R(mx + 360, y + 25, 140, 4, 2, C["neutro_bg"]) + R(mx + 360, y + 25, 90, 4, 2, C["primaria"]) +
                     T(mx + mw - 40, y + 30, "64%", 12, 500, C["texto_sec"], "end"))
        elif st == "ok":
            p.append(I("check", mx + mw - 58, y + 17, 18, C["sucesso"]) + T(mx + mw - 64, y + 31, "Enviado", 12, 500, C["sucesso"], "end"))
        else:
            p.append(T(mx + mw - 40, y + 31, "Remover", 12, 500, C["erro"], "end"))
    y = my + 246 + 3 * 62 + 8
    p.append(T(mx + 24, y + 10, "Título (opcional)", 12, 600, C["texto_sec"]) + R(mx + 24.5, y + 20.5, 270, 33, 6, "#FFFFFF", C["borda_forte"]) +
             T(mx + 38, y + 41, "Gerado a partir do conteúdo", 13, 400, C["texto_mudo"]))
    p.append(T(mx + 312, y + 10, "Idioma", 12, 600, C["texto_sec"]) + R(mx + 312.5, y + 20.5, 263, 33, 6, "#FFFFFF", C["borda_forte"]) +
             T(mx + 326, y + 41, "Português (Brasil)", 13, 400) + I("chevron_baixo", mx + mw - 56, y + 29, 16, C["texto_mudo"]))
    p.append(I("cadeado", mx + 24, y + 70, 14, C["texto_mudo"]) + T(mx + 44, y + 82, "O áudio é apagado depois do processamento.", 12, 400, C["texto_mudo"]))
    p.append(LN(mx, my + mh - 64, mw))
    b1, w1 = btn(0, 0, "Cancelar", "sec")
    b2, w2 = btn(0, 0, "Enviar 2 arquivos", "pri")
    p.append(f'<g transform="translate({mx + mw - 24 - w2} {my + mh - 48})">{b2}</g><g transform="translate({mx + mw - 32 - w2 - w1} {my + mh - 48})">{b1}</g>')
    return p


# ------------------------------------------------------------ cabeçalho de reunião
def cab_reuniao(status, tp, extra_acoes=True, pronto=True):
    p = [T(SB + 28, 82, "Reuniões", 13, 400, C["texto_mudo"]) + I("chevron", SB + 28 + 58, 70, 14, C["texto_mudo"]) +
         T(SB + 28 + 78, 82, "Planejamento Q1 – Produto", 13, 400, C["texto_sec"])]
    p.append(TT(SB + 28, 114, "Planejamento Q1 – Produto", 22))
    s, sw = pill(SB + 28, 126, status, tp)
    p.append(s)
    meta = "03 dez 2026, 14:00  ·  47:12  ·  4 falantes" if pronto else "03 dez 2026, 14:00  ·  47:12  ·  enviado por Davi Matos"
    p.append(T(SB + 28 + sw + 12, 141, meta, 13, 400, C["texto_sec"]))
    if pronto:
        mx = SB + 28 + sw + 12 + ui.larg_texto(meta, 13) + 14
        p.append(I("cadeado", mx, 128, 14, C["texto_mudo"]) + T(mx + 20, 141, "Áudio apagado após o processamento", 12, 400, C["texto_mudo"]))
    if extra_acoes:
        b3, w3 = btn(0, 0, "Exportar", "sec", "upload")
        b2, w2 = btn(0, 0, "Compartilhar", "sec", "compartilhar")
        x = W - 28 - w3
        p.append(f'<g transform="translate({x} 92)">{b3}</g>')
        p.append(f'<g transform="translate({x - 8 - w2} 92)">{b2}</g>')
    return p


# ------------------------------------------------------------ 05 processando
def tela_processando():
    p = casca(0)
    p += cab_reuniao("Processando", "warn", extra_acoes=False, pronto=False)
    x0, y0 = SB + 28, 172
    wl, wr = 760, W - SB - 56 - 760 - 16
    p.append(card(x0, y0, wl, 520))
    p.append(T(x0 + 20, y0 + 32, "Andamento", 14, 600) + T(x0 + wl - 20, y0 + 32, "Etapa 2 de 5 · tempo decorrido 04:12", 12, 400, C["texto_mudo"], "end"))
    p.append(LN(x0, y0 + 48, wl))
    et = [("Envio do arquivo", "Concluído", "00:38", "ok"), ("Transcrição", "Em andamento · 62%", "02:51", "run"),
          ("Separação por falante", "Aguardando", "", "wait"), ("Resumo, decisões e tarefas", "Aguardando", "", "wait"),
          ("Indexação para perguntas", "Aguardando", "", "wait")]
    for i, (nome, est, tempo, st) in enumerate(et):
        y = y0 + 48 + i * 76
        cx, cy = x0 + 36, y + 38
        if i < len(et) - 1:
            p.append(R(cx - .5, cy + 14, 1, 48, 0, C["primaria"] if st == "ok" else C["borda"]))
        if st == "ok":
            p.append(ui.circulo(cx, cy, 11, C["sucesso"]) + I("check", cx - 7, cy - 7, 14, "#FFFFFF"))
        elif st == "run":
            p.append(ui.circulo(cx, cy, 11, "#FFFFFF", C["primaria"], 2) + ui.circulo(cx, cy, 4, C["primaria"]))
        else:
            p.append(ui.circulo(cx, cy, 11, "#FFFFFF", C["borda_forte"], 1.5))
        p.append(T(x0 + 64, y + 34, nome, 14, 600 if st != "wait" else 500, C["texto"] if st != "wait" else C["texto_sec"]))
        p.append(T(x0 + 64, y + 54, est, 12, 400, C["primaria"] if st == "run" else C["texto_mudo"]))
        if tempo:
            p.append(T(x0 + wl - 20, y + 40, tempo, 13, 400, C["texto_sec"], "end"))
        if st == "run":
            p.append(R(x0 + 64, y + 62, 360, 4, 2, C["neutro_bg"]) + R(x0 + 64, y + 62, 223, 4, 2, C["primaria"]))
        if i < len(et) - 1:
            p.append(LN(x0 + 64, y + 76, wl - 84) if st != "run" and False else "")
    xr = x0 + wl + 16
    p.append(card(xr, y0, wr, 270))
    p.append(T(xr + 20, y0 + 32, "Detalhes", 14, 600) + LN(xr, y0 + 48, wr))
    det = [("Arquivo", "planejamento-q1.m4a"), ("Tamanho", "38,4 MB"), ("Duração", "47:12"), ("Idioma", "Português (Brasil)"),
           ("Posição na fila", "1ª"), ("Previsão", "cerca de 6 minutos")]
    for i, (a, b) in enumerate(det):
        y = y0 + 74 + i * 31
        p.append(T(xr + 20, y, a, 13, 400, C["texto_mudo"]) + T(xr + wr - 20, y, b, 13, 500, C["texto"], "end"))
    p.append(card(xr, y0 + 286, wr, 118, C["ceu_2"]))
    p.append(I("info", xr + 20, y0 + 306, 16, C["primaria"]) + T(xr + 44, y0 + 319, "Você pode sair desta página", 13, 600))
    p.append(T(xr + 20, y0 + 346, "Avisamos por e-mail quando a reunião estiver pronta.", 13, 400, C["texto_sec"]) + T(xr + 20, y0 + 366, "O áudio é apagado assim que o processamento termina.", 13, 400, C["texto_sec"]))
    return p


# ------------------------------------------------------------ 06 pronta
TURNOS = [
    (0, "00:00", "Bom dia, pessoal. A pauta de hoje é fechar o escopo do primeiro trimestre e definir quem assume cada frente."),
    (1, "00:42", "Do lado de pagamentos, a integração atrasou. Estimo mais duas semanas até termos o ambiente de homologação liberado."),
    (2, "02:15", "Se atrasar duas semanas, o QA precisa de cinco dias úteis antes da publicação. Isso empurra a versão 2 para fevereiro."),
    (0, "03:08", "Então fica decidido: lançamento da versão 2 em 15 de fevereiro. Rafael, você atualiza o cronograma até sexta?"),
    (1, "03:31", "Atualizo sim. Também vou alinhar com o parceiro para confirmar a data de homologação por escrito."),
    (3, "05:47", "Sobre o orçamento: precisamos de aprovação para mais duas pessoas em suporte, senão não sustentamos o volume de dezembro."),
    (0, "06:20", "Levo para a diretoria na terça. Tiago, me manda a projeção de tickets até segunda para eu anexar."),
    (3, "06:55", "Mando. Já tenho os números de novembro, falta só consolidar o comparativo com o mesmo período do ano passado."),
]
NOMES = ["Marina Alves", "Rafael Costa", "Beatriz Lima", "Tiago Nunes"]


def tela_pronta():
    p = casca(0)
    p += cab_reuniao("Pronta", "ok")
    x0, y0 = SB + 28, 164
    wl, wr = 740, W - SB - 56 - 740 - 16
    hh = H - y0 - 24
    # coluna esquerda
    p.append(card(x0, y0, wl, hh))
    # player
    p.append(R(x0 + 1, y0 + 1, wl - 2, 64, 7, "#FFFFFF") + LN(x0, y0 + 65, wl))
    p.append(ui.circulo(x0 + 32, y0 + 33, 14, C["texto"]) + ui.icone("play", x0 + 26.5, y0 + 27.5, 12, "#FFFFFF", 1))
    p.append(T(x0 + 58, y0 + 38, "00:03:31", 13, 500) + T(x0 + 118, y0 + 38, "/ 47:12", 13, 400, C["texto_mudo"]))
    bx, bw = x0 + 182, wl - 182 - 84
    seg = [(0, .12), (1, .1), (2, .06), (0, .1), (3, .12), (1, .08), (0, .12), (2, .1), (3, .1), (1, .1)]
    xx = bx
    for idx, fr in seg:
        ww = round(bw * fr)
        p.append(R(xx, y0 + 26, ww - 1, 14, 2, ui.FALANTES[idx], ) .replace("/>", ' opacity="0.28"/>'))
        xx += ww
    p.append(R(bx, y0 + 26, 70, 14, 2, C["texto_mudo"]).replace("/>", ' opacity="0.0"/>'))
    p.append(R(bx + 70, y0 + 22, 2, 22, 1, C["primaria"]))
    p.append(T(x0 + wl - 20, y0 + 38, "1,0x", 12, 600, C["texto_sec"], "end") + I("relogio", x0 + wl - 48, y0 + 24, 0, C["texto_sec"]) if False else T(x0 + wl - 20, y0 + 38, "1,0x", 12, 600, C["texto_sec"], "end"))
    # busca/filtro
    p.append(R(x0 + 20.5, y0 + 81.5, 300, 29, 6, C["fundo"], C["borda"]) + I("busca", x0 + 30, y0 + 88, 15, C["texto_mudo"]) +
             T(x0 + 52, y0 + 100, "Buscar na transcrição", 13, 400, C["texto_mudo"]))
    fx = x0 + 336
    for j in range(4):
        lab = NOMES[j].split()[0]
        w = round(ui.larg_texto(lab, 12, 500) + 30)
        p.append(R(fx + .5, y0 + 81.5, w - 1, 29, 6, "#FFFFFF", C["borda"]) + ui.circulo(fx + 12, y0 + 96, 4, ui.FALANTES[j]) +
                 T(fx + 22, y0 + 100.5, lab, 12, 500, C["texto_sec"]))
        fx += w + 6
    p.append(LN(x0, y0 + 124, wl))
    # turnos
    y = y0 + 142
    for i, (spk, t, txt_) in enumerate(TURNOS):
        linhas = ui.quebrar(txt_, 14, wl - 40 - 66 - 20)
        h = 24 + len(linhas) * 21 + 8
        if y + h > y0 + hh - 8:
            break
        ativo = i == 4
        if ativo:
            p.append(R(x0 + 8, y - 12, wl - 16, h + 6, 6, C["primaria_suave"]) + R(x0 + 8, y - 12, 3, h + 6, 1.5, C["primaria"]))
        p.append(avatar(x0 + 24, y - 6, 22, INI[spk], spk, False))
        p.append(T(x0 + 54, y + 9, NOMES[spk], 13, 600, ui.FALANTES[spk]) + T(x0 + 54 + ui.larg_texto(NOMES[spk], 13, 600) + 10, y + 9, t, 12, 400, C["texto_mudo"]))
        for k, l in enumerate(linhas):
            p.append(T(x0 + 54, y + 31 + k * 21, l, 14, 400, C["texto"]))
        y += h + 8
    # coluna direita
    xr = x0 + wl + 16
    p.append(card(xr, y0, wr, hh))
    ty = y0
    for i, (lab, n) in enumerate([("Resumo", None), ("Decisões", 3), ("Tarefas", 4), ("Perguntas", None)]):
        pass
    tx = xr + 20
    for i, lab in enumerate(["Resumo", "Decisões 3", "Tarefas 4"]):
        cw = ui.larg_texto(lab, 13, 600)
        p.append(T(tx, y0 + 31, lab, 13, 600, C["texto"] if i == 0 else C["texto_mudo"]))
        if i == 0:
            p.append(R(tx, y0 + 45, round(cw), 2, 1, C["primaria"]))
        tx += cw + 24
    p.append(LN(x0 + wl + 16, y0 + 46, wr))
    sy = y0 + 70
    p.append(T(xr + 20, sy, "RESUMO", 11, 600, C["texto_mudo"], ls=0.8))
    res = ["A equipe revisou o escopo do primeiro trimestre e confirmou o atraso na integração de pagamentos.",
           "O lançamento da versão 2 foi remarcado para 15 de fevereiro, considerando cinco dias úteis de QA.",
           "O suporte precisa de duas contratações para dezembro; o pedido vai à diretoria na terça-feira."]
    yy = sy + 22
    for r in res:
        ls_ = ui.quebrar(r, 13, wr - 56)
        p.append(ui.circulo(xr + 24, yy - 4, 2, C["texto_mudo"]))
        for k, l in enumerate(ls_):
            p.append(T(xr + 36, yy + k * 19, l, 13, 400, C["texto"]))
        yy += len(ls_) * 19 + 8
    yy += 10
    p.append(LN(xr + 20, yy - 8, wr - 40))
    yy += 18
    p.append(T(xr + 20, yy, "DECISÕES", 11, 600, C["texto_mudo"], ls=0.8) + T(xr + wr - 20, yy, "3", 11, 600, C["texto_mudo"], "end"))
    yy += 22
    for d, t in [("Lançar a versão 2 em 15 de fevereiro", "03:08"), ("Levar pedido de duas vagas de suporte à diretoria", "06:20"),
                 ("Confirmar homologação do parceiro por escrito", "03:31")]:
        p.append(I("check", xr + 20, yy - 12, 14, C["sucesso"]) + T(xr + 42, yy, d, 13, 500) + T(xr + wr - 20, yy, t, 12, 500, C["primaria"], "end"))
        yy += 26
    yy += 2
    p.append(LN(xr + 20, yy - 8, wr - 40))
    yy += 18
    p.append(T(xr + 20, yy, "TAREFAS", 11, 600, C["texto_mudo"], ls=0.8) + T(xr + wr - 20, yy, "4", 11, 600, C["texto_mudo"], "end"))
    yy += 16
    for t, resp, idx, pz in [("Atualizar o cronograma da versão 2", "RC", 1, "sex, 05 dez"), ("Alinhar data de homologação com o parceiro", "RC", 1, "qua, 10 dez"),
                             ("Enviar projeção de tickets de novembro", "TN", 3, "seg, 08 dez"), ("Apresentar pedido de vagas à diretoria", "MA", 0, "ter, 09 dez")]:
        p.append(checkbox(xr + 20, yy + 3))
        p.append(T(xr + 42, yy + 14, t, 13, 400))
        p.append(avatar(xr + 42, yy + 22, 16, resp, idx, False) + T(xr + 64, yy + 34, pz, 12, 400, C["texto_mudo"]))
        yy += 52
    return p


# ------------------------------------------------------------ 07 tarefas
def tela_tarefas():
    p = casca(1)
    p += cabecalho("Tarefas", "12 abertas")
    x0, w = SB + 28, W - SB - 56
    y = 118
    xx = x0
    for i, t in enumerate(["Abertas  12", "Concluídas  8", "Todas  20"]):
        cw = round(ui.larg_texto(t, 13, 500) + 24)
        if i == 0:
            p.append(R(xx, y, cw, 30, 6, C["primaria_suave"]) + T(xx + 12, y + 19.5, t, 13, 600, C["primaria"]))
        else:
            p.append(T(xx + 12, y + 19.5, t, 13, 500, C["texto_sec"]))
        xx += cw + 4
    d1, _ = dropdown(W - 28 - 170 - 8 - 150, y - 1, "Responsável: todos", 170)
    d2, _ = dropdown(W - 28 - 150, y - 1, "Prazo: qualquer", 150)
    p += [d1, d2]
    ty = 164
    cols = {"tar": x0 + 44, "resp": x0 + 560, "prazo": x0 + 760, "orig": x0 + 900}
    p.append(card(x0, ty, w, 700))
    p.append(R(x0 + 1, ty + 1, w - 2, 36, 7, C["fundo"]) + R(x0 + 1, ty + 30, w - 2, 7, 0, C["fundo"]) + LN(x0, ty + 37, w))
    for k, lab in (("tar", "Tarefa"), ("resp", "Responsável"), ("prazo", "Prazo"), ("orig", "Origem")):
        p.append(T(cols[k], ty + 23, lab, 12, 600, C["texto_mudo"], ls=0.2))
    grupos = [("Atrasadas", 2, C["erro"], [
        ("Enviar proposta revisada à Atlas Logística", "BL", 2, "Beatriz Lima", "28 nov", True, "Entrevista com cliente · 21:04"),
        ("Fechar contrato de licenças de transcrição", "RC", 1, "Rafael Costa", "01 dez", True, "Revisão de orçamento 2027 · 34:50")]),
        ("Esta semana", 5, C["texto"], [
        ("Atualizar o cronograma da versão 2", "RC", 1, "Rafael Costa", "05 dez", False, "Planejamento Q1 · 03:08"),
        ("Enviar projeção de tickets de novembro", "TN", 3, "Tiago Nunes", "08 dez", False, "Planejamento Q1 · 06:20"),
        ("Apresentar pedido de vagas à diretoria", "MA", 0, "Marina Alves", "09 dez", False, "Planejamento Q1 · 06:20"),
        ("Alinhar data de homologação com o parceiro", "RC", 1, "Rafael Costa", "10 dez", False, "Planejamento Q1 · 03:31"),
        ("Documentar o fluxo de onboarding", "CS", 5, "Carla Souza", "10 dez", False, "Onboarding de analistas · 12:18")]),
        ("Depois", 5, C["texto"], [
        ("Revisar métricas de retenção do T4", "JP", 4, "João Pereira", "15 dez", False, "Retrospectiva da sprint 24 · 41:10"),
        ("Definir critérios de aceite do módulo Aurora", "BL", 2, "Beatriz Lima", "18 dez", False, "Kickoff do projeto Aurora · 18:42"),
        ("Agendar treinamento do time de suporte", "TN", 3, "Tiago Nunes", "19 dez", False, "Alinhamento de vendas · 22:30")])]
    y = ty + 38
    for nome, n, cor, itens in grupos:
        p.append(R(x0 + 1, y, w - 2, 32, 0, "#FAFBFD") + T(x0 + 16, y + 21, nome, 12, 600, cor) + T(x0 + 16 + ui.larg_texto(nome, 12, 600) + 8, y + 21, str(len(itens)), 12, 500, C["texto_mudo"]) + LN(x0, y + 32, w))
        y += 33
        for tar, ini, idx, resp, prazo, atras, orig in itens:
            p.append(checkbox(x0 + 16, y + 17) + T(cols["tar"], y + 29, tar, 14, 500))
            p.append(avatar(cols["resp"], y + 12, 24, ini, idx, False) + T(cols["resp"] + 32, y + 29, resp, 13, 400, C["texto_sec"]))
            p.append(T(cols["prazo"], y + 29, prazo, 13, 500 if atras else 400, C["erro"] if atras else C["texto_sec"]))
            p.append(T(cols["orig"], y + 29, orig, 13, 400, C["primaria"]))
            p.append(LN(x0, y + 47, w))
            y += 48
    return p


# ------------------------------------------------------------ 08 perguntar
def tela_perguntar():
    p = casca(2, "Buscar nas reuniões")
    x0 = SB
    # histórico
    p.append(R(x0, TOP, 260, H - TOP, 0, "#FFFFFF") + R(x0 + 259, TOP, 1, H - TOP, 0, C["borda"]))
    b, _ = btn(0, 0, "Nova conversa", "sec", "mais")
    p.append(f'<g transform="translate({x0 + 16} 68)">{b}</g>')
    p.append(T(x0 + 20, 134, "RECENTES", 11, 600, C["texto_mudo"], ls=0.8))
    for i, t in enumerate(["Prazo de lançamento da versão 2", "Pendências da Atlas Logística", "Decisões de orçamento em novembro", "Quem ficou com o onboarding?"]):
        y = 146 + i * 34
        if i == 0:
            p.append(R(x0 + 10, y, 240, 30, 6, C["primaria_suave"]))
        p.append(T(x0 + 22, y + 19.5, t, 13, 500 if i == 0 else 400, C["primaria"] if i == 0 else C["texto_sec"]))
    # conversa
    cx0 = x0 + 260 + 60
    cw = W - cx0 - 60 - 0
    cw = 820
    p.append(R(cx0 - 20, 92, cw + 40, 36, 0, C["fundo"]))
    p.append(TT(cx0, 112, "Perguntar", 22))
    p.append(T(cx0 + 112, 111, "Escopo: todas as reuniões  ·  48 reuniões indexadas", 13, 400, C["texto_mudo"]))
    # pergunta
    yq = 156
    qt = "O que ficou decidido sobre o prazo de lançamento da versão 2?"
    p.append(ui.circulo(cx0 + 12, yq + 12, 12, C["ceu"]) + T(cx0 + 12, yq + 16, "DM", 10, 700, C["texto"], "middle"))
    p.append(T(cx0 + 36, yq + 17, "Você", 13, 600) + T(cx0 + 36, yq + 42, qt, 15, 400))
    # resposta
    ya = yq + 82
    p.append(R(cx0, ya, 24, 24, 6, C["escuro"]) + ui.simbolo(cx0 + 4.5, ya + 4.5, 15, "perg-simbolo", fala="#FFFFFF", escuta="#8FB1F7"))
    p.append(T(cx0 + 36, ya + 17, "Ouvira", 13, 600))
    resp = ["O lançamento da versão 2 foi remarcado para 15 de fevereiro [1]. A mudança decorre do atraso de cerca de duas semanas na integração de pagamentos, estimado por Rafael [2].",
            "Beatriz lembrou que o QA precisa de cinco dias úteis antes da publicação, o que impede uma data anterior [3]. Rafael ficou responsável por atualizar o cronograma até sexta-feira."]
    yy = ya + 44
    for par in resp:
        for l in ui.quebrar(par, 14, cw - 40):
            p.append(T(cx0 + 36, yy, l, 14, 400))
            yy += 22
        yy += 8
    # fontes
    p.append(T(cx0 + 36, yy + 14, "FONTES", 11, 600, C["texto_mudo"], ls=0.8))
    yy += 28
    fontes = [("1", "Planejamento Q1 – Produto", "03:08", "Marina Alves", 0, "“Então fica decidido: lançamento da versão 2 em 15 de fevereiro.”"),
              ("2", "Planejamento Q1 – Produto", "00:42", "Rafael Costa", 1, "“A integração atrasou. Estimo mais duas semanas até a homologação.”"),
              ("3", "Planejamento Q1 – Produto", "02:15", "Beatriz Lima", 2, "“O QA precisa de cinco dias úteis antes da publicação.”")]
    for n, tit, t, quem, idx, trecho in fontes:
        p.append(R(cx0 + 36.5, yy + .5, cw - 37, 63, 6, "#FFFFFF", C["borda"]))
        p.append(R(cx0 + 48, yy + 12, 20, 20, 4, C["primaria_suave"]) + T(cx0 + 58, yy + 26, n, 12, 600, C["primaria"], "middle"))
        p.append(T(cx0 + 78, yy + 26, tit, 13, 600, C["primaria"]) + T(cx0 + 78 + ui.larg_texto(tit, 13, 600) + 8, yy + 26, f"· {t}", 13, 500, C["primaria"]))
        p.append(ui.circulo(cx0 + cw - 150, yy + 22, 4, ui.FALANTES[idx]) + T(cx0 + cw - 142, yy + 26, quem, 12, 500, C["texto_sec"]))
        p.append(T(cx0 + 78, yy + 48, trecho, 13, 400, C["texto_sec"]))
        yy += 72
    # campo
    fy = H - 92
    p.append(R(cx0 + .5, fy + .5, cw - 1, 55, 8, "#FFFFFF", C["borda_forte"]))
    p.append(T(cx0 + 16, fy + 31, "Pergunte algo sobre suas reuniões", 14, 400, C["texto_mudo"]))
    p.append(R(cx0 + cw - 44, fy + 11, 32, 32, 6, C["primaria"]) + I("chevron", cx0 + cw - 36, fy + 19, 16, "#FFFFFF"))
    p.append(T(cx0, fy + 76, "As respostas usam apenas o conteúdo das suas reuniões e sempre indicam a fonte.", 12, 400, C["texto_mudo"]))
    return p


# ------------------------------------------------------------ 09 conta
def tela_conta():
    p = casca(3)
    p += cabecalho("Conta e uso")
    x0 = SB + 28
    # subnav
    for i, t in enumerate(["Perfil", "Uso do mês", "Preferências", "Dados e privacidade"]):
        y = 118 + i * 32
        if i == 1:
            p.append(R(x0 - 8, y, 188, 30, 6, C["primaria_suave"]))
        p.append(T(x0 + 4, y + 19.5, t, 13, 600 if i == 1 else 500, C["primaria"] if i == 1 else C["texto_sec"]))
    cx, cw = x0 + 220, 900
    # perfil
    p.append(card(cx, 112, cw, 96))
    p.append(ui.circulo(cx + 44, 160, 20, C["ceu"]) + T(cx + 44, 165, "DM", 14, 700, C["texto"], "middle"))
    p.append(T(cx + 80, 154, "Davi Matos", 15, 600) + T(cx + 80, 174, "davi@exemplo.com  ·  Entrou com Google", 13, 400, C["texto_sec"]))
    b, bw = btn(0, 0, "Sair", "sec", "sair")
    p.append(f'<g transform="translate({cx + cw - 20 - bw} 144)">{b}</g>')
    # uso
    p.append(card(cx, 224, cw, 276))
    p.append(T(cx + 20, 254, "Uso do mês", 14, 600) + T(cx + cw - 20, 254, "Renova em 01 jan 2027", 12, 400, C["texto_mudo"], "end") + LN(cx, 270, cw))
    p.append(T(cx + 20, 312, "312", 28, 600) + T(cx + 20 + ui.larg_texto("312", 28, 600) + 6, 312, "de 600 minutos", 14, 400, C["texto_sec"]))
    p.append(T(cx + cw - 20, 312, "52%", 14, 600, C["texto"], "end"))
    p.append(R(cx + 20, 326, cw - 40, 6, 3, C["neutro_bg"]) + R(cx + 20, 326, round((cw - 40) * .52), 6, 3, C["primaria"]))
    p.append(T(cx + 20, 350, "288 minutos restantes. Os minutos são contados pela duração do áudio enviado.", 12, 400, C["texto_mudo"]))
    for i, (a, b_) in enumerate([("Reuniões processadas", "9"), ("Maior reunião", "1:21:37"), ("Média por reunião", "34:41")]):
        x = cx + 20 + i * 290
        p.append(R(x + .5, 374.5, 269, 61, 6, C["fundo"], C["borda"]) + T(x + 14, 396, a, 12, 400, C["texto_mudo"]) + T(x + 14, 421, b_, 16, 600))
    # semanas
    vals = [64, 98, 82, 68]
    for i, v in enumerate(vals):
        x = cx + 20 + i * 100
    p.append(T(cx + 20, 466, "Por semana", 12, 600, C["texto_sec"]))
    for i, v in enumerate(vals):
        x = cx + 110 + i * 190
        p.append(T(x, 466, f"Sem {i + 1}", 12, 400, C["texto_mudo"]) + R(x + 46, 458, round(v * 0.9), 8, 2, C["primaria_borda"]) + T(x + 52 + round(v * .9), 466, f"{v} min", 12, 500, C["texto_sec"]))
    # preferências
    p.append(card(cx, 516, cw, 148))
    p.append(T(cx + 20, 546, "Preferências", 14, 600) + LN(cx, 562, cw))
    for i, (a, b_, on) in enumerate([("Avisar por e-mail quando a reunião ficar pronta", "Enviado para davi@exemplo.com", True),
                                      ("Idioma padrão das reuniões", "Português (Brasil)", None)]):
        y = 596 + i * 40
        p.append(T(cx + 20, y, a, 13, 500))
        if on:
            p.append(R(cx + cw - 56, y - 14, 36, 20, 10, C["primaria"]) + ui.circulo(cx + cw - 30, y - 4, 7, "#FFFFFF"))
        else:
            p.append(T(cx + cw - 20, y, b_, 13, 400, C["texto_sec"], "end"))
    # dados
    p.append(card(cx, 680, cw, 150))
    p.append(T(cx + 20, 710, "Dados e privacidade", 14, 600) + LN(cx, 726, cw))
    p.append(T(cx + 20, 756, "Exportar meus dados", 13, 500) + T(cx + 20, 776, "Baixe reuniões, transcrições e tarefas em um arquivo.", 12, 400, C["texto_mudo"]))
    b1, w1 = btn(0, 0, "Exportar", "sec", "upload")
    p.append(f'<g transform="translate({cx + cw - 20 - w1} 744)">{b1}</g>')
    p.append(T(cx + 20, 800, "Excluir conta", 13, 500) + T(cx + 20 + 0, 820, "Remove perfil, reuniões e transcrições de forma permanente.", 12, 400, C["texto_mudo"]) if False else "")
    p.append(LN(cx + 20, 790, cw - 40) + T(cx + 20, 814, "Excluir conta", 13, 500, C["erro"]))
    b2, w2 = btn(0, 0, "Excluir conta", "perigo", "lixeira")
    p.append(f'<g transform="translate({cx + cw - 20 - w2} 798)">{b2}</g>')
    return p


TELAS = [("01-entrar", tela_entrar), ("02-reunioes", tela_reunioes), ("03-reunioes-vazio", tela_vazio),
         ("04-enviar-audio", tela_enviar), ("05-reuniao-processando", tela_processando), ("06-reuniao-pronta", tela_pronta),
         ("07-tarefas", tela_tarefas), ("08-perguntar", tela_perguntar), ("09-conta-uso", tela_conta)]

if __name__ == "__main__":
    for nome, fn in TELAS:
        salvar(nome + ".svg", fn())
