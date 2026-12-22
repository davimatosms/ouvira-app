"""Agenda em calendário (mockup): a tela Agenda vira uma grade quadrada de mês ou semana, com o dia ao lado.

Pedido do Davi: a agenda de hoje (web/components/app/AgendaView.tsx) é uma pilha de cards. Aqui o calendário é o
elemento principal; agendas conectadas, regra do robô e e-mail do robô vão para "Ajustes da agenda".
"Hoje" nas telas é quarta, 16 de dezembro de 2026, 14:20. A API lê 14 dias à frente (até 30/12); os dias passados
mostram os robôs recentes (GET /api/bot/sessions), porque a API não devolve reunião que já terminou.

Uso: python3 -I docs/design/agenda-calendario/gerador.py
Depois: python3 -I docs/design/combinar.py docs/design/agenda-calendario "16 · Agenda em calendário" 4
Só usa a Paleta D. Sem gradiente, filtro nem clipPath próprios. O estado do robô tem sempre ícone ou texto, nunca só cor.
"""
import importlib.util
import os

AQUI = os.path.dirname(os.path.abspath(__file__))
_spec = importlib.util.spec_from_file_location("agenda_robo", os.path.join(AQUI, "..", "agenda-robo", "gerador.py"))
ar = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(ar)
pro, ui, C = ar.pro, ar.ui, ar.C
T, TT, R, I, LN, G = ar.T, ar.TT, ar.R, ar.I, ar.LN, ui.grupo
LT = ui.larg_texto
FOLGA = 1.06  # a Inter real sai um pouco mais larga que a estimativa do kit: vale ao quebrar e cortar texto
W, H = 1440, 900
X0, XF = pro.SB + 28, W - 28          # área de conteúdo: 260 a 1412
CALW, PX, PW = 816, X0 + 832, 320     # calendário, x e largura do painel do dia
CY, CH = 152, 658                     # topo e altura do calendário e do painel
ui._ICONES.setdefault("sino", "M6 16V11a6 6 0 0 1 12 0v5l1.5 2h-15z M10 21h4")
ui._ICONES.setdefault("chevron_esq", "M15 6l-6 6 6 6")
ui._ICONES.setdefault("atualizar", "M19 12a7 7 0 1 1-2-5 M19 4v4h-4")
ui._ICONES.setdefault("repete", "M5 11V9a2 2 0 0 1 2-2h11 M15 4l3 3-3 3 M19 13v2a2 2 0 0 1-2 2H6 M9 20l-3-3 3-3")

SEMANA = ["dom", "seg", "ter", "qua", "qui", "sex", "sáb"]
HOJE, LIDO_ATE = 16, 30
DAILY, REV, CLI, WORK = "Daily do produto", "Revisão do trimestre", "Reunião com cliente", "Workshop de marca"
# dia -> [(início, fim, título, estado)], estado = tipo do chip (CHIP)
MES = {
    2: [("10:00", "10:40", "Alinhamento comercial", "pronta")], 4: [("15:00", "16:00", "Retrospectiva", "pronta")],
    8: [("11:00", "11:30", "Conversa com fornecedor", "erro")], 9: [("16:00", "17:00", "Revisão de metas", "pronta")],
    10: [("09:30", "09:45", DAILY, "pronta")], 11: [("09:30", "09:45", DAILY, "pronta"), ("14:00", "15:00", CLI, "pronta")],
    14: [("09:30", "09:45", DAILY, "pronta"), ("13:00", "14:00", "Entrevista de pesquisa", "pronta")],
    15: [("09:30", "09:45", DAILY, "pronta"), ("16:00", "16:45", "Conversa com parceiro", "erro")],
    16: [("09:30", "09:45", DAILY, "pronta"), ("14:00", "15:00", REV, "gravando"), ("16:00", "17:00", CLI, "entra"),
         ("17:30", "18:30", WORK, "zoom")],
    17: [("09:30", "09:45", DAILY, "entra"), ("11:00", "12:00", "Planejamento", "entra")],
    18: [("09:30", "09:45", DAILY, "entra"), ("15:00", "15:30", "Conversa individual", "nao")],
    21: [("09:30", "09:45", DAILY, "entra"), ("10:30", "11:30", "Comitê de produto", "entra"), ("14:00", "15:00", CLI, "entra")],
    22: [("09:30", "09:45", DAILY, "entra")],
    23: [("09:30", "09:45", DAILY, "entra"), ("16:00", "17:00", "Fechamento do mês", "entra")],
    24: [("09:30", "09:45", DAILY, "nao")], 25: [("09:30", "09:45", DAILY, "nao")],
    28: [("09:30", "09:45", DAILY, "entra")], 29: [("09:30", "09:45", DAILY, "entra"), ("11:00", "12:00", "Planejamento", "entra")],
    30: [("09:30", "09:45", DAILY, "entra")],
}
# tipo do chip -> (fundo, borda, texto, tracejado, ícone, legenda)
CHIP = {
    "entra": (C["primaria_suave"], C["primaria_borda"], C["texto"], None, "marca", "Ouvira entra"),
    "nao": ("#FFFFFF", C["borda_forte"], C["texto_sec"], None, "vazio", "Não entra"),
    "zoom": ("#FFFFFF", C["texto_mudo"], C["texto_sec"], "3 2", "info", "Sem suporte (Zoom)"),
    "espera": (C["aviso_bg"], C["aviso_bg"], C["aviso"], None, "relogio", "Entrando"),
    "processando": (C["primaria_suave"], C["primaria_borda"], C["primaria_escura"], None, "relogio", "Processando"),
    "vaga": (C["aviso_bg"], C["aviso_bg"], C["aviso"], None, "alerta", "Sem vaga"),
    "gravando": (C["primaria"], C["primaria"], "#FFFFFF", None, "ponto", "Gravando"),
    "pronta": (C["neutro_bg"], C["neutro_bg"], C["texto"], None, "check", "Gravada"),
    "erro": (C["erro_bg"], C["erro_bg"], C["erro"], None, "alerta", "Não gravou"),
}


# ------------------------------------------------------------ peças
def corta(s, tam, larg, peso=400):
    """Encurta com reticências, como o truncate do app."""
    larg /= FOLGA
    if LT(s, tam, peso) <= larg:
        return s
    while s and LT(s + "…", tam, peso) > larg:
        s = s[:-1]
    return s.rstrip() + "…"


def salvar(nome, partes, w=W, h=H):
    corpo = "\n".join(partes).replace("<text ", '<text font-variant-numeric="tabular-nums" ')
    # a casca compartilhada traz um nome; no mockup a conta é genérica
    for a, b in ((">Davi Matos<", ">Sua conta<"), ("davi@exemplo.com", "voce@empresa.com.br"), (">DM<", ">SC<")):
        corpo = corpo.replace(a, b)
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" viewBox="0 0 {w} {h}">\n'
           f'<rect id="fundo-pagina" width="{w}" height="{h}" fill="{C["fundo"]}"/>\n{corpo}\n</svg>\n')
    open(os.path.join(AQUI, nome + ".svg"), "w", encoding="utf-8").write(svg)
    print(nome, f"{w}x{h}", round(len(svg) / 1024), "KB")


def bt(x, y, label, kind="sec", h=32, icon=None, w=None, fim=False):
    """Botão com altura livre (44 no celular). fim=True alinha pela direita. Devolve (svg, largura)."""
    lw = LT(label, 13, 500) if label else 0
    w = w or round(lw + (28 if label else h) + (22 if icon and label else 0))
    x = x - w if fim else x
    fundo, borda, cor = {"pri": (C["primaria"], None, "#FFFFFF"), "sec": ("#FFFFFF", C["borda_forte"], C["texto"]),
                         "off": (C["desabilitado_bg"], None, C["texto_mudo"])}[kind]
    p = R(x + .5, y + .5, w - 1, h - 1, 6, fundo, borda)
    x1 = x + (w - lw - (22 if icon and label else 16 if icon else 0)) / 2
    if icon:
        p += I(icon, round(x1, 1), y + (h - 16) / 2, 16, cor)
        x1 += 22
    if label:
        p += T(round(x1, 1), y + h / 2 + 4.5, label, 13, 500, cor)
    return p, w


def par(x, y, texto, larg, tam=12, cor=None, peso=400):
    """Parágrafo quebrado; devolve (svg, altura)."""
    t, n = ar.linhas(x, y + tam, texto, larg / FOLGA, tam, cor, peso)
    return t, round(n * tam * 1.5)


def sinal(x, y, tipo, tam=10, cor=None):
    """Ícone do estado do robô: a forma muda junto com a cor."""
    forma = CHIP[tipo][4]
    cor = cor or CHIP[tipo][2]
    if forma == "marca":
        return ui.simbolo(x, y, tam)
    if forma == "vazio":
        return ui.circulo(x + tam / 2, y + tam / 2, tam / 2 - .8, "none", cor, 1.4) + \
            ui.caminho(f"M{x + tam * .25:.1f} {y + tam * .75:.1f}L{x + tam * .75:.1f} {y + tam * .25:.1f}", cor, 1.4)
    if forma == "ponto":
        return ui.circulo(x + tam / 2, y + tam / 2, tam / 2 - .7, "none", cor, 1.4) + ui.circulo(x + tam / 2, y + tam / 2, tam * .22, cor)
    return ui.icone(forma, x - 1, y - 1, tam + 2, C["sucesso"] if forma == "check" else cor, 1.6)


def chip(x, y, w, ev, marcado=False, h=33):
    """Reunião na grade: ícone do estado e horário em cima, título embaixo."""
    ini, fim, tit, tipo = ev
    bg, bd, fg, dash = CHIP[tipo][:4]
    p = R(x + .5, y + .5, w - 1, h - 1, 4, bg, C["primaria"] if marcado else bd, dash)
    if marcado:
        p = R(x - 1, y - 1, w + 2, h + 2, 5, C["primaria"]) + p
    p += sinal(x + 5, y + 5.5, tipo)
    p += T(x + 19, y + 14.5, ini, 11, 600, fg) + T(x + 6, y + 27.5, corta(tit, 11, w - 9), 11, 400, fg)
    return p


def chave(xr, cy, rotulo, on):
    """Rótulo + interruptor alinhados à direita, centrados em cy."""
    return ar.switch(xr - 36, cy - 10, on) + T(xr - 44, cy + 4.5, rotulo, 12, 500, C["texto_sec"], "end")


def legenda(x, y, tipos=("entra", "nao", "zoom", "gravando", "pronta", "erro"), passo=16, tam=12):
    p = []
    for t in tipos:
        rot = CHIP[t][5]
        cor = C["primaria"] if t == "gravando" else None
        p.append(sinal(x, y - 9, t, 10, cor) + T(x + 15, y, rot, tam, 400, C["texto_sec"]))
        x += 15 + LT(rot, tam) + passo
    return G(f"legenda-{tipos[0]}", *p)


# ------------------------------------------------------------ desktop: casca, barra, calendário
def base(modo="Mês", titulo="Dezembro de 2026"):
    pro.H = H
    p = [G("casca", *pro.casca(1))]
    p.append(G("cabecalho", TT(X0, 86, "Agenda", 22), T(X0 + 90, 85, "O Ouvira Notetaker entra nas suas reuniões do Meet e do Teams, "
                                                        "grava e entrega a transcrição e o resumo.", 13, 400, C["texto_mudo"])))
    y, b = 106, []
    b.append(bt(X0, y, "", icon="chevron_esq")[0] + bt(X0 + 36, y, "", icon="chevron")[0])
    s, w = bt(X0 + 76, y, "Hoje")
    b.append(s + T(X0 + 76 + w + 16, y + 22, titulo, 17, 600))
    s, w = bt(XF, y, "Enviar robô", icon="link", fim=True)
    b.append(s)
    b.append(segmentado(XF - w - 12 - 144, y, 144, 32, modo))
    p.append(G("barra-de-ferramentas", *b))
    p.append(faixa_ajustes())
    return p


def segmentado(x, y, w, h, modo):
    p = R(x, y, w, h, 6, C["neutro_bg"])
    for i, m in enumerate(("Mês", "Semana")):
        on = m == modo
        if on:
            p += R(x + 3 + i * (w - 6) / 2 + .5, y + 3.5, (w - 6) / 2 - 1, h - 7, 4, "#FFFFFF", C["borda_forte"])
        p += T(x + 3 + (i + .5) * (w - 6) / 2, y + h / 2 + 4.5, m, 13, 600 if on else 500, C["texto"] if on else C["texto_sec"], "middle")
    return G("mes-semana", p)


def faixa_ajustes(conectada=True):
    """Resumo compacto do que hoje ocupa dois cards: agenda, regra e e-mail do robô."""
    y, h = 826, 50
    p = [pro.card(X0, y, XF - X0, h)]
    x, cy = X0 + 16, y + 30
    if conectada:
        p.append(I("check", x, y + 17, 16, C["sucesso"]) + T(x + 22, cy, "Google Calendar conectado", 12, 500))
        x += 22 + LT("Google Calendar conectado", 12, 500) + 10
        s, w = bt(x, y + 11, "Atualizar agora", h=28)
    else:
        p.append(I("info", x, y + 17, 16) + T(x + 22, cy, "Nenhuma agenda conectada", 12, 500))
        w, s = LT("Nenhuma agenda conectada", 12, 500) + 22, ""
    p.append(s)
    x += w + 16
    p.append(R(x, y + 13, 1, 24, 0, C["borda"]) + T(x + 16, cy, "Entra sozinho:", 12, 400, C["texto_mudo"]) +
             T(x + 100, cy, "em todas com link", 12, 500))
    x += 100 + LT("em todas com link", 12, 500) + 16
    p.append(R(x, y + 13, 1, 24, 0, C["borda"]) + T(x + 16, cy, "E-mail do robô:", 12, 400, C["texto_mudo"]) +
             T(x + 106, cy, "robo@exemplo.com", 12, 500))
    p.append(bt(x + 106 + LT("robo@exemplo.com", 12, 500) + 10, y + 11, "Copiar", h=28)[0])
    p.append(bt(XF - 11, y + 11, "Ajustes da agenda", h=28, icon="engrenagem", fim=True)[0])
    return G("faixa-ajustes", *p)


def dias_grade():
    """35 casas de dezembro de 2026, de dom 29/11 a sáb 02/01: (dia, está em dezembro)."""
    return [(29, False), (30, False)] + [(d, True) for d in range(1, 32)] + [(1, False), (2, False)]


def calendario_mes(sel=HOJE, eventos=MES, serie=None, rodape=True):
    p = [pro.card(X0, CY, CALW, CH)]
    topo, lado = CY + 32, CALW / 7
    alt = 118
    for i, s in enumerate(SEMANA):
        p.append(T(X0 + (i + .5) * lado, CY + 21, s, 12, 600, C["texto_mudo"], "middle"))
    for n, (d, dez) in enumerate(dias_grade()):
        x, y = round(X0 + (n % 7) * lado, 1), topo + n // 7 * alt
        fora = not dez or d > LIDO_ATE
        q = [R(x + (.5 if n % 7 == 0 else 0), y, round(lado, 1) - (1 if n % 7 == 6 else 0), alt, 0,
               C["fundo"] if fora else "#FFFFFF", C["borda"])]
        if dez and d == sel:
            q.append(R(x + 1, y + 1, round(lado, 1) - 2, alt - 2, 4, C["ceu_2"], C["primaria"]))
        if dez and d == HOJE:
            q.append(ui.circulo(x + 16, y + 16, 11, C["primaria"]) + T(x + 16, y + 20.5, str(d), 12, 700, "#FFFFFF", "middle"))
            q.append(T(x + 32, y + 20.5, "Hoje", 11, 600, C["primaria_escura"]))
        else:
            q.append(T(x + 10, y + 20.5, str(d) + ("" if dez else " nov" if d > 20 else " jan"), 12, 600 if dez else 400,
                       C["texto"] if dez and not fora else C["texto_mudo"]))
        evs = eventos.get(d, []) if dez else []
        cabe = evs[:2]
        for k, ev in enumerate(cabe):
            q.append(chip(x + 5, y + 28 + k * 36, round(lado, 1) - 10, ev, marcado=serie == ev[2] and d >= HOJE + 1))
        if len(evs) > 2:
            q.append(T(x + 10, y + 111.5, f"+{len(evs) - 2} " + ("reunião" if len(evs) == 3 else "reuniões"), 11, 600, C["primaria_escura"]))
        p.append(G(f"dia-{n + 1:02d}", *q))
    if rodape:
        p.append(legenda(X0 + 14, CY + CH - 12, passo=13))
        p.append(T(X0 + CALW - 14, CY + CH - 12, "Agenda lida até 30 de dez", 12, 400, C["texto_mudo"], "end"))
    return G("calendario", *p)


# ------------------------------------------------------------ painel do dia (desktop e celular)
DIA = [  # início, fim, título, meta, status, chave, detalhe
    ("09:30", None, DAILY, "Google Meet", "CONCLUIDO", None, None, "Abrir reunião"),
    ("14:00", "15:00", REV, "Google Meet · você organiza", "GRAVANDO", True, None, "Tirar o robô"),
    ("16:00", "17:00", CLI, "Microsoft Teams · convidados de fora", "AGENDADO", True, None, "Tirar o robô"),
    ("17:30", "18:30", WORK, "Zoom · você organiza", None, None,
     "O robô ainda não entra no Zoom. Use a extensão do Chrome para gravar.", None),
]


def cartao_reuniao(x, y, w, ev, cel=False):
    """Reunião do dia: horário e selo, título, meta, chave "Ouvira entra" e ação. Devolve (svg, altura)."""
    ini, fim, tit, meta, status, entra, nota, acao = ev
    bh, p, yy = (44 if cel else 28), [], y + 12
    p.append(T(x + 14, yy + 14, f"{ini} – {fim}" if fim else ini, 12, 600, C["texto_sec"]))
    if status:
        p.append(ar.selo(x + w - 14, yy - 2, status, ancora_fim=True)[0])
    p.append(T(x + 14, yy + 36, corta(tit, 14, w - 56, 600), 14, 600) + I("chevron", x + w - 30, yy + 23, 16, C["texto_mudo"]))
    p.append(T(x + 14, yy + 54, meta, 12, 400, C["texto_mudo"]))
    yy += 62
    if nota:
        t, h = par(x + 14, yy, nota, w - 28, 12, C["texto_sec"])
        p.append(t)
        yy += h + 4
    if acao or entra is not None:
        cy = yy + 4 + bh / 2
        if acao == "Tirar o robô" or cel and acao:
            p.append(bt(x + 14, yy + 4, acao, h=bh)[0])
        elif acao:
            p.append(T(x + 14, cy + 4.5, acao, 13, 500, C["primaria_escura"]))
        if entra is not None:
            p.append(chave(x + w - 14, cy, "Ouvira entra", entra))
        yy += bh + 6
    h = yy + 8 - y
    return G("reuniao-" + ini.replace(":", ""), pro.card(x, y, w, h), *p), h


def painel(*partes, id="painel-do-dia"):
    return G(id, pro.card(PX, CY, PW, CH), *partes)


def painel_dia():
    p = [T(PX + 16, CY + 28, "Quarta, 16 de dezembro", 15, 600), T(PX + 16, CY + 47, "4 reuniões com link", 12, 400, C["texto_mudo"])]
    y = CY + 62
    for ev in DIA:
        s, h = cartao_reuniao(PX + 10, y, PW - 20, ev)
        p.append(s)
        y += h + 10
    p.append(par(PX + 16, CY + CH - 50, "Reuniões gravadas pelo robô também aparecem em Reuniões, com a origem “Robô”.", PW - 32)[0])
    return painel(*p)


def bloco_chave(x, y, w, titulo, texto, on, volta=None, rh=0):
    """Título + interruptor, explicação e o link "Voltar a...". rh = folga extra para o toque no celular."""
    p = [LN(x, y, w), T(x, y + 27 + rh / 2, titulo, 13, 600), ar.switch(x + w - 36, y + 12 + rh / 2, on),
         T(x + w - 44, y + 27 + rh / 2, "Sim" if on else "Não", 12, 500, C["texto_sec"], "end")]
    yy = y + 36 + rh
    t, h = par(x, yy, texto, w, 12)
    p.append(t)
    yy += h
    if volta:
        p.append(T(x, yy + 14 + rh / 2, volta, 12, 600, C["primaria_escura"]))
        yy += 18 + rh
    return "".join(p), yy + 12 - y


def detalhe(x, y, w, cel=False, serie=True):
    """Reunião aberta. serie=True: a Daily (série, você organiza); senão, reunião avulsa de outra pessoa."""
    rh, p = (20 if cel else 0), []
    if serie:
        tit, quando, meta = DAILY, "Quinta, 24 de dezembro · 09:30 – 09:45", "Google Meet · você organiza"
    else:
        tit, quando, meta = CLI, "Quarta, 16 de dezembro · 16:00 – 17:00", "Microsoft Teams · convidados de fora"
    p.append(T(x, y + 18, tit, 17, 600))
    if serie:
        lw = LT(tit, 17, 600) + 10
        p.append(R(x + lw, y + 3, 84, 20, 4, C["neutro_bg"]) + I("repete", x + lw + 6, y + 6, 14) + T(x + lw + 24, y + 17, "Dias úteis", 11, 500, C["texto_sec"]))
    p.append(T(x, y + 40, quando, 12, 500, C["texto_sec"]) + T(x, y + 58, meta, 12, 400, C["texto_mudo"]))
    bh = 44 if cel else 28
    y += 72
    if not serie:
        p.append(ar.selo(x, y + (bh - 22) / 2, "AGENDADO")[0] + bt(x + w, y, "Tirar o robô", h=bh, fim=True)[0])
        y += bh + 12
    if not serie:
        blocos = [("Ouvira entra", "Escolha feita só nesta reunião.", True, "Voltar à regra geral")]
    else:
        blocos = [("Ouvira entra nesta data", "Escolha feita só nesta data. Ela vence a da série.", False, "Voltar à escolha da série"),
                  ("Ouvira entra na série toda", "Escolha feita para a série toda, inclusive as datas que ainda vão chegar.", True, "Voltar à regra geral"),
                  ("Robô no convite", "Ele entra direto, sem ninguém precisar admitir. Os convidados não recebem aviso.", False, None)]
    for b in blocos:
        s, h = bloco_chave(x, y, w, *b, rh=rh)
        p.append(s)
        y += h
    if not serie:
        t, h = par(x, y + 12, "O robô entra cerca de 1 minuto antes, avisa no chat que está gravando e espera o anfitrião admitir.", w)
        return "".join(p) + LN(x, y, w) + t, y + h + 12
    p.append(LN(x, y, w) + T(x, y + 24, "Próximas datas", 13, 600))
    y += 34
    lh = 48 if cel else 30
    for dia, on, so in (("qui, 17 de dez", True, ""), ("sex, 18 de dez", True, ""), ("seg, 21 de dez", True, ""),
                        ("qui, 24 de dez", False, "só nesta data"), ("sex, 25 de dez", False, "só nesta data")):
        cy = y + lh / 2
        p.append(T(x, cy + 4.5, dia, 12, 500))
        if so:
            p.append(T(x + 92, cy + 4.5, so, 12, 400, C["texto_mudo"]))
        p.append(chave(x + w, cy, "Entra" if on else "Não entra", on))
        y += lh
    p.append(T(x, y + (30 if cel else 18), "Ver as 10 datas", 12, 600, C["primaria_escura"]))
    return "".join(p), y + (44 if cel else 24)


def painel_detalhe(serie=True):
    volta = "Quinta, 24 de dezembro" if serie else "Quarta, 16 de dezembro"
    p = [I("chevron_esq", PX + 12, CY + 14, 16) + T(PX + 34, CY + 26.5, volta, 12, 500, C["texto_sec"]), LN(PX + 1, CY + 42, PW - 2)]
    p.append(detalhe(PX + 16, CY + 54, PW - 32, serie=serie)[0])
    return painel(*p, id="reuniao-aberta")


# ------------------------------------------------------------ semana
def calendario_semana():
    p = [pro.card(X0, CY, CALW, CH)]
    eixo, topo, hh, h0 = 48, CY + 50, 52, 8
    lado = (CALW - eixo) / 7
    p.append(R(X0 + eixo + 3 * lado, CY + 1, lado, topo - CY + 11 * hh - 1, 0, C["ceu_2"]))
    for i in range(12):
        y = topo + i * hh
        p.append(LN(X0 + 1, y, CALW - 2))
        if i < 11:
            p.append(T(X0 + eixo - 8, y + 15, f"{h0 + i:02d}:00", 11, 400, C["texto_mudo"], "end"))
    for i, s in enumerate(SEMANA):
        d, x = 13 + i, X0 + eixo + i * lado
        p.append(R(round(x, 1), CY + 1, 1, topo - CY + 11 * hh - 1, 0, C["borda"]))
        cx, hoje = x + lado / 2, d == HOJE
        p.append(T(cx - 14, CY + 31, s, 12, 600, C["primaria_escura"] if hoje else C["texto_mudo"], "middle"))
        if hoje:
            p.append(ui.circulo(cx + 14, CY + 26.5, 12, C["primaria"]))
        p.append(T(cx + 14, CY + 31.5, str(d), 14, 700 if hoje else 600, "#FFFFFF" if hoje else C["texto"], "middle"))
        if hoje:  # agora, 14:20: a linha passa por trás das reuniões para não riscar o texto
            y = topo + (14 + 20 / 60 - h0) * hh
            p.append(G("agora", R(x, y - 1, lado, 2, 0, C["texto"]), ui.circulo(x, y, 4, C["texto"])))
        for ini, fim, tit, tipo in MES.get(d, []):
            a, b = (int(t[:2]) + int(t[3:]) / 60 - h0 for t in (ini, fim))
            bx, by, bw, alt = round(x + 4, 1), topo + a * hh + 1, round(lado - 8, 1), max(33, (b - a) * hh - 2)
            aberta = d == HOJE and tit == CLI
            if alt < 40:
                q = chip(bx, by, bw, (ini, fim, tit, tipo), aberta)
            else:
                bg, bd, fg, dash = CHIP[tipo][:4]
                q = R(bx - 1, by - 1, bw + 2, alt + 2, 5, C["primaria"]) if aberta else ""
                q += R(bx + .5, by + .5, bw - 1, alt - 1, 4, bg, bd, dash) + sinal(bx + 5, by + 6, tipo) + T(bx + 19, by + 15, ini, 11, 600, fg)
                ls = ui.quebrar(tit, 11, (bw - 12) / FOLGA, 500)[:2]
                q += ui.txt(bx + 6, by + 29, "\n".join(ls), 11, 500, fg, lh=1.25)
            p.append(G(f"reuniao-{d}-{ini.replace(':', '')}", q))
    p.append(R(X0 + 1, topo + 11 * hh, CALW - 2, CH - 50 - 11 * hh - 1, 8, "#FFFFFF") + LN(X0 + 1, topo + 11 * hh, CALW - 2))
    p.append(legenda(X0 + 14, CY + CH - 12, passo=13) + T(X0 + CALW - 14, CY + CH - 12, "Agenda lida até 30 de dez", 12, 400, C["texto_mudo"], "end"))
    return G("calendario-semana", *p)


# ------------------------------------------------------------ ajustes e enviar robô
def ajustes(x, y, w, cel=False):
    """Agendas conectadas, regra e e-mail do robô: tudo o que hoje fica em dois cards. Devolve (svg, y final)."""
    bh, p = (44 if cel else 28), []
    p.append(T(x, y + 14, "Agendas conectadas", 14, 600) + bt(x + w, y - (14 if cel else 6), "Atualizar agora", h=bh, icon="atualizar", fim=True)[0])
    y += 34
    t, h = par(x, y, "O Ouvira lê os eventos e só muda um convite quando você pede. O acesso fica cifrado e você pode desconectar quando quiser.", w)
    p.append(t)
    y += h + 8
    p.append(LN(x, y, w) + T(x, y + 24, "Google Calendar", 13, 600) + T(x, y + 42, "Conectada · voce@empresa.com.br", 12, 400, C["texto_mudo"]))
    p.append(bt(x + w, y + 12, "Desconectar", h=bh, fim=True)[0])
    y += 60 if not cel else 68
    p.append(LN(x, y, w) + T(x, y + 24, "Outlook", 13, 600) + T(x, y + 42, "Não conectada", 12, 400, C["texto_mudo"]) +
             bt(x + w, y + 12, "Conectar", "pri", h=bh, fim=True)[0])
    y += 68
    p.append(LN(x, y, w))
    p.append(T(x, y + 28, "Quando o robô entra sozinho", 14, 600))
    y += 40
    for rid, rot, dica in ar.REGRAS:
        on = rid == "TODAS"
        ls = ui.quebrar(dica, 12, (w - 44) / FOLGA)
        rh = 34 + 17 * len(ls)
        if on:
            p.append(R(x - 8, y, w + 16, rh, 6, C["primaria_suave"]))
        p.append(ar.radio(x, y + 9, on) + T(x + 28, y + 21, rot, 13, 500) + ui.txt(x + 28, y + 38, "\n".join(ls), 12, 400, C["texto_sec"] if on else C["texto_mudo"], lh=1.4))
        y += rh + 2
    t, h = par(x, y + 8, "O robô entra cerca de 1 minuto antes, como convidado, e espera o anfitrião admitir. Ele avisa no chat que está gravando e "
               "qualquer pessoa pode mandá-lo embora digitando /sair-ouvira: ele sai e apaga tudo. Até 2 robôs entram ao mesmo tempo; "
               "se todos estiverem ocupados, você recebe um aviso e pode usar a extensão.", w)
    p.append(t)
    y += h + 20
    p.append(LN(x, y, w) + T(x, y + 26, "Para o robô entrar sem esperar", 14, 600))
    t, h = par(x, y + 36, "Nas reuniões que você organiza, adicione este e-mail como convidado. Assim o robô entra direto, sem ninguém precisar "
               "admitir. Sem ele no convite, o robô pede para entrar, como sempre.", w)
    p.append(t)
    y += 36 + h + 10
    cw = round(LT("robo@exemplo.com", 13) + 24)
    p.append(R(x, y, cw, bh, 6, C["fundo"], C["borda"]) + T(x + 12, y + bh / 2 + 4.5, "robo@exemplo.com", 13, 400, C["texto_sec"]) +
             bt(x + cw + 8, y, "Copiar", h=bh)[0])
    return G("ajustes-da-agenda", *p), y + bh + 20


def enviar(x, y, w, cel=False):
    """Formulário "Enviar robô agora": link, e-mails dos participantes e envio. Devolve (svg, y final)."""
    bh, p = (44 if cel else 36), []
    p.append(T(x, y + 13, "Link da reunião", 13, 600))
    t, h = par(x, y + 20, "Google Meet ou Microsoft Teams que já está acontecendo ou vai começar.", w)
    y += 28 + h
    p.append(t + R(x + .5, y + .5, w - 1, bh - 1, 6, "#FFFFFF", C["primaria"]) + T(x + 12, y + bh / 2 + 5, "https://meet.google.com/abc-defg-hij", 14))
    y += bh + 20
    p.append(T(x, y + 13, "E-mails dos participantes", 13, 600) + T(x + LT("E-mails dos participantes", 13, 600) + 8, y + 13, "(opcional)", 13, 400, C["texto_mudo"]))
    p.append(R(x + .5, y + 22.5, w - 1, 63, 6, "#FFFFFF", C["borda_forte"]) + T(x + 12, y + 45, "time@exemplo.com, cliente@exemplo.com", 14))
    t, h = par(x, y + 94, "Separe por vírgula ou linha. Depois da reunião, quem está nesta lista e o robô viu na chamada recebe a transcrição por "
               "e-mail. Quem não entrar na reunião não recebe.", w)
    p.append(t)
    y += 94 + h + 18
    if cel:
        p.append(bt(x, y, "Enviar robô", "pri", h=44, w=w)[0])
    else:
        s, bw = bt(x + w, y, "Enviar robô", "pri", h=36, fim=True)
        p.append(s + bt(x + w - bw - 8, y, "Cancelar", h=36, fim=True)[0])
    return "".join(p), y + bh


def veu(w=W, h=H):
    return ui.scrim(0, 0, w, h, id="veu")


# ------------------------------------------------------------ telas desktop
def tela_mes():
    return base() + [calendario_mes(), painel_dia()]


def tela_serie():
    return base() + [calendario_mes(sel=24, serie=DAILY), painel_detalhe()]


def tela_semana():
    return base("Semana", "13 a 19 de dezembro de 2026") + [calendario_semana(), painel_detalhe(serie=False)]


def tela_ajustes():
    x, w = W - 460, 460
    corpo, _ = ajustes(x + 24, 80, w - 48)
    return tela_mes() + [veu(), G("gaveta", R(x, 0, w, H, 0, "#FFFFFF"), T(x + 24, 38, "Ajustes da agenda", 17, 600),
                                  I("x", W - 44, 22, 20), LN(x, 59, w), corpo)]


def tela_enviar():
    w = 520
    x, y = (W - w) / 2, 220
    corpo, yf = enviar(x + 24, y + 80, w - 48)
    return tela_mes() + [veu(), G("enviar-robo", R(x, y, w, yf + 24 - y, 12, "#FFFFFF"), T(x + 24, y + 38, "Enviar robô agora", 17, 600),
                                  I("x", x + w - 44, y + 22, 20), LN(x, y + 60, w), corpo)]


def conectar(x, y, w, cel=False):
    """Cartão "Conecte sua agenda" sobre a grade vazia. Devolve (svg, altura)."""
    bh, pad = (44 if cel else 32), 24
    p = [I("calendario", x + pad, y + 24, 24, C["primaria"]) + T(x + pad + 34, y + 42, "Conecte sua agenda", 17, 600)]
    t, h = par(x + pad, y + 60, "O Ouvira passa a ver suas reuniões com link e o robô entra sozinho, de acordo com a regra.", w - 2 * pad, 13, C["texto_sec"])
    p.append(t)
    yy = y + 60 + h + 12
    for nome in ("Google Calendar", "Outlook"):
        p.append(LN(x + pad, yy, w - 2 * pad) + T(x + pad, yy + 10 + bh / 2 + 4.5, nome, 13, 600) + bt(x + w - pad, yy + 10, "Conectar", "pri", h=bh, fim=True)[0])
        yy += bh + 20
    p.append(LN(x + pad, yy, w - 2 * pad))
    t, h = par(x + pad, yy + 12, "Ao conectar o Google Agenda, o Google pode avisar que não verificou o app. A verificação do Ouvira está em andamento. "
               "Para seguir, clique em Avançado e depois em Acessar ouvira.app.", w - 2 * pad)
    p.append(t)
    h = yy + 12 + h + 20 - y
    return G("conecte-sua-agenda", R(x + .5, y + .5, w - 1, h - 1, 12, "#FFFFFF", C["borda_forte"]), *p), h


def painel_vazio(titulo, texto, acao=True):
    p = [T(PX + 16, CY + 28, "Quarta, 16 de dezembro", 15, 600), LN(PX + 1, CY + 46, PW - 2), T(PX + 16, CY + 78, titulo, 14, 600)]
    t, h = par(PX + 16, CY + 88, texto, PW - 32, 13, C["texto_sec"])
    p.append(t)
    if acao:
        p.append(bt(PX + 16, CY + 88 + h + 14, "Enviar robô", icon="link")[0])
    return painel(*p)


def tela_sem_agenda():
    p = base()[:-1] + [faixa_ajustes(False), calendario_mes(eventos={}, rodape=False)]
    p.append(conectar(X0 + (CALW - 440) / 2, CY + 150, 440)[0])
    return p + [painel_vazio("Sem agenda conectada", "Você ainda pode mandar o robô para uma reunião do Meet ou do Teams: é só colar o link.")]


def tela_sem_reunioes():
    p = base() + [calendario_mes(eventos={})]
    w, x, y = 440, X0 + (CALW - 440) / 2, CY + 400
    t, h = par(x + 24, y + 48, "Quando houver uma reunião do Meet ou do Teams, ela aparece aqui e o robô entra sozinho, de acordo com a regra.", w - 48, 13, C["texto_sec"])
    p.append(G("sem-reunioes", R(x + .5, y + .5, w - 1, 48 + h + 19, 12, "#FFFFFF", C["borda_forte"]),
               T(x + 24, y + 36, "Nenhuma reunião com link nos próximos dias", 15, 600), t))
    return p + [painel_vazio("Nenhuma reunião neste dia", "Vai entrar em uma que não está na agenda? Cole o link e mande o robô. Quando ele entrar, o andamento aparece aqui.")]


def aviso(x, y, w, texto, tom, acao=None):
    fg, bg = {"ok": ("sucesso", "sucesso_bg"), "warn": ("aviso", "aviso_bg"), "err": ("erro", "erro_bg"), "info": ("primaria_escura", "info_bg")}[tom]
    ls = ui.quebrar(texto, 13, (w - 58 - (LT(acao, 13, 500) + 40 if acao else 0)) / FOLGA)
    h = max(44, 24 + 20 * len(ls))
    p = R(x, y, w, h, 6, C[bg]) + I("check" if tom == "ok" else "info" if tom == "info" else "alerta", x + 14, y + h / 2 - 8, 16, C[fg])
    p += ui.txt(x + 40, y + h / 2 + 4.5 - (len(ls) - 1) * 10, "\n".join(ls), 13, 400, C["texto"], lh=20 / 13)
    if acao:
        p += bt(x + w - 10, y + h / 2 - 14, acao, "pri", h=28, fim=True)[0]
    return p, h


ESTADOS = [("AGENDADO", "entra"), ("ENTRANDO", "espera"), ("SALA_DE_ESPERA", "espera"), ("GRAVANDO", "gravando"), ("PROCESSANDO", "processando"),
           ("CONCLUIDO", "pronta"), ("NAO_ADMITIDO", "erro"), ("REMOVIDO", "nao"), ("OPT_OUT", "nao"), ("CANCELADO", "nao"), ("LIMITE", "vaga"), ("ERRO", "erro")]


def tela_estados():
    p = [R(0, 0, W, 1000, 0, C["fundo"]), TT(80, 92, "Agenda em calendário: estados", 22)]
    x, w = 80, 400
    p.append(T(x, 136, "Robô no calendário e no painel", 14, 600) + pro.card(x, 152, w, 12 * 36 + 16))
    for i, (st, tipo) in enumerate(ESTADOS):
        y = 160 + i * 36
        p.append(chip(x + 16, y + 1.5, 140, ("10:00", "", "Reunião", tipo)) + ar.selo(x + 200, y + 7, st)[0])
    p.append(T(x, 640, "Carregando", 14, 600) + pro.card(x, 656, w, 132))
    for i in range(4):
        for j in range(2):
            p.append(R(x + 16 + i * 94, 672 + j * 54, 86, 46, 4, C["neutro_bg"]))
    p.append(T(x, 824, "Falta a permissão de mudar convidados", 14, 600) + pro.card(x, 840, w, 132) + T(x + 16, 866, "Google Calendar", 13, 600) +
             T(x + 16, 884, "Conectada · voce@empresa.com.br", 12, 400, C["texto_mudo"]))
    p.append(par(x + 16, 890, "Para pôr o robô no convite das suas reuniões, conecte de novo e aceite a permissão de mudar convidados.", w - 32, cor=C["texto_sec"])[0])
    s, bw = bt(x + 16, 934, "Dar permissão", "pri", h=28)
    p.append(s + bt(x + 24 + bw, 934, "Desconectar", h=28)[0])
    x, w = 520, 400
    p.append(T(x, 136, "Avisos acima do calendário", 14, 600))
    y = 152
    for a in (("Google Calendar conectado. Suas próximas reuniões já aparecem no calendário.", "ok"),
              ("A conexão com o Outlook foi cancelada. Nada foi conectado; você pode tentar de novo.", "warn"),
              ("Não foi possível conectar o Outlook agora. Tente de novo; se continuar, fale com o suporte.", "err"),
              ("O acesso ao Google Calendar expirou. Conecte de novo.", "warn", "Reconectar"),
              ("Você estava nas boas-vindas. Quer continuar de onde parou?", "info", "Continuar"),
              ("Não foi possível carregar as reuniões da agenda.", "err"), ("Não foi possível carregar as agendas.", "err"),
              ("Não foi possível carregar os robôs recentes.", "err")):
        s, h = aviso(x, y, w, *a)
        p.append(s)
        y += h + 10
    p.append(T(x, y + 24, "Erros em “Enviar robô agora”", 14, 600))
    y += 40
    s, h = aviso(x, y, w, "Não foi possível enviar o robô agora. Confira o link e tente de novo.", "err")
    p.append(s)
    y += h + 10
    p.append(T(x, y + 24, "Agenda não disponível", 14, 600) + pro.card(x, y + 40, w, 60) + T(x + 16, y + 65, "Outlook", 13, 600) +
             T(x + 16, y + 83, "Ainda não disponível neste servidor", 12, 400, C["texto_mudo"]))
    x, w = 960, 400
    p.append(T(x, 136, "Reuniões no painel do dia", 14, 600))
    y = 152
    for ev in (("11:00", None, "Conversa com fornecedor", "Google Meet · enviado por você", "NAO_ADMITIDO", None,
                "Ninguém admitiu o Ouvira Notetaker a tempo. Peça ao anfitrião para admitir o robô ou use a extensão nesta reunião.", None),
               ("15:00", "15:30", "Conversa individual", "Google Meet · você organiza", None, False, None, None),
               ("14:15", None, "Reunião no Google Meet", "Google Meet · enviado por você", "SALA_DE_ESPERA", None, None, "Tirar o robô")):
        s, h = cartao_reuniao(x, y, w, ev)
        p.append(s)
        y += h + 10
    p.append(T(x, y + 24, "Confirmações", 14, 600))
    y += 40
    for msg, ok in (("Robô a caminho. O anfitrião precisa admitir.", 1), ("Robô retirado desta reunião", 1), ("Regra salva", 1),
                    ("Robô adicionado ao convite. Ninguém foi avisado.", 1), ("E-mail do robô copiado.", 1),
                    ("Não foi possível mudar esta reunião agora.", 0)):
        p.append(R(x, y, round(LT(msg, 13, 500) + 54), 38, 8, C["escuro"]) + I("check" if ok else "alerta", x + 14, y + 11, 16, C["sucesso_bg"] if ok else C["erro_bg"]) +
                 T(x + 38, y + 23.5, msg, 13, 500, "#FFFFFF"))
        y += 46
    return p


# ------------------------------------------------------------ celular (390)
MW, MX, MI = 390, 12, 366


def topo_cel():
    b, _ = bt(MW - 12, 4, "Gravar", "pri", h=44, icon="microfone", fim=True)
    return G("topo", R(0, 0, MW, 52, 0, "#FFFFFF"), LN(0, 51, MW), I("menu", 22, 16, 20), I("sino", MW - 146, 17, 18), b)


def cel_topo_agenda():
    p = [topo_cel(), TT(16, 90, "Agenda", 22)]
    p.append(bt(MW - 12, 62, "", h=44, icon="engrenagem", fim=True)[0] + bt(MW - 64, 62, "Enviar robô", h=44, icon="link", fim=True)[0])
    p.append(bt(MX, 116, "", h=44, icon="chevron_esq")[0] + bt(MX + 50, 116, "", h=44, icon="chevron")[0])
    p.append(T(MX + 106, 143, "Dezembro de 2026", 16, 600) + bt(MW - 12, 116, "Hoje", h=44, fim=True)[0])
    return p


def grade_cel(y, eventos=MES, sel=HOJE):
    lado, alt = MI / 7, 50
    p = [pro.card(MX, y, MI, 30 + 5 * alt + 4)]
    for i, s in enumerate(SEMANA):
        p.append(T(MX + (i + .5) * lado, y + 20, s, 12, 600, C["texto_mudo"], "middle"))
    for n, (d, dez) in enumerate(dias_grade()):
        x, yy = MX + (n % 7) * lado, y + 30 + n // 7 * alt
        fora = not dez or d > LIDO_ATE
        q = [LN(x + (1 if n % 7 == 0 else 0), yy, lado - (1 if n % 7 in (0, 6) else 0))]
        if n % 7:
            q.append(R(round(x, 1), yy, 1, alt, 0, C["borda"]))
        cor = C["texto_mudo"] if fora else C["texto"]
        if dez and d == sel:
            q.append(R(round(x + 1.5, 1), yy + 1.5, round(lado - 2, 1), alt - 2, 4, C["ceu_2"], C["primaria"]))
        if dez and d == HOJE:
            q.append(ui.circulo(x + lado / 2, yy + 18, 13, C["primaria"]))
            cor = "#FFFFFF"
        q.append(T(x + lado / 2, yy + 23, str(d), 14, 600 if dez else 400, cor, "middle"))
        evs = eventos.get(d, []) if dez else []
        ts = [e[3] for e in evs][:3 if len(evs) < 4 else 2]
        x1 = x + lado / 2 - (len(ts) * 11 - 3 + (17 if len(evs) > 3 else 0)) / 2
        for k, t in enumerate(ts):
            q.append(sinal(round(x1 + k * 11, 1), yy + 36, t, 8, C["primaria"] if t == "gravando" else None))
        if len(evs) > 3:
            q.append(T(round(x1 + 23, 1), yy + 44, f"+{len(evs) - 2}", 11, 600, C["texto_sec"]))
        p.append(G(f"dia-{n + 1:02d}", *q))
    return G("calendario", *p), 30 + 5 * alt + 4


def cel_mes():
    p = cel_topo_agenda()
    s, h = grade_cel(172)
    y = 172 + h + 20
    p += [s, legenda(MX + 4, y, ("entra", "nao", "zoom")),
          legenda(MX + 4, y + 20, ("gravando", "pronta", "erro"))]
    y += 38
    p.append(T(16, y + 20, "Quarta, 16 de dezembro", 16, 600) + T(16, y + 40, "4 reuniões com link", 12, 400, C["texto_mudo"]))
    y += 52
    for ev in DIA:
        s, h = cartao_reuniao(MX, y, MI, ev, cel=True)
        p.append(s)
        y += h + 10
    return p, y + 14


def cel_pagina(titulo, corpo, yf):
    """Tela cheia no celular: voltar (44 px), título e conteúdo."""
    return [R(0, 0, MW, yf, 0, "#FFFFFF"), I("chevron_esq", 14, 16, 20), T(48, 32, titulo, 16, 600), LN(0, 51, MW), corpo], yf


def cel_serie():
    s, y = detalhe(16, 68, MW - 32, cel=True)
    return cel_pagina("Quinta, 24 de dezembro", s, round(y + 20))


def cel_ajustes():
    s, y = ajustes(16, 82, MW - 32, cel=True)
    return cel_pagina("Ajustes da agenda", s, y)


def cel_enviar():
    s, y = enviar(16, 72, MW - 32, cel=True)
    return cel_pagina("Enviar robô agora", s, max(844, y + 24))


def cel_sem_agenda():
    p = cel_topo_agenda()
    s, h = grade_cel(172, {})
    c, hc = conectar(MX, 172 + h + 14, MI, cel=True)
    return p + [s, c], 172 + h + 14 + hc + 24


TELAS = [("01-mes", tela_mes), ("02-mes-serie-aberta", tela_serie), ("03-semana", tela_semana), ("04-ajustes-da-agenda", tela_ajustes),
         ("05-enviar-robo", tela_enviar), ("06-sem-agenda", tela_sem_agenda), ("07-sem-reunioes", tela_sem_reunioes), ("08-estados", tela_estados)]
CEL = [("09-celular-mes", cel_mes), ("10-celular-serie-aberta", cel_serie), ("11-celular-sem-agenda", cel_sem_agenda),
       ("12-celular-ajustes", cel_ajustes), ("13-celular-enviar-robo", cel_enviar)]

if __name__ == "__main__":
    for nome, fn in TELAS:
        salvar(nome, fn(), h=1000 if fn is tela_estados else H)
    for nome, fn in CEL:
        partes, h = fn()
        salvar(nome, partes, MW, round(h))
