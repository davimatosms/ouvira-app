"""Reunião pronta: menu "Baixar legendas" com .srt e .vtt (issue #241).

Ao lado de "Baixar texto", um botão "Baixar legendas" abre um menu com "Legendas .srt" e "Legendas .vtt".
O arquivo é gerado no navegador, uma legenda por trecho, com o nome do falante na frente da fala.
Só aparece com a reunião pronta e com transcrição. O menu abre pelo teclado (Enter, Espaço ou setas),
as setas andam entre as opções e Esc fecha e volta o foco ao botão.
Duas telas desktop (1440x900) a partir da tela "Reunião pronta" da página app-web-pro:
1. Cabeçalho com "Baixar texto" e "Baixar legendas" (menu fechado).
2. Menu aberto, com foco em "Legendas .srt".

Uso: python3 -I docs/design/legendas/gerador.py
Depois: python3 -I docs/design/combinar.py docs/design/legendas "34 · Reunião: baixar legendas .srt e .vtt" 2
Só usa a Paleta D. Sem gradiente nem filtro próprios.
"""
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.normpath(os.path.join(AQUI, "..", "app-web-pro")))
import gerador as pro  # noqa: E402

ui = pro.ui
C = ui.COR
T, R, I, LN = pro.T, pro.R, pro.I, pro.LN
W, H, SB = pro.W, pro.H, pro.SB
BY = 92  # topo dos botões do cabeçalho


def salvar(nome, partes):
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}">\n'
           f'<rect id="fundo-pagina" width="{W}" height="{H}" fill="{C["fundo"]}"/>\n'
           + "\n".join(partes).replace("<text ", '<text font-variant-numeric="tabular-nums" ') + "\n</svg>\n")
    open(os.path.join(AQUI, nome), "w", encoding="utf-8").write(svg)
    print(nome, round(len(svg) / 1024), "KB")


def icone_baixar(x, y, cor):
    """Seta para baixo sobre uma bandeja (o DownloadIcon do app), em 16 px."""
    return (f'<path d="M{x + 8} {y + 2.5}v8M{x + 4.5} {y + 7.5}l3.5 3.5 3.5-3.5M{x + 2.5} {y + 11.5}v1.5a1 1 0 0 0 1 1h9a1 1 0 0 0 1-1v-1.5" '
            f'fill="none" stroke="{cor}" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"/>')


def botao(x, label, seta=None, aberto=False):
    """Botão secundário de 32 px com o ícone de baixar e, no menu, a seta. Devolve (svg, largura)."""
    w = round(ui.larg_texto(label, 13, 500) + 28 + 22 + (20 if seta else 0))
    out = R(x + .5, BY + .5, w - 1, 31, 6, C["hover_bg"] if aberto else "#FFFFFF", C["borda_forte"])
    out += icone_baixar(x + 12, BY + 8, C["texto"]) + T(x + 34, BY + 20.5, label, 13, 500, C["texto"])
    if seta:
        out += I("chevron_baixo", x + w - 26, BY + 9, 14, C["texto_sec"])
    return out, w


def acoes(aberto):
    """Da direita para a esquerda: Compartilhar, Baixar legendas, Baixar texto, Exportar (o resto não muda)."""
    p = []
    xd = W - 28
    b, w = pro.btn(0, 0, "Compartilhar", "sec", "compartilhar")
    xd -= w
    p.append(f'<g transform="translate({xd} {BY})">{b}</g>')
    wl = round(ui.larg_texto("Baixar legendas", 13, 500) + 70)
    xd -= 8 + wl
    leg, _ = botao(xd, "Baixar legendas", seta=True, aberto=aberto)
    p.append(leg)
    x_leg = xd
    wt = round(ui.larg_texto("Baixar texto", 13, 500) + 50)
    xd -= 8 + wt
    p.append(botao(xd, "Baixar texto")[0])
    b, w = pro.btn(0, 0, "Exportar", "sec", "upload")
    xd -= 8 + w
    p.append(f'<g transform="translate({xd} {BY})">{b}</g>')
    return p, x_leg, wl


def menu(x_leg, wl):
    """Menu de 2 opções alinhado pela direita do botão; foco (anel azul) em "Legendas .srt"."""
    mw, mh = 176, 80
    mx, my = x_leg + wl - mw, BY + 38
    p = [R(mx + .5, my + 2.5, mw - 1, mh - 1, 12, C["borda"]).replace("/>", ' opacity="0.5"/>'),
         R(mx + .5, my + .5, mw - 1, mh - 1, 12, "#FFFFFF", C["borda"])]
    for i, lab in enumerate(["Legendas .srt", "Legendas .vtt"]):
        iy = my + 4 + i * 36
        if i == 0:
            p.append(R(mx + 4, iy, mw - 8, 36, 8, C["hover_bg"]) + R(mx + 2, iy - 2, mw - 4, 40, 10, "none", C["primaria"]))
        p.append(T(mx + 16, iy + 23, lab, 14, 400, C["texto"]))
    return p


def tela(nome, aberto):
    ui.reiniciar_ids()
    partes = pro.tela_pronta()
    partes = [s for s in partes if not (s.startswith('<g transform="translate(') and s.split(" ")[2].startswith(f"{BY})"))]
    novas, x_leg, wl = acoes(aberto)
    partes += novas
    if aberto:
        partes += menu(x_leg, wl)
    salvar(nome, partes)


if __name__ == "__main__":
    tela("1-baixar-legendas.svg", False)
    tela("2-menu-legendas.svg", True)
