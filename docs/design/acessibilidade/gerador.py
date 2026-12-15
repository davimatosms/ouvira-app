"""Acessibilidade do site e do app (issue #167): o que muda na tela ao navegar por teclado.

1. "Pular para o conteúdo": primeiro item ao apertar Tab, em pílula navy no canto superior esquerdo,
   com o contorno de foco azul (3 px, 3 px de folga). Fica escondido até receber foco. Landing, termos,
   privacidade e app.
2. Menu do app no celular: ao abrir, o foco vai para o botão Fechar (contorno azul) e o Tab fica preso
   dentro do menu; Esc fecha e devolve o foco ao botão do menu.

Uso: python3 -I docs/design/acessibilidade/gerador.py
Depois: python3 -I docs/design/combinar.py docs/design/acessibilidade "25 · Site: acessibilidade (foco)"
Só usa a Paleta D. Ids de gradiente e filtro vêm de ui.defs() (g..., f...) e não repetem id de camada.
"""
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.normpath(os.path.join(AQUI, "..", "componentes")))
import ui  # noqa: E402

C = ui.COR
PULAR = "Pular para o conteúdo"


def salvar(nome, w, h, partes):
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" viewBox="0 0 {w} {h}">\n'
           f'<defs>{ui.defs()}</defs>\n'
           f'<rect id="fundo-pagina" width="{w}" height="{h}" fill="{C["fundo"]}"/>\n'
           + "\n".join(partes) + "\n</svg>\n")
    open(os.path.join(AQUI, nome), "w", encoding="utf-8").write(svg)
    print(nome, round(len(svg) / 1024, 1), "KB")


def foco(x, y, w, h, rx, id):
    """Contorno de foco: 3 px azul, 3 px de folga."""
    return ui.retangulo(x - 4.5, y - 4.5, w + 9, h + 9, rx + 4.5, "none", C["primaria"], 3, id=id)


def pular(x, y, id="pular-conteudo"):
    w = round(ui.larg_texto(PULAR, 15, 600) + 48)
    return ui.grupo(id,
                    foco(x, y, w, 48, 24, id + "-foco"),
                    ui.retangulo(x, y, w, 48, 24, C["escuro"], id=id + "-fundo"),
                    ui.txt(x + 24, y + 29.5, PULAR, 15, 600, "#FFFFFF", id=id + "-texto"))


def desktop():
    ui.reiniciar_ids()
    w, h = 1440, 900
    p = [ui.menu_lateral(0, 0, 232, h, ativo=0, id="menu"),
         ui.barra_topo(232, 0, w - 232, "Minhas reuniões", acao="Gravar reunião", id="topo")]
    y = 96
    for i, (t, meta) in enumerate((("Reunião de planejamento", "Hoje · 42 min · 4 pessoas"),
                                   ("1:1 com a Ana", "Ontem · 28 min · 2 pessoas"),
                                   ("Revisão do beta", "Seg · 55 min · 5 pessoas"))):
        p.append(ui.item_reuniao(264, y, w - 296, t, meta, id=f"reuniao-{i + 1}"))
        y += 88
    p.append(pular(16, 16))
    p.append(ui.txt(264, h - 40, "Primeiro Tab da página: o link aparece por cima do menu e leva o foco ao conteúdo.",
                    13, 400, C["texto_mudo"], id="nota-pular"))
    salvar("01-pular-conteudo-desktop.svg", w, h, p)


def celular():
    ui.reiniciar_ids()
    w, h = 390, 844
    p = [ui.retangulo(0, 0, w, 52, 0, "#FFFFFF", id="topo-fundo"),
         ui.retangulo(0, 51, w, 1, 0, C["borda"], id="topo-divisor")]
    y = 72
    for i in range(4):
        p.append(ui.card(16, y, w - 32, 76, 12, id=f"card-{i + 1}"))
        y += 88
    p.append(ui.scrim(0, 0, w, h, id="veu"))
    mw = 260
    p.append(ui.menu_lateral(0, 0, mw, h, ativo=0, id="menu-celular"))
    bx, by = mw - 40, 8
    p.append(ui.grupo("fechar-menu",
                      foco(bx, by, 32, 32, 8, "fechar-menu-foco"),
                      ui.retangulo(bx, by, 32, 32, 8, "#FFFFFF", id="fechar-menu-fundo"),
                      ui.caminho(f"M{bx + 10} {by + 10}L{bx + 22} {by + 22}M{bx + 22} {by + 10}L{bx + 10} {by + 22}",
                                 C["texto_mudo"], 1.8, id="fechar-menu-x")))
    p.append(ui.txt(mw + 14, h - 64, "Foco no Fechar.", 13, 600, "#FFFFFF", id="nota-1"))
    p.append(ui.txt(mw + 14, h - 44, "Esc fecha e volta", 13, 400, "#FFFFFF", id="nota-2"))
    p.append(ui.txt(mw + 14, h - 26, "ao botão do menu.", 13, 400, "#FFFFFF", id="nota-3"))
    salvar("02-menu-celular-foco.svg", w, h, p)


desktop()
celular()
