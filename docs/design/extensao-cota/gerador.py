"""Extensão: aviso de cota na pílula (issue #215).

Quem grava perto do fim da cota do mês vê, logo abaixo da pílula na videochamada, quanto falta. O aviso
só aparece com 10 min ou menos e de novo quando os minutos acabam. A gravação nunca para.
Duas telas (800x450, a mesma cena da pílula da página da extensão):
1. Faltam 8 min do seu plano.
2. Os minutos do seu plano acabaram. A gravação continua.

Uso: python3 -I docs/design/extensao-cota/gerador.py
Depois: python3 -I docs/design/combinar.py docs/design/extensao-cota "32 · Extensão: aviso de cota" 2
Só usa a Paleta D e o amarelo de aviso da extensão. Sem gradiente nem filtro próprios.
"""
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.normpath(os.path.join(AQUI, "..", "extensao")))
import gerador as ext  # noqa: E402

ui = ext.ui
from ui import COR, txt, retangulo, circulo, grupo  # noqa: E402

AVISO_BG, AVISO_BORDA, AVISO_TXT = "#FEF3C7", "#F5D98B", "#7C3F06"


def salvar(nome, conteudo):
    with open(os.path.join(AQUI, nome), "w", encoding="utf-8") as f:
        f.write(conteudo)
    print(nome, round(len(conteudo) / 1024), "KB")


def cena():
    """Videochamada genérica (grade de participantes, topo e barra), igual à tela 08 da extensão."""
    p = [retangulo(0, 0, 800, 450, 0, "#2B2B2E", id="meet-fundo")]
    tons = ["#4A4A4F", "#424247", "#505055", "#3E3E43", "#47474C", "#3B3B40"]
    for i, n in enumerate(["AL", "BR", "CM", "DF", "EG", "VC"]):
        x, y = 16 + (i % 3) * 256, 64 + (i // 3) * 162
        p.append(retangulo(x, y, 244, 150, 12, tons[i], id=f"grade-quadro-{i + 1}"))
        p.append(circulo(x + 122, y + 67, 26, "#6B6B72", id=f"grade-avatar-{i + 1}"))
        p.append(txt(x + 122, y + 76, n, 17, 600, "#E5E5E8", "middle", id=f"grade-iniciais-{i + 1}"))
    p.append(retangulo(0, 0, 800, 48, 0, "#222225", id="meet-topo"))
    p.append(retangulo(16, 18, 120, 10, 5, "#4A4A4F", id="meet-topo-titulo"))
    p.append(retangulo(0, 394, 800, 56, 0, "#222225", id="meet-barra"))
    for i in range(5):
        p.append(circulo(300 + i * 52, 422, 18, "#3B3B40", id=f"meet-botao-{i + 1}"))
    p.append(retangulo(542, 404, 58, 36, 18, "#8E3A3A", id="meet-sair"))
    return p


def pilula(tempo):
    px, py, pw, ph = 494, 60, 294, 44
    return [
        ui.sombra(px, py, pw, ph, 22, "m", "pilula-sombra"),
        retangulo(px, py, pw, ph, 22, COR["escuro"], "#44403C", 1, id="pilula-fundo"),
        ui.icone_app(px + 10, py + 11, 22, "pilula-icone"),
        circulo(px + 49, py + 22, 10, ext.VERM, op=0.3, id="pilula-halo"),
        circulo(px + 49, py + 22, 5, ext.VERM, id="pilula-ponto"),
        txt(px + 64, py + 27, "Ouvira gravando", 14, 600, "#FFFFFF", id="pilula-texto"),
        txt(px + 190, py + 27, tempo, 14, 600, "#C9D3E0", id="pilula-tempo"),
        circulo(px + 264, py + 22, 14, ext.VERM, id="pilula-parar-fundo"),
        retangulo(px + 259, py + 17, 10, 10, 2, "#FFFFFF", id="pilula-parar-icone"),
    ]


def aviso_cota(texto):
    """Caixa de aviso alinhada à direita, logo abaixo da pílula (.avisos .aviso.cota no content script)."""
    linhas = ui.quebrar(texto, 13, 236, 500)
    w = min(260, 32 + max(ui.larg_texto(l, 13, 500) for l in linhas))
    h = 20 + 19 * len(linhas)
    x, y = 788 - w, 112
    return grupo("aviso-cota",
                 ui.sombra(x, y, w, h, 12, "p", "aviso-cota-sombra"),
                 retangulo(x, y, w, h, 12, AVISO_BG, AVISO_BORDA, 1, id="aviso-cota-fundo"),
                 txt(x + 12, y + 24, "\n".join(linhas), 13, 500, AVISO_TXT, lh=1.45, id="aviso-cota-texto"))


def tela(nome, tempo, texto, titulo):
    ui.reiniciar_ids()
    salvar(nome, ext.svg(800, 450, grupo("tela-meet-cota", *cena(), *pilula(tempo), aviso_cota(texto)), titulo))


if __name__ == "__main__":
    tela("1-faltam-minutos.svg", "47:20", "Faltam 8 min do seu plano", "Pílula com aviso: faltam 8 min do plano")
    tela("2-cota-acabou.svg", "55:41", "Os minutos do seu plano acabaram. A gravação continua.",
         "Pílula com aviso: os minutos do plano acabaram")
