"""Falantes com os nomes da chamada (#454): sugestões no lugar de "Falante N", na aba Resumo da reunião.

Tirado de web/components/app/MeetingView.tsx (NameChips). Duas telas do painel "Falantes" (largura 580):
  01  dois falantes sem nome: cada um mostra os nomes que o robô viu na chamada
  02  depois de um toque: "Falante 1" virou Ana Lima; no Falante 2 o nome usado fica apagado

Uso: python3 -I -B docs/design/falantes-nomes/gerador.py
Depois: python3 -I -B docs/design/combinar.py falantes-nomes "Falantes · Nomes da chamada" 2
Só usa a Paleta D e os tokens de docs/design/componentes/ui.py. Falantes nunca em azul.
"""
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.normpath(os.path.join(AQUI, "..", "app-web-pro")))
import gerador as pro  # noqa: E402

ui = pro.ui
C = ui.COR
T, R, LN = pro.T, pro.R, pro.LN
W = 580
NOMES = ["Ana Lima", "Bruno Costa", "Carla Dias"]


def chip(x, y, nome, usado_por=None):
    if usado_por:
        s = f"{nome} · já é o {usado_por}"
        w = round(ui.larg_texto(s, 12, 400) + 22)
        return R(x + 0.5, y + 0.5, w - 1, 27, 14, "#FFFFFF", C["borda"]) + T(x + 11, y + 18, s, 12, 400, C["texto_mudo"]), w
    w = round(ui.larg_texto(nome, 12, 500) + 22)
    return R(x + 0.5, y + 0.5, w - 1, 27, 14, "#FFFFFF", C["borda_forte"]) + T(x + 11, y + 18, nome, 12, 500, C["texto_sec"]), w


def campo(x, y, w, valor):
    p = R(x + 0.5, y + 0.5, w - 1, 31, 6, "#FFFFFF", C["borda_forte"])
    if valor:
        return p + T(x + 10, y + 20.5, valor, 13, 400, C["texto"])
    return p + T(x + 10, y + 20.5, "Digite o nome…", 13, 400, C["desabilitado_txt"])


def falante(y, idx, nome, usados):
    """Uma linha do painel: chips (se sem nome) e o campo com o avatar."""
    p = []
    if nome is None:
        x = 34
        for n in NOMES:
            dono = usados.get(n)
            c, cw = chip(x, y, n, dono)
            p.append(c)
            x += cw + 6
        y += 34
    ini = "".join(w[0] for w in (nome or f"F {idx}").split()[:2])
    p.append(ui.avatar(0, y + 4, 24, ini, idx - 1))
    p.append(campo(34, y, W - 34 - 48, nome))
    return p, y + 32


def tela(atribuidos):
    p = [R(0, 0, W, 330, 8, "#FFFFFF", C["borda"])]
    x0, y = 24, 34
    inner = []
    inner.append(T(0, 0, "FALANTES", 12, 600, C["texto_mudo"], ls=0.6))
    inner.append(T(0, 22, "Toque em quem estava na chamada ou digite o nome. A transcrição inteira se atualiza.", 12, 400, C["texto_mudo"]))
    yy = 40
    usados = {n: f"Falante {i}" for i, n in atribuidos.items()}
    for idx in (1, 2):
        nome = atribuidos.get(idx)
        part, yy = falante(yy, idx, nome, {k: v for k, v in usados.items() if v != f"Falante {idx}"})
        inner += part
        yy += 14
    p.append(f'<g transform="translate({x0} {y})">' + "".join(inner) + "</g>")
    h = y + yy + 16
    p[0] = R(0.5, 0.5, W - 1, h - 1, 8, "#FFFFFF", C["borda"])
    return p, h


def salvar(nome, partes, h):
    ui.reiniciar_ids()
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{W + 80}" height="{h + 80}" viewBox="0 0 {W + 80} {h + 80}">\n'
           f'<rect id="fundo-pagina" width="{W + 80}" height="{h + 80}" fill="{C["fundo"]}"/>\n'
           f'<g transform="translate(40 40)">' + "\n".join(partes) + "</g>\n</svg>\n")
    open(os.path.join(AQUI, nome), "w", encoding="utf-8").write(svg)
    print(nome, round(len(svg) / 1024), "KB")


if __name__ == "__main__":
    salvar("01-falantes-sem-nome.svg", *tela({}))
    salvar("02-falantes-um-toque.svg", *tela({1: "Ana Lima"}))
