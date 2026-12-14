"""App web da Ouvira, novos recursos (estilo profissional da página 12).

Telas desktop (1440 de largura) dos recursos novos: tópicos, perguntas em aberto, tempo de fala, coach de fala,
áudio guardado, "Enviar para…", conta (preferências, treino de IA, integrações, equipes, coach), equipes,
compartilhar com equipe, perguntas recentes do Perguntar e e-mails (recapitulação e resumo da semana).
Reaproveita os helpers de docs/design/app-web-pro/gerador.py e os tokens de docs/design/componentes/ui.py.

Uso: python3 -I docs/design/app-web-novos/gerador.py
Só usa a Paleta D. Falantes nunca em azul. Exceção: logos de terceiros (Notion, Trello, Slack), simplificados.
"""
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.normpath(os.path.join(AQUI, "..", "app-web-pro")))
import gerador as pro  # noqa: E402

ui = pro.ui
C = ui.COR
T, TT, R, I, LN, card, btn, pill, avatar = pro.T, pro.TT, pro.R, pro.I, pro.LN, pro.card, pro.btn, pro.pill, pro.avatar
W, SB, TOP = 1440, pro.SB, pro.TOP
NOMES, INI, TURNOS = pro.NOMES, pro.INI, pro.TURNOS
TITULO = "Planejamento Q1 – Produto"
X0 = SB + 28

# Logos de terceiros (cores próprias das marcas, simplificadas)
NOTION_PRETO, TRELLO_AZUL = "#000000", "#0079BF"
SLACK = ["#E01E5A", "#36C5F0", "#2EB67D", "#ECB22E"]


def salvar(nome, partes, h=900, w=W, fundo=None):
    fundo = fundo or C["fundo"]
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" viewBox="0 0 {w} {h}">\n'
           f'<rect id="fundo-pagina" width="{w}" height="{h}" fill="{fundo}"/>\n'
           + "\n".join(partes).replace("<text ", '<text font-variant-numeric="tabular-nums" ') + "\n</svg>\n")
    open(os.path.join(AQUI, nome), "w", encoding="utf-8").write(svg)
    print(nome, round(len(svg) / 1024), "KB")


def com_altura(h, fn):
    pro.H = h
    try:
        return fn()
    finally:
        pro.H = 900


def switch(x, y, on):
    if on:
        return R(x, y, 36, 20, 10, C["primaria"]) + ui.circulo(x + 26, y + 10, 7, "#FFFFFF")
    return R(x, y, 36, 20, 10, C["borda_forte"]) + ui.circulo(x + 10, y + 10, 7, "#FFFFFF")


def chip(x, y, label, on=False, logo=None):
    w = round(ui.larg_texto(label, 13, 500) + 28 + (24 if logo else 0))
    if on:
        s = R(x + .5, y + .5, w - 1, 31, 6, C["primaria_suave"], C["primaria"])
    else:
        s = R(x + .5, y + .5, w - 1, 31, 6, "#FFFFFF", C["borda_forte"])
    tx = x + 14
    if logo:
        s += logo(x + 12, y + 8)
        tx = x + 36
    s += T(tx, y + 20.5, label, 13, 600 if on else 500, C["primaria"] if on else C["texto"])
    return s, w


def logo_notion(x, y, t=16):
    return R(x + .5, y + .5, t - 1, t - 1, 3, "#FFFFFF", NOTION_PRETO) + T(x + t / 2, y + t - 3.5, "N", round(t * .7), 700, NOTION_PRETO, "middle")


def logo_trello(x, y, t=16):
    return R(x, y, t, t, 3, TRELLO_AZUL) + R(x + 3, y + 3, 4, 9, 1, "#FFFFFF") + R(x + 9, y + 3, 4, 5.5, 1, "#FFFFFF")


def logo_slack(x, y, t=16):
    h = t / 2 - 1
    return (R(x, y, h, h, h / 2, SLACK[0]) + R(x + t - h, y, h, h, h / 2, SLACK[1]) +
            R(x, y + t - h, h, h, h / 2, SLACK[2]) + R(x + t - h, y + t - h, h, h, h / 2, SLACK[3]))


LOGOS = {"Notion": logo_notion, "Trello": logo_trello, "Slack": logo_slack}


def modal(titulo, mw, mh, my=None):
    my = my if my is not None else max(40, (900 - mh) // 2)
    mx = (W - mw) // 2
    p = [ui.scrim(0, 0, W, 900, None), R(mx, my, mw, mh, 8, "#FFFFFF", C["borda"]),
         TT(mx + 24, my + 38, titulo, 20) + I("x", mx + mw - 40, my + 20, 18, C["texto_mudo"]) + LN(mx, my + 60, mw)]
    return p, mx, my


# ------------------------------------------------------------ reunião (base)
TABS = [("Resumo", None), ("Decisões", 3), ("Tarefas", 4), ("Tópicos", 8), ("Perguntas em aberto", 4),
        ("Tempo de fala", None), ("Coach de fala", None)]
WL = 680


def cabecalho_reuniao():
    p = [T(X0, 82, "Reuniões", 13, 400, C["texto_mudo"]) + I("chevron", X0 + 58, 70, 14, C["texto_mudo"]) +
         T(X0 + 78, 82, TITULO, 13, 400, C["texto_sec"]), TT(X0, 114, TITULO, 22)]
    s, sw = pill(X0, 126, "Pronta", "ok")
    meta = "03 dez 2026, 14:00  ·  47:12  ·  4 falantes"
    p += [s, T(X0 + sw + 12, 141, meta, 13, 400, C["texto_sec"])]
    mx = X0 + sw + 12 + ui.larg_texto(meta, 13) + 14
    p.append(I("cadeado", mx, 128, 14, C["texto_mudo"]) + T(mx + 20, 141, "Áudio guardado até 03 dez 2027", 12, 400, C["texto_mudo"]))
    b1, w1 = btn(0, 0, "Enviar para…", "sec", "upload")
    b2, w2 = btn(0, 0, "Compartilhar", "sec", "compartilhar")
    x = W - 28 - w1
    p.append(f'<g transform="translate({x} 92)">{b1}</g><g transform="translate({x - 8 - w2} 92)">{b2}</g>')
    return p


def coluna_esquerda(y0, hh, pos=0.14):
    x0 = X0
    p = [card(x0, y0, WL, hh)]
    # player do áudio guardado
    p.append(R(x0 + 1, y0 + 1, WL - 2, 64, 7, "#FFFFFF") + LN(x0, y0 + 65, WL))
    p.append(ui.circulo(x0 + 32, y0 + 33, 14, C["texto"]) + ui.icone("play", x0 + 26.5, y0 + 27.5, 12, "#FFFFFF", 1))
    p.append(T(x0 + 58, y0 + 30, "00:03:31", 13, 500) + T(x0 + 118, y0 + 30, "/ 47:12", 13, 400, C["texto_mudo"]))
    p.append(T(x0 + 58, y0 + 47, "Marina Alves", 11, 500, ui.FALANTES[0]))
    bx, bw = x0 + 172, 200
    seg = [(0, .12), (1, .1), (2, .06), (0, .1), (3, .12), (1, .08), (0, .12), (2, .1), (3, .1), (1, .1)]
    xx = bx
    for idx, fr in seg:
        ww = round(bw * fr)
        p.append(R(xx, y0 + 26, ww - 1, 14, 2, ui.FALANTES[idx]).replace("/>", ' opacity="0.28"/>'))
        xx += ww
    p.append(R(bx + round(bw * pos), y0 + 22, 2, 22, 1, C["primaria"]))
    cx = bx + bw + 20
    cx += 12
    p.append(T(cx, y0 + 38, "1,0x", 12, 600, C["texto_sec"]))
    p.append(I("lixeira", cx + 56, y0 + 25, 14, C["texto_sec"]) + T(cx + 76, y0 + 38, "Apagar áudio", 12, 500, C["texto_sec"]))
    # transcrição
    p.append(R(x0 + 20.5, y0 + 81.5, 300, 29, 6, C["fundo"], C["borda"]) + I("busca", x0 + 30, y0 + 88, 15, C["texto_mudo"]) +
             T(x0 + 52, y0 + 100, "Buscar na transcrição", 13, 400, C["texto_mudo"]))
    p.append(LN(x0, y0 + 124, WL))
    y = y0 + 142
    for i, (spk, t, txt_) in enumerate(TURNOS):
        linhas = ui.quebrar(txt_, 14, WL - 40 - 66 - 20)
        h = 24 + len(linhas) * 21 + 8
        if y + h > y0 + hh - 8:
            break
        if i == 4:
            p.append(R(x0 + 8, y - 12, WL - 16, h + 6, 6, C["primaria_suave"]) + R(x0 + 8, y - 12, 3, h + 6, 1.5, C["primaria"]))
        p.append(avatar(x0 + 24, y - 6, 22, INI[spk], spk, False))
        p.append(T(x0 + 54, y + 9, NOMES[spk], 13, 600, ui.FALANTES[spk]) + T(x0 + 54 + ui.larg_texto(NOMES[spk], 13, 600) + 10, y + 9, t, 12, 400, C["texto_mudo"]))
        for k, l in enumerate(linhas):
            p.append(T(x0 + 54, y + 31 + k * 21, l, 14, 400, C["texto"]))
        y += h + 8
    return p


def abas(xr, y0, wr, ativa):
    """Abas da reunião; a lista rola para mostrar a aba ativa (as que não cabem ficam fora, com uma seta)."""
    larg = [ui.larg_texto(l + (f" {n}" if n else ""), 13, 600) for l, n in TABS]
    ini = 0
    while ini < len(TABS) and sum(larg[ini:ativa + 1]) + 24 * (ativa - ini) > wr - 80:
        ini += 1
    p, tx = [], xr + 20
    for i in range(ini, len(TABS)):
        if tx + larg[i] > xr + wr - 36:
            p.append(I("chevron", xr + wr - 30, y0 + 17, 16, C["texto_mudo"]))
            break
        lab, n = TABS[i]
        on = i == ativa
        p.append(T(tx, y0 + 31, lab, 13, 600, C["texto"] if on else C["texto_mudo"]))
        if n:
            p.append(T(tx + ui.larg_texto(lab + " ", 13, 600), y0 + 31, str(n), 13, 600, C["primaria"] if on else C["texto_mudo"]))
        if on:
            p.append(R(tx, y0 + 45, round(larg[i]), 2, 1, C["primaria"]))
        tx += larg[i] + 24
    p.append(LN(xr, y0 + 46, wr))
    return p


def rotulo(x, y, s, n=None, wr=None):
    r = T(x, y, s, 11, 600, C["texto_mudo"], ls=0.8)
    if n is not None and wr:
        r += T(x + wr - 40, y, str(n), 11, 600, C["texto_mudo"], "end")
    return r


def tab_topicos(xr, y0, wr):
    tops = [("Abertura e pauta do trimestre", "00:00 – 00:42"), ("Atraso na integração de pagamentos", "00:42 – 02:15"),
            ("Impacto do QA no cronograma", "02:15 – 03:08"), ("Lançamento da versão 2 em fevereiro", "03:08 – 05:47"),
            ("Pedido de duas vagas em suporte", "05:47 – 06:55"), ("Projeção de tickets de novembro", "06:55 – 09:30"),
            ("Revisão do orçamento de 2027", "09:30 – 21:40"), ("Plano de contratações e próximos passos", "21:40 – 47:12")]
    p = [rotulo(xr + 20, y0 + 76, f"TÓPICOS · {len(tops)}")]
    y = y0 + 90
    for t, tm in tops:
        p.append(T(xr + 20, y + 26, t, 13, 500) + T(xr + wr - 20, y + 26, tm, 12, 500, C["primaria"], "end") + LN(xr + 20, y + 40, wr - 40))
        y += 41
    return p


def tab_perguntas(xr, y0, wr):
    qs = ["Quem confirma com o parceiro a data de liberação do ambiente de homologação?",
          "A diretoria vai aprovar as duas vagas de suporte antes de dezembro acabar?",
          "O QA consegue reduzir os cinco dias úteis se a publicação for feita em duas etapas?",
          "Qual será o impacto da integração de pagamentos no orçamento do primeiro trimestre?"]
    p = [rotulo(xr + 20, y0 + 76, f"PERGUNTAS EM ABERTO · {len(qs)}")]
    y = y0 + 106
    for q in qs:
        ls_ = ui.quebrar(q, 13, wr - 70)
        p.append(ui.circulo(xr + 24, y - 4, 2, C["texto_mudo"]))
        for k, l in enumerate(ls_):
            p.append(T(xr + 36, y + k * 19, l, 13, 400))
        y += len(ls_) * 19 + 14
    return p


def tab_tempo(xr, y0, wr):
    st = [(0, "21:14", 45, 21), (1, "12:44", 27, 14), (2, "07:05", 15, 9), (3, "06:09", 13, 7)]
    p = [rotulo(xr + 20, y0 + 76, "TEMPO DE FALA POR PESSOA")]
    y = y0 + 104
    for idx, tm, pct, falas in st:
        cor = ui.FALANTES[idx]
        p.append(ui.circulo(xr + 24, y - 4, 4, cor) + T(xr + 36, y, NOMES[idx], 13, 500))
        p.append(T(xr + wr - 20, y, f"{tm} · {pct}% · {falas} falas", 13, 400, C["texto_mudo"], "end"))
        p.append(R(xr + 20, y + 10, wr - 40, 4, 2, C["neutro_bg"]) + R(xr + 20, y + 10, round((wr - 40) * pct / 100), 4, 2, cor))
        y += 52
    p.append(LN(xr + 20, y - 8, wr - 40))
    p.append(T(xr + 20, y + 16, "Total", 13, 500, C["texto_sec"]) + T(xr + wr - 20, y + 16, "47:12 · 51 falas", 13, 500, C["texto_sec"], "end"))
    return p


def tab_coach(xr, y0, wr):
    dados = [(0, "21:14", 45, "148", "5,1", "12", "1:42", "2", "4", [("tipo", 7), ("né", 5)]),
             (1, "12:44", 27, "162", "3,2", "7", "1:05", "3", "2", [("então", 5), ("tipo", 2)]),
             (2, "07:05", 15, "139", "2,8", "4", "0:48", "0", "3", [("né", 3), ("então", 1)]),
             (3, "06:09", 13, "171", "1,6", "2", "0:36", "1", "1", [("então", 2)])]
    p = [rotulo(xr + 20, y0 + 76, "COACH DE FALA")]
    p.append(T(xr + 20, y0 + 96, "Calculado só da transcrição, sem IA, para cada pessoa.", 12, 400, C["texto_mudo"]))
    y = y0 + 108
    for idx, tm, pct, wpm, fpm, ft, mono, im, ir, fl in dados:
        ch = 144
        p.append(R(xr + 20.5, y + .5, wr - 41, ch - 1, 6, "#FFFFFF", C["borda"]))
        p.append(ui.circulo(xr + 36, y + 20, 4, ui.FALANTES[idx]) + T(xr + 46, y + 24, NOMES[idx], 13, 600) +
                 T(xr + 46 + ui.larg_texto(NOMES[idx], 13, 600) + 8, y + 24, f"· {tm} de fala ({pct}%)", 13, 400, C["texto_mudo"]))
        itens = [("Ritmo", f"{wpm} palavras/min"), ("Vícios de linguagem", f"{ft} ({fpm}/min)"),
                 ("Maior monólogo", mono), ("Interrupções", f"{im} feitas · {ir} recebidas")]
        cw = (wr - 41 - 24 - 8) // 2
        for k, (a, b) in enumerate(itens):
            bx, by = xr + 32 + (k % 2) * (cw + 8), y + 36 + (k // 2) * 44
            p.append(R(bx, by, cw, 40, 6, C["fundo"]) + T(bx + 10, by + 15, a, 12, 400, C["texto_mudo"]) + T(bx + 10, by + 32, b, 13, 600))
        p.append(T(xr + 32, y + 136, "Mais usados: " + ", ".join(f"“{t}” {n}x" for t, n in fl) + ".", 12, 400, C["texto_sec"]))
        y += ch + 6
    return p


def tab_resumo(xr, y0, wr):
    p = [rotulo(xr + 20, y0 + 76, "RESUMO")]
    res = ["A equipe revisou o escopo do primeiro trimestre e confirmou o atraso na integração de pagamentos.",
           "O lançamento da versão 2 foi remarcado para 15 de fevereiro, considerando cinco dias úteis de QA.",
           "O suporte precisa de duas contratações para dezembro; o pedido vai à diretoria na terça-feira."]
    yy = y0 + 98
    for r in res:
        ls_ = ui.quebrar(r, 13, wr - 56)
        p.append(ui.circulo(xr + 24, yy - 4, 2, C["texto_mudo"]))
        for k, l in enumerate(ls_):
            p.append(T(xr + 36, yy + k * 19, l, 13, 400))
        yy += len(ls_) * 19 + 8
    return p


def reuniao(ativa, conteudo, pos=0.14):
    p = pro.casca(0)
    p += cabecalho_reuniao()
    y0 = 164
    hh = 900 - y0 - 24
    p += coluna_esquerda(y0, hh, pos)
    xr = X0 + WL + 16
    wr = W - SB - 56 - WL - 16
    p.append(card(xr, y0, wr, hh))
    p += abas(xr, y0, wr, ativa)
    p += conteudo(xr, y0, wr)
    return p


def tela_topicos():
    return reuniao(3, tab_topicos)


def tela_perguntas():
    return reuniao(4, tab_perguntas)


def tela_tempo():
    return reuniao(5, tab_tempo)


def tela_coach():
    return reuniao(6, tab_coach)


def tela_audio():
    p = reuniao(0, tab_resumo, pos=0.6)
    m, mx, my = modal("Apagar o áudio?", 440, 238, 250)
    p += m
    ls_ = ui.quebrar("O áudio guardado será apagado do servidor e você não poderá mais ouvir a reunião. A transcrição, o resumo e as tarefas continuam no seu perfil.", 14, 392)
    for k, l in enumerate(ls_):
        p.append(T(mx + 24, my + 94 + k * 22, l, 14, 400, C["texto_sec"]))
    p.append(LN(mx, my + 238 - 64, 440))
    b1, w1 = btn(0, 0, "Cancelar", "sec")
    b2, w2 = btn(0, 0, "Apagar áudio", "perigo")
    p.append(f'<g transform="translate({mx + 440 - 24 - w2} {my + 238 - 48})">{b2}</g><g transform="translate({mx + 440 - 32 - w2 - w1} {my + 238 - 48})">{b1}</g>')
    return p


def tela_audio_travado():
    """Plano Grátis: o áudio está guardado, mas ouvir de novo é do Pro (a API responde 402 PLAN_REQUIRED)."""
    p = reuniao(0, tab_resumo, pos=0.14)
    x0, y0 = X0, 164
    # cobre o player normal e desenha o travado (sem play nem velocidade)
    p.append(R(x0 + 1, y0 + 1, WL - 2, 64, 7, "#FFFFFF"))
    p.append(I("cadeado", x0 + 20, y0 + 25, 14, C["texto"]) + T(x0 + 40, y0 + 37, "Ouvir de novo é do plano Pro", 12, 500, C["texto"]))
    ux = x0 + 40 + ui.larg_texto("Ouvir de novo é do plano Pro", 12, 500) + 10
    rot = "Fazer upgrade"
    uw = round(ui.larg_texto(rot, 12, 600) + 20)
    p.append(R(ux, y0 + 19, uw, 28, 6, C["primaria"]) + T(ux + uw / 2, y0 + 37, rot, 12, 600, "#FFFFFF", "middle"))
    tx = ux + uw + 16
    p.append(T(tx, y0 + 30, "00:00", 13, 500) + T(tx + 40, y0 + 30, "/ 47:12", 13, 400, C["texto_mudo"]) + T(tx, y0 + 47, "início", 11, 500, C["texto_mudo"]))
    bx = tx + 104
    bw = x0 + WL - 20 - bx
    p.append(R(bx, y0 + 26, bw, 14, 2, C["neutro_bg"]))
    seg = [(0, .12), (1, .1), (2, .06), (0, .1), (3, .12), (1, .08), (0, .12), (2, .1), (3, .1), (1, .1)]
    xx = bx
    for idx, fr in seg:
        ww = round(bw * fr)
        p.append(R(xx, y0 + 26, ww - 1, 14, 2, ui.FALANTES[idx]).replace("/>", ' opacity="0.28"/>'))
        xx += ww
    # segunda linha do player (quebra no flex): validade do áudio e apagar; a busca da transcrição desce um pouco
    p.append(R(x0 + 1, y0 + 65, WL - 2, 58, 0, "#FFFFFF") + LN(x0, y0 + 93, WL))
    p.append(T(x0 + 20, y0 + 83, "Áudio guardado até 21 dez", 12, 400, C["texto_mudo"]))
    ax = x0 + 20 + ui.larg_texto("Áudio guardado até 21 dez", 12) + 20
    p.append(I("lixeira", ax, y0 + 71, 14, C["texto_sec"]) + T(ax + 20, y0 + 83, "Apagar áudio", 12, 500, C["texto_sec"]))
    p.append(R(x0 + 20.5, y0 + 98.5, 300, 22, 6, C["fundo"], C["borda"]) + I("busca", x0 + 30, y0 + 102, 14, C["texto_mudo"]) +
             T(x0 + 52, y0 + 113.5, "Buscar na transcrição", 12, 400, C["texto_mudo"]))
    return p


# ------------------------------------------------------------ perguntar: perguntas recentes
def tela_perguntar_recentes():
    """Perguntar sem conversa aberta: sugestões e a lista "Perguntas recentes" (até 20), cada uma com Apagar."""
    p = pro.casca(2, "Buscar nas reuniões")
    p += pro.cabecalho("Perguntar", "Escopo: todas as suas reuniões")
    cw = 820
    cx0 = SB + (W - SB - cw) // 2
    y = 156
    p.append(T(cx0, y, "O que você quer saber?", 16, 600))
    p.append(T(cx0, y + 24, "Pergunte sobre qualquer reunião. A resposta vem com o trecho e o minuto de origem.", 13, 400, C["texto_sec"]))
    y += 64
    p.append(T(cx0, y, "EXPERIMENTE PERGUNTAR", 11, 600, C["texto_mudo"], ls=0.8))
    sug = ["O que ficou decidido sobre o prazo do Projeto X?", "Quais tarefas estão com o Carlos?",
           "Resuma a última reunião com o cliente", "Quem falou sobre orçamento?"]
    sw = (cw - 8) // 2
    for k, t in enumerate(sug):
        sx, sy = cx0 + (k % 2) * (sw + 8), y + 12 + (k // 2) * 56
        p.append(R(sx + .5, sy + .5, sw - 1, 47, 8, "#FFFFFF", C["borda"]))
        p.append(I("mais", sx + 14, sy + 16, 16, C["primaria"]) + T(sx + 40, sy + 28.5, t, 13, 500))
    y += 12 + 2 * 56 + 30
    p.append(T(cx0, y, "PERGUNTAS RECENTES", 11, 600, C["texto_mudo"], ls=0.8))
    rec = [("O que ficou decidido sobre o prazo de lançamento da versão 2?", "Hoje, 16:42"),
           ("Quais tarefas estão com a Marina?", "Hoje, 11:05"),
           ("Resuma a última reunião com a Atlas Logística", "Ontem, 17:30"),
           ("Quem ficou com o onboarding do suporte?", "Sex, 11 dez")]
    ly = y + 12
    rh = 62
    p.append(R(cx0 + .5, ly + .5, cw - 1, rh * len(rec) - 1, 8, "#FFFFFF", C["borda"]))
    for k, (q, quando) in enumerate(rec):
        ry = ly + k * rh
        if k:
            p.append(LN(cx0, ry, cw))
        if k == 0:
            p.append(R(cx0 + 1, ry + 1, cw - 2, rh - 2, 7, C["fundo"]))
        p.append(T(cx0 + 16, ry + 27, q, 13, 500) + T(cx0 + 16, ry + 46, quando, 12, 400, C["texto_mudo"]))
        p.append(I("lixeira", cx0 + cw - 34, ry + 23, 16, C["texto_mudo"]))
    # campo
    fy = 900 - 92
    p.append(R(cx0 + .5, fy + .5, cw - 1, 47, 8, "#FFFFFF", C["borda_forte"]))
    p.append(T(cx0 + 16, fy + 29, "Pergunte algo sobre suas reuniões", 14, 400, C["texto_mudo"]))
    p.append(R(cx0 + cw - 40, fy + 8, 32, 32, 6, C["primaria"]) + I("chevron", cx0 + cw - 32, fy + 16, 16, "#FFFFFF"))
    p.append(T(cx0, fy + 68, "As respostas usam apenas o conteúdo das suas reuniões e sempre indicam a fonte.", 12, 400, C["texto_mudo"]))
    return p


# ------------------------------------------------------------ enviar para…
def tela_enviar(sucesso=False, ja_enviado=False, confirmar=False):
    p = reuniao(2, tab_resumo)
    mw, mh = 500, 560 if sucesso else 576 if ja_enviado else 596 if confirmar else 520
    m, mx, my = modal("Enviar para…", mw, mh, 150)
    p += m
    p.append(T(mx + 24, my + 86, TITULO + ". O áudio nunca vai junto: só o texto.", 14, 400, C["texto_sec"]))
    y = my + 108
    serv = "Trello" if sucesso else "Notion"
    p.append(T(mx + 24, y + 12, "Serviço", 13, 600))
    x = mx + 24
    for nome in ("Notion", "Trello", "Slack"):
        s, w = chip(x, y + 24, nome, nome == serv, LOGOS[nome])
        p.append(s)
        x += w + 8
    y += 78
    destino = "Quadro Produto · Lista A fazer" if sucesso else "Reuniões da equipe · Banco de dados"
    p.append(T(mx + 24, y + 12, "Destino", 13, 600))
    p.append(R(mx + 24.5, y + 20.5, mw - 49, 35, 6, "#FFFFFF", C["borda_forte"]) + T(mx + 38, y + 43, destino, 13, 400) +
             I("chevron_baixo", mx + mw - 56, y + 30, 16, C["texto_mudo"]))
    y += 78
    p.append(T(mx + 24, y + 12, "O que enviar", 13, 600))
    s1, w1 = chip(mx + 24, y + 24, "Tarefas pendentes", True)
    s2, w2 = chip(mx + 24 + w1 + 8, y + 24, "Resumo", False)
    p += [s1, s2]
    p.append(T(mx + 24, y + 78, "4 tarefas pendentes vão virar uma por item.", 12, 400, C["texto_mudo"]))
    y += 98
    if sucesso:
        p.append(R(mx + 24.5, y + .5, mw - 49, 69, 6, C["sucesso_bg"], C["sucesso"]))
        p.append(I("check", mx + 40, y + 16, 18, C["sucesso"]) + T(mx + 66, y + 30, "Enviado para o Trello", 14, 600, C["sucesso"]) +
                 T(mx + 66, y + 52, "4 tarefas criadas.", 13, 400, C["texto"]) + T(mx + 66 + ui.larg_texto("4 tarefas criadas.", 13) + 18, y + 52, "Abrir", 13, 600, C["primaria"]))
        y += 85
    if ja_enviado:
        # Linha de aviso quando o mesmo serviço e conteúdo já foram enviados (não bloqueia)
        p.append(R(mx + 24.5, y + .5, mw - 49, 43, 6, C["info_bg"], C["primaria_borda"]) + I("info", mx + 38, y + 14, 16, C["primaria"]))
        aviso = "Já enviado para o Notion · Hoje, 15:42."
        p.append(T(mx + 62, y + 26.5, aviso, 13, 400, C["texto"]) + T(mx + 62 + ui.larg_texto(aviso, 13) + 6, y + 26.5, "Abrir", 13, 600, C["primaria"]))
        y += 56
    if confirmar:
        # A API recusou o envio repetido (409): o aviso de erro explica e o botão passa a confirmar o reenvio
        p.append(R(mx + 24.5, y + .5, mw - 49, 63, 6, C["erro_bg"], C["erro"]) + I("info", mx + 38, y + 14, 16, C["erro"]))
        p.append(T(mx + 62, y + 26.5, "Esta reunião já foi enviada para esse destino.", 13, 400, C["texto"]) +
                 T(mx + 62, y + 46.5, "Confirme para enviar de novo.", 13, 400, C["texto"]))
        y += 76
    rotulo_btn = "Enviar de novo" if ja_enviado or confirmar else "Enviar"
    p.append(R(mx + 24, y, mw - 48, 48, 6, C["primaria"]) + T(mx + mw / 2, y + 29.5, rotulo_btn, 14, 600, "#FFFFFF", "middle"))
    return p


# ------------------------------------------------------------ conta
def secao(cx, y, cw, h, titulo):
    return [card(cx, y, cw, h), T(cx + 20, y + 30, titulo, 14, 600), LN(cx, y + 46, cw)]


def tela_conta():
    H = 1860
    p = pro.casca(3)
    p += pro.cabecalho("Conta e uso")
    x0 = X0
    for i, t in enumerate(["Perfil", "Uso do mês", "Preferências", "Integrações", "Equipes", "Coach de fala", "Dados e privacidade"]):
        y = 118 + i * 32
        if i == 2:
            p.append(R(x0 - 8, y, 188, 30, 6, C["primaria_suave"]))
        p.append(T(x0 + 4, y + 19.5, t, 13, 600 if i == 2 else 500, C["primaria"] if i == 2 else C["texto_sec"]))
    cx, cw = x0 + 220, 900
    y = 112
    # convite
    p.append(R(cx + .5, y + .5, cw - 1, 55, 8, C["ceu_2"], C["primaria_borda"]))
    x1 = cx + 20
    x2 = x1 + ui.larg_texto("Marina Alves", 13, 600) + 6
    x3 = x2 + ui.larg_texto("convidou você para a equipe", 13) + 12
    p.append(T(x1, y + 33, "Marina Alves", 13, 600) + T(x2, y + 33, "convidou você para a equipe", 13, 400) + T(x3, y + 33, "Comercial", 13, 600))
    b1, w1 = btn(0, 0, "Aceitar", "pri", None, 32)
    b2, w2 = btn(0, 0, "Recusar", "sec", None, 32)
    p.append(f'<g transform="translate({cx + cw - 16 - w1} {y + 12})">{b1}</g><g transform="translate({cx + cw - 24 - w1 - w2} {y + 12})">{b2}</g>')
    y += 71
    # preferências
    h = 46 + 3 * 62 + 112
    p += secao(cx, y, cw, h, "Preferências")
    prefs = [("Avisar por e-mail quando a reunião ficar pronta", "Receba um link assim que o resumo estiver disponível.", True),
             ("Recapitulação por e-mail", "Resumo, decisões e tarefas enviados logo depois de cada reunião.", True),
             ("Resumo semanal de tarefas", "Toda segunda-feira, com o que vence na semana.", False)]
    for i, (a, b_, on) in enumerate(prefs):
        yy = y + 46 + i * 62
        p.append(T(cx + 20, yy + 28, a, 13, 500) + T(cx + 20, yy + 47, b_, 12, 400, C["texto_mudo"]) + switch(cx + cw - 56, yy + 20, on) + LN(cx + 20, yy + 61, cw - 40))
    yy = y + 46 + 3 * 62
    p.append(T(cx + 20, yy + 28, "Permitir o uso das minhas reuniões para treinar IA (opcional)", 13, 500))
    tr = ("Desligado por padrão. Se ligar, trechos das suas reuniões, sem nome e e-mail, podem ajudar a melhorar a transcrição em português. "
          "Sem a sua autorização, nada é usado para treinar IA. Você pode desligar quando quiser; ao desligar, suas reuniões saem do treino.")
    for k, l in enumerate(ui.quebrar(tr, 12, 700)):
        p.append(T(cx + 20, yy + 48 + k * 18, l, 12, 400, C["texto_mudo"]))
    p.append(switch(cx + cw - 56, yy + 20, False))
    y += h + 16
    # integrações
    h = 46 + 56 + 3 * 64 + 8
    p += secao(cx, y, cw, h, "Integrações")
    for k, l in enumerate(ui.quebrar("Conecte uma vez e envie as tarefas pendentes ou o resumo de cada reunião pronta pelo botão “Enviar para…”. A Ouvira guarda só o token de acesso, cifrado, e você pode desconectar quando quiser.", 12, 820)):
        p.append(T(cx + 20, y + 70 + k * 18, l, 12, 400, C["texto_mudo"]))
    ints = [("Notion", "Conectado · Espaço de Davi Matos", True), ("Trello", "Não conectado", False), ("Slack", "Conectado · Equipe Produto", True)]
    for i, (n, st, on) in enumerate(ints):
        yy = y + 110 + i * 64
        p.append(LN(cx, yy, cw) + R(cx + 20, yy + 16, 32, 32, 6, C["fundo"], C["borda"]) + LOGOS[n](cx + 28, yy + 24, 16))
        p.append(T(cx + 64, yy + 30, n, 13, 600) + T(cx + 64, yy + 48, st, 12, 400, C["sucesso"] if on else C["texto_mudo"]))
        b, bw = btn(0, 0, "Desconectar" if on else "Conectar", "sec" if on else "pri", None, 32)
        p.append(f'<g transform="translate({cx + cw - 20 - bw} {yy + 16})">{b}</g>')
    y += h + 16
    # equipes
    h = 46 + 62 + 2 * 60 + 70
    p += secao(cx, y, cw, h, "Equipes")
    for k, l in enumerate(ui.quebrar("Uma equipe é uma pasta compartilhada. Quem é da equipe lê as reuniões que você compartilhar com ela (transcrição, resumo e tarefas). O áudio fica sempre só com quem gravou.", 12, 820)):
        p.append(T(cx + 20, y + 70 + k * 18, l, 12, 400, C["texto_mudo"]))
    for i, (n, q, papel) in enumerate([("Produto", "4 pessoas", "dono"), ("Comercial", "6 pessoas", "membro")]):
        yy = y + 108 + i * 60
        p.append(LN(cx + 20, yy, cw - 40) + T(cx + 20, yy + 26, n, 13, 500) + T(cx + 20, yy + 44, f"{q} · {papel}", 12, 400, C["texto_mudo"]))
        b, bw = btn(0, 0, "Gerenciar", "sec", None, 32)
        p.append(f'<g transform="translate({cx + cw - 20 - bw} {yy + 14})">{b}</g>')
    yy = y + 108 + 2 * 60 + 8
    p.append(R(cx + 20.5, yy + .5, 600, 35, 6, "#FFFFFF", C["borda_forte"]) + T(cx + 34, yy + 23, "Nome da nova equipe", 13, 400, C["texto_mudo"]))
    b, bw = btn(0, 0, "Criar", "sec", None, 36)
    p.append(f'<g transform="translate({cx + 636} {yy})">{b}</g>')
    y += h + 16
    # coach
    h = 46 + 50 + 2 * 62 + 54
    p += secao(cx, y, cw, h, "Coach de fala: sua evolução")
    p.append(T(cx + 20, y + 70, "Calculado com as reuniões em que você aparece como Davi Matos. Base: 9 de 10 reuniões.", 12, 400, C["texto_mudo"]))
    itens = [("Ritmo", "152 palavras/min"), ("Vícios de linguagem", "3,4/min"), ("Maior monólogo", "1:28"),
             ("Interrupções feitas", "1,8"), ("Interrupções recebidas", "2,3")]
    cw3 = (cw - 40 - 16) // 3
    for k, (a, b_) in enumerate(itens):
        bx, by = cx + 20 + (k % 3) * (cw3 + 8), y + 86 + (k // 3) * 62
        p.append(R(bx, by, cw3, 54, 6, C["fundo"]) + T(bx + 12, by + 20, a, 12, 400, C["texto_mudo"]) + T(bx + 12, by + 41, b_, 14, 600))
    p.append(T(cx + 20, y + h - 20, "Mais usados: “tipo” 31x, “né” 22x, “então” 14x.", 12, 400, C["texto_sec"]))
    y += h + 16
    # dados e privacidade
    h = 46 + 62 + 80 + 66
    p += secao(cx, y, cw, h, "Dados e privacidade")
    for k, l in enumerate(ui.quebrar("O áudio das reuniões fica guardado na sua conta por 1 ano, para você ouvir de novo. Você pode apagar o áudio de uma reunião quando quiser (a transcrição continua), e ele é apagado de vez ao fim do prazo.", 12, 820)):
        p.append(T(cx + 20, y + 70 + k * 18, l, 12, 400, C["texto_mudo"]))
    yy = y + 114
    p.append(LN(cx, yy, cw) + T(cx + 20, yy + 30, "Exportar meus dados", 13, 500) +
             T(cx + 20, yy + 49, "Baixe transcrições, resumos, decisões e tarefas em JSON. Seus dados são seus (LGPD).", 12, 400, C["texto_mudo"]))
    b, bw = btn(0, 0, "Exportar", "sec", "upload")
    p.append(f'<g transform="translate({cx + cw - 20 - bw} {yy + 20})">{b}</g>')
    yy += 80
    p.append(LN(cx, yy, cw) + T(cx + 20, yy + 30, "Excluir conta", 13, 500, C["erro"]) +
             T(cx + 20, yy + 49, "Apaga perfil, reuniões, áudios guardados e transcrições em até 30 dias. Não dá para desfazer.", 12, 400, C["texto_mudo"]))
    b, bw = btn(0, 0, "Excluir conta", "perigo", "lixeira")
    p.append(f'<g transform="translate({cx + cw - 20 - bw} {yy + 16})">{b}</g>')
    y += h + 24
    return p, y


def tela_conta_h():
    # a altura final vem do cálculo; roda duas vezes para a sidebar acompanhar a altura
    pro.H = 1750
    try:
        p, y = tela_conta()
    finally:
        pro.H = 900
    return p, y


def tela_equipe_gerenciar():
    p, _ = tela_conta_h()
    return p


# ------------------------------------------------------------ equipes: lista de reuniões
def tela_equipes():
    p = pro.casca(0)
    p += pro.cabecalho("Reuniões", "12 na equipe Produto")
    w = W - SB - 56
    y = 118
    # escopo
    esc = ["Minhas", "Produto", "Comercial"]
    ew = sum(round(ui.larg_texto(e, 13, 600) + 28) for e in esc) + 4
    p.append(R(X0 + .5, y - 1.5, ew, 34, 6, "#FFFFFF", C["borda"]))
    xx = X0 + 3
    for i, e in enumerate(esc):
        cw_ = round(ui.larg_texto(e, 13, 600) + 28)
        if i == 1:
            p.append(R(xx, y + 1, cw_ - 2, 28, 4, C["primaria_suave"]) + T(xx + cw_ / 2 - 1, y + 19.5, e, 13, 600, C["primaria"], "middle"))
        else:
            p.append(T(xx + cw_ / 2 - 1, y + 19.5, e, 13, 500, C["texto_sec"], "middle"))
        xx += cw_
    fx = X0 + ew + 20
    for i, t in enumerate(["Todas  12", "Prontas  11", "Processando  1"]):
        cw_ = round(ui.larg_texto(t, 13, 500) + 24)
        if i == 0:
            p.append(R(fx, y, cw_, 30, 6, C["primaria_suave"]) + T(fx + 12, y + 19.5, t, 13, 600, C["primaria"]))
        else:
            p.append(T(fx + 12, y + 19.5, t, 13, 500, C["texto_sec"]))
        fx += cw_ + 4
    d1, _ = pro.dropdown(W - 28 - 150 - 8 - 150, y - 1, "Período: 30 dias", 150)
    d2, _ = pro.dropdown(W - 28 - 150, y - 1, "Ordenar: data", 150)
    p += [d1, d2]
    ty = 164
    rows = [("Planejamento Q1 – Produto", "Compartilhada por você", "03 dez 2026, 14:00", "47:12", 4, "ok", "Pronta"),
            ("Retrospectiva da sprint 24", "De Rafael Costa", "02 dez 2026, 16:00", "58:03", 6, "warn", "Processando"),
            ("Revisão de roadmap do segundo trimestre", "De Marina Alves", "02 dez 2026, 10:30", "36:41", 4, "ok", "Pronta"),
            ("Daily de engenharia", "De Tiago Nunes", "01 dez 2026, 09:00", "14:36", 5, "ok", "Pronta"),
            ("Priorização do backlog de novembro", "Compartilhada por você", "28 nov 2026, 15:00", "52:18", 3, "ok", "Pronta"),
            ("Kickoff do projeto Aurora", "De Marina Alves", "28 nov 2026, 14:30", "53:20", 5, "ok", "Pronta"),
            ("Alinhamento com o time de design", "De Beatriz Lima", "26 nov 2026, 11:00", "27:09", 3, "ok", "Pronta"),
            ("Definição de metas do T4", "De Marina Alves", "24 nov 2026, 10:00", "1:04:12", 4, "ok", "Pronta")]
    p.append(card(X0, ty, w, 38 + len(rows) * 56 + 44))
    cols = {"tit": X0 + 20, "data": X0 + 520, "dur": X0 + 700, "fal": X0 + 810, "st": X0 + 960}
    p.append(R(X0 + 1, ty + 1, w - 2, 36, 7, C["fundo"]) + R(X0 + 1, ty + 30, w - 2, 7, 0, C["fundo"]) + LN(X0, ty + 37, w))
    for k, lab in (("tit", "Título"), ("data", "Data"), ("dur", "Duração"), ("fal", "Falantes"), ("st", "Status")):
        p.append(T(cols[k], ty + 23, lab, 12, 600, C["texto_mudo"], ls=0.2))
    for i, (tit, orig, dt, dur, nf, tp, st) in enumerate(rows):
        ry = ty + 38 + i * 56
        p.append(T(cols["tit"], ry + 24, tit, 14, 500) + T(cols["tit"], ry + 43, orig, 12, 400, C["texto_mudo"]))
        p.append(T(cols["data"], ry + 33, dt, 13, 400, C["texto_sec"]) + T(cols["dur"], ry + 33, dur, 13, 400, C["texto_sec"]))
        for j in range(min(nf, 4)):
            p.append(avatar(cols["fal"] + j * 22, ry + 16, 24, INI[j], j))
        if nf > 4:
            p.append(T(cols["fal"] + 4 * 22 + 28, ry + 33, f"+{nf - 4}", 12, 500, C["texto_mudo"]))
        s, _ = pill(cols["st"], ry + 17, st, tp)
        p.append(s)
        if orig.startswith("Compartilhada"):
            p.append(I("compartilhar", X0 + w - 112, ry + 20, 14, C["texto_mudo"]) + T(X0 + w - 92, ry + 33, "Produto", 12, 500, C["texto_sec"]))
        p.append(T(X0 + w - 28, ry + 33, "···", 14, 600, C["texto_mudo"], "middle") + LN(X0, ry + 55, w))
    fy = ty + 38 + len(rows) * 56
    p.append(T(X0 + 16, fy + 27, "1–8 de 12 reuniões da equipe", 12, 400, C["texto_mudo"]))
    return p


def tela_compartilhar():
    p = reuniao(0, tab_resumo)
    mw, mh = 540, 640
    m, mx, my = modal("Compartilhar reunião", mw, mh, 130)
    p += m
    p.append(T(mx + 24, my + 86, TITULO + " · quem tiver o link vê sem precisar de conta.", 14, 400, C["texto_sec"]))
    y = my + 112
    p.append(T(mx + 24, y + 12, "Equipes", 14, 700) + T(mx + 24, y + 36, "Leem transcrição, resumo e tarefas. O áudio fica só com você.", 13, 400, C["texto_sec"]))
    for i, (n, on) in enumerate([("Produto", True), ("Comercial", False)]):
        yy = y + 54 + i * 40
        p.append(T(mx + 24, yy + 24, n, 14, 500) + switch(mx + mw - 60, yy + 12, on))
    y += 54 + 80 + 12
    p.append(LN(mx + 24, y, mw - 48))
    y += 24
    p.append(T(mx + 24, y + 12, "Link ativo", 14, 700))
    p.append(R(mx + 24.5, y + 24.5, mw - 49, 43, 8, C["fundo"], C["borda"]) + T(mx + 40, y + 51, "ouvira.app/c/Qm7xT2vN9aRk", 14, 400))
    b, bw = btn(0, 0, "Copiar", "pri", "link", 32)
    p.append(f'<g transform="translate({mx + mw - 24 - 6 - bw} {y + 30})">{b}</g>')
    p.append(T(mx + 24, y + 92, "Expira em 10 dezembro · com a transcrição", 13, 600, C["texto_sec"]))
    y += 116
    p.append(LN(mx + 24, y, mw - 48))
    y += 24
    p.append(T(mx + 24, y + 12, "Gerar outro link", 14, 700))
    p.append(T(mx + 24, y + 42, "Incluir transcrição", 15, 700) + T(mx + 24, y + 62, "Desligado, o link mostra só o resumo, as decisões e as tarefas.", 13, 400, C["texto_sec"]) + switch(mx + mw - 60, y + 38, True))
    p.append(T(mx + 24, y + 98, "O link vale por", 15, 700))
    xx = mx + 24
    for i, l in enumerate(["1 dia", "7 dias", "30 dias", "Sem validade"]):
        s, w = chip(xx, y + 110, l, i == 1)
        p.append(s)
        xx += w + 8
    p.append(LN(mx, my + mh - 64, mw))
    b1, w1 = btn(0, 0, "Revogar link", "perigo")
    b2, w2 = btn(0, 0, "Gerar link novo", "sec")
    p.append(f'<g transform="translate({mx + 24} {my + mh - 48})">{b1}</g><g transform="translate({mx + mw - 24 - w2} {my + mh - 48})">{b2}</g>')
    return p


def tela_equipe_modal():
    p = tela_equipes()
    mw, mh = 520, 560
    m, mx, my = modal("Produto", mw, mh, 150)
    p += m
    p.append(T(mx + 24, my + 86, "Você é o dono desta equipe.", 13, 400, C["texto_sec"]))
    mem = [("Davi Matos", "davi@exemplo.com", "dono", "desde 12 out 2026"), ("Marina Alves", "marina@exemplo.com", "membro", "desde 12 out 2026"),
           ("Rafael Costa", "rafael@exemplo.com", "membro", "desde 20 out 2026"), ("Beatriz Lima", "beatriz@exemplo.com", "membro", "desde 03 nov 2026")]
    y = my + 100
    for i, (n, e, r, d) in enumerate(mem):
        yy = y + i * 54
        p.append(LN(mx + 24, yy, mw - 48) + T(mx + 24, yy + 24, n, 13, 500) + T(mx + 24, yy + 42, f"{e} · {r} · {d}", 12, 400, C["texto_mudo"]))
        if r != "dono":
            b, bw = btn(0, 0, "Remover", "sec", None, 28)
            p.append(f'<g transform="translate({mx + mw - 24 - bw} {yy + 12})">{b}</g>')
    y += 4 * 54 + 8
    p.append(LN(mx + 24, y, mw - 48) + T(mx + 24, y + 34, "Convidar por e-mail", 13, 600))
    p.append(R(mx + 24.5, y + 46.5, 368, 35, 6, "#FFFFFF", C["borda_forte"]) + T(mx + 38, y + 69, "nome@empresa.com", 13, 400, C["texto_mudo"]))
    b, bw = btn(0, 0, "Convidar", "pri", None, 36)
    p.append(f'<g transform="translate({mx + mw - 24 - bw} {y + 46})">{b}</g>')
    p.append(T(mx + 24, y + 104, "Convite enviado para tiago@exemplo.com.", 12, 400, C["sucesso"]))
    p.append(LN(mx, my + mh - 64, mw))
    b1, w1 = btn(0, 0, "Apagar equipe", "perigo")
    b2, w2 = btn(0, 0, "Fechar", "sec")
    p.append(f'<g transform="translate({mx + 24} {my + mh - 48})">{b1}</g><g transform="translate({mx + mw - 24 - w2} {my + mh - 48})">{b2}</g>')
    return p


# ------------------------------------------------------------ e-mails (cartão de 600, moldura de 680)
CX, CW, PAD = 40, 600, 40
EX, TW = CX + PAD, CW - 2 * PAD


class Email:
    def __init__(self, arq, assunto, pre):
        self.arq, self.assunto, self.pre, self.p, self.y = arq, assunto, pre, [], 0

    def add(self, s):
        self.p.append(s)

    def par(self, texto, tam=15, peso=400, cor=None, gap=14, lh=1.55):
        ls_ = ui.quebrar(texto, tam, TW, peso)
        self.add(ui.txt(EX, self.y + tam, "\n".join(ls_), tam, peso, cor or C["texto"], lh=lh))
        self.y += tam * lh * (len(ls_) - 1) + tam * 1.25 + gap

    def topo(self, etiqueta):
        self.add(ui.txt(CX, 30, f"Assunto: {self.assunto}", 12, 600, C["texto_sec"]))
        self.add(ui.txt(CX, 50, f"Pré-cabeçalho: {self.pre}", 12, 400, C["texto_mudo"]))
        self.cy = 68
        self.y = self.cy + 36
        self.add(ui.icone_app(EX, self.y, 40, "logo-icone"))
        self.add(ui.txt(EX + 50, self.y + 27, "Ouvira", 22, 800, C["texto"]))
        w = round(ui.larg_texto(etiqueta, 12, 600) + 24)
        self.add(ui.retangulo(EX + TW - w, self.y + 8, w, 24, 12, C["primaria_suave"]) + ui.txt(EX + TW - w / 2, self.y + 24, etiqueta, 12, 600, C["primaria_escura"], ancora="middle"))
        self.y += 68
        self.add(ui.retangulo(EX, self.y, TW, 1, 0, C["borda"]))
        self.y += 28

    def titulo(self, t):
        self.add(ui.txt(EX, self.y + 28, t, 26, 800, C["texto"], id="titulo-email"))
        self.y += 46

    def bloco(self, rotulo, itens, fill, cor):
        linhas = [(ui.quebrar(t, 14, TW - 56), m) for t, m in itens]
        h = 18 + 18 + 14 + sum(len(l) * 21 + (19 if m else 0) + 10 for l, m in linhas) - 10 + 18
        self.add(ui.retangulo(EX, self.y, TW, h, 12, fill))
        y = self.y + 20
        self.add(ui.txt(EX + 20, y + 10, rotulo.upper(), 11, 700, cor, ls=1))
        y += 32
        for l, m in linhas:
            self.add(ui.circulo(EX + 26, y + 8, 3.5, cor))
            self.add(ui.txt(EX + 40, y + 13, "\n".join(l), 14, 500, C["texto"], lh=21 / 14))
            y += len(l) * 21
            if m:
                self.add(ui.txt(EX + 40, y + 12, m, 12, 400, C["texto_sec"]))
                y += 19
            y += 10
        self.y += h + 12

    def botao(self, texto):
        w = round(ui.larg_texto(texto, 15, 600) + 52)
        self.add(ui.retangulo(EX, self.y, w, 46, 12, C["primaria"]) + ui.txt(EX + w / 2, self.y + 29, texto, 15, 600, "#FFFFFF", ancora="middle"))
        self.y += 46

    def rodape(self, motivo, link):
        self.y += 24
        self.add(ui.retangulo(EX, self.y, TW, 1, 0, C["borda"]))
        self.y += 20
        ls_ = ui.quebrar(motivo, 12, TW)
        self.add(ui.txt(EX, self.y + 12, "\n".join(ls_), 12, 400, C["texto_sec"], lh=1.5))
        self.y += len(ls_) * 18 + 8
        self.add(ui.txt(EX, self.y + 12, link, 12, 500, C["primaria_escura"], deco="underline"))
        self.y += 12 + 32

    def salvar(self):
        alt = self.y + 40
        corpo = "".join(self.p)
        svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="680" height="{alt}" viewBox="0 0 680 {alt}">'
               f'{ui.retangulo(0, 0, 680, alt, 0, C["fundo"], id="fundo-pagina")}'
               f'{ui.retangulo(CX, self.cy, CW, self.y - self.cy, 16, "#FFFFFF", C["borda"], 1, id="cartao")}{corpo}</svg>')
        open(os.path.join(AQUI, self.arq), "w", encoding="utf-8").write(svg)
        print(self.arq, alt)
        return alt


def email_recap():
    ui.reiniciar_ids(1)
    e = Email("12-email-recapitulacao.svg", "Recapitulação: Planejamento Q1 – Produto", "Resumo, decisões e tarefas de Planejamento Q1 – Produto")
    e.topo("Reunião pronta")
    e.titulo("Planejamento Q1 – Produto")
    e.par("A reunião \"Planejamento Q1 – Produto\" ficou pronta. Aqui vai o essencial; a transcrição completa está no app.", 14, 400, C["texto_sec"], 20)
    e.add(ui.txt(EX, e.y + 11, "RESUMO", 11, 700, C["texto_sec"], ls=1))
    e.y += 22
    e.par("A equipe revisou o escopo do primeiro trimestre e confirmou o atraso na integração de pagamentos. O lançamento da versão 2 foi remarcado para 15 de fevereiro, considerando cinco dias úteis de QA. O suporte precisa de duas contratações para dezembro.", 14, 400, None, 20)
    e.bloco("Decisões", [("Lançar a versão 2 em 15 de fevereiro.", None), ("Levar o pedido de duas vagas de suporte à diretoria.", None)], C["primaria_suave"], C["primaria_escura"])
    e.bloco("Tarefas", [("Atualizar o cronograma da versão 2", "Rafael Costa · até 5 de dezembro"), ("Enviar a projeção de tickets de novembro", "Tiago Nunes · até 8 de dezembro")], C["neutro_bg"], C["texto_sec"])
    e.bloco("Perguntas em aberto", [("Quem confirma com o parceiro a data de liberação da homologação?", None), ("A diretoria aprova as duas vagas antes do fim de dezembro?", None)], C["fundo"], C["texto_sec"])
    e.y += 16
    e.botao("Abrir a reunião")
    e.y += 18
    e.add(ui.icone("cadeado", EX, e.y, 16, C["texto_mudo"]) + ui.txt(EX + 24, e.y + 13, "O áudio fica guardado na sua conta por 1 ano. O conteúdo fica só no seu perfil.", 12, 500, C["texto_sec"]))
    e.y += 20
    e.rodape("Você recebeu este e-mail porque a recapitulação após cada reunião está ligada.", "Ajustar preferências")
    return e.salvar()


def email_semana():
    ui.reiniciar_ids(1)
    e = Email("13-email-resumo-semana.svg", "Sua semana na Ouvira: 4 reuniões", "Você teve 4 reuniões nesta semana.")
    e.topo("Resumo da semana")
    e.titulo("Sua semana na Ouvira")
    e.par("Você teve 4 reuniões nesta semana.", 14, 400, C["texto_sec"], 20)
    e.bloco("Reuniões da semana", [("03 dez · Planejamento Q1 – Produto", None), ("03 dez · Alinhamento semanal de vendas", None),
                                   ("02 dez · Retrospectiva da sprint 24", None), ("02 dez · Entrevista com cliente – Atlas Logística", None)], C["neutro_bg"], C["texto_sec"])
    e.bloco("Decisões", [("Lançar a versão 2 em 15 de fevereiro. Planejamento Q1 – Produto", None), ("Priorizar a proposta da Atlas. Entrevista com cliente", None)], C["primaria_suave"], C["primaria_escura"])
    e.bloco("Tarefas em aberto", [("Atualizar o cronograma da versão 2", "Rafael Costa · até 5 de dezembro · Planejamento Q1 – Produto"),
                                  ("Enviar proposta revisada à Atlas Logística", "Beatriz Lima · até 28 de novembro · Entrevista com cliente"),
                                  ("Enviar a projeção de tickets de novembro", "Tiago Nunes · até 8 de dezembro · Planejamento Q1 – Produto")], C["fundo"], C["texto_sec"])
    e.y += 16
    e.botao("Abrir a Ouvira")
    e.rodape("Você recebe este resumo às sextas porque teve reuniões na semana.", "Descadastrar")
    return e.salvar()


def main():
    telas = [("01-reuniao-topicos", tela_topicos), ("02-reuniao-perguntas-em-aberto", tela_perguntas),
             ("03-reuniao-tempo-de-fala", tela_tempo), ("04-reuniao-coach-de-fala", tela_coach),
             ("05-reuniao-audio-guardado", tela_audio), ("06-enviar-para", lambda: tela_enviar(False)),
             ("07-enviar-para-enviado", lambda: tela_enviar(True)),
             ("14-enviar-para-ja-enviado", lambda: tela_enviar(False, True)),
             ("09-equipes-reunioes", tela_equipes), ("10-equipe-gerenciar", tela_equipe_modal),
             ("11-compartilhar-equipe", tela_compartilhar),
             ("15-reuniao-audio-travado", tela_audio_travado),
             ("16-perguntar-perguntas-recentes", tela_perguntar_recentes),
             ("17-enviar-para-confirmar-reenvio", lambda: tela_enviar(confirmar=True))]
    for nome, fn in telas:
        salvar(nome + ".svg", fn())
    p, y = tela_conta_h()
    print("fim da conta em", y)
    salvar("08-conta-preferencias-integracoes-equipes.svg", p, h=1750)
    email_recap()
    email_semana()


if __name__ == "__main__":
    main()
