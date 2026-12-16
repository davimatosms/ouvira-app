"""Reunião: copiar o link de um trecho da transcrição (issue #273).

Cada fala ganha um botão discreto "Copiar link" ao lado do tempo, que aparece no hover da fala e no foco do
teclado. Ao clicar, o link /app/reuniao/?id=<id>&t=<segundos> vai para a área de transferência e o próprio
botão mostra "Link copiado" com o check verde por 2 s.
Duas telas desktop (1440x900), a partir da tela da reunião pronta do app-web-pro.

Uso: python3 -I docs/design/link-trecho/gerador.py
Depois: python3 -I docs/design/combinar.py docs/design/link-trecho "37 · Reunião: copiar link de um trecho" 2
Só usa a Paleta D. Sem gradiente nem filtro próprios. Falantes nunca em azul.
"""
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.normpath(os.path.join(AQUI, "..", "app-web-pro")))
import gerador as pro  # noqa: E402

ui = pro.ui
C = ui.COR
T, R, I = pro.T, pro.R, pro.I
W, H, SB = pro.W, pro.H, pro.SB
FALA = 2  # a terceira fala está com o mouse em cima


def salvar(nome, partes):
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}">\n'
           f'<rect id="fundo-pagina" width="{W}" height="{H}" fill="{C["fundo"]}"/>\n'
           + "\n".join(partes).replace("<text ", '<text font-variant-numeric="tabular-nums" ') + "\n</svg>\n")
    open(os.path.join(AQUI, nome), "w", encoding="utf-8").write(svg)
    print(nome, round(len(svg) / 1024), "KB")


def y_da_fala(i):
    """Mesma conta de pro.tela_pronta: base do nome da fala i na coluna da transcrição."""
    x0, y0, wl = SB + 28, 164, 740
    y = y0 + 142
    for j, (_, _, txt_) in enumerate(pro.TURNOS):
        linhas = ui.quebrar(txt_, 14, wl - 40 - 66 - 20)
        h = 24 + len(linhas) * 21 + 8
        if j == i:
            return x0, y, h
        y += h + 8
    raise IndexError(i)


def tela(copiado):
    ui.reiniciar_ids()
    p = pro.tela_pronta()
    x0, y, h = y_da_fala(FALA)
    spk, t, _ = pro.TURNOS[FALA]
    nx = x0 + 54 + ui.larg_texto(pro.NOMES[spk], 13, 600) + 10
    bx = nx + ui.larg_texto(t, 12, 400) + 12
    if copiado:
        lab, cor, ico = "Link copiado", C["sucesso"], "check"
    else:
        lab, cor, ico = "Copiar link", C["primaria"], "link"
    bw = round(ui.larg_texto(lab, 12, 500) + 30)
    p.append(R(bx, y - 5, bw, 20, 4, C["primaria_suave"] if not copiado else C["sucesso_bg"]))
    p.append(I(ico, bx + 6, y - 2, 14, cor) + T(bx + 24, y + 9, lab, 12, 500, cor))
    if not copiado:  # cursor sobre o botão
        cx_, cy_ = bx + bw - 10, y + 10
        p.append(f'<path id="cursor" d="M{cx_} {cy_}l0 14 3.6-3.4 2.4 5.4 2.2-1-2.4-5.3 5-.2z" fill="{C["texto"]}" stroke="#FFFFFF" stroke-width="1"/>')
    salvar("2-link-copiado.svg" if copiado else "1-copiar-link-hover.svg", p)


if __name__ == "__main__":
    tela(False)
    tela(True)
