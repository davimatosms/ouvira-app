"""Lista de reuniões: botão "Carregar mais" (issue #193, GET /api/meetings paginada com X-Next-Cursor).

Três telas desktop (1440x900) a partir da tela de reuniões da página app-web-pro:
1. Primeira página da API carregada: "50 carregadas" e o botão "Carregar mais" no rodapé da lista.
2. Fim da lista: sem cursor, o botão some e o total volta a ser "no total".
3. Erro ao carregar mais: aviso em PT-BR abaixo da lista; o que já carregou continua na tela.

Uso: python3 -I docs/design/carregar-mais/gerador.py
Depois: python3 -I docs/design/combinar.py docs/design/carregar-mais "27 · Reuniões: carregar mais" 3
Só usa a Paleta D. Sem gradiente nem filtro próprios.
"""
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.normpath(os.path.join(AQUI, "..", "app-web-pro")))
import gerador as pro  # noqa: E402

ui = pro.ui
C = ui.COR
T, R, I, btn = pro.T, pro.R, pro.I, pro.btn
W, H, SB = pro.W, pro.H, pro.SB
X0, LW = SB + 28, W - SB - 56
FY = 164 + 38 + 12 * 48  # topo do rodapé da tabela (igual à página app-web-pro)
ERRO = "Sem conexão com o servidor. Confira sua internet e tente de novo."


def salvar(nome, partes):
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}">\n'
           f'<rect id="fundo-pagina" width="{W}" height="{H}" fill="{C["fundo"]}"/>\n'
           + "\n".join(partes).replace("<text ", '<text font-variant-numeric="tabular-nums" ') + "\n</svg>\n")
    open(os.path.join(AQUI, nome), "w", encoding="utf-8").write(svg)
    print(nome, round(len(svg) / 1024), "KB")


def lista(sub, rodape, botoes):
    """Tela de reuniões com outro subtítulo, outro texto no rodapé e os botões dados (rótulo, desabilitado)."""
    p = pro.tela_reunioes()
    p = [x.replace(">48 no total<", f">{sub}<").replace(">1–12 de 48 reuniões<", f">{rodape}<") for x in p]
    p.pop()  # botões Anterior/Próxima originais
    x = X0 + LW - 16
    grupo = []
    for rotulo, desab in reversed(botoes):
        b, bw = btn(0, 0, rotulo, "sec", h=28)
        x -= bw
        g = f'<g transform="translate({x} {FY + 8})">{b}</g>'
        grupo.append(f'<g opacity="0.45">{g}</g>' if desab else g)
        x -= 8
    p.append("".join(grupo))
    return p


def tela_carregar_mais():
    return lista("50 carregadas", "1–12 de 50 reuniões carregadas",
                 [("Carregar mais", False), ("Anterior", True), ("Próxima", False)])


def tela_fim():
    return lista("120 no total", "109–120 de 120 reuniões",
                 [("Anterior", False), ("Próxima", True)])


def tela_erro():
    p = lista("100 carregadas", "97–100 de 100 reuniões carregadas",
              [("Carregar mais", False), ("Anterior", False), ("Próxima", True)])
    y = FY + 44 + 12
    p.append(R(X0, y, LW, 40, 6, C["erro_bg"]) + I("alerta", X0 + 14, y + 12, 16, C["erro"])
             + T(X0 + 38, y + 25, ERRO, 13, 500, C["erro"]))
    return p


TELAS = [("01-carregar-mais", tela_carregar_mais), ("02-fim-da-lista", tela_fim), ("03-erro-ao-carregar", tela_erro)]

if __name__ == "__main__":
    for nome, fn in TELAS:
        salvar(nome + ".svg", fn())
