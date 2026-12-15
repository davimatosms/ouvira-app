"""Conta e uso: "Sair de todos os dispositivos" (issue #183, rota POST /api/me/logout-all).

Três telas desktop (1440x900) no estilo das páginas 12 e 13 (app-web-pro / app-web-novos):
1. Card "Dados e privacidade" com a linha nova entre "Exportar meus dados" e "Excluir conta".
2. Confirmação: "Você vai precisar entrar de novo em todos os aparelhos, inclusive neste."
3. Erro de rede na confirmação: mensagem em PT-BR, continua logado e pode tentar de novo.

Uso: python3 -I docs/design/conta-sessoes/gerador.py
Depois: python3 -I docs/design/combinar.py docs/design/conta-sessoes "26 · Conta: sair de todos os dispositivos" 3
Só usa a Paleta D. Sem gradiente nem filtro próprios.
"""
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.normpath(os.path.join(AQUI, "..", "app-web-pro")))
import gerador as pro  # noqa: E402

ui = pro.ui
C = ui.COR
T, TT, R, LN, card, btn = pro.T, pro.TT, pro.R, pro.LN, pro.card, pro.btn
W, H, SB = pro.W, pro.H, pro.SB
CONFIRMA = "Você vai precisar entrar de novo em todos os aparelhos, inclusive neste."
ERRO = "Sem conexão com o servidor. Confira sua internet e tente de novo."


def salvar(nome, partes):
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}">\n'
           f'<rect id="fundo-pagina" width="{W}" height="{H}" fill="{C["fundo"]}"/>\n'
           + "\n".join(partes).replace("<text ", '<text font-variant-numeric="tabular-nums" ') + "\n</svg>\n")
    open(os.path.join(AQUI, nome), "w", encoding="utf-8").write(svg)
    print(nome, round(len(svg) / 1024), "KB")


def em(x, y, b):
    return f'<g transform="translate({x} {y})">{b}</g>'


def linha(cx, y, cw, titulo, texto, rotulo, tipo, icone, cor_titulo=None):
    b, bw = btn(0, 0, rotulo, tipo, icone)
    return [LN(cx, y, cw), T(cx + 20, y + 30, titulo, 13, 500, cor_titulo),
            T(cx + 20, y + 49, texto, 12, 400, C["texto_mudo"]), em(cx + cw - 20 - bw, y + 20, b)]


def conta():
    p = pro.casca(3)
    p += pro.cabecalho("Conta e uso")
    cx, cw = SB + 28 + 196, 900
    # navegação das seções (só desktop)
    for i, s in enumerate(("Perfil", "Uso do mês", "Preferências", "Integrações", "Equipes", "Coaching Trends")):
        p.append(T(SB + 38, 140 + i * 30, s, 13, 500, C["texto_sec"]))
    p.append(R(SB + 28, 302, 180, 30, 6, C["hover_bg"]) + T(SB + 38, 321, "Dados e privacidade", 13, 600, C["texto"]))
    y = 120
    h = 46 + 62 + 80 * 3
    p += [card(cx, y, cw, h), T(cx + 20, y + 30, "Dados e privacidade", 14, 600), LN(cx, y + 46, cw)]
    for k, l in enumerate(ui.quebrar("O áudio das reuniões fica guardado na sua conta por 7 dias no plano Grátis e por 1 ano nos planos pagos (ouvir de novo é do Pro). Você pode apagar o áudio de uma reunião quando quiser, em qualquer plano (a transcrição continua), e ele é apagado de vez ao fim do prazo.", 12, cw - 40)):
        p.append(T(cx + 20, y + 70 + k * 18, l, 12, 400, C["texto_mudo"]))
    yy = y + 114
    p += linha(cx, yy, cw, "Exportar meus dados", "Baixe transcrições, resumos, decisões e tarefas em JSON. Seus dados são seus (LGPD).",
               "Exportar", "sec", "upload")
    yy += 80
    p += linha(cx, yy, cw, "Sair de todos os dispositivos",
               "Encerra o acesso em todos os aparelhos e navegadores em que você entrou, inclusive neste.",
               "Sair de todos", "sec", "sair")
    yy += 80
    p += linha(cx, yy, cw, "Excluir conta", "Apaga perfil, reuniões, áudios guardados e transcrições em até 30 dias. Não dá para desfazer.",
               "Excluir conta", "perigo", "lixeira", C["erro"])
    return p


def modal(erro=False):
    p = conta()
    p.append(R(0, 0, W, H, 0, C["escuro"]).replace("/>", ' opacity="0.4"/>', 1))
    mw = 460
    mh = 196 + (72 if erro else 0)
    mx, my = (W - mw) / 2, (H - mh) / 2
    p.append(R(mx + .5, my + .5, mw - 1, mh - 1, 8, "#FFFFFF", C["borda"]))
    p.append(TT(mx + 24, my + 44, "Sair de todos os dispositivos?", 20))
    p.append(ui.icone("x", mx + mw - 44, my + 24, 18, C["texto_mudo"], 1.6))
    for k, l in enumerate(ui.quebrar(CONFIRMA, 14, mw - 48)):
        p.append(T(mx + 24, my + 84 + k * 22, l, 14, 400, C["texto_sec"]))
    by = my + mh - 56
    if erro:
        ny = my + 132
        p.append(R(mx + 24.5, ny + .5, mw - 49, 55, 6, C["erro_bg"], "#F2B8B8"))
        for k, l in enumerate(ui.quebrar(ERRO, 13, mw - 76)):
            p.append(T(mx + 38, ny + 23 + k * 19, l, 13, 400, "#991B1B"))
    b2, w2 = btn(0, 0, "Sair de todos", "pri", "sair")
    b1, w1 = btn(0, 0, "Cancelar", "sec")
    p.append(em(mx + mw - 24 - w2, by, b2) + em(mx + mw - 24 - w2 - 8 - w1, by, b1))
    return p


salvar("01-conta-sair-de-todos.svg", conta())
salvar("02-confirmar-sair-de-todos.svg", modal())
salvar("03-erro-de-rede.svg", modal(erro=True))
