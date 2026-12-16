"""Busca do app: atalhos "/" e Ctrl/Cmd+K (issue #219).

O campo de busca do topo mostra as duas teclas ("/" e "⌘K" no Mac, "Ctrl K" no Windows e Linux). Com o
campo focado, a dica vira "Esc", que limpa e fecha. Duas telas desktop (1440x900) a partir da tela de
reuniões da página app-web-pro:
1. Campo em repouso, com a dica dos atalhos (Windows: "Ctrl K").
2. Campo focado depois do atalho, com texto digitado e a dica "Esc".

Uso: python3 -I docs/design/atalho-busca/gerador.py
Depois: python3 -I docs/design/combinar.py docs/design/atalho-busca "30 · Busca: atalhos de teclado" 2
Só usa a Paleta D. Sem gradiente nem filtro próprios.
"""
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.normpath(os.path.join(AQUI, "..", "app-web-pro")))
import gerador as pro  # noqa: E402

ui = pro.ui
C = ui.COR
T, R, I, kbd = pro.T, pro.R, pro.I, pro.kbd
W, H, SB = pro.W, pro.H, pro.SB
BX, BY, BW = SB + 24, 10, 380


def salvar(nome, partes):
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}">\n'
           f'<rect id="fundo-pagina" width="{W}" height="{H}" fill="{C["fundo"]}"/>\n'
           + "\n".join(partes).replace("<text ", '<text font-variant-numeric="tabular-nums" ') + "\n</svg>\n")
    open(os.path.join(AQUI, nome), "w", encoding="utf-8").write(svg)
    print(nome, round(len(svg) / 1024), "KB")


def teclas(dicas):
    """Teclas alinhadas à direita do campo, 4 px entre elas."""
    larg = [kbd(0, 0, d)[1] for d in dicas]
    x = BX + BW - 8 - sum(larg) - 4 * (len(dicas) - 1)
    out = ""
    for d, w in zip(dicas, larg):
        out += kbd(x, BY + 6, d)[0]
        x += w + 4
    return out


def campo(focado, texto=""):
    tampa = R(BX - 4, BY - 4, BW + 8, 40, 0, "#FFFFFF")  # cobre o campo da tela base
    if focado:
        caixa = R(BX - 2.5, BY - 2.5, BW + 5, 36, 8, "none", C["primaria_suave"]) + R(BX - 1.5, BY - 1.5, BW + 3, 34, 7, "none", C["primaria_suave"])
        caixa += R(BX + .5, BY + .5, BW - 1, 31, 6, "#FFFFFF", C["primaria"])
    else:
        caixa = R(BX + .5, BY + .5, BW - 1, 31, 6, C["fundo"], C["borda"])
    busca = I("busca", BX + 12, BY + 8, 16, C["texto_mudo"])
    if texto:
        tx = T(BX + 36, BY + 20.5, texto, 13, 400, C["texto"])
        cursor = R(BX + 36 + round(ui.larg_texto(texto, 13, 400)) + 1, BY + 8, 1, 16, 0, C["texto"])
    else:
        tx = T(BX + 36, BY + 20.5, "Buscar reuniões, falas e tarefas", 13, 400, C["texto_mudo"])
        cursor = ""
    return tampa + caixa + busca + tx + cursor + teclas(["Esc"] if focado else ["/", "Ctrl K"])


def nota(linhas):
    """Legenda embaixo da tabela, à esquerda (não cobre o título nem os filtros)."""
    h = 14 + 18 * len(linhas)
    x, y = SB + 28, H - 4 - h
    out = R(x, y, 520, h, 8, "#FFFFFF", C["borda_forte"])
    for i, l in enumerate(linhas):
        out += T(x + 14, y + 21 + 18 * i, l, 12, 400 if i else 600, C["texto"] if i == 0 else C["texto_sec"])
    return out


def tela_repouso():
    p = pro.tela_reunioes()
    p.append(campo(False))
    p.append(nota(["Atalhos da busca", "“/” foca a busca quando você não está digitando em outro campo.",
                       "Ctrl+K (⌘K no Mac) foca de qualquer tela; Enter leva à lista filtrada."]))
    return p


def tela_focada():
    p = pro.tela_reunioes()
    p.append(campo(True, "planejamento"))
    p.append(nota(["Campo focado", "A dica vira “Esc”: limpa o texto e tira o foco do campo.",
                       "Com uma janela aberta, os atalhos não agem."]))
    return p


if __name__ == "__main__":
    salvar("1-busca-atalhos.svg", tela_repouso())
    salvar("2-busca-focada.svg", tela_focada())
