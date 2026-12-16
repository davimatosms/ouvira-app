"""Tarefas: botão "Exportar CSV" (issue #198). O CSV sai da lista na tela, com os filtros aplicados.

Duas telas desktop (1440x900) a partir da tela de tarefas da página app-web-pro:
1. Lista de tarefas com busca, responsável e o botão "Exportar CSV" na barra de filtros.
2. Busca sem resultado: o botão fica desabilitado (não há o que baixar).

Uso: python3 -I docs/design/tarefas-csv/gerador.py
Depois: python3 -I docs/design/combinar.py docs/design/tarefas-csv "28 · Tarefas: exportar CSV" 2
Só usa a Paleta D. Sem gradiente nem filtro próprios.
"""
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.normpath(os.path.join(AQUI, "..", "app-web-pro")))
import gerador as pro  # noqa: E402

ui = pro.ui
C = ui.COR
T, R, I, btn, card, casca, cabecalho = pro.T, pro.R, pro.I, pro.btn, pro.card, pro.casca, pro.cabecalho
W, H, SB = pro.W, pro.H, pro.SB
X0, LW, Y = SB + 28, W - SB - 56, 118


def salvar(nome, partes):
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}">\n'
           f'<rect id="fundo-pagina" width="{W}" height="{H}" fill="{C["fundo"]}"/>\n'
           + "\n".join(partes).replace("<text ", '<text font-variant-numeric="tabular-nums" ') + "\n</svg>\n")
    open(os.path.join(AQUI, nome), "w", encoding="utf-8").write(svg)
    print(nome, round(len(svg) / 1024), "KB")


def baixar(x, y, cor):
    """Ícone de download (seta para baixo sobre a linha), 16 px, no traço dos ícones do app."""
    return (f'<g transform="translate({x} {y}) scale(0.6667)" fill="none" stroke="{cor}" stroke-width="2.4" '
            f'stroke-linecap="round" stroke-linejoin="round"><path d="M12 4v11M7 11l5 5 5-5M5 20h14"/></g>')


def barra(busca, desab=False):
    """Busca, responsável e Exportar CSV, alinhados à direita como no app."""
    label = "Exportar CSV"
    bw = round(ui.larg_texto(label, 13, 500) + 28 + 22)
    bx = W - 28 - bw
    b = (R(bx + .5, Y + .5, bw - 1, 31, 6, "#FFFFFF", C["borda_forte"]) + baixar(bx + 12, Y + 8, C["texto"])
         + T(bx + 34, Y + 20.5, label, 13, 500, C["texto"]))
    if desab:
        b = f'<g opacity="0.45">{b}</g>'
    d, dw = pro.dropdown(bx - 8 - 170, Y, "Responsável: todos", 170)
    sx = bx - 8 - 170 - 8 - 176
    s = (R(sx + .5, Y + .5, 175, 31, 6, "#FFFFFF", C["borda_forte"]) + I("busca", sx + 10, Y + 8, 16, C["texto_mudo"])
         + T(sx + 34, Y + 20.5, busca or "Buscar tarefas", 13, 400, C["texto"] if busca else C["texto_mudo"]))
    return [s, d, b]


def tela_lista():
    p = pro.tela_tarefas()
    p = [x for x in p if "Responsável: todos" not in x and "Prazo: qualquer" not in x]
    return p + barra("")


def tela_sem_resultado():
    p = casca(1)
    p += cabecalho("Tarefas", "12 abertas")
    xx = X0
    for i, t in enumerate(["Abertas  12", "Concluídas  8", "Todas  20"]):
        cw = round(ui.larg_texto(t, 13, 500) + 24)
        if i == 0:
            p.append(R(xx, Y, cw, 30, 6, C["primaria_suave"]) + T(xx + 12, Y + 19.5, t, 13, 600, C["primaria"]))
        else:
            p.append(T(xx + 12, Y + 19.5, t, 13, 500, C["texto_sec"]))
        xx += cw + 4
    p += barra("orçamento", desab=True)
    cy = 164
    p.append(card(X0, cy, LW, 220))
    cx = X0 + LW / 2
    p.append(T(cx, cy + 96, "Nenhuma tarefa com “orçamento”", 16, 600, C["texto"], "middle"))
    p.append(T(cx, cy + 122, "Tente outra palavra ou limpe a busca.", 13, 400, C["texto_sec"], "middle"))
    return p


TELAS = [("01-exportar-csv", tela_lista), ("02-sem-resultado", tela_sem_resultado)]

if __name__ == "__main__":
    for nome, fn in TELAS:
        salvar(nome + ".svg", fn())
