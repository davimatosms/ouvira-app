"""Lista de reuniões: trecho da busca com a palavra destacada (issue #263).

Quando a busca acha a palavra fora do título (resumo, decisões, tarefas ou transcrição), a linha da reunião
mostra, abaixo do título, o trecho em volta dela (até duas linhas), com cada ocorrência em <mark> céu e texto navy.
Quando a palavra está no título, ou sem busca, nenhum trecho aparece (o título não ganha destaque).
Uma tela desktop (1440x900) com a busca "orçamento".

Uso: python3 -I docs/design/trecho-busca/gerador.py
Depois: python3 -I docs/design/combinar.py docs/design/trecho-busca "36 · Reuniões: trecho da busca destacado" 1
Só usa a Paleta D. Sem gradiente nem filtro próprios.
"""
import os
import re
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.normpath(os.path.join(AQUI, "..", "app-web-pro")))
import gerador as pro  # noqa: E402

ui = pro.ui
C = ui.COR
T, R, LN, card, checkbox, avatar, pill = pro.T, pro.R, pro.LN, pro.card, pro.checkbox, pro.avatar, pro.pill
W, H, SB = pro.W, pro.H, pro.SB
TERMO = "orçamento"

LINHAS = [
    ("Revisão de orçamento 2027", "01 dez 2026, 15:00", "1:12:09", 3, None),
    ("Planejamento Q1 – Produto", "03 dez 2026, 14:00", "47:12", 4,
     "…Tiago: sobre o orçamento, precisamos de aprovação para mais duas pessoas em suporte, senão não sustentamos o volume de dezembro."),
    ("Comitê de riscos", "27 nov 2026, 16:00", "38:55", 3,
     "Decisão: congelar o orçamento de marketing até a revisão de janeiro; o orçamento de infraestrutura segue."),
]


# Avanço de cada letra no Inter (em em), lido dos arquivos da fonte, só para as letras dos trechos abaixo.
# Com ele o destaque cai em cima da palavra; ui.larg_texto é aproximado demais para emendar pedaços.
AVANCO = {
    400: {" ": 0.2812, ",": 0.2881, ".": 0.2881, ":": 0.2881, ";": 0.3018, "D": 0.7217, "T": 0.6455, "a": 0.5615, "b": 0.6123, "c": 0.5713, "d": 0.6123, "e": 0.583, "f": 0.3701, "g": 0.6133, "i": 0.2422, "j": 0.2422, "k": 0.5488, "l": 0.2422, "m": 0.876, "n": 0.5908, "o": 0.5996, "p": 0.6123, "r": 0.3765, "s": 0.5278, "t": 0.3271, "u": 0.5913, "v": 0.562, "z": 0.5522, "ã": 0.5615, "ç": 0.5713, "é": 0.583, "…": 0.8643},
    600: {" ": 0.252, ",": 0.3188, ".": 0.3188, ":": 0.3188, ";": 0.3291, "D": 0.7222, "T": 0.6602, "a": 0.5742, "b": 0.624, "c": 0.5825, "d": 0.624, "e": 0.5913, "f": 0.3887, "g": 0.6255, "i": 0.2617, "j": 0.2617, "k": 0.5693, "l": 0.2617, "m": 0.9004, "n": 0.6118, "o": 0.6089, "p": 0.624, "r": 0.397, "s": 0.5493, "t": 0.353, "u": 0.6123, "v": 0.5869, "z": 0.5659, "ã": 0.5742, "ç": 0.5825, "é": 0.5913, "…": 0.9561},
}


def larg(texto, peso=400, tam=13):
    return sum(AVANCO[peso].get(c, ui.larg_texto(c, 1, peso)) for c in texto) * tam


def salvar(nome, partes):
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}">\n'
           f'<rect id="fundo-pagina" width="{W}" height="{H}" fill="{C["fundo"]}"/>\n'
           + "\n".join(partes).replace("<text ", '<text font-variant-numeric="tabular-nums" ') + "\n</svg>\n")
    open(os.path.join(AQUI, nome), "w", encoding="utf-8").write(svg)
    print(nome, round(len(svg) / 1024), "KB")


def linha_destacada(x, y, texto):
    """Uma linha de 13 px com cada ocorrência do termo num fundo céu e em negrito navy.
    Cada pedaço é posto pela largura de tudo o que vem antes dele (o SVG descarta espaços nas pontas)."""
    out, antes = [], ""
    for parte in re.split(f"({TERMO})", texto, flags=re.I):
        if not parte:
            continue
        marcado = parte.lower() == TERMO
        peso = 600 if marcado else 400
        miolo = parte.lstrip()
        cx = x + larg(antes + parte[:len(parte) - len(miolo)])
        lw = larg(miolo.rstrip(), peso)
        if marcado:
            out.append(R(round(cx - 2), y - 13, round(lw + 4), 18, 2, C["ceu"]))
        if miolo.strip():
            out.append(T(round(cx, 1), y, miolo.rstrip(), 13, peso, C["texto"] if marcado else C["texto_sec"]))
        antes += parte
    return "".join(out)


def tela():
    ui.reiniciar_ids()
    p = pro.casca(0, busca="")
    p.append(T(SB + 60, 30.5, TERMO, 13, 400, C["texto"]))
    p += pro.cabecalho("Reuniões", f"3 resultados para “{TERMO}”")
    x0, w = SB + 28, W - SB - 56
    ty = 124
    cols = {"tit": x0 + 44, "data": x0 + 600, "dur": x0 + 780, "fal": x0 + 880, "st": x0 + 1010}
    alturas = [48 if not s else 48 + 2 * 19 + 4 for *_, s in LINHAS]
    p.append(card(x0, ty, w, 38 + sum(alturas) + 44))
    p.append(R(x0 + 1, ty + 1, w - 2, 36, 7, C["fundo"]) + R(x0 + 1, ty + 30, w - 2, 7, 0, C["fundo"]) + LN(x0, ty + 37, w))
    p.append(checkbox(x0 + 16, ty + 12))
    for k, lab in (("tit", "Título"), ("data", "Data"), ("dur", "Duração"), ("fal", "Falantes"), ("st", "Status")):
        p.append(T(cols[k], ty + 23, lab, 12, 600, C["texto_mudo"], ls=0.2))
    ry = ty + 38
    for (tit, dt, dur, nf, trecho), h in zip(LINHAS, alturas):
        p.append(checkbox(x0 + 16, ry + 17))
        if trecho:
            p.append(T(cols["tit"], ry + 29, tit, 14, 500))
            for k, l in enumerate(ui.quebrar(trecho, 13, cols["data"] - cols["tit"] - 32)[:2]):
                p.append(linha_destacada(cols["tit"], ry + 50 + k * 19, l))
        else:  # a palavra bateu no título: sem trecho, e o título não ganha destaque
            p.append(T(cols["tit"], ry + 29, tit, 14, 500))
        p.append(T(cols["data"], ry + 29, dt, 13, 400, C["texto_sec"]) + T(cols["dur"], ry + 29, dur, 13, 400, C["texto_sec"]))
        for j in range(min(nf, 4)):
            p.append(avatar(cols["fal"] + j * 22, ry + 12, 24, pro.INI[j], j))
        p.append(pill(cols["st"], ry + 13, "Pronta", "ok")[0])
        p.append(LN(x0, ry + h - 1, w))
        ry += h
    p.append(T(x0 + 16, ry + 27, "3 reuniões", 12, 400, C["texto_mudo"]))
    salvar("1-trecho-busca.svg", p)


if __name__ == "__main__":
    tela()
