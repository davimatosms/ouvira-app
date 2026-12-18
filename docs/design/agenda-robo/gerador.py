"""Agenda e robô de reunião (Ouvira Notetaker), no estilo profissional do app web (página 12).

Telas desktop (1440 de largura), tiradas de web/components/app/AgendaView.tsx:
  01  agenda conectada: regra geral, reuniões da semana (com escolha só nesta reunião e Zoom) e robôs recentes
  02  sem agenda conectada: os dois "Conectar" e os estados vazios
  03  robô enviado agora: link colado, robô aguardando admissão com "Tirar o robô" e o aviso de sucesso
  04  estados do robô: os 12 selos de status e os avisos de erro do "Enviar robô"
  06  robô no convite pelo Ouvira (#472): "Dar permissão" na agenda e a chave "No convite" nas reuniões que você organiza

Reaproveita os helpers de docs/design/app-web-pro/gerador.py. O menu lateral segue o do app
(web/components/app/Shell.tsx), com Agenda e Planos.

Uso: python3 -I docs/design/agenda-robo/gerador.py
Depois: python3 -I docs/design/combinar.py docs/design/agenda-robo "18 · Agenda e robô"
Só usa a Paleta D (trilho do switch desligado = borda_forte, o --color-track do app).
"""
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.normpath(os.path.join(AQUI, "..", "app-web-pro")))
import gerador as pro  # noqa: E402

ui = pro.ui
C = ui.COR
T, TT, R, I, LN, btn = pro.T, pro.TT, pro.R, pro.I, pro.LN, pro.btn
W, SB = 1440, pro.SB
X0, CW = SB + 28, 900

# ícones do menu do app que o kit ainda não tem (traços de 24 px, como os de ui.py)
ui._ICONES.setdefault("calendario", "M5 5h14v15H5z M5 10h14 M9 3v4 M15 3v4")
ui._ICONES.setdefault("cartao", "M3 6h18v12H3z M3 10h18 M7 15h4")
pro.MENU = [("lista", "Reuniões"), ("calendario", "Agenda"), ("tarefas", "Tarefas"), ("balao", "Perguntar"),
            ("cartao", "Planos"), ("usuario", "Conta e uso")]

SUB = "O Ouvira Notetaker entra nas suas reuniões do Meet e do Teams, grava e entrega a transcrição e o resumo, sem você apertar nada."

# selos do robô (BOT_LABEL em AgendaView.tsx): rótulo, cor do texto, fundo
NEU, AVI, AZU, OK, ERR = ((C["texto_sec"], C["neutro_bg"]), (C["aviso"], C["aviso_bg"]),
                          (C["primaria_escura"], C["primaria_suave"]), (C["sucesso"], C["sucesso_bg"]), (C["erro"], C["erro_bg"]))
SELO = {
    "AGENDADO": ("Agendado", NEU), "ENTRANDO": ("Entrando", AVI), "SALA_DE_ESPERA": ("Aguardando admissão", AVI),
    "GRAVANDO": ("Gravando", AZU), "PROCESSANDO": ("Processando", AZU), "CONCLUIDO": ("Pronta", OK),
    "NAO_ADMITIDO": ("Não admitido", ERR), "REMOVIDO": ("Removido da chamada", NEU), "OPT_OUT": ("Saiu a pedido", NEU),
    "CANCELADO": ("Cancelado", NEU), "LIMITE": ("Sem vaga", AVI), "ERRO": ("Erro", ERR),
}

REGRAS = [
    ("TODAS", "Em todas as reuniões com link", "Meet e Teams da sua agenda, organizadas por você ou não."),
    ("ORGANIZO", "Só nas que eu organizo", "Reuniões em que você é a pessoa organizadora."),
    ("EXTERNOS", "Só com convidados de fora da empresa", "Clientes, fornecedores e candidatos; reuniões internas ficam de fora."),
    ("NENHUMA", "Em nenhuma (eu mando o robô na hora)", "O robô só entra onde você ligar “Ouvira entra” ou colar o link."),
]


# ------------------------------------------------------------ peças
def em(x, y, b):
    return f'<g transform="translate({x} {y})">{b}</g>'


def salvar(nome, partes, h):
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{h}" viewBox="0 0 {W} {h}">\n'
           f'<rect id="fundo-pagina" width="{W}" height="{h}" fill="{C["fundo"]}"/>\n'
           + "\n".join(partes).replace("<text ", '<text font-variant-numeric="tabular-nums" ') + "\n</svg>\n")
    open(os.path.join(AQUI, nome), "w", encoding="utf-8").write(svg)
    print(nome, round(len(svg) / 1024), "KB")


def linhas(x, y, texto, larg, tam=12, cor=None, peso=400):
    ls = ui.quebrar(texto, tam, larg, peso)
    return ui.txt(x, y, "\n".join(ls), tam, peso, cor or C["texto_mudo"], lh=1.5), len(ls)


def selo(x, y, status, ancora_fim=False):
    label, (fg, bg) = SELO[status]
    w = round(ui.larg_texto(label, 12, 500) + 30)
    if ancora_fim:
        x -= w
    return R(x, y, w, 22, 4, bg) + ui.circulo(x + 13, y + 11, 3, fg) + T(x + 21, y + 15.5, label, 12, 500, fg), w


def switch(x, y, on):
    return R(x, y, 36, 20, 10, C["primaria"] if on else C["borda_forte"]) + ui.circulo(x + (26.5 if on else 10), y + 10, 7, "#FFFFFF")


def radio(x, y, on):
    if on:
        return ui.circulo(x + 8, y + 8, 7.5, C["primaria"]) + ui.circulo(x + 8, y + 8, 3, "#FFFFFF")
    return ui.circulo(x + 8, y + 8, 7.5, "#FFFFFF", C["borda_forte"])


def botao_sm(x, y, label, kind="sec", fim=True):
    b, w = btn(0, 0, label, kind, h=28)
    return em(x - w if fim else x, y, b), w


def cartao(y, h):
    return R(X0 + .5, y + .5, CW - 1, h - 1, 8, "#FFFFFF", C["borda"])


def cabeca(y, titulo, acao=None):
    """Cabeçalho do card (título 14 + linha). Devolve partes e a altura usada."""
    h = 52 if acao else 45
    p = [T(X0 + 20, y + h / 2 + 5, titulo, 14, 600), LN(X0 + 1, y + h - 1, CW - 2)]
    if acao:
        p.append(botao_sm(X0 + CW - 20, y + 12, acao)[0])
    return p, h


def toast(texto, h):
    tw = round(ui.larg_texto(texto, 13, 500) + 52)
    return (R(W - 24 - tw, h - 64, tw, 40, 8, C["escuro"]) + I("check", W - 24 - tw + 14, h - 52, 16, C["sucesso_bg"]) +
            T(W - 24 - tw + 38, h - 39.5, texto, 13, 500, "#FFFFFF"))


def aviso_erro(x, y, w, texto):
    t, n = linhas(x + 14, y + 22, texto, w - 28, 13, C["erro"])
    h = 20 + n * 19.5
    return R(x + .5, y + .5, w - 1, h - 1, 6, C["erro_bg"], C["erro"]) + t, h


# ------------------------------------------------------------ cards
def card_agendas(y, conectada, permissao=False):
    p, hh = cabeca(y, "Agendas conectadas", "Atualizar agora" if conectada else None)
    t, n0 = linhas(X0 + 20, y + hh + 30, "O Ouvira lê os eventos e só muda um convite quando você pede: põe o robô como convidado nas "
                  "reuniões que você organiza. O acesso fica cifrado e você pode desconectar quando quiser.", CW - 40)
    p.append(t)
    extra = (n0 - 1) * 18
    yy = y + hh + 46 + extra
    if not conectada:  # enquanto o Google não verifica o app (#346)
        t, n = linhas(X0 + 20, y + hh + 50 + extra, "Ao conectar o Google Agenda, o Google pode avisar que não verificou o app. A verificação do "
                      "Ouvira está em andamento. Para seguir, clique em Avançado e depois em Acessar ouvira.app.", CW - 40)
        p.append(t)
        yy += n * 18 + 4
    agendas = [("Google Calendar", "Conectada · voce@empresa.com.br" if conectada else "Não conectada", conectada),
               ("Outlook", "Não conectada", False)]
    for i, (nome, est, on) in enumerate(agendas):
        if i:
            p.append(LN(X0 + 20, yy, CW - 40))
        p.append(T(X0 + 20, yy + 28, nome, 13, 500) + T(X0 + 20, yy + 46, est, 12, 400, C["texto_mudo"]))
        b, bw = botao_sm(X0 + CW - 20, yy + 18, "Desconectar" if on else "Conectar", "sec" if on else "pri")
        p.append(b)
        if on and permissao:  # #472: falta a permissão de mudar convidados
            p.append(botao_sm(X0 + CW - 20 - bw - 8, yy + 18, "Dar permissão", "pri")[0])
            p.append(T(X0 + 20, yy + 64, "Para pôr o robô no convite das suas reuniões, conecte de novo e aceite a permissão de mudar convidados.",
                       12, 400, C["texto_sec"]))
            yy += 18
        yy += 64
    h = yy - y + 6
    return [cartao(y, h)] + p, h


def card_regra(y, atual="TODAS", max_robos=2, convite=None):
    p, hh = cabeca(y, "Quando o robô entra sozinho")
    yy = y + hh + 12
    for rid, label, dica in REGRAS:
        on = rid == atual
        if on:
            p.append(R(X0 + 12, yy, CW - 24, 56, 6, C["primaria_suave"]))
        p.append(radio(X0 + 24, yy + 13, on) + T(X0 + 52, yy + 25, label, 13, 500) + T(X0 + 52, yy + 43, dica, 12, 400, C["texto_mudo"]))
        yy += 60
    yy += 8
    p.append(LN(X0 + 1, yy, CW - 2))
    txt = ("O robô entra cerca de 1 minuto antes, como convidado, e espera o anfitrião admitir. Ele avisa no chat que está gravando "
           "e qualquer pessoa pode mandá-lo embora digitando /sair-ouvira: ele sai e apaga tudo. "
           f"Até {max_robos} robôs entram ao mesmo tempo; se todos estiverem ocupados, você recebe um aviso e pode usar a extensão.")
    t, n = linhas(X0 + 20, yy + 30, txt, CW - 40)
    p.append(t)
    yy += 18 + n * 18 + 12
    if convite:  # robô como convidado (#466): InviteEmailTip em AgendaView.tsx
        p.append(LN(X0 + 1, yy, CW - 2))
        p.append(T(X0 + 20, yy + 28, "Para o robô entrar sem esperar", 13, 500))
        t, n = linhas(X0 + 20, yy + 48, "Nas reuniões que você organiza, adicione este e-mail como convidado. Assim o robô entra direto, "
                      "sem ninguém precisar admitir. Sem ele no convite, o robô pede para entrar, como sempre.", CW - 40)
        p.append(t)
        yc = yy + 48 + n * 18
        cw = round(ui.larg_texto(convite, 12.5, 400) + 16)
        p.append(R(X0 + 20, yc - 4, cw, 26, 6, C["fundo"]) + T(X0 + 28, yc + 13, convite, 12.5, 400, C["texto_sec"]))
        p.append(botao_sm(X0 + 20 + cw + 8, yc - 5, "Copiar", fim=False)[0])
        yy = yc + 34
    h = yy - y
    return [cartao(y, h)] + p, h


def card_enviar(y, link=None, erro=None):
    p, hh = cabeca(y, "Enviar robô agora")
    yy = y + hh + 20
    p.append(T(X0 + 20, yy + 13, "Cole o link da reunião (Google Meet ou Microsoft Teams) que já está acontecendo ou vai começar.", 12, 400, C["texto_mudo"]))
    yy += 26
    bw = round(ui.larg_texto("Enviar robô", 13, 500) + 28)
    iw = CW - 40 - 8 - bw
    p.append(R(X0 + 20.5, yy + .5, iw - 1, 35, 6, "#FFFFFF", C["primaria"] if link else C["borda_forte"]))
    p.append(T(X0 + 32, yy + 23, link or "https://meet.google.com/abc-defg-hij", 14, 400, C["texto"] if link else C["desabilitado_txt"]))
    b, _ = btn(0, 0, "Enviar robô", "pri", h=36)
    if link:
        p.append(em(X0 + 20 + iw + 8, yy, b))
    else:  # sem link o botão fica desabilitado
        p.append(R(X0 + 20 + iw + 8, yy, bw, 36, 6, C["desabilitado_bg"]) + T(X0 + 34 + iw + 8, yy + 22.5, "Enviar robô", 13, 500, C["desabilitado_txt"]))
    yy += 36
    if erro:
        a, ah = aviso_erro(X0 + 20, yy + 8, CW - 40, erro)
        p.append(a)
        yy += 8 + ah
    h = yy - y + 20
    return [cartao(y, h)] + p, h


def card_proximas(y, eventos, conectada=True):
    p, hh = cabeca(y, "Próximas reuniões")
    yy = y + hh
    if not eventos:
        tit = "Nenhuma reunião com link pelos próximos dias" if conectada else "Conecte sua agenda"
        txt = ("Quando houver uma reunião do Meet ou do Teams, ela aparece aqui e o robô entra sozinho, de acordo com a regra."
               if conectada else "Conecte o Google Calendar ou o Outlook acima e o Ouvira passa a ver suas reuniões com link.")
        p.append(T(X0 + CW / 2, yy + 64, tit, 16, 600, C["texto"], "middle"))
        ls = ui.quebrar(txt, 13, 460)
        p.append(ui.txt(X0 + CW / 2, yy + 88, "\n".join(ls), 13, 400, C["texto_sec"], "middle", lh=1.55))
        h = hh + 88 + len(ls) * 20 + 44
        return [cartao(y, h)] + p, h
    for i, ev in enumerate(eventos):
        if i:
            p.append(LN(X0 + 1, yy, CW - 2))
        titulo, quando, plat, extras, status, abrir, entra, so_esta, aviso = ev[:9]
        p.append(T(X0 + 20, yy + 28, titulo, 14, 500))
        meta = f"{quando} · {plat}" + "".join(f" · {e}" for e in extras)
        p.append(T(X0 + 20, yy + 47, meta, 12, 400, C["texto_mudo"]))
        ry = yy + 25
        xr = X0 + CW - 20
        if entra is not None:
            p.append(switch(xr - 36, ry - 4, entra))
            xr -= 36 + 8
            lw = ui.larg_texto("Ouvira entra", 12)
            p.append(T(xr, ry + 10, "Ouvira entra", 12, 400, C["texto_sec"], "end"))
            xr -= lw + 12
        if abrir:
            p.append(T(xr, ry + 10, "Abrir", 12, 500, C["primaria_escura"], "end"))
            xr -= ui.larg_texto("Abrir", 12, 500) + 12
        if status:
            s, _ = selo(xr, ry - 5, status, ancora_fim=True)
            p.append(s)
        yh = 66
        if aviso:
            p.append(T(X0 + 20, yy + 66, aviso, 12, 400, C["texto_mudo"]))
            yh += 18
        convite = ev[9] if len(ev) > 9 else None
        if convite is not None:  # #472: chave "No convite" em reunião que você organiza
            p.append(R(X0 + 20, yy + yh - 12, CW - 40, 36, 6, C["fundo"]))
            txt = ("O robô está no convite e entra direto, sem sala de espera." if convite else
                   "Pôr o robô no convite: ele entra direto, sem ninguém precisar admitir. Os convidados não recebem aviso.")
            p.append(T(X0 + 32, yy + yh + 10.5, txt, 12, 400, C["texto_sec"]))
            p.append(switch(X0 + CW - 32 - 36, yy + yh - 2, convite))
            p.append(T(X0 + CW - 32 - 36 - 8, yy + yh + 10.5, "No convite", 12, 400, C["texto_sec"], "end"))
            yh += 44
        if so_esta:
            p.append(T(X0 + 20, yy + yh, "Escolha feita só nesta reunião.", 12, 400, C["texto_mudo"]) +
                     T(X0 + 20 + ui.larg_texto("Escolha feita só nesta reunião. ", 12), yy + yh, "Voltar à regra geral", 12, 500, C["primaria_escura"]))
            yh += 18
        yy += yh + 2
    h = yy - y
    return [cartao(y, h)] + p, h


def card_recentes(y, sessoes):
    p, hh = cabeca(y, "Robôs recentes")
    yy = y + hh
    if not sessoes:
        p.append(T(X0 + 20, yy + 34, "Quando o robô entrar numa reunião, o andamento aparece aqui.", 13, 400, C["texto_mudo"]))
        yy += 56
    for i, (titulo, quando, plat, manual, status, detalhe, abrir, tirar) in enumerate(sessoes):
        if i:
            p.append(LN(X0 + 1, yy, CW - 2))
        p.append(T(X0 + 20, yy + 28, titulo, 13, 500))
        p.append(T(X0 + 20, yy + 46, f"{quando} · {plat}" + (" · enviado por você" if manual else ""), 12, 400, C["texto_mudo"]))
        xr = X0 + CW - 20
        ry = yy + 25
        if tirar:
            b, w = botao_sm(xr, ry - 9, "Tirar o robô")
            p.append(b)
            xr -= w + 12
        if abrir:
            p.append(T(xr, ry + 10, "Abrir reunião", 12, 500, C["primaria_escura"], "end"))
            xr -= ui.larg_texto("Abrir reunião", 12, 500) + 12
        p.append(selo(xr, ry - 5, status, ancora_fim=True)[0])
        yh = 64
        if detalhe:
            t, n = linhas(X0 + 20, yy + 66, detalhe, 560, 12, C["texto_sec"] if status in ("NAO_ADMITIDO", "LIMITE", "ERRO") else C["texto_mudo"])
            p.append(t)
            yh += n * 18
        yy += yh
    p.append(T(X0 + 20, yy + 20, "Reuniões gravadas pelo robô aparecem na lista de reuniões com a origem “Robô”.", 11, 600, C["texto_mudo"], ls=0.2))
    h = yy - y + 36
    return [cartao(y, h)] + p, h


# ------------------------------------------------------------ telas
def pagina(cards, toast_txt=None, extra_h=0):
    """Empilha os cards com 16 px entre eles; a altura da tela segue o conteúdo."""
    corpo, y = [], 136
    for fn in cards:
        p, h = fn(y)
        corpo += p
        y += h + 16
    h = max(900, round(y + 24 + extra_h))
    pro.H = h
    p = pro.casca(1) + pro.cabecalho("Agenda", SUB) + corpo
    if toast_txt:
        p.append(toast(toast_txt, h))
    return p, h


EVENTOS = [
    ("Revisão semanal do time", "Hoje, 14:48", "Google Meet", [], "GRAVANDO", True, True, False, None),
    ("Daily · Time de Produto", "Hoje, 15:08", "Google Meet", ["você organiza"], "AGENDADO", False, True, False, None),
    ("Reunião com cliente · Marlin", "Hoje, 17:00", "Microsoft Teams", ["convidados de fora"], None, False, False, True, None),
    ("Planejamento do trimestre", "Amanhã, 17:00", "Google Meet", ["você organiza"], None, False, True, False, None),
    ("Workshop de produto", "qua, 16 de dez, 21:00", "Zoom", ["você organiza", "convidados de fora"], None, False, None, False,
     "O robô ainda não entra no Zoom. Use a extensão do Chrome para gravar esta reunião."),
]

SESSOES = [
    ("Daily · Time de Produto", "Hoje, 09:30", "Google Meet", False, "CONCLUIDO", None, True, False),
    ("Reunião com cliente · Marlin", "dom, 13 de dez, 16:00", "Microsoft Teams", False, "CONCLUIDO", None, True, False),
    ("Alinhamento com fornecedor", "sáb, 12 de dez, 11:00", "Google Meet", True, "NAO_ADMITIDO",
     "Ninguém admitiu o Ouvira Notetaker a tempo. Peça ao anfitrião para admitir o robô ou use a extensão nesta reunião.", False, False),
]


def tela_conectada():
    return pagina([lambda y: card_agendas(y, True), lambda y: card_regra(y), lambda y: card_enviar(y),
                   lambda y: card_proximas(y, EVENTOS), lambda y: card_recentes(y, SESSOES)])


def tela_sem_agenda():
    return pagina([lambda y: card_agendas(y, False), lambda y: card_regra(y), lambda y: card_enviar(y),
                   lambda y: card_proximas(y, [], conectada=False), lambda y: card_recentes(y, [])])


def tela_robo_enviado():
    link = "https://meet.google.com/xyz-abcd-efg"
    agora = ("Reunião no Google Meet", "Hoje, 14:52", "Google Meet", True, "SALA_DE_ESPERA", None, False, True)
    return pagina([lambda y: card_enviar(y, link), lambda y: card_recentes(y, [agora] + SESSOES[:2])],
                  toast_txt="Robô a caminho. Ele pede para entrar e o anfitrião precisa admitir.")


def tela_estados():
    p = [R(0, 0, W, 900, 0, C["fundo"])]
    p.append(TT(80, 96, "Estados do robô", 22) + T(80, 122, "Selos de BOT_LABEL em AgendaView.tsx e os avisos de “Enviar robô agora”.", 13, 400, C["texto_mudo"]))
    p.append(R(80.5, 152.5, 600 - 1, 420 - 1, 8, "#FFFFFF", C["borda"]))
    p.append(T(104, 186, "Selo", 12, 600, C["texto_mudo"], ls=0.4) + T(320, 186, "Status", 12, 600, C["texto_mudo"], ls=0.4))
    for i, st in enumerate(SELO):
        y = 204 + i * 30
        p.append(selo(104, y, st)[0] + T(320, y + 15.5, st, 12, 400, C["texto_sec"]))
    x = 720
    p.append(T(x, 186, "Erros ao enviar o robô", 12, 600, C["texto_mudo"], ls=0.4))
    yy = 204
    for msg in ["Não foi possível enviar o robô agora. Confira o link e tente de novo.",
                "Esta agenda ainda não está disponível neste servidor."]:
        a, ah = aviso_erro(x, yy, 640, msg)
        p.append(a)
        yy += ah + 12
    p.append(T(x, yy + 30, "Avisos (toast)", 12, 600, C["texto_mudo"], ls=0.4))
    yy += 48
    for msg in ["Robô a caminho. Ele pede para entrar e o anfitrião precisa admitir.", "Robô retirado desta reunião", "Regra salva"]:
        tw = round(ui.larg_texto(msg, 13, 500) + 52)
        p.append(R(x, yy, tw, 40, 8, C["escuro"]) + I("check", x + 14, yy + 12, 16, C["sucesso_bg"]) + T(x + 38, yy + 24.5, msg, 13, 500, "#FFFFFF"))
        yy += 52
    return p, 900


def tela_robo_convidado():
    return pagina([lambda y: card_agendas(y, True), lambda y: card_regra(y, convite="robo@exemplo.com"), lambda y: card_enviar(y)],
                  toast_txt="E-mail do robô copiado.")


def tela_robo_no_convite():
    eventos = [
        ("Daily · Time de Produto", "Hoje, 15:08", "Google Meet", ["você organiza"], "AGENDADO", False, True, True, None, True),
        ("Reunião com cliente · Marlin", "Hoje, 17:00", "Google Meet", ["convidados de fora"], None, False, False, False, None),
        ("Planejamento do trimestre", "Amanhã, 17:00", "Google Meet", ["você organiza"], None, False, True, False, None, False),
    ]
    return pagina([lambda y: card_agendas(y, True, permissao=True), lambda y: card_proximas(y, eventos)],
                  toast_txt="Robô adicionado ao convite. Ninguém foi avisado.")


TELAS = [("01-agenda-conectada", tela_conectada), ("02-agenda-sem-agenda", tela_sem_agenda),
         ("03-agenda-robo-enviado", tela_robo_enviado), ("04-estados-do-robo", tela_estados),
         ("05-agenda-robo-convidado", tela_robo_convidado), ("06-agenda-robo-no-convite", tela_robo_no_convite)]

if __name__ == "__main__":
    for nome, fn in TELAS:
        partes, h = fn()
        salvar(nome + ".svg", partes, h)
