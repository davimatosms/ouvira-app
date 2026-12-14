"""Peças da Chrome Web Store para a extensão da Ouvira (página "21 · Extensão: Chrome Web Store").

  01  captura 1280x800: gravar com um clique (popup "Gravando")
  02  captura 1280x800: reunião pronta no app (transcrição, resumo, tarefas)
  03  captura 1280x800: a reunião vai direto para a conta (popup "Enviado")
  04  bloco promocional pequeno 440x280

Cada captura reaproveita uma tela já desenhada (docs/design/extensao/ ou docs/design/app-web-pro/),
dentro de uma moldura de navegador. Uma tela embutida por arquivo, para os ids não se repetirem.

Uso: python3 -I docs/design/extensao-loja/gerador.py
Depois: python3 -I docs/design/combinar.py docs/design/extensao-loja "21 · Extensão: Chrome Web Store" 2
Só usa a Paleta D. Falantes nunca em azul.
"""
import os
import re
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
DESIGN = os.path.normpath(os.path.join(AQUI, ".."))
sys.path.insert(0, os.path.join(DESIGN, "componentes"))
import ui  # noqa: E402

C = ui.COR


def salvar(nome, w, h, partes, titulo):
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" viewBox="0 0 {w} {h}">'
           f"<title>{titulo}</title>\n" + "\n".join(partes) + "\n</svg>\n")
    open(os.path.join(AQUI, nome), "w", encoding="utf-8").write(svg)
    print(nome, round(len(svg) / 1024), "KB")


def embutir(caminho, x, y, escala, id):
    """Coloca o conteúdo de outro SVG (sem a tag raiz e o título) num grupo posicionado e escalado."""
    s = open(os.path.join(DESIGN, caminho), encoding="utf-8").read()
    raiz = re.search(r"<svg\b[^>]*>", s)
    larg = float(re.search(r'\bwidth="([\d.]+)"', raiz.group(0)).group(1))
    alt = float(re.search(r'\bheight="([\d.]+)"', raiz.group(0)).group(1))
    corpo = s[raiz.end():s.rindex("</svg>")]
    corpo = re.sub(r"<title>.*?</title>", "", corpo, flags=re.S)
    return (f'<g id="{id}" transform="translate({x} {y}) scale({escala})">{corpo}</g>', larg * escala, alt * escala)


def texto(x, y, s, tam, peso, cor, id, larg=None, lh=1.3):
    linhas = ui.quebrar(s, tam, larg, peso) if larg else [s]
    return ui.txt(x, y, "\n".join(linhas), tam, peso, cor, lh=lh, id=id), len(linhas)


def lado_texto(titulo, sub, y0=300):
    p = [ui.simbolo(96, 96, 40, "loja-marca"), ui.txt(148, 128, "Ouvira", 30, 800, C["texto"], ls=-0.8, id="loja-marca-nome")]
    t, n = texto(96, y0, titulo, 44, 800, C["texto"], "loja-titulo", 470, 1.12)
    p.append(t)
    s, _ = texto(96, y0 + n * 50 + 24, sub, 20, 400, C["texto_sec"], "loja-sub", 450, 1.5)
    p.append(s)
    return p


def fundo(w, h):
    return [ui.retangulo(0, 0, w, h, 0, C["fundo"], id="loja-fundo"),
            ui.retangulo(w * 0.52, 0, w * 0.48, h, 0, C["primaria_suave"], id="loja-faixa")]


def captura_popup(nome, arquivo, titulo, sub, rotulo):
    w, h = 1280, 800
    p = fundo(w, h) + lado_texto(titulo, sub)
    escala = 1.35
    g, pw, ph = embutir(arquivo, 0, 0, escala, "loja-popup")
    x, y = round(w * 0.76 - pw / 2), round((h - ph) / 2)
    p.append(ui.retangulo(x + 6, y + 10, pw, ph, 16, C["borda_forte"], op=0.35, id="loja-popup-sombra"))
    p.append(g.replace('transform="translate(0 0)', f'transform="translate({x} {y})', 1))
    salvar(nome, w, h, p, rotulo)


def captura_app():
    w, h = 1280, 800
    p = fundo(w, h)
    p.append(ui.simbolo(96, 64, 32, "loja-marca"))
    p.append(ui.txt(140, 90, "Ouvira", 26, 800, C["texto"], ls=-0.7, id="loja-marca-nome"))
    t, _ = texto(96, 168, "Quem falou o quê, o resumo, as decisões e as tarefas", 36, 800, C["texto"], "loja-titulo", 1088, 1.15)
    p.append(t)
    bx, by, bw = 96, 220, 1088
    escala = bw / 1440
    g, _, gh = embutir("app-web-pro/06-reuniao-pronta.svg", 0, 0, escala, "loja-app")
    bh = round(min(gh, h - by - 40 - 36))
    p.append(ui.retangulo(bx + 4, by + 8, bw, bh + 36, 14, C["borda_forte"], op=0.35, id="loja-janela-sombra"))
    p.append(ui.retangulo(bx, by, bw, bh + 36, 14, "#FFFFFF", C["borda"], id="loja-janela"))
    for k in range(3):
        p.append(ui.circulo(bx + 22 + k * 18, by + 18, 5, C["borda_forte"], id=f"loja-janela-botao-{k + 1}"))
    p.append(ui.retangulo(bx + 96, by + 8, 420, 20, 10, C["fundo"], id="loja-janela-endereco"))
    p.append(ui.txt(bx + 110, by + 22, "app.ouvira", 11, 500, C["texto_mudo"], id="loja-janela-endereco-texto"))
    p.append(f'<clipPath id="cJanela"><rect x="{bx}" y="{by + 36}" width="{bw}" height="{bh}"/></clipPath>')
    p.append(f'<g id="loja-app-recorte" clip-path="url(#cJanela)">' + g.replace('transform="translate(0 0)', f'transform="translate({bx} {by + 36})', 1) + "</g>")
    salvar("02-captura-reuniao-pronta.svg", w, h, p, "Chrome Web Store · captura 2")


def promo():
    w, h = 440, 280
    p = [ui.retangulo(0, 0, w, h, 0, C["texto"], id="loja-promo-fundo"),
         ui.simbolo(40, 48, 44, "loja-promo-marca", C["primaria_suave"], C["primaria"]),
         ui.txt(98, 82, "Ouvira", 32, 800, "#FFFFFF", ls=-0.8, id="loja-promo-nome")]
    t, n = texto(40, 160, "Grave a reunião. Receba quem falou, o resumo e as tarefas.", 22, 700, "#FFFFFF", "loja-promo-titulo", 360, 1.25)
    p.append(t)
    p.append(ui.txt(40, 160 + n * 28 + 20, "Meet, Teams e Zoom · em português", 15, 500, C["primaria_borda"], id="loja-promo-sub"))
    salvar("04-promo-pequeno-440x280.svg", w, h, p, "Chrome Web Store · bloco promocional pequeno")


def main():
    captura_popup("01-captura-gravando.svg", "extensao/04-gravando.svg", "Grave o Meet, o Teams e o Zoom com um clique",
                  "Sem robô na chamada. Avise quem está na reunião, clique em gravar e, no fim, em parar.", "Chrome Web Store · captura 1")
    captura_app()
    captura_popup("03-captura-enviado.svg", "extensao/06-enviado.svg", "A reunião vai direto para a sua conta",
                  "A Ouvira transcreve, separa quem falou e resume. O áudio fica no seu perfil e você apaga quando quiser.", "Chrome Web Store · captura 3")
    promo()


if __name__ == "__main__":
    main()
