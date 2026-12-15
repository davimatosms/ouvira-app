"""Onboarding do primeiro acesso: passo "Conecte suas ferramentas" (issue 94).

Telas:
  01  boas-vindas, passo 3 de 4: agendas (Google, Outlook) e integrações (Notion, Trello, Slack), desktop
  02  o mesmo passo no celular (390 de largura)
  03  Agenda depois de conectar: aviso "Continuar as boas-vindas"
  04  Conta: link "Ver as boas-vindas de novo" no card do perfil

Reaproveita os helpers de docs/design/app-web-pro/gerador.py e docs/design/agenda-robo/gerador.py.

Uso: python3 -I docs/design/onboarding/gerador.py
Depois: python3 -I docs/design/combinar.py docs/design/onboarding "22 · Onboarding" 2
Só usa a Paleta D. Falantes nunca em azul.
"""
import importlib.util
import os
import re
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.normpath(os.path.join(AQUI, "..", "app-web-pro")))
import gerador as pro  # noqa: E402

_spec = importlib.util.spec_from_file_location("agenda", os.path.join(AQUI, "..", "agenda-robo", "gerador.py"))
agenda = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(agenda)

ui = pro.ui
C = ui.COR
T, TT, R, I, LN, btn = pro.T, pro.TT, pro.R, pro.I, pro.LN, pro.btn

STEPS = ["O que a Ouvira faz", "Sua primeira reunião", "Conecte suas ferramentas", "Seu áudio fica com você"]
AGENDAS = [("Google Calendar", "O robô vê suas reuniões com link e entra para gravar", "conectar"),
           ("Outlook", "O robô vê suas reuniões com link e entra para gravar", "conectar")]
INTEGRACOES = [("Notion", "Conectado · Davi Matos", "pronto"),
               ("Trello", "Disponível em breve", "breve"),
               ("Slack", "Posta o resumo num canal", "conectar")]


def salvar(nome, partes, w, h):
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" viewBox="0 0 {w} {h}">\n'
           f'<rect id="fundo-pagina" width="{w}" height="{h}" fill="{C["fundo"]}"/>\n'
           + "\n".join(partes).replace("<text ", '<text font-variant-numeric="tabular-nums" ') + "\n</svg>\n")
    open(os.path.join(AQUI, nome), "w", encoding="utf-8").write(svg)
    print(nome, round(len(svg) / 1024), "KB")


def em(x, y, b):
    return f'<g transform="translate({x} {y})">{b}</g>'


def paragrafo(x, y, texto, largura, tam=15, cor=None):
    linhas = ui.quebrar(texto, tam, largura)
    return ui.txt(x, y, "\n".join(linhas), tam, 400, cor or C["texto_sec"], "start", lh=1.55), len(linhas)


def grupo(x, y, w, titulo, itens):
    """Rótulo do grupo e a lista com borda; cada linha tem nome, estado e o botão (ou "Pronto")."""
    p = [T(x, y + 12, titulo.upper(), 12, 700, C["texto_mudo"], ls=1.2)]
    y += 24
    lh = 64
    p.append(R(x + .75, y + .75, w - 1.5, lh * len(itens) - 1.5, 18, "#FFFFFF", C["borda"]))
    for i, (nome, est, tipo) in enumerate(itens):
        yy = y + i * lh
        if i:
            p.append(LN(x + 1, yy, w - 2))
        cor = C["sucesso"] if tipo == "pronto" else C["texto_sec"]
        est_max = w - 32 - (110 if tipo == "conectar" else 70)
        linha = ui.quebrar(est, 13, est_max)[0]
        if linha != est:
            linha = linha.rstrip(" .,") + "…"
        p.append(T(x + 16, yy + 27, nome, 15, 700) + T(x + 16, yy + 47, linha, 13, 400, cor))
        if tipo == "conectar":
            b, bw = btn(0, 0, "Conectar", "sec", None, 32)
            p.append(em(x + w - 16 - bw, yy + 16, b))
        elif tipo == "pronto":
            p.append(T(x + w - 16, yy + 37, "Pronto", 13, 600, C["sucesso"], "end"))
    return p, 24 + lh * len(itens)


def passo_conexoes(W, cw, pad, topo, celular=False):
    """Welcome.tsx, passo 3 de 4 (OnboardingConnections.tsx)."""
    p = [ui.simbolo(16 if celular else 40, 24 if celular else 32, 22 if celular else 26, "logo-simbolo") +
         TT(44 if celular else 74, 42 if celular else 53, "Ouvira", 18 if celular else 22)]
    cx = W / 2
    x0 = (W - cw) / 2
    p.append(T(cx, topo - 50, "PASSO 3 DE 4 · CONECTE SUAS FERRAMENTAS", 11 if celular else 12, 700, C["primaria_escura"], "middle", ls=1.2))
    bw, gap = (40, 8) if celular else (48, 8)
    tot = 4 * bw + 3 * gap
    for k in range(4):
        p.append(R(cx - tot / 2 + k * (bw + gap), topo - 32, bw, 6, 3, C["primaria"] if k <= 2 else C["borda"]))
    x, w = x0 + pad, cw - 2 * pad
    partes = []
    y = topo + pad + 26
    tit = 24 if celular else 28
    if celular:
        partes.append(TT(x, y, "Conecte suas", tit) + TT(x, y + 30, "ferramentas", tit))
        y += 30
    else:
        partes.append(TT(x, y, "Conecte suas ferramentas", tit))
    txt, n = paragrafo(x, y + 30, "Com a agenda conectada, a Ouvira sabe das suas reuniões. Com as integrações, o resumo e as tarefas "
                       "vão direto para onde você já trabalha. Dá para conectar mais de uma conta e fazer isso depois.", w, 14 if celular else 15)
    partes.append(txt)
    y += 30 + n * (22 if celular else 23) + 14
    g, gh = grupo(x, y, w, "Agendas", AGENDAS)
    partes += g
    y += gh + 20
    g, gh = grupo(x, y, w, "Para onde mandar o resumo", INTEGRACOES)
    partes += g
    y += gh + 32
    if celular:
        partes.append(R(x, y, w, 44, 8, C["primaria"]) + T(x + w / 2, y + 27, "Continuar", 15, 600, "#FFFFFF", "middle"))
        y += 56
        partes.append(T(x, y + 22, "Voltar", 14, 600, C["texto_sec"]) + T(x + w, y + 22, "Pular por agora", 14, 600, C["texto_sec"], "end"))
        y += 34
    else:
        b1, _ = btn(0, 0, "Voltar", "sec", None, 40)
        b2, w2 = btn(0, 0, "Continuar", "pri", None, 40)
        b3, w3 = btn(0, 0, "Pular por agora", "sec", None, 40)
        partes.append(em(x, y, b1) + em(x + w - w2, y, b2) + em(x + w - w2 - 8 - w3, y, b3))
        y += 40
    y += pad
    p.append(R(x0 + .5, topo + .5, cw - 1, y - topo - 1, 20 if celular else 28, "#FFFFFF", C["borda"]))
    p += partes
    return p, round(y + (24 if celular else 60))


def aviso_continuar(y):
    """ContinueOnboardingNotice + aviso de conectado (AgendaView.tsx, na volta do OAuth)."""
    X0, CW = agenda.X0, agenda.CW
    p = [R(X0 + .5, y + .5, CW - 1, 55, 6, C["info_bg"], C["primaria_borda"]) + I("info", X0 + 14, y + 20, 16, C["primaria"]),
         T(X0 + 40, y + 33, "Você estava nas boas-vindas. Quer continuar de onde parou?", 13, 400, C["texto"])]
    b, bw = btn(0, 0, "Continuar as boas-vindas", "pri", None, 32)
    p.append(em(X0 + CW - 12 - bw, y + 12, b))
    y2 = y + 56 + 16
    p.append(R(X0 + .5, y2 + .5, CW - 1, 43, 6, C["sucesso_bg"], C["sucesso"]) + I("check", X0 + 14, y2 + 14, 16, C["sucesso"]) +
             T(X0 + 40, y2 + 27, "Google Calendar conectado. Suas próximas reuniões já aparecem abaixo.", 13, 400, C["texto"]))
    return p, 56 + 16 + 44


def tela_agenda_volta():
    return agenda.pagina([aviso_continuar, lambda y: agenda.card_agendas(y, True), lambda y: agenda.card_regra(y)])


def tela_conta_rever():
    """AccountView.tsx: o card do perfil ganha a linha "Ver as boas-vindas de novo"; o resto desce 48 px."""
    pro.H = 948
    base = len(pro.casca(3)) + len(pro.cabecalho("Conta e uso"))
    p = pro.tela_conta()
    x0, cw = pro.SB + 28 + 220, 900
    velho, novo = pro.card(x0, 112, cw, 96), pro.card(x0, 112, cw, 144)
    out = []
    for k, parte in enumerate(p):
        if parte == velho:
            out.append(novo)
            continue
        m = re.search(r'\by="([\d.]+)"', parte)
        if k >= base and m and float(m.group(1)) >= 220:
            parte = em(0, 48, parte)
        out.append(parte)
    out += [LN(x0 + 1, 208, cw - 2),
            T(x0 + 20, 237, "Quer rever o que a Ouvira faz ou conectar suas agendas e ferramentas?", 12, 400, C["texto_mudo"]),
            T(x0 + cw - 20, 237, "Ver as boas-vindas de novo", 13, 600, C["primaria"], "end")]
    return out


def main():
    p, h = passo_conexoes(1440, 600, 40, 160)
    salvar("01-boas-vindas-conexoes.svg", p, 1440, max(900, h))
    p, h = passo_conexoes(390, 358, 20, 120, celular=True)
    salvar("02-boas-vindas-conexoes-celular.svg", p, 390, h)
    p, h = tela_agenda_volta()
    salvar("03-agenda-continuar-boas-vindas.svg", p, 1440, h)
    salvar("04-conta-rever-boas-vindas.svg", tela_conta_rever(), 1440, 948)


if __name__ == "__main__":
    main()
