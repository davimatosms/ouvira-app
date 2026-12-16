"""Reunião pronta: "Copiar" no Resumo, nas Decisões e nas Tarefas (issue #242).

Cada seção com conteúdo ganha um botão "Copiar" no cabeçalho, no mesmo estilo do "Copiar" da transcrição.
O texto vai para a área de transferência e um aviso confirma ("Tarefas copiadas"). Seção vazia não tem botão.
Três telas desktop (1440x900) a partir da tela "Reunião pronta" da página app-web-pro, trocando a coluna da direita:
1. Aba Resumo: Copiar ao lado de Editar.
2. Aba Decisões: Copiar no cabeçalho.
3. Aba Tarefas: Copiar com foco (acabou de ser usado) e o aviso "Tarefas copiadas" no canto.

Uso: python3 -I docs/design/copiar-secoes/gerador.py
Depois: python3 -I docs/design/combinar.py docs/design/copiar-secoes "33 · Reunião: copiar resumo, decisões e tarefas" 3
Só usa a Paleta D. Sem gradiente nem filtro próprios.
"""
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.normpath(os.path.join(AQUI, "..", "app-web-pro")))
import gerador as pro  # noqa: E402

ui = pro.ui
C = ui.COR
T, R, I, LN, card, checkbox, avatar = pro.T, pro.R, pro.I, pro.LN, pro.card, pro.checkbox, pro.avatar
W, H, SB = pro.W, pro.H, pro.SB

X0, Y0 = SB + 28, 164
WL = 740
WR = W - SB - 56 - WL - 16
HH = H - Y0 - 24
XR = X0 + WL + 16


def salvar(nome, partes):
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}">\n'
           f'<rect id="fundo-pagina" width="{W}" height="{H}" fill="{C["fundo"]}"/>\n'
           + "\n".join(partes).replace("<text ", '<text font-variant-numeric="tabular-nums" ') + "\n</svg>\n")
    open(os.path.join(AQUI, nome), "w", encoding="utf-8").write(svg)
    print(nome, round(len(svg) / 1024), "KB")


def icone_copiar(x, y, cor):
    """Dois retângulos sobrepostos (o CopyIcon do app), em 14 px."""
    return (R(x + 4.5, y + 4.5, 9, 9, 2, "none", cor) +
            f'<path d="M{x + 2.5} {y + 10.5}V{y + 3.5}a1 1 0 0 1 1-1h7" fill="none" stroke="{cor}" stroke-width="1.4" stroke-linecap="round"/>')


def botao_ghost(xd, y, label, icone, foco=False):
    """Botão fantasma de 24 px (Copiar / Editar), alinhado pela direita em xd. Devolve (svg, largura)."""
    w = round(ui.larg_texto(label, 12, 500) + 32)
    x = xd - w
    out = R(x, y, w, 24, 6, C["hover_bg"] if foco else "none")
    if foco:
        out += R(x - 2, y - 2, w + 4, 28, 8, "none", C["primaria"])
    out += (icone_copiar(x + 6, y + 5, C["texto_sec"]) if icone == "copiar" else I("lapis", x + 6, y + 5, 14, C["texto_sec"]))
    out += T(x + 24, y + 16, label, 12, 500, C["texto_sec"])
    return out, w


def abas(ativa):
    p = [card(XR, Y0, WR, HH)]
    tx = XR + 20
    for i, lab in enumerate(["Resumo", "Decisões 3", "Tarefas 4"]):
        cw = ui.larg_texto(lab, 13, 600)
        p.append(T(tx, Y0 + 31, lab, 13, 600, C["texto"] if i == ativa else C["texto_mudo"]))
        if i == ativa:
            p.append(R(tx, Y0 + 45, round(cw), 2, 1, C["primaria"]))
        tx += cw + 24
    p.append(LN(XR, Y0 + 46, WR))
    return p


def cabecalho_secao(y, rotulo, botoes):
    p = [T(XR + 20, y + 16, rotulo, 11, 600, C["texto_mudo"], ls=0.8)]
    xd = XR + WR - 20
    for label, icone, foco in botoes:
        b, w = botao_ghost(xd, y, label, icone, foco)
        p.append(b)
        xd -= w + 4
    return p


def coluna_resumo():
    p = abas(0)
    sy = Y0 + 66
    p += cabecalho_secao(sy, "RESUMO", [("Editar", "lapis", False), ("Copiar", "copiar", False)])
    res = ["A equipe revisou o escopo do primeiro trimestre e confirmou o atraso na integração de pagamentos.",
           "O lançamento da versão 2 foi remarcado para 15 de fevereiro, considerando cinco dias úteis de QA.",
           "O suporte precisa de duas contratações para dezembro; o pedido vai à diretoria na terça-feira."]
    yy = sy + 48
    for r in res:
        ls_ = ui.quebrar(r, 13, WR - 72)
        p.append(ui.circulo(XR + 24, yy - 4, 2, C["texto_mudo"]))
        for k, l in enumerate(ls_):
            p.append(T(XR + 36, yy + k * 19, l, 13, 400, C["texto"]))
        yy += len(ls_) * 19 + 8
    p.append(LN(XR + 20, yy + 6, WR - 40))
    p.append(T(XR + 20, yy + 34, "FALANTES", 11, 600, C["texto_mudo"], ls=0.8))
    yy += 50
    for i, nome in enumerate(pro.NOMES[:4]):
        p.append(avatar(XR + 20, yy, 24, pro.INI[i], i, False))
        p.append(R(XR + 54.5, yy - 3.5, WR - 75, 31, 6, "#FFFFFF", C["borda_forte"]) + T(XR + 66, yy + 16, nome, 13, 400, C["texto"]))
        yy += 40
    return p


def coluna_decisoes():
    p = abas(1)
    sy = Y0 + 66
    p += cabecalho_secao(sy, "DECISÕES · 3", [("Copiar", "copiar", False)])
    yy = sy + 52
    for d in ["Lançar a versão 2 em 15 de fevereiro", "Levar pedido de vagas à diretoria",
              "Confirmar homologação do parceiro por escrito"]:
        p.append(I("check", XR + 20, yy - 12, 14, C["sucesso"]) + T(XR + 42, yy, d, 13, 500))
        yy += 28
    return p


def coluna_tarefas():
    p = abas(2)
    sy = Y0 + 66
    p += cabecalho_secao(sy, "TAREFAS · 4 ABERTAS", [("Copiar", "copiar", True)])
    for k, l in enumerate(ui.quebrar("Sugeridas pela Ouvira a partir da conversa. Revise antes de compartilhar.", 12, WR - 40)):
        p.append(T(XR + 20, sy + 44 + k * 17, l, 12, 400, C["texto_mudo"]))
    yy = sy + 80
    for t, resp, idx, pz in [("Atualizar o cronograma da versão 2", "RC", 1, "sex, 05 dez"),
                             ("Alinhar data de homologação com o parceiro", "RC", 1, "qua, 10 dez"),
                             ("Enviar projeção de tickets de novembro", "TN", 3, "seg, 08 dez"),
                             ("Apresentar pedido de vagas à diretoria", "MA", 0, "ter, 09 dez")]:
        p.append(checkbox(XR + 20, yy + 3))
        p.append(T(XR + 42, yy + 14, t, 13, 400))
        p.append(avatar(XR + 42, yy + 22, 16, resp, idx, False) + T(XR + 64, yy + 34, pz, 12, 400, C["texto_mudo"]))
        yy += 52
    return p


def aviso(texto):
    """Toast de sucesso no canto inferior direito, como o do app."""
    w = round(ui.larg_texto(texto, 13, 500) + 56)
    x, y = W - 24 - w, H - 24 - 44
    return (R(x, y, w, 44, 10, C["escuro"]) +
            I("check", x + 16, y + 14, 16, "#8FD6A8") +
            T(x + 40, y + 27, texto, 13, 500, "#FFFFFF"))


def tela(nome, coluna, toast=None):
    ui.reiniciar_ids()
    partes = pro.tela_pronta()
    corte = partes.index(card(XR, Y0, WR, HH))  # a coluna da direita da tela original começa aqui
    partes = partes[:corte] + coluna()
    if toast:
        partes.append(aviso(toast))
    salvar(nome, partes)


if __name__ == "__main__":
    tela("1-resumo-copiar.svg", coluna_resumo)
    tela("2-decisoes-copiar.svg", coluna_decisoes)
    tela("3-tarefas-copiadas.svg", coluna_tarefas, "Tarefas copiadas")
