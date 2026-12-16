"""App: lista de atalhos do teclado (issue #271).

"?" (fora de campos de texto) ou o link "Atalhos" no menu da conta abre a janela "Atalhos do teclado":
foco preso, Esc fecha e o foco volta para onde estava. Os atalhos são os de hoje, em dois grupos.
Duas telas desktop (1440x900) sobre a lista de reuniões da página 12 (app-web-pro):
1. Menu da conta com o link "Atalhos ?" (com o ponteiro em cima).
2. A janela aberta.

Uso: python3 -I docs/design/atalhos/gerador.py
Depois: python3 -I docs/design/combinar.py docs/design/atalhos "38 · App: lista de atalhos do teclado" 2
Só usa a Paleta D. Sem gradiente nem filtro próprios.
"""
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.normpath(os.path.join(AQUI, "..", "app-web-pro")))
import gerador as pro  # noqa: E402

ui = pro.ui
C = ui.COR
T, TT, R, LN, kbd = pro.T, pro.TT, pro.R, pro.LN, pro.kbd
W, H, SB = pro.W, pro.H, pro.SB

GRUPOS = [
    ("EM QUALQUER TELA", None, [
        ("Buscar reuniões, falas e tarefas", [["/"]]),
        ("Buscar, mesmo com o cursor num campo", [["⌘", "K"]]),
        ("Mostrar esta lista de atalhos", [["?"]]),
        ("Fechar a janela ou o menu aberto", [["Esc"]]),
    ]),
    ("NA REUNIÃO", "Com a linha do tempo do áudio selecionada", [
        ("Ir para a fala anterior ou a próxima", [["←"], ["→"]]),
        ("Ir para a primeira ou a última fala", [["Home"], ["End"]]),
    ]),
]


def salvar(nome, partes):
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}">\n'
           f'<rect id="fundo-pagina" width="{W}" height="{H}" fill="{C["fundo"]}"/>\n'
           + "\n".join(partes).replace("<text ", '<text font-variant-numeric="tabular-nums" ') + "\n</svg>\n")
    open(os.path.join(AQUI, nome), "w", encoding="utf-8").write(svg)
    print(nome, round(len(svg) / 1024), "KB")


def link_atalhos(hover):
    """Linha "Atalhos ?" logo acima do uso do mês, no rodapé do menu."""
    y = H - 132 - 12 - 30
    p = []
    if hover:
        p.append(R(12, y, SB - 24, 30, 6, C["hover_bg"]))
    p.append(T(22, y + 19.5, "Atalhos", 12, 500, C["texto_sec"] if hover else C["texto_mudo"]))
    k, kw = kbd(0, 0, "?")
    p.append(f'<g transform="translate({SB - 22 - kw} {y + 5.5})">{k}</g>')
    if hover:
        # ponteiro do mouse
        px, py = 64, y + 16
        p.append(f'<path d="M{px} {py} l0 15 l4 -4 l3 6 l2.4 -1.2 l-3 -6 l5.6 0 z" fill="{C["texto"]}" stroke="#FFFFFF" stroke-width="1"/>')
    return p


def tela_link():
    p = pro.tela_reunioes()
    p += link_atalhos(True)
    return p


def combo(x, y, teclas):
    """Desenha as teclas da direita para a esquerda, terminando em x. Devolve as partes."""
    out, cx = [], x
    for i, c in enumerate(reversed(teclas)):
        for k in reversed(c):
            b, w = kbd(0, 0, k)
            cx -= w
            out.append(f'<g transform="translate({cx} {y})">{b}</g>')
            cx -= 3
        if i < len(teclas) - 1:
            cx -= 4
            out.append(T(cx, y + 14, "ou", 11, 400, C["texto_mudo"], "end"))
            cx -= ui.larg_texto("ou", 11, 400) + 5
    return out


def tela_modal():
    p = pro.tela_reunioes()
    p += link_atalhos(False)
    p.append(R(0, 0, W, H, 0, C["escuro"]).replace("/>", ' opacity="0.4"/>', 1))
    mw = 480
    linhas = sum(len(g[2]) for g in GRUPOS)
    mh = 24 + 44 + sum(26 + (18 if g[1] else 0) + 8 + len(g[2]) * 41 + 20 for g in GRUPOS) + 4
    mx, my = round((W - mw) / 2), round((H - mh) / 2)
    p.append(R(mx + .5, my + .5, mw - 1, mh - 1, 8, "#FFFFFF", C["borda"]))
    p.append(TT(mx + 24, my + 44, "Atalhos do teclado", 20))
    p.append(ui.icone("x", mx + mw - 44, my + 24, 18, C["texto_mudo"], 1.6))
    y = my + 24 + 44 + 20
    for titulo, nota, itens in GRUPOS:
        p.append(T(mx + 24, y + 12, titulo, 12, 600, C["texto_mudo"], ls=0.7))
        y += 18
        if nota:
            p.append(T(mx + 24, y + 12, nota, 12, 400, C["texto_mudo"]))
            y += 18
        y += 8
        bh = len(itens) * 41
        p.append(R(mx + 24.5, y + .5, mw - 49, bh - 1, 6, "#FFFFFF", C["borda"]))
        for i, (desc, teclas) in enumerate(itens):
            ly = y + i * 41
            if i:
                p.append(LN(mx + 25, ly, mw - 50))
            p.append(T(mx + 36, ly + 25, desc, 13, 400, C["texto"]))
            p += combo(mx + mw - 36, ly + 11, teclas)
        y += bh + 20
    assert linhas == 6
    return p


if __name__ == "__main__":
    salvar("1-link-atalhos.svg", tela_link())
    salvar("2-janela-atalhos.svg", tela_modal())
