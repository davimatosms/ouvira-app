"""Tela de erro inesperado do site (web/app/error.tsx e web/app/global-error.tsx), issue #166.

Mesmo desenho da página 404 do web (web/app/not-found.tsx): símbolo da marca, título, texto curto e dois botões
("Tentar de novo" e "Ir para o início"). Sem stack nem mensagem técnica. Desktop (1440) e celular (390).

Uso: python3 -I docs/design/erro-app/gerador.py
Depois: python3 -I docs/design/combinar.py docs/design/erro-app "24 · Site: tela de erro"
Só usa a Paleta D. Ids de gradiente e filtro vêm de ui.defs() (g..., f...) e não repetem id de camada.
"""
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.normpath(os.path.join(AQUI, "..", "componentes")))
import ui  # noqa: E402

C = ui.COR
TITULO = "Algo deu errado"
TEXTO = ("Esta página teve um problema inesperado. Suas reuniões continuam salvas. "
         "Tente de novo ou volte para o início.")


def salvar(nome, w, h, partes):
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" viewBox="0 0 {w} {h}">\n'
           f'<defs>{ui.defs()}</defs>\n'
           f'<rect id="fundo-pagina" width="{w}" height="{h}" fill="{C["fundo"]}"/>\n'
           + "\n".join(partes) + "\n</svg>\n")
    open(os.path.join(AQUI, nome), "w", encoding="utf-8").write(svg)
    print(nome, round(len(svg) / 1024, 1), "KB")


def tela(nome, w, h, larg_texto, tam_titulo, empilhar):
    ui.reiniciar_ids()
    cx = w / 2
    lado = 96
    y = h / 2 - 190
    p = [ui.simbolo(cx - lado / 2, y, lado, id="marca")]
    y += lado + 24 + tam_titulo
    p.append(ui.txt(cx, y, TITULO, tam_titulo, 800, C["texto"], "middle", id="titulo-erro", ls=-1))
    linhas = ui.quebrar(TEXTO, 15, larg_texto)
    y += 32
    p.append(ui.txt(cx, y, "\n".join(linhas) if isinstance(linhas, list) else linhas, 15, 400, C["texto_sec"],
                    "middle", lh=1.55, id="texto-erro"))
    n = len(linhas) if isinstance(linhas, list) else str(linhas).count("\n") + 1
    y += (n - 1) * 15 * 1.55 + 32
    w1, w2 = ui.botao_larg("Tentar de novo"), ui.botao_larg("Ir para o início")
    if empilhar:
        bw = max(w1, w2, 260)
        p.append(ui.botao(cx - bw / 2, y, "Tentar de novo", "primario", w=bw, id="botao-tentar"))
        p.append(ui.botao(cx - bw / 2, y + 52, "Ir para o início", "secundario", w=bw, id="botao-inicio"))
    else:
        x0 = cx - (w1 + 12 + w2) / 2
        p.append(ui.botao(x0, y, "Tentar de novo", "primario", id="botao-tentar"))
        p.append(ui.botao(x0 + w1 + 12, y, "Ir para o início", "secundario", id="botao-inicio"))
    salvar(nome, w, h, p)


tela("01-erro-desktop.svg", 1440, 900, 460, 28, False)
tela("02-erro-celular.svg", 390, 844, 330, 26, True)
