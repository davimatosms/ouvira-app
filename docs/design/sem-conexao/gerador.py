"""App: faixa de "Sem conexão" no topo (issue #254).

Quando a internet cai ou a API não responde, uma faixa discreta aparece logo abaixo da barra do topo,
em toda tela do app, com "Sem conexão. Tentando de novo…" (região viva, aria-live="polite").
O conteúdo desce 36 px. Quando a conexão volta, a faixa some e a tela recarrega uma vez.
Duas telas desktop (1440x900) a partir das telas da página app-web-pro:
1. Lista de reuniões sem conexão.
2. Reunião pronta sem conexão.

Uso: python3 -I docs/design/sem-conexao/gerador.py
Depois: python3 -I docs/design/combinar.py docs/design/sem-conexao "35 · App: aviso de sem conexão" 2
Só usa a Paleta D. Sem gradiente nem filtro próprios.
"""
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.normpath(os.path.join(AQUI, "..", "app-web-pro")))
import gerador as pro  # noqa: E402

ui = pro.ui
C = ui.COR
T, R = pro.T, pro.R
W, H, SB, TOP = pro.W, pro.H, pro.SB, pro.TOP
FAIXA = 36


def salvar(nome, partes):
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}">\n'
           f'<rect id="fundo-pagina" width="{W}" height="{H}" fill="{C["fundo"]}"/>\n'
           + "\n".join(partes).replace("<text ", '<text font-variant-numeric="tabular-nums" ') + "\n</svg>\n")
    open(os.path.join(AQUI, nome), "w", encoding="utf-8").write(svg)
    print(nome, round(len(svg) / 1024), "KB")


def icone_offline(x, y, cor):
    """Wi-fi cortado (o OfflineIcon do app), em 16 px (grade 24 escalada)."""
    d = ("M3 3l18 18M8.5 16.4a5 5 0 0 1 7 0M5 12.9a10 10 0 0 1 4.3-2.4M14.7 10.5A10 10 0 0 1 19 12.9"
         "M2 9.3a14.9 14.9 0 0 1 4.5-2.7M11 5.1a15 15 0 0 1 11 4.2M12 20h.01")
    return (f'<path transform="translate({x} {y}) scale({16 / 24})" d="{d}" fill="none" stroke="{cor}" '
            f'stroke-width="2.25" stroke-linecap="round" stroke-linejoin="round"/>')


def faixa():
    """Faixa âmbar clara na largura da área de conteúdo, centralizada, logo abaixo da barra do topo."""
    texto = "Sem conexão. Tentando de novo…"
    tw = ui.larg_texto(texto, 13, 500)
    cx = SB + (W - SB) / 2
    x = round(cx - (tw + 24) / 2)
    return (R(SB, TOP, W - SB, FAIXA, 0, C["aviso_bg"]) + R(SB, TOP + FAIXA - 1, W - SB, 1, 0, "#F5D98B") +
            icone_offline(x, TOP + 10, C["aviso"]) + T(x + 24, TOP + 22.5, texto, 13, 500, C["texto"]))


def tela(nome, fabrica):
    ui.reiniciar_ids()
    n = len(pro.casca(0))  # a casca (barra lateral e topo) fica parada; o conteúdo desce
    ui.reiniciar_ids()
    partes = fabrica()
    casca, conteudo = partes[:n], partes[n:]
    salvar(nome, casca + [f'<g transform="translate(0 {FAIXA})">'] + conteudo + ["</g>", faixa()])


if __name__ == "__main__":
    tela("1-reunioes-sem-conexao.svg", pro.tela_reunioes)
    tela("2-reuniao-sem-conexao.svg", pro.tela_pronta)
