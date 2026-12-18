"""Minutos que restam hoje (#455): Conta e janela de envio.

No beta cada pessoa tem um teto de minutos por dia. Antes ela só descobria ao ter o envio recusado.
Duas telas (600 de largura), tiradas de web/components/app/AccountView.tsx e UploadModal.tsx:
1. Conta: o cartão "Uso do mês" ganha a barra "Hoje" com "Restam X min hoje".
2. Envio: a linha "Restam X minutos hoje" na área de arrastar; com menos de 15 min, o aviso fica em vermelho.

Uso: python3 -I -B docs/design/minutos-hoje/gerador.py
Depois (em docs/design): python3 -I -B combinar.py minutos-hoje "Minutos de hoje" 2
"""
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.normpath(os.path.join(AQUI, "..", "componentes")))
import ui  # noqa: E402
from ui import COR, txt, retangulo, grupo, icone  # noqa: E402

W = 600


def svg(w, h, corpo, titulo):
    return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" viewBox="0 0 {w} {h}">'
            f'<title>{titulo}</title><defs>{ui.defs()}</defs>{corpo}</svg>')


def salvar(nome, conteudo):
    with open(os.path.join(AQUI, nome), "w", encoding="utf-8") as f:
        f.write(conteudo)
    print(nome, round(len(conteudo) / 1024), "KB")


def barra(x, y, w, valor, nome):
    return grupo(nome,
                 retangulo(x, y, w, 6, 3, COR["neutro_bg"], id=f"{nome}-trilho"),
                 retangulo(x, y, max(6, round(w * valor)), 6, 3, COR["primaria"], id=f"{nome}-uso"))


def tela_conta():
    ui.reiniciar_ids()
    x, cw = 24, W - 48
    p = [retangulo(0, 0, W, 364, 0, COR["fundo"], id="conta-fundo"),
         txt(x, 44, "Conta e uso", 24, 800, COR["texto"], id="conta-titulo"),
         retangulo(x, 68, cw, 272, 12, COR["superficie"], COR["borda"], 1, id="uso-cartao"),
         txt(x + 20, 96, "Uso do mês", 14, 600, COR["texto"], id="uso-titulo"),
         txt(x + cw - 20, 96, "Renova em 01 jan 2027", 12, 400, COR["texto_mudo"], "end", id="uso-renova"),
         ui.divisor(x, 112, cw, id="uso-divisor"),
         txt(x + 20, 154, "3 h 10", 28, 600, COR["texto"], id="uso-horas"),
         txt(x + 112, 154, "de 5 h", 14, 400, COR["texto_sec"], id="uso-de"),
         txt(x + cw - 20, 154, "63%", 14, 600, COR["texto"], "end", id="uso-pct"),
         barra(x + 20, 168, cw - 40, 0.63, "uso-barra-mes"),
         txt(x + 20, 198, "Restam 1 h 50 em dezembro de 2026. Os minutos são contados\npela duração do áudio enviado.",
             12, 400, COR["texto_mudo"], id="uso-restam-mes"),
         ui.divisor(x + 20, 236, cw - 40, id="hoje-divisor"),
         txt(x + 20, 264, "Hoje", 13, 600, COR["texto"], id="hoje-titulo"),
         txt(x + cw - 20, 264, "82 de 120 min", 13, 400, COR["texto_sec"], "end", id="hoje-uso"),
         barra(x + 20, 276, cw - 40, 82 / 120, "hoje-barra"),
         txt(x + 20, 306, "Restam 38 min hoje. O limite do dia recomeça à meia-noite (horário de Brasília).",
             12, 400, COR["texto_mudo"], id="hoje-restam")]
    salvar("01-conta-hoje.svg", svg(W, 364, grupo("tela-conta-hoje", *p), "Conta: barra de minutos de hoje"))


def tela_envio():
    ui.reiniciar_ids()
    x, cw = 24, W - 48
    p = [retangulo(0, 0, W, 300, 0, COR["fundo"], id="envio-fundo"),
         retangulo(x, 20, cw, 260, 12, COR["superficie"], COR["borda"], 1, id="envio-janela"),
         txt(x + 24, 56, "Importar arquivo de áudio", 18, 600, COR["texto"], id="envio-titulo"),
         icone("x", x + cw - 40, 40, 20, COR["texto_sec"], id="envio-fechar"),
         retangulo(x + 24, 80, cw - 48, 172, 10, COR["fundo"], COR["borda_forte"], 1, dash="5 4", id="envio-area"),
         icone("upload", W / 2 - 11, 106, 22, COR["texto_sec"], id="envio-icone"),
         txt(W / 2, 156, "Arraste os arquivos aqui ou selecione do computador", 14, 500, COR["texto"], "middle",
             id="envio-chamada"),
         txt(W / 2, 180, "MP3, M4A, WAV, WEBM, OGG ou MP4 · até 500 MB e 2 horas por arquivo", 12, 400,
             COR["texto_mudo"], "middle", id="envio-formatos"),
         txt(W / 2, 202, "Restam 12 minutos hoje. Um arquivo mais longo que isso será recusado.", 12, 500,
             COR["erro"], "middle", id="envio-restam-hoje"),
         txt(W / 2, 226, "Com 15 min ou mais, a mesma linha fica cinza: “Restam 38 minutos hoje.”", 11, 400,
             COR["texto_mudo"], "middle", id="envio-nota")]
    salvar("02-envio-hoje.svg", svg(W, 300, grupo("tela-envio-hoje", *p), "Envio: minutos que restam hoje"))


if __name__ == "__main__":
    tela_conta()
    tela_envio()
