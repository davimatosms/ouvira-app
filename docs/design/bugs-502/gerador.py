"""Trechos de tela mudados pelas correções da issue #502.

Uso: python3 -I docs/design/bugs-502/gerador.py
"""
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(AQUI, "..", "componentes"))
import ui  # noqa: E402

C = ui.COR


def tela(nome, altura, partes):
    ui.reiniciar_ids()
    corpo = ui.retangulo(0, 0, 640, altura, fill=C["fundo"]) + "".join(partes)
    with open(os.path.join(AQUI, nome + ".svg"), "w", encoding="utf-8") as f:
        f.write(f'<svg xmlns="http://www.w3.org/2000/svg" width="640" height="{altura}" viewBox="0 0 640 {altura}">'
                f'<defs>{ui.defs()}</defs>{corpo}</svg>\n')


def cartao(h):
    return ui.retangulo(16, 16, 608, h, 12, stroke=C["borda"])


tela("01-reuniao-falantes-e-prazo", 184, [
    cartao(152), ui.chip(32, 32, "Falante 1"), ui.chip(150, 32, "Falante 2"),
    ui.txt(32, 106, "Enviar os convites", 15, 500, C["texto"]),
    ui.txt(32, 130, "Sem responsável · 25/12/2026", 13, 400, C["texto_sec"]),
])
tela("02-reunioes-vazia-limites", 100, [
    cartao(68),
    ui.txt(320, 46, "Importar aceita MP3, M4A, WAV, WEBM, OGG e MP4, até 500 MB e 2 horas por arquivo", 12, 400, C["texto_mudo"], "middle"),
    ui.txt(320, 66, "no plano Grátis, 5 horas por mês, até 90 minutos por dia.", 12, 400, C["texto_mudo"], "middle"),
])
tela("03-admin-convidar-proximos", 132, [
    cartao(100), ui.txt(32, 46, "Convidar os próximos da lista de espera", 14, 600, C["texto"]),
    ui.retangulo(32, 62, 400, 40, 8, stroke=C["borda_forte"]), ui.txt(44, 87, "5", 14, 400, C["texto"]),
    ui.botao(444, 62, "Convidar próximos"),
])
