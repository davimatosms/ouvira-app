"""Integrações para desenvolvedores: servidor MCP (Claude / ChatGPT) e webhooks de saída.

Telas desktop (1440 de largura), tiradas de web/components/app/DeveloperCards.tsx (página Integrações):
  01  cards do MCP e de Webhooks: endereço do servidor, token criado, webhook ativo e um desativado, formulário "Novo webhook"
  02  token do MCP gerado: aviso "Copie o token agora" com Copiar token / Já guardei
  03  janela "Webhook criado" com o segredo (só aparece uma vez) e como conferir a assinatura
A janela "Entregas" já está na página 16 (docs/design/app-web-dezembro, tela 05), e o card de integrações
(Slack, Notion, Trello...) na página 14 (docs/design/app-web-novos, tela 08); aqui os cards começam no do MCP.

Reaproveita os helpers de docs/design/app-web-pro/gerador.py e o modal de docs/design/app-web-novos/gerador.py.

Uso: python3 -I docs/design/desenvolvedores/gerador.py
Depois: python3 -I docs/design/combinar.py docs/design/desenvolvedores "19 · Webhooks e MCP"
Só usa a Paleta D (o bg-sand do código é o hover_bg do kit).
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
T, TT, R, I, LN, btn, checkbox = pro.T, pro.TT, pro.R, pro.I, pro.LN, pro.btn, pro.checkbox
W, SB = 1440, pro.SB
X0, CW = SB + 28, 900
MONO = "ui-monospace, SFMono-Regular, Menlo, monospace"

# menu como o do app (web/components/app/Shell.tsx); a página Integrações não acende nenhum item
ui._ICONES.setdefault("calendario", "M5 5h14v15H5z M5 10h14 M9 3v4 M15 3v4")
ui._ICONES.setdefault("cartao", "M3 6h18v12H3z M3 10h18 M7 15h4")
pro.MENU = [("lista", "Reuniões"), ("calendario", "Agenda"), ("tarefas", "Tarefas"), ("balao", "Perguntar"),
            ("cartao", "Planos"), ("usuario", "Conta e uso")]

EVENTOS = [("Reunião pronta", "com resumo, decisões e tarefas"), ("Reunião falhou", "com o código do erro"),
           ("Tarefas criadas", "as tarefas que a IA encontrou")]
SERVIDOR = "https://api.ouvira.app/mcp"
TOKEN = "ouv_Q7mZ2xKp9TfL4aVb8NcR1sWd6YhJ3eUg5oIk0nBtXq"
SEGREDO = "whsec_9f3K2mPq7ZxL1vB8nC4tR6yW0aS5dE3gH7jU2kI9oM"


# ------------------------------------------------------------ peças
def em(x, y, b):
    return f'<g transform="translate({x} {y})">{b}</g>'


def salvar(nome, partes, h):
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{h}" viewBox="0 0 {W} {h}">\n'
           f'<rect id="fundo-pagina" width="{W}" height="{h}" fill="{C["fundo"]}"/>\n'
           + "\n".join(partes).replace("<text ", '<text font-variant-numeric="tabular-nums" ') + "\n</svg>\n")
    open(os.path.join(AQUI, nome), "w", encoding="utf-8").write(svg)
    print(nome, round(len(svg) / 1024), "KB")


def linhas(x, y, texto, larg, tam=12, cor=None, peso=400, lh=1.5):
    ls = ui.quebrar(texto, tam, larg, peso)
    return ui.txt(x, y, "\n".join(ls), tam, peso, cor or C["texto_mudo"], lh=lh), len(ls)


def mono(x, y, s, tam=12, cor=None):
    return (f'<text font-family="{MONO}" font-size="{tam}" fill="{cor or C["texto"]}"><tspan x="{x}" y="{y}">{s}</tspan></text>')


def bloco_codigo(x, y, w, s, fill=None):
    return R(x, y, w, 32, 6, fill or C["hover_bg"]) + mono(x + 12, y + 20.5, s)


def b(x, y, label, kind="sec", h=28, fim=False):
    out, w = btn(0, 0, label, kind, h=h)
    return em(x - w if fim else x, y, out), w


def b_perigo(x, y, label, fim=True):
    return b(x, y, label, "perigo", fim=fim)


def cartao(y, h):
    return R(X0 + .5, y + .5, CW - 1, h - 1, 8, "#FFFFFF", C["borda"])


def cabeca(y, titulo):
    return [T(X0 + 20, y + 27.5, titulo, 14, 600), LN(X0 + 1, y + 44, CW - 2)], 45


def campo(x, y, w, valor=None, dica=""):
    return (R(x + .5, y + .5, w - 1, 35, 6, "#FFFFFF", C["borda_forte"]) +
            T(x + 12, y + 23, valor or dica, 14, 400, C["texto"] if valor else C["desabilitado_txt"]))


def toast(texto, h):
    tw = round(ui.larg_texto(texto, 13, 500) + 52)
    return (R(W - 24 - tw, h - 64, tw, 40, 8, C["escuro"]) + I("check", W - 24 - tw + 14, h - 52, 16, C["sucesso_bg"]) +
            T(W - 24 - tw + 38, h - 39.5, texto, 13, 500, "#FFFFFF"))


# ------------------------------------------------------------ card do MCP
def card_mcp(y, token_novo=False):
    p, hh = cabeca(y, "Conectar ao Claude / ChatGPT (MCP)")
    x, w = X0 + 20, CW - 40
    t, n = linhas(x, y + hh + 30, "Deixe o Claude ou o ChatGPT consultarem as suas reuniões: resumo, decisões, tarefas, busca na transcrição "
                  "e perguntas com citações. Só leitura, só o que você já pode ver (as suas e as das equipes). O áudio nunca sai do Ouvira.", w)
    p.append(t)
    yy = y + hh + 16 + n * 18 + 16
    p.append(T(x, yy + 14, "Endereço do servidor", 13, 600))
    yy += 22
    cb, cw_ = btn(0, 0, "Copiar", "sec")
    p.append(bloco_codigo(x, yy, w - 8 - cw_, SERVIDOR) + em(x + w - cw_, yy, cb))
    yy += 32 + 16
    tokens = [("Claude", "ouv_a1B2", "Criado em 11 de dez, 10:14 · usado em 14 de dez, 09:02")]
    if token_novo:
        tokens.insert(0, ("ChatGPT", "ouv_Q7mZ", "Criado em 14 de dez, 15:20 · ainda não usado"))
    for i, (nome, pref, meta) in enumerate(tokens):
        p.append(LN(x, yy, w) if i else LN(x, yy, w))
        p.append(T(x, yy + 26, nome, 13, 500) + mono(x + ui.larg_texto(nome, 13, 500) + 6, yy + 26, pref + "…", 12, C["texto_mudo"]))
        p.append(T(x, yy + 44, meta, 12, 400, C["texto_mudo"]))
        p.append(b_perigo(x + w, yy + 14, "Revogar")[0])
        yy += 58
    p.append(LN(x, yy, w))
    yy += 12
    gb, gw = btn(0, 0, "Gerar token", "pri", h=36)
    p.append(campo(x, yy, w - 8 - gw, "ChatGPT" if token_novo else "Claude") + em(x + w - gw, yy, gb))
    yy += 36
    if token_novo:
        nh = 128
        p.append(R(x + .5, yy + 12.5, w - 1, nh - 1, 6, C["sucesso_bg"], C["sucesso"]))
        p.append(T(x + 14, yy + 36, "Copie o token agora: ele só aparece desta vez.", 13, 600, C["sucesso"]))
        p.append(bloco_codigo(x + 14, yy + 48, w - 28, TOKEN, "#FFFFFF"))
        b1, w1 = b(x + 14, yy + 92, "Copiar token", "pri")
        p.append(b1 + b(x + 14 + w1 + 8, yy + 92, "Já guardei")[0])
        yy += 12 + nh
    yy += 20
    cw2 = (w - 12) / 2
    passos = [("No Claude", ["Abra Configurações, Conectores, e escolha “Adicionar conector personalizado”.",
                             "Cole o endereço do servidor acima.",
                             "Quando pedir autenticação, informe o token como chave de acesso (cabeçalho Authorization: Bearer)."]),
              ("No ChatGPT", ["Ative o modo desenvolvedor em Configurações, Conectores.", "Crie um conector MCP com o endereço do servidor.",
                              "Informe o token como chave de acesso (Bearer)."])]
    caixas, alt = [], 0
    for j, (tit, itens) in enumerate(passos):
        bx = x + j * (cw2 + 12)
        q = [T(bx + 16, yy + 26, tit, 13, 600)]
        ly = yy + 48
        for k, it in enumerate(itens):
            t, n = linhas(bx + 32, ly, it, cw2 - 48, 12, C["texto_sec"], lh=1.6)
            q.append(T(bx + 16, ly, f"{k + 1}.", 12, 400, C["texto_sec"]) + t)
            ly += n * 19.2
        alt = max(alt, ly - yy)
        caixas.append((bx, q))
    for bx, q in caixas:
        p.append(R(bx, yy, cw2, alt + 6, 6, C["fundo"]))
        p += q
    yy += alt + 6 + 12
    t, n = linhas(x, yy + 14, "As telas dos dois serviços mudam com frequência; se algo estiver em outro lugar, procure por “conector personalizado” "
                  "ou “MCP”. O login com um clique (OAuth) virá numa próxima etapa; por enquanto o acesso é pelo token. "
                  "Trate o token como uma senha e revogue se vazar.", w)
    p.append(t)
    yy += n * 18 + 16
    h = yy - y
    return [cartao(y, h)] + p, h


# ------------------------------------------------------------ card de webhooks
def card_webhooks(y):
    p, hh = cabeca(y, "Webhooks")
    x, w = X0 + 20, CW - 40
    t, n = linhas(x, y + hh + 30, "O Ouvira avisa o seu sistema (Zapier, Make, n8n ou um servidor seu) quando algo acontece numa reunião. "
                  "Só endereços https públicos. Cada envio leva a assinatura Ouvira-Signature (HMAC-SHA256) para você conferir que veio "
                  "de nós, e falhas são tentadas de novo até 5 vezes.", w)
    p.append(t)
    yy = y + hh + 16 + n * 18 + 8
    hooks = [("https://hooks.zapier.com/hooks/catch/123456/abcdef/", "Reunião pronta, Tarefas criadas", None),
             ("https://n8n.minhaempresa.com.br/webhook/ouvira", "Reunião pronta, Reunião falhou",
              "Desativado: Desativado depois de 15 falhas seguidas.")]
    for i, (url, evs, desat) in enumerate(hooks):
        if i:
            p.append(LN(x, yy, w))
        p.append(T(x, yy + 28, url, 13, 500) + T(x, yy + 46, evs, 12, 400, C["texto_mudo"]))
        rh = 64
        if desat:
            p.append(T(x, yy + 64, desat, 12, 500, C["erro"]))
            rh += 18
        xr = x + w
        b4, w4 = b_perigo(xr, yy + 18, "Apagar")
        xr -= w4 + 8
        b3, w3 = b(xr, yy + 18, "Reativar" if desat else "Pausar", "pri" if desat else "sec", fim=True)
        xr -= w3 + 8
        b2, w2 = b(xr, yy + 18, "Entregas", fim=True)
        xr -= w2 + 8
        b1, _ = b(xr, yy + 18, "Testar", fim=True)
        p.append(b1 + b2 + b3 + b4)
        yy += rh
    yy += 12
    p.append(LN(x, yy, w))
    yy += 16
    p.append(T(x, yy + 14, "Novo webhook", 13, 600))
    yy += 22
    p.append(campo(x, yy, w, dica="https://seu-sistema.com/ouvira"))
    yy += 36 + 12
    for k, (ev, dica) in enumerate(EVENTOS):
        p.append(checkbox(x, yy + 1, k == 0) + T(x + 22, yy + 12, ev, 13, 500) +
                 T(x + 22 + ui.larg_texto(ev + " ", 13, 500), yy + 12, "· " + dica, 13, 400, C["texto_mudo"]))
        yy += 24
    yy += 6
    p.append(R(x, yy, round(ui.larg_texto("Adicionar webhook", 13, 500) + 28), 36, 6, C["desabilitado_bg"]) +
             T(x + 14, yy + 22.5, "Adicionar webhook", 13, 500, C["desabilitado_txt"]))
    yy += 36 + 20
    h = yy - y
    return [cartao(y, h)] + p, h


# ------------------------------------------------------------ telas
def pagina(cards, toast_txt=None, h_fixa=None):
    corpo, y = [], 120
    for fn in cards:
        p, h = fn(y)
        corpo += p
        y += h + 16
    h = h_fixa or max(900, round(y + 24))
    pro.H = h
    p = pro.casca(-1) + pro.cabecalho("Integrações") + corpo
    if toast_txt:
        p.append(toast(toast_txt, h))
    return p, h


def tela_cards():
    return pagina([lambda y: card_mcp(y), card_webhooks])


def tela_token():
    return pagina([lambda y: card_mcp(y, True)])


def tela_webhook_criado():
    p, h = pagina([card_webhooks, lambda y: card_mcp(y)], h_fixa=900)
    mw, mh = 520, 340
    m, mx, my = novos.modal("Webhook criado", mw, mh)
    p += m
    t, n = linhas(mx + 24, my + 86, "Guarde o segredo agora: ele só aparece desta vez. Use para conferir a assinatura de cada envio.",
                  mw - 48, 13, C["texto_sec"])
    p.append(t)
    yy = my + 72 + n * 19.5 + 12
    p.append(bloco_codigo(mx + 24, yy, mw - 48, SEGREDO))
    yy += 32 + 12
    t, n = linhas(mx + 24, yy + 14, "A assinatura vem em Ouvira-Signature: t=<hora>,v1=<hash>. O hash é o HMAC-SHA256, em hexadecimal, "
                  "de <hora>.<corpo> com este segredo. Recuse envios com hora muito antiga.",
                  mw - 48)
    p.append(t)
    b2, w2 = btn(0, 0, "Já guardei", "pri")
    b1, w1 = btn(0, 0, "Copiar segredo", "sec")
    p.append(em(mx + mw - 24 - w2, my + mh - 56, b2) + em(mx + mw - 24 - w2 - 8 - w1, my + mh - 56, b1))
    return p, h


TELAS = [("01-integracoes-mcp-webhooks", tela_cards), ("02-mcp-token-gerado", tela_token), ("03-webhook-criado", tela_webhook_criado)]

if __name__ == "__main__":
    for nome, fn in TELAS:
        partes, h = fn()
        salvar(nome + ".svg", partes, h)
