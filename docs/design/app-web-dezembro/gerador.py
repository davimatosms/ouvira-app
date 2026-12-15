"""App web da Ouvira, telas de dezembro (estilo profissional da página 12).

Telas desktop (1440 de largura) do que entrou em 14/12/2026:
  01/02  confirmação da lista de espera (vaga confirmada e link que não vale mais)  ·  PR 35
  03     equipe: renomear e cancelar convite pendente                                ·  PR 31
  04     tarefas: escopo da equipe, só leitura                                       ·  PRs 29 e 32
  05     webhooks: entregas com "Reenviar" na que falhou                             ·  PR 41
  06     gravar reunião sem a extensão publicada: aviso e "Importar arquivo de áudio"  ·  issue 81
  07     boas-vindas, passo 2, sem a extensão publicada: importar vem primeiro          ·  issue 85
  08     "Reuniões" vazia sem a extensão publicada: importar é a ação principal          ·  issue 85
O e-mail da lista de espera já está em docs/design/emails/01-confirmar-lista.svg.

Reaproveita os helpers de docs/design/app-web-pro/gerador.py e docs/design/app-web-novos/gerador.py.

Uso: python3 -I docs/design/app-web-dezembro/gerador.py
Depois: python3 -I docs/design/combinar.py docs/design/app-web-dezembro "16 · App web: dezembro"
Só usa a Paleta D. Falantes nunca em azul.
"""
import importlib.util
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.normpath(os.path.join(AQUI, "..", "app-web-pro")))
import gerador as pro  # noqa: E402

_spec = importlib.util.spec_from_file_location("novos", os.path.join(AQUI, "..", "app-web-novos", "gerador.py"))
novos = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(novos)

ui = pro.ui
C = ui.COR
T, TT, R, I, LN, btn, pill, avatar, checkbox, dropdown = (pro.T, pro.TT, pro.R, pro.I, pro.LN, pro.btn, pro.pill,
                                                          pro.avatar, pro.checkbox, pro.dropdown)
W, SB = 1440, pro.SB
X0 = SB + 28


def salvar(nome, partes, h=900):
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{h}" viewBox="0 0 {W} {h}">\n'
           f'<rect id="fundo-pagina" width="{W}" height="{h}" fill="{C["fundo"]}"/>\n'
           + "\n".join(partes).replace("<text ", '<text font-variant-numeric="tabular-nums" ') + "\n</svg>\n")
    open(os.path.join(AQUI, nome), "w", encoding="utf-8").write(svg)
    print(nome, round(len(svg) / 1024), "KB")


def em(x, y, b):
    return f'<g transform="translate({x} {y})">{b}</g>'


def paragrafo(x, y, texto, largura, tam=15, cor=None, anc="start"):
    linhas = ui.quebrar(texto, tam, largura)
    return ui.txt(x, y, "\n".join(linhas), tam, 400, cor or C["texto_sec"], anc, lh=1.55), len(linhas)


# ------------------------------------------------------------ 01/02 lista de espera
def lista_espera(confirmada):
    cw, cx = 480, (W - 480) // 2
    p = []
    marca = 64  # BrandMark size=128 desenha o símbolo com 64 px
    if confirmada:
        badge, bw = pill(0, 0, "E-mail confirmado", "ok")
        titulo = "Seu link de indicação está pronto"
        texto = ("Sua vaga já estava garantida desde a inscrição. Agora você tem um link de indicação "
                 "para subir na fila. O convite do beta chega neste mesmo e-mail.")
        botoes = [("Conhecer a Ouvira", "pri")]
    else:
        badge, bw = None, 0
        titulo = "Este link não vale mais"
        texto = ("O link de confirmação está incompleto ou já expirou. Sua vaga na lista continua valendo. "
                 "Para ganhar o link de indicação, entre na lista de novo com o seu e-mail e mandamos um link novo.")
        botoes = [("Entrar na lista de novo", "pri"), ("Conhecer a Ouvira", "sec")]
    linhas = len(ui.quebrar(texto, 15, cw - 80))
    ch = 48 + marca + (28 + 22 if badge else 0) + 20 + 34 + 16 + round(linhas * 15 * 1.55) + 32 + len(botoes) * 52 + 36
    cy = (900 - ch) // 2
    p.append(R(cx + .5, cy + .5, cw - 1, ch - 1, 16, "#FFFFFF", C["borda"]))
    y = cy + 48
    p.append(ui.simbolo((W - marca) // 2, y, marca, "marca-lista-confirmada" if confirmada else "marca-lista-invalida"))
    y += marca + 28
    if badge:
        p.append(em((W - bw) // 2, y, badge))
        y += 22 + 20 + 28
    else:
        y += 20
    tw = ui.larg_texto(titulo, 26, 800)
    p.append(TT(round((W - tw) / 2), y, titulo, 26))
    y += 16 + 12
    par, n = paragrafo(W // 2, y, texto, cw - 80, 15, None, "middle")
    p.append(par)
    y += round(n * 15 * 1.55) + 24
    for label, kind in botoes:
        _, w = btn(0, 0, label, kind, None, 44)
        bx = cx + 40
        largura = cw - 80
        if kind == "pri":
            s = R(bx, y, largura, 44, 8, C["primaria"]) + T(W // 2, y + 27.5, label, 15, 600, "#FFFFFF", "middle")
        else:
            s = R(bx + .5, y + .5, largura - 1, 43, 8, "#FFFFFF", C["borda_forte"]) + T(W // 2, y + 27.5, label, 15, 500, C["texto"], "middle")
        p.append(s)
        y += 52
    p.append(T(W // 2, cy + ch + 32, "ouvira.app", 12, 500, C["texto_mudo"], "middle"))
    return p


# ------------------------------------------------------------ 03 equipe: renomear e cancelar convite
def tela_equipe_convites():
    p = novos.tela_equipes()
    mw, mh = 520, 760
    m, mx, my = novos.modal("Produto", mw, mh, 70)
    p += m
    p.append(T(mx + 24, my + 86, "Você é o dono desta equipe.", 13, 400, C["texto_sec"]))
    mem = [("Davi Matos", "davi@exemplo.com", "dono", "desde 12 out 2026"),
           ("Marina Alves", "marina@exemplo.com", "membro", "desde 12 out 2026"),
           ("Rafael Costa", "rafael@exemplo.com", "membro", "desde 20 out 2026")]
    y = my + 100
    for i, (n, e, r, d) in enumerate(mem):
        yy = y + i * 54
        p.append(LN(mx + 24, yy, mw - 48) + T(mx + 24, yy + 24, n, 13, 500) + T(mx + 24, yy + 42, f"{e} · {r} · {d}", 12, 400, C["texto_mudo"]))
        if r != "dono":
            b, bw = btn(0, 0, "Remover", "sec", None, 28)
            p.append(em(mx + mw - 24 - bw, yy + 12, b))
    y += 3 * 54 + 8
    # convites pendentes
    p.append(T(mx + 24, y + 22, "Convites pendentes", 13, 600))
    y += 30
    for e, quando in (("tiago@exemplo.com", "Enviado em 13 dez 2026"), ("carla@exemplo.com", "Enviado em 14 dez 2026")):
        p.append(LN(mx + 24, y, mw - 48) + T(mx + 24, y + 22, e, 13) + T(mx + 24, y + 40, quando, 12, 400, C["texto_mudo"]))
        b, bw = btn(0, 0, "Cancelar convite", "sec", None, 28)
        p.append(em(mx + mw - 24 - bw, y + 10, b))
        y += 50
    p.append(LN(mx + 24, y, mw - 48))
    y += 12
    # renomear
    p.append(T(mx + 24, y + 22, "Nome da equipe", 13, 600))
    b, bw = btn(0, 0, "Renomear", "sec", None, 36)
    iw = mw - 48 - bw - 8
    p.append(R(mx + 24.5, y + 34.5, iw - 1, 35, 6, "#FFFFFF", C["primaria"]) + R(mx + 22, y + 32, iw + 4, 40, 8, "none", C["primaria_suave"]) +
             T(mx + 38, y + 57, "Produto e Design", 13, 400, C["texto"]))
    p.append(em(mx + mw - 24 - bw, y + 34, b))
    y += 86
    # convidar
    p.append(T(mx + 24, y + 22, "Convidar por e-mail", 13, 600))
    b, bw = btn(0, 0, "Convidar", "pri", None, 36)
    iw = mw - 48 - bw - 8
    p.append(R(mx + 24.5, y + 34.5, iw - 1, 35, 6, "#FFFFFF", C["borda_forte"]) + T(mx + 38, y + 57, "nome@empresa.com", 13, 400, C["texto_mudo"]))
    p.append(em(mx + mw - 24 - bw, y + 34, b))
    p.append(LN(mx, my + mh - 64, mw))
    b1, _ = btn(0, 0, "Apagar equipe", "perigo")
    b2, w2 = btn(0, 0, "Fechar", "sec")
    p.append(em(mx + 24, my + mh - 48, b1) + em(mx + mw - 24 - w2, my + mh - 48, b2))
    # aviso (toast) do renomear
    tx = "Nome da equipe atualizado"
    tw = round(ui.larg_texto(tx, 13, 500) + 52)
    p.append(R(W - 24 - tw, 900 - 64, tw, 40, 8, C["escuro"]) + I("check", W - 24 - tw + 14, 900 - 52, 16, C["sucesso_bg"]) +
             T(W - 24 - tw + 38, 900 - 39.5, tx, 13, 500, "#FFFFFF"))
    return p


# ------------------------------------------------------------ 04 tarefas: escopo da equipe
def tela_tarefas_equipe():
    p = pro.casca(1)
    p += pro.cabecalho("Tarefas", "6 abertas")
    x0, w = X0, W - SB - 56
    y = 116
    # seletor de escopo
    itens = ["Minhas", "Produto", "Comercial"]
    larg = [round(ui.larg_texto(s, 13, 600) + 24) for s in itens]
    sw = sum(larg) + 2 * (len(itens) - 1) + 4
    p.append(R(x0 + .5, y + .5, sw - 1, 31, 6, "#FFFFFF", C["borda_forte"]))
    xx = x0 + 2
    for i, (s, lw) in enumerate(zip(itens, larg)):
        if i == 1:
            p.append(R(xx, y + 2, lw, 28, 4, C["primaria_suave"]) + T(xx + 12, y + 20.5, s, 13, 600, C["primaria"]))
        else:
            p.append(T(xx + 12, y + 20.5, s, 13, 500, C["texto_sec"]))
        xx += lw + 2
    y += 44
    # filtros (zerados ao trocar de escopo)
    xx = x0
    for i, t in enumerate(["Abertas  6", "Concluídas  3", "Todas  9"]):
        cw = round(ui.larg_texto(t, 13, 500) + 24)
        if i == 0:
            p.append(R(xx, y, cw, 30, 6, C["primaria_suave"]) + T(xx + 12, y + 19.5, t, 13, 600, C["primaria"]))
        else:
            p.append(T(xx + 12, y + 19.5, t, 13, 500, C["texto_sec"]))
        xx += cw + 4
    p.append(R(W - 28 - 170 - 8 - 176.5, y - .5, 176, 31, 6, "#FFFFFF", C["borda_forte"]) + I("busca", W - 28 - 170 - 8 - 166, y + 7, 16, C["texto_mudo"]) +
             T(W - 28 - 170 - 8 - 144, y + 19.5, "Buscar tarefas", 13, 400, C["texto_mudo"]))
    d, _ = dropdown(W - 28 - 170, y - 1, "Responsável: todos", 170)
    p.append(d)
    # aviso de só leitura
    y += 44
    p.append(R(x0 + .5, y + .5, w - 1, 39, 8, C["ceu_2"], C["primaria_borda"]) + I("info", x0 + 14, y + 12, 16, C["primaria"]) +
             T(x0 + 40, y + 24.5, "Tarefas das reuniões compartilhadas com a equipe Produto. Só quem gravou a reunião marca a tarefa.", 13, 400, C["texto"]))
    ty = y + 52
    cols = {"tar": x0 + 44, "resp": x0 + 560, "prazo": x0 + 760, "orig": x0 + 900}
    grupos = [("Atrasadas", C["erro"], [
        ("Enviar proposta revisada à Atlas Logística", "BL", 2, "Beatriz Lima", "28 nov", True, "Entrevista com cliente · 21:04")]),
        ("Esta semana", C["texto"], [
        ("Atualizar o cronograma da versão 2", "RC", 1, "Rafael Costa", "16 dez", False, "Planejamento Q1 · 03:08"),
        ("Enviar projeção de tickets de novembro", "TN", 3, "Tiago Nunes", "17 dez", False, "Planejamento Q1 · 06:20"),
        ("Apresentar pedido de vagas à diretoria", "MA", 0, "Marina Alves", "18 dez", False, "Planejamento Q1 · 06:20")]),
        ("Depois", C["texto"], [
        ("Revisar métricas de retenção do T4", "JP", 4, "João Pereira", "22 dez", False, "Retrospectiva da sprint 24 · 41:10"),
        ("Definir critérios de aceite do módulo Aurora", "BL", 2, "Beatriz Lima", "08 jan", False, "Kickoff do projeto Aurora · 18:42")])]
    altura = 38 + sum(33 + 48 * len(g[2]) for g in grupos)
    p.append(R(x0 + .5, ty + .5, w - 1, altura, 8, "#FFFFFF", C["borda"]))
    p.append(R(x0 + 1, ty + 1, w - 2, 36, 7, C["fundo"]) + R(x0 + 1, ty + 30, w - 2, 7, 0, C["fundo"]) + LN(x0, ty + 37, w))
    for k, lab in (("tar", "Tarefa"), ("resp", "Responsável"), ("prazo", "Prazo"), ("orig", "Origem")):
        p.append(T(cols[k], ty + 23, lab, 12, 600, C["texto_mudo"], ls=0.2))
    y = ty + 38
    dica = None
    for nome, cor, itens_g in grupos:
        p.append(R(x0 + 1, y, w - 2, 32, 0, C["fundo"]) + T(x0 + 16, y + 21, nome, 12, 600, cor) +
                 T(x0 + 16 + ui.larg_texto(nome, 12, 600) + 8, y + 21, str(len(itens_g)), 12, 500, C["texto_mudo"]) + LN(x0, y + 32, w))
        y += 33
        for tar, ini, idx, resp, prazo, atras, orig in itens_g:
            # caixa desativada (só leitura)
            p.append(R(x0 + 16.5, y + 17.5, 13, 13, 3, C["desabilitado_bg"], C["borda"]) + T(cols["tar"], y + 29, tar, 14, 500))
            p.append(avatar(cols["resp"], y + 12, 24, ini, idx, False) + T(cols["resp"] + 32, y + 29, resp, 13, 400, C["texto_sec"]))
            p.append(T(cols["prazo"], y + 29, prazo, 13, 500 if atras else 400, C["erro"] if atras else C["texto_sec"]))
            p.append(T(cols["orig"], y + 29, orig, 13, 400, C["primaria"]))
            p.append(LN(x0, y + 47, w))
            if dica is None and not atras:
                dica = (x0 + 16, y + 17)
            y += 48
    # dica ao passar o mouse na caixa desativada
    dx, dy = dica
    tx = "Só quem gravou a reunião marca a tarefa"
    tw = round(ui.larg_texto(tx, 12, 500) + 24)
    p.append(R(dx - 10, dy - 40, tw, 30, 6, C["escuro"]) + T(dx + 2, dy - 20.5, tx, 12, 500, "#FFFFFF") +
             f'<path d="M{dx + 1} {dy - 10.5}l6 6 6-6z" fill="{C["escuro"]}"/>')
    return p


# ------------------------------------------------------------ 05 webhooks: entregas com "Reenviar"
def tela_webhook_entregas():
    p = pro.casca(3)
    p += pro.cabecalho("Conta e uso")
    mw, mh = 640, 520
    m, mx, my = novos.modal("Entregas", mw, mh, 150)
    p += m
    p.append(T(mx + 24, my + 84, "https://hooks.exemplo.com/ouvira", 12, 400, C["texto_mudo"]))
    # erro do reenviar (opcional)
    y = my + 100
    entregas = [("Reunião pronta", "Falhou · HTTP 503", "err", "14 dez 2026, 15:42 · 3 tentativas", "O servidor respondeu 503 (indisponível).", True),
                ("Reunião pronta", "Entregue · HTTP 200", "ok", "14 dez 2026, 11:08 · 1 tentativa", None, False),
                ("Teste", "Aguardando", "warn", "14 dez 2026, 10:55 · 1 tentativa · próxima em 14 dez 2026, 11:00", None, False),
                ("Reunião pronta", "Entregue · HTTP 200", "ok", "13 dez 2026, 17:20 · 1 tentativa", None, False)]
    for ev, st, tipo, meta, erro, falhou in entregas:
        cor = {"ok": C["sucesso"], "err": C["erro"], "warn": C["aviso"]}[tipo]
        p.append(LN(mx + 24, y, mw - 48) + T(mx + 24, y + 24, ev, 13, 500) + T(mx + mw - 24, y + 24, st, 12, 500, cor, "end"))
        p.append(T(mx + 24, y + 42, meta, 12, 400, C["texto_mudo"]))
        h = 54
        if erro:
            p.append(T(mx + 24, y + 60, erro, 12, 400, C["erro"]))
            h += 18
        if falhou:
            b, _ = btn(0, 0, "Reenviar", "sec", None, 28)
            p.append(em(mx + 24, y + h + 2, b))
            h += 40
        y += h
    p.append(LN(mx, my + mh - 64, mw))
    b1, _ = btn(0, 0, "Atualizar", "sec")
    b2, w2 = btn(0, 0, "Fechar", "pri")
    p.append(em(mx + 24, my + mh - 48, b1) + em(mx + mw - 24 - w2, my + mh - 48, b2))
    return p


# ------------------------------------------------------------ 06 gravar sem a extensão publicada
def tela_gravar_sem_extensao():
    """RecordModal quando NEXT_PUBLIC_EXTENSION_URL está vazio: aviso e importar como ação principal."""
    p = pro.tela_reunioes()
    mw, mh = 520, 600
    m, mx, my = novos.modal("Gravar reunião com a extensão", mw, mh, 140)
    p += m
    y = my + 84
    p.append(R(mx + 24, y, 40, 40, 6, C["primaria_suave"]) + I("microfone", mx + 34, y + 10, 20, C["primaria"]))
    txt, n = paragrafo(mx + 78, y + 16, "Você não precisa enviar nada. A reunião aparece em “Reuniões” sozinha, com o status “Transcrevendo…”, e fica pronta em alguns minutos.", mw - 102, 14, C["texto_sec"])
    p.append(txt)
    y += max(48, n * 22 + 8) + 8
    passos = ["Instale a extensão da Ouvira no Chrome e entre com a mesma conta.",
              "Abra a reunião no Meet, no Teams ou no Zoom (versão web).",
              "Clique na extensão e em “Começar a gravar”. Avise os participantes antes.",
              "Quando a reunião acabar, clique em “Parar”. Pronto: a gravação vai direto para a sua conta."]
    for i, t in enumerate(passos):
        p.append(ui.circulo(mx + 36, y + 10, 12, C["primaria_suave"]) + T(mx + 36, y + 14.5, str(i + 1), 12, 700, C["primaria"], "middle"))
        txt, n = paragrafo(mx + 60, y + 15, t, mw - 84, 14, C["texto"])
        p.append(txt)
        y += n * 22 + 10
    y += 6
    p.append(R(mx + 24.5, y + .5, mw - 49, 63, 6, C["aviso_bg"], C["aviso"]) + I("alerta", mx + 38, y + 14, 16, C["aviso"]))
    p.append(T(mx + 62, y + 26.5, "A extensão ainda não está na Chrome Web Store.", 13, 400, C["texto"]) +
             T(mx + 62, y + 46.5, "Por enquanto, importe o arquivo de áudio da reunião.", 13, 400, C["texto"]))
    y += 76
    p.append(R(mx + 24.5, y + .5, mw - 49, 63, 6, C["info_bg"], C["primaria_borda"]) + I("info", mx + 38, y + 14, 16, C["primaria"]))
    p.append(T(mx + 62, y + 26.5, "O áudio fica guardado na sua conta por 7 dias no Grátis", 13, 400, C["texto"]) +
             T(mx + 62, y + 46.5, "e 1 ano nos planos pagos, e você pode apagar quando quiser.", 13, 400, C["texto"]))
    b1, _ = btn(0, 0, "Entendi", "sec", None, 36)
    b2, w2 = btn(0, 0, "Importar arquivo de áudio", "pri", "upload", 36)
    p.append(em(mx + 24, my + mh - 56, b1) + em(mx + mw - 24 - w2, my + mh - 56, b2))
    return p


# ------------------------------------------------------------ 07 boas-vindas sem a extensão
def tela_boas_vindas_sem_extensao():
    """Welcome.tsx, passo 2, com NEXT_PUBLIC_EXTENSION_URL vazio."""
    p = [ui.simbolo(40, 32, 26, "logo-simbolo") + TT(74, 53, "Ouvira", 22)]
    cx, cw = W / 2, 600
    x0 = (W - cw) / 2
    p.append(T(cx, 110, "PASSO 2 DE 3 · SUA PRIMEIRA REUNIÃO", 12, 700, C["primaria_escura"], "middle", ls=1.4))
    for k in range(3):
        p.append(R(cx - 84 + k * 58, 128, 50, 6, 3, C["primaria"] if k <= 1 else C["borda"]))
    top, pad = 160, 40
    x, w = x0 + pad, cw - 2 * pad
    partes = []
    y = top + pad + 28
    partes.append(TT(x, y, "Como gravar sua primeira reunião", 28))
    txt, n = paragrafo(x, y + 32, "Por enquanto, o jeito de começar é importar o arquivo de áudio da reunião. A extensão do Chrome, que grava sem você enviar nada, chega em breve.", w, 15)
    partes.append(txt)
    y += 32 + n * 23 + 12
    cartoes = [("upload", "Importe o áudio da reunião", "MP3, M4A, WAV, WEBM, OGG ou MP4. Até 2 h e 500 MB.", True),
               ("microfone", "Gravar com a extensão", "Em breve na Chrome Web Store. Ela grava o Meet, o Teams ou o Zoom e manda a reunião direto para a sua conta.", False)]
    for ic, t, d, on in cartoes:
        linhas = ui.quebrar(d, 14, w - 76)
        hh = 56 + len(linhas) * 20
        partes.append(R(x + .75, y + .75, w - 1.5, hh - 1.5, 18, C["primaria_suave"] if on else "#FFFFFF", C["primaria_borda"] if on else C["borda"]))
        partes.append(I(ic, x + 20, y + 20, 26, C["primaria"] if on else C["texto_sec"]))
        partes.append(T(x + 62, y + 36, t, 16, 700))
        partes.append(ui.txt(x + 62, y + 58, "\n".join(linhas), 14, 400, C["texto_sec"], lh=1.45))
        y += hh + 12
    partes.append(R(x + .5, y + .5, w - 1, 63, 6, C["info_bg"], C["primaria_borda"]) + I("info", x + 14, y + 14, 16, C["primaria"]))
    txt, _ = paragrafo(x + 38, y + 26, "Dica: avise quem está na reunião antes de gravar. Tem uma mensagem pronta no próximo passo.", w - 54, 13, C["texto"])
    partes.append(txt)
    y += 64 + 32
    b1, _ = btn(0, 0, "Voltar", "sec", None, 40)
    b2, w2 = btn(0, 0, "Continuar", "pri", None, 40)
    partes.append(em(x, y, b1) + em(x + w - w2, y, b2))
    y += 40 + pad
    p.append(R(x0 + .5, top + .5, cw - 1, y - top - 1, 28, "#FFFFFF", C["borda"]))
    p += partes
    return p


# ------------------------------------------------------------ 08 reuniões vazia sem a extensão
def tela_reunioes_vazia_sem_extensao():
    """MeetingsView.tsx, estado vazio, com NEXT_PUBLIC_EXTENSION_URL vazio."""
    p = pro.casca(0)
    p += pro.cabecalho("Reuniões", "0 no total")
    x0, w = SB + 28, W - SB - 56
    p.append(pro.card(x0, 118, w, 520))
    cx = x0 + w / 2
    p.append(ui.simbolo(cx - 14, 250, 28, "vazio-simbolo"))
    p.append(T(cx, 326, "Nenhuma reunião ainda", 16, 600, anc="middle"))
    p.append(T(cx, 352, "Importe o áudio de uma reunião e a Ouvira transcreve, separa quem falou e resume.", 13, 400, C["texto_sec"], "middle"))
    p.append(T(cx, 372, "A extensão do Chrome, que grava sem você enviar nada, chega em breve.", 13, 400, C["texto_sec"], "middle"))
    b1, w1 = btn(0, 0, "Importar arquivo de áudio", "pri", "upload", 36)
    b2, w2 = btn(0, 0, "Gravar reunião", "sec", "microfone", 36)
    tot = w1 + 8 + w2
    p.append(em(cx - tot / 2, 400, b1) + em(cx - tot / 2 + w1 + 8, 400, b2))
    p.append(T(cx, 462, "Importar aceita MP3, M4A, WAV, WEBM, OGG e MP4, até 500 MB e 2 horas · 10 horas por mês grátis.", 12, 400, C["texto_mudo"], "middle"))
    return p


def main():
    salvar("01-lista-espera-confirmada.svg", lista_espera(True))
    salvar("02-lista-espera-link-invalido.svg", lista_espera(False))
    salvar("03-equipe-renomear-convites.svg", tela_equipe_convites())
    salvar("04-tarefas-equipe-so-leitura.svg", tela_tarefas_equipe())
    salvar("05-webhook-entregas-reenviar.svg", tela_webhook_entregas())
    salvar("06-gravar-sem-extensao-publicada.svg", tela_gravar_sem_extensao())
    salvar("07-boas-vindas-sem-extensao.svg", tela_boas_vindas_sem_extensao())
    salvar("08-reunioes-vazia-sem-extensao.svg", tela_reunioes_vazia_sem_extensao())


if __name__ == "__main__":
    main()
