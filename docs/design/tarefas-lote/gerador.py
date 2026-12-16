"""Tarefas: marcar várias como feitas de uma vez (issue #220).

"Selecionar" na barra de filtros troca as caixas da lista para seleção (a caixa normal conclui na hora).
Aparece a barra de ação com "Selecionar todas (N)" (só as abertas que estão na tela), a contagem,
"Cancelar" e "Marcar como feitas (N)". Se alguma falhar, o aviso diz quantas e elas continuam selecionadas.
Duas telas desktop (1440x900) a partir da tela de tarefas da página app-web-pro:
1. Lista com o botão "Selecionar".
2. Modo de seleção com 3 tarefas escolhidas e a barra de ação.

Uso: python3 -I docs/design/tarefas-lote/gerador.py
Depois: python3 -I docs/design/combinar.py docs/design/tarefas-lote "31 · Tarefas: marcar várias" 2
Só usa a Paleta D. Sem gradiente nem filtro próprios.
"""
import os
import re
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.normpath(os.path.join(AQUI, "..", "app-web-pro")))
import gerador as pro  # noqa: E402

ui = pro.ui
C = ui.COR
T, R, I, btn, checkbox = pro.T, pro.R, pro.I, pro.btn, pro.checkbox
W, H, SB = pro.W, pro.H, pro.SB
X0, LW, Y = SB + 28, W - SB - 56, 118
DESLOCA = 56  # a barra de ação empurra a lista para baixo


def salvar(nome, partes):
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}">\n'
           f'<rect id="fundo-pagina" width="{W}" height="{H}" fill="{C["fundo"]}"/>\n'
           + "\n".join(partes).replace("<text ", '<text font-variant-numeric="tabular-nums" ') + "\n</svg>\n")
    open(os.path.join(AQUI, nome), "w", encoding="utf-8").write(svg)
    print(nome, round(len(svg) / 1024), "KB")


def botao(xd, label, kind="sec"):
    """Botão de 32 px alinhado pela direita em xd; devolve (svg, x esquerdo)."""
    b, w = btn(0, 0, label, kind)
    return f'<g transform="translate({xd - w} {Y})">{b}</g>', xd - w


def barra_filtros(com_selecionar):
    """Busca, responsável, Selecionar e Exportar CSV, alinhados à direita como no app."""
    p, xd = [], W - 28
    b, xd = botao(xd, "Exportar CSV")
    p.append(b)
    if com_selecionar:
        b, xd = botao(xd - 8, "Selecionar")
        p.append(b)
    d, _ = pro.dropdown(xd - 8 - 170, Y, "Responsável: todos", 170)
    sx = xd - 8 - 170 - 8 - 176
    p.append(d + R(sx + .5, Y + .5, 175, 31, 6, "#FFFFFF", C["borda_forte"]) + I("busca", sx + 10, Y + 8, 16, C["texto_mudo"])
             + T(sx + 34, Y + 20.5, "Buscar tarefas", 13, 400, C["texto_mudo"]))
    return p


def base(desloca=0):
    p = pro.tela_tarefas()
    p = [x for x in p if "Responsável: todos" not in x and "Prazo: qualquer" not in x]
    if desloca:
        # parte da lista (do card para baixo) desce para dar lugar à barra de ação
        i = next(k for k, x in enumerate(p) if 'height="699"' in x or 'height="700"' in x)
        topo, lista = p[:i], p[i:]
        p = topo + [f'<g transform="translate(0 {desloca})">' + "\n".join(lista) + "</g>"]
    return p


def tela_lista():
    return base() + barra_filtros(True)


def tela_selecao():
    p = base(DESLOCA) + barra_filtros(False)
    by = 164
    p.append(R(X0 + .5, by + .5, LW - 1, 43, 8, "#F1F5FE", C["primaria_borda"]))
    p.append(R(X0 + 16, by + 15, 14, 14, 3, C["primaria"]) + R(X0 + 19, by + 21, 8, 2, 1, "#FFFFFF"))  # indeterminada
    p.append(T(X0 + 38, by + 26.5, "Selecionar todas (10)", 13, 500))
    p.append(T(X0 + 38 + ui.larg_texto("Selecionar todas (10)", 13, 500) + 16, by + 26.5, "3 selecionadas", 13, 400, C["texto_sec"]))
    b1, w1 = btn(0, 0, "Marcar como feitas (3)", "pri")
    b2, w2 = btn(0, 0, "Cancelar", "sec")
    p.append(f'<g transform="translate({X0 + LW - 12 - w1} {by + 6})">{b1}</g>')
    p.append(f'<g transform="translate({X0 + LW - 12 - w1 - 8 - w2} {by + 6})">{b2}</g>')
    # marca 3 caixas da lista (as 3 primeiras de "Esta semana") trocando a caixa vazia pela marcada
    svg = "\n".join(p)
    cont = [0]

    def troca(m):
        cont[0] += 1
        x, y = float(m.group(1)) - .5, float(m.group(2)) - .5
        return checkbox(x, y, True) if cont[0] in (3, 4, 6) else m.group(0)
    caixa = re.compile(r'<rect stroke="' + C["borda_forte"] + r'" stroke-width="1" x="([\d.]+)" y="([\d.]+)" width="13" height="13" rx="3" fill="#FFFFFF"/>')
    return [caixa.sub(troca, svg)]


if __name__ == "__main__":
    salvar("1-tarefas-selecionar.svg", tela_lista())
    salvar("2-tarefas-em-lote.svg", tela_selecao())
