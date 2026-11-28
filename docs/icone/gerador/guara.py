"""Gera o ícone da Ouvira com o mascote lobo-guará.

Uso: python3 -I docs/icone/gerador/guara.py docs/icone
Saída: ouvira-icone-guara-claro.svg, ouvira-icone-guara-escuro.svg e o quadro de comparação.
Os SVGs abrem no FigCraft como camadas editáveis.

Atenção: ids de gradientes/filtros começam com g/f/c para não colidir com ids de camadas
(o FigCraft descarta a camada quando o id dela é igual ao de um gradiente).
"""
import re
import sys

out = sys.argv[1]


def mx(d):
    """Espelha um path no eixo x = 512."""
    return re.sub(r"(-?\d+(?:\.\d+)?) (-?\d+(?:\.\d+)?)",
                  lambda m: f"{1024 - float(m.group(1)):g} {m.group(2)}", d)


DEFS = '''<linearGradient id="gPelo" x1="0.3" y1="0" x2="0.7" y2="1">
      <stop offset="0" stop-color="#FB923C"/><stop offset="0.5" stop-color="#EA580C"/><stop offset="1" stop-color="#C2410C"/></linearGradient>
    <linearGradient id="gPeloEscuro" x1="0" y1="0" x2="0" y2="1">
      <stop offset="0" stop-color="#EA580C"/><stop offset="1" stop-color="#9A3412"/></linearGradient>
    <linearGradient id="gFocinho" x1="0" y1="0" x2="0" y2="1">
      <stop offset="0" stop-color="#F97316"/><stop offset="0.55" stop-color="#9A3412"/><stop offset="0.85" stop-color="#1C1917"/></linearGradient>
    <linearGradient id="gCreme" x1="0" y1="0" x2="0" y2="1">
      <stop offset="0" stop-color="#FFFFFF"/><stop offset="1" stop-color="#FDE7D6"/></linearGradient>
    <radialGradient id="gCrina" cx="0.5" cy="0.1" r="0.9">
      <stop offset="0" stop-color="#3D3734"/><stop offset="1" stop-color="#141110"/></radialGradient>
    <radialGradient id="gFundoClaro" cx="0.3" cy="0.15" r="0.9">
      <stop offset="0" stop-color="#FFFFFF"/><stop offset="1" stop-color="#F3EBE0"/></radialGradient>
    <radialGradient id="gFundoEscuro" cx="0.3" cy="0.15" r="0.9">
      <stop offset="0" stop-color="#3A3431"/><stop offset="1" stop-color="#141110"/></radialGradient>
    <filter id="fSuave" x="-20%" y="-20%" width="140%" height="140%"><feGaussianBlur stdDeviation="20"/></filter>
    <filter id="fLeve" x="-20%" y="-20%" width="140%" height="140%"><feGaussianBlur stdDeviation="8"/></filter>
    <clipPath id="cRecorte"><rect width="1024" height="1024" rx="230"/></clipPath>'''

ORELHA = "M300 500 C 250 380 215 220 232 100 C 236 70 266 62 288 80 C 384 160 448 280 468 400 Z"
#M300 520 C 262 400 232 250 248 140 C 252 112 280 106 300 122 C 382 190 442 300 462 405 Z"
ORELHA_IN = "M322 452 C 290 360 270 240 280 150 C 350 214 400 304 424 396 Z"
#M322 468 C 298 378 284 272 292 188 C 352 242 396 322 420 402 Z"
CABECA = ("M512 340 C 640 340 740 390 776 480 C 800 545 770 600 720 640 C 660 690 590 760 512 790 "
          "C 434 760 364 690 304 640 C 254 600 224 545 248 480 C 284 390 384 340 512 340 Z")
BOCHECHA = "M252 506 C 272 594 340 652 432 684 C 402 622 362 562 252 506 Z"
FOCINHO = ("M512 520 C 548 520 572 590 584 660 C 594 720 560 770 512 790 "
           "C 464 770 430 720 440 660 C 452 590 476 520 512 520 Z")
BOCA = "M446 712 C 466 760 490 796 512 800 C 534 796 558 760 578 712 C 542 736 482 736 446 712 Z"
CRINA = ("M292 920 L318 770 L362 808 L392 722 L440 772 L512 700 L584 772 L632 722 L662 808 L706 770 L732 920 Z")
OMBROS = "M180 1100 C180 950 290 856 420 836 L512 868 L604 836 C734 856 844 950 844 1100 Z"
PEITO = "M436 846 C 446 930 478 990 512 1004 C 546 990 578 930 588 846 L512 870 Z"


def guara(fundo):
    return f'''<rect id="fundo" width="1024" height="1024" rx="230" fill="url(#{fundo})"/>
  <g id="lobo-guara" clip-path="url(#cRecorte)">
    <path id="sombra" d="{CABECA}" fill="#1C1917" opacity="0.25" transform="translate(0 40)" filter="url(#fSuave)"/>
    <g id="corpo">
      <path id="crina" d="{CRINA}" fill="url(#gCrina)"/>
      <path id="ombros" d="{OMBROS}" fill="url(#gPeloEscuro)"/>
      <path id="peito" d="{PEITO}" fill="url(#gCreme)"/>
    </g>
    <g id="cabeca" transform="rotate(-8 512 560)">
      <g id="orelha-esq">
        <path id="orelha-esq-fora" d="{ORELHA}" fill="url(#gPeloEscuro)"/>
        <path id="orelha-esq-dentro" d="{ORELHA_IN}" fill="url(#gCreme)"/>
      </g>
      <g id="orelha-dir" transform="rotate(10 600 420)">
        <path id="orelha-dir-fora" d="{mx(ORELHA)}" fill="url(#gPeloEscuro)"/>
        <path id="orelha-dir-dentro" d="{mx(ORELHA_IN)}" fill="url(#gCreme)"/>
      </g>
      <path id="rosto" d="{CABECA}" fill="url(#gPelo)"/>
      <ellipse id="brilho-testa" cx="450" cy="420" rx="110" ry="45" fill="#FFFFFF" opacity="0.12" filter="url(#fLeve)"/>
      <path id="bochecha-esq" d="{BOCHECHA}" fill="url(#gCreme)"/>
      <path id="bochecha-dir" d="{mx(BOCHECHA)}" fill="url(#gCreme)"/>
      <path id="focinho" d="{FOCINHO}" fill="url(#gFocinho)"/>
      <ellipse id="nariz" cx="512" cy="742" rx="36" ry="24" fill="#1C1917"/>
      <ellipse id="nariz-brilho" cx="500" cy="734" rx="12" ry="6" fill="#FFFFFF" opacity="0.5"/>
      <g id="olhos">
        <path id="contorno-olho-esq" d="M392 548 Q 430 520 470 550 Q 432 590 392 548 Z" fill="#7C2D12" opacity="0.35"/>
        <ellipse id="olho-esq" cx="432" cy="556" rx="30" ry="36" fill="#1C1917"/>
        <circle id="olho-esq-brilho" cx="442" cy="544" r="9" fill="#FFFFFF"/>
        <path id="contorno-olho-dir" d="M632 548 Q 594 520 554 550 Q 592 590 632 548 Z" fill="#7C2D12" opacity="0.35"/>
        <ellipse id="olho-dir" cx="592" cy="556" rx="30" ry="36" fill="#1C1917"/>
        <circle id="olho-dir-brilho" cx="602" cy="544" r="9" fill="#FFFFFF"/>
      </g>
    </g>
  </g>
  <rect id="borda-interna" x="4" y="4" width="1016" height="1016" rx="226" fill="none" stroke="#FFFFFF" stroke-opacity="0.18" stroke-width="8"/>'''


def svg(defs, g, w=1024, h=1024):
    return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" viewBox="0 0 {w} {h}">\n'
            f'  <defs>{defs}</defs>\n  {g}\n</svg>\n')


def prefix(defs, g, p):
    def fix(t):
        t = re.sub(r'id="([^"]+)"', lambda m: f'id="{p}{m.group(1)}"', t)
        return re.sub(r"url\(#([^)]+)\)", lambda m: f"url(#{p}{m.group(1)})", t)
    return fix(defs), fix(g)


variantes = [
    ("ouvira-icone-guara-claro", "Lobo-guará · fundo claro", guara("gFundoClaro")),
    ("ouvira-icone-guara-escuro", "Lobo-guará · fundo escuro", guara("gFundoEscuro")),
]
for nome, _, g in variantes:
    with open(f"{out}/{nome}.svg", "w") as f:
        f.write(svg(DEFS, g))

cell, gap, pad, lab = 512, 64, 80, 56
W, H = pad * 2 + cell * 2 + gap, pad * 2 + cell + lab
alld, allg = "", f'<rect id="quadro" width="{W}" height="{H}" fill="#F5F0E8"/>'
for k, (_, rotulo, g) in enumerate(variantes):
    d, gg = prefix(DEFS, g, f"q{k}-")
    x, y = pad + k * (cell + gap), pad
    alld += d
    allg += f'\n  <g id="opcao-{k + 1}" transform="translate({x} {y}) scale(0.5)">{gg}</g>'
    allg += (f'\n  <text id="rotulo-{k + 1}" x="{x}" y="{y + cell + 40}" '
             f'font-family="Inter, Helvetica, sans-serif" font-size="28" fill="#57514C">{rotulo}</text>')
with open(f"{out}/ouvira-icones-guara-comparacao.svg", "w") as f:
    f.write(svg(alld, allg, W, H))
print("ok")
