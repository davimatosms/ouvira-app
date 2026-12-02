"""Imagem de compartilhamento (og.png) e ícones do site com a marca "Fala e escuta".

Lê os SVGs-mestre de docs/icone/marca, monta cada arte em HTML e fotografa com o
Chrome headless (Python sem dependências; precisa do Google Chrome instalado).

    python3 -I docs/design/compartilhamento/gerador.py

Saída em web/public:
  og.png               1200x630  direção D da landing: céu, logo navy + azul, título em Bricolage 800 (--og gera só ela)
  icon-maskable-512.png 512x512  fundo terracota sangrando, símbolo dentro da área segura
  apple-touch-icon.png 180x180   fundo terracota sangrando (o iOS arredonda), símbolo a 56%

Com --svg, gera só o quadro vetorial para o FigCraft (página "00 · Marca"):
  docs/design/compartilhamento/compartilhamento-e-icones.svg
"""
import os
import re
import shutil
import subprocess
import sys
import tempfile

RAIZ = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", ".."))
MARCA = os.path.join(RAIZ, "docs", "icone", "marca")
SAIDA = os.path.join(RAIZ, "web", "public")

FUNDO, TERRA, TEXTO, TEXTO_2 = "#FAF7F2", "#C2410C", "#1C1917", "#44403C"
CHROME = [
    "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome",
    shutil.which("google-chrome") or "",
    shutil.which("chromium") or "",
]


def ler(nome):
    with open(os.path.join(MARCA, nome)) as f:
        return f.read()


def recolorir(svg, cor):
    return re.sub(r'fill="#[0-9A-Fa-f]{6}"', f'fill="{cor}"', svg)


def pagina(w, h, corpo, css=""):
    return f"""<!doctype html><html><head><meta charset="utf-8">
<link rel="preconnect" href="https://fonts.googleapis.com">
<link href="https://fonts.googleapis.com/css2?family=Inter:wght@500;600;800&display=block" rel="stylesheet">
<style>*{{margin:0;padding:0;box-sizing:border-box}}
html,body{{width:{w}px;height:{h}px;overflow:hidden}}
body{{font-family:Inter,sans-serif;-webkit-font-smoothing:antialiased}}
svg{{display:block}}{css}</style></head><body>{corpo}</body></html>"""


def og():
    logo = ler("ouvira-logo-terracota.svg").replace('width="415.37" height="90"', 'width="277" height="60"')
    logo = re.sub(r'(<path id="logo-nome"[^>]*fill=")#[0-9A-Fa-f]{6}', rf"\g<1>{TEXTO}", logo)
    simbolo = recolorir(ler("ouvira-simbolo-terracota.svg"), TERRA).replace(
        'width="512" height="512"', 'width="560" height="560"')
    corpo = f"""<div class="og">
  <div class="simbolo">{simbolo}</div>
  <div class="logo">{logo}</div>
  <h1>A reunião acabou.<br><span>O resumo já está pronto.</span></h1>
  <p>Transcrição em português com quem falou o quê,<br>resumo, decisões e tarefas.</p>
</div>"""
    css = f""".og{{position:relative;width:1200px;height:630px;background:{FUNDO};padding:84px 88px;overflow:hidden}}
.simbolo{{position:absolute;right:-200px;top:35px;opacity:.10}}
.logo{{position:relative}}
h1{{position:relative;margin-top:64px;font-size:72px;line-height:80px;font-weight:800;letter-spacing:-.035em;color:{TEXTO}}}
h1 span{{color:{TERRA}}}
p{{position:relative;margin-top:28px;font-size:28px;line-height:40px;font-weight:500;color:{TEXTO_2};letter-spacing:-.01em}}"""
    return pagina(1200, 630, corpo, css)


# Direção D da landing (docs/design/landing-v2): céu, navy, azul vivo e Bricolage Grotesque 800.
NAVY, AZUL, AZUL_CLARO, ARDOSIA = "#0E1A2B", "#2459E8", "#8FB1F7", "#4A5A70"
SIM_FALA = "M225.28 1.85A256 256 0 0 0 225.28 510.15Z"
SIM_ESCUTA = "M266.24 0.2A256 256 0 0 1 266.24 511.8L266.24 393.86A138.24 138.24 0 0 0 266.24 118.14Z"


def og_d():
    """og.png na direção D: céu com nuvens, logo navy + azul, título pesado em navy."""
    logo = ler("ouvira-logo-terracota.svg")
    d_simb = re.search(r'id="logo-simbolo" d="([^"]+)"', logo).group(1)
    d_nome = re.search(r'id="logo-nome" d="([^"]+)"', logo).group(1)
    corte = d_simb.index("M", 1)
    logo_svg = (f'<svg width="277" height="60" viewBox="0 0 415.37 90"><path d="{d_simb[:corte]}" fill="{NAVY}"/>'
                f'<path d="{d_simb[corte:]}" fill="{AZUL}"/><path d="{d_nome}" fill="{NAVY}"/></svg>')
    simbolo = (f'<svg width="520" height="520" viewBox="0 0 512 512"><path d="{SIM_FALA}" fill="#FFFFFF"/>'
               f'<path d="{SIM_ESCUTA}" fill="#FFFFFF"/></svg>')
    nuvem = lambda x, y, s: (f'<div class="nuvem" style="left:{x}px;top:{y}px;transform:scale({s})">'
                             '<i style="left:15%;top:10%;width:62%;height:80%"></i><i style="left:0;top:32%;width:50%;height:62%"></i>'
                             '<i style="left:45%;top:28%;width:55%;height:66%"></i><i style="left:28%;top:0;width:44%;height:70%"></i></div>')
    corpo = f"""<div class="og">
  {nuvem(820, 40, 1.1)}{nuvem(-60, 470, 1.0)}{nuvem(900, 470, .8)}
  <div class="simbolo">{simbolo}</div>
  <div class="logo">{logo_svg}</div>
  <h1>A reunião acabou.<br>O resumo já está pronto.</h1>
  <p>Transcrição em português com quem falou o quê,<br>resumo, decisões e tarefas.</p>
</div>"""
    css = f""".og{{position:relative;width:1200px;height:630px;background:linear-gradient(180deg,#B9D2EE,#EAF2FB);padding:84px 88px;overflow:hidden}}
.nuvem{{position:absolute;width:300px;height:120px;transform-origin:0 0}}
.nuvem i{{position:absolute;border-radius:50%;background:radial-gradient(closest-side,rgba(255,255,255,.85),rgba(255,255,255,0))}}
.simbolo{{position:absolute;right:-150px;top:55px;opacity:.45}}
.logo{{position:relative}}
h1{{position:relative;margin-top:60px;font-family:'Bricolage Grotesque',sans-serif;font-size:80px;line-height:84px;font-weight:800;
font-variation-settings:'opsz' 96;letter-spacing:-.04em;color:{NAVY}}}
p{{position:relative;margin-top:30px;font-size:28px;line-height:40px;font-weight:500;color:{ARDOSIA};letter-spacing:-.01em}}"""
    return pagina(1200, 630, corpo, css).replace(
        "family=Inter:wght@500;600;800", "family=Bricolage+Grotesque:opsz,wght@12..96,800&family=Inter:wght@500;600;800")


def icone(lado, simbolo_frac):
    d = round(lado * simbolo_frac)
    s = recolorir(ler("ouvira-simbolo-terracota.svg"), FUNDO).replace(
        'width="512" height="512"', f'width="{d}" height="{d}"')
    css = f"body{{background:{TERRA};display:flex;align-items:center;justify-content:center}}"
    return pagina(lado, lado, s, css)


def fotografar(html, w, h, destino):
    chrome = next((c for c in CHROME if c and os.path.exists(c)), None)
    if not chrome:
        sys.exit("Google Chrome não encontrado.")
    with tempfile.TemporaryDirectory() as tmp:
        arq = os.path.join(tmp, "arte.html")
        with open(arq, "w") as f:
            f.write(html)
        subprocess.run([chrome, "--headless=new", "--disable-gpu", "--hide-scrollbars",
                        "--force-device-scale-factor=1", f"--user-data-dir={tmp}/perfil",
                        f"--window-size={w},{h}", "--virtual-time-budget=8000",
                        f"--screenshot={destino}", "file://" + arq],
                       check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    print("ok", os.path.relpath(destino, RAIZ))


def quadro_svg():
    """Quadro vetorial (camadas editáveis no FigCraft) com as três artes, nas mesmas medidas dos PNGs."""
    simb = re.search(r' d="([^"]+)"', ler("ouvira-simbolo-terracota.svg")).group(1)
    logo = ler("ouvira-logo-terracota.svg")
    d_simb_logo = re.search(r'id="logo-simbolo" d="([^"]+)"', logo).group(1)
    d_nome = re.search(r'id="logo-nome" d="([^"]+)"', logo).group(1)
    F = 'font-family="Inter, Helvetica, sans-serif"'

    def s_path(id, x, y, lado, cor, op=None):
        o = f' opacity="{op}"' if op else ""
        return f'<path id="{id}" transform="translate({x} {y}) scale({lado / 512:.5f})" d="{simb}" fill="{cor}" fill-rule="evenodd"{o}/>'

    def rot(id, x, y, t, sub):
        return (f'<text id="{id}" x="{x}" y="{y}" {F} font-size="22" font-weight="700" fill="{TEXTO}">{t}</text>'
                f'<text id="{id}-sub" x="{x}" y="{y + 26}" {F} font-size="15" font-weight="500" fill="#57534E">{sub}</text>')

    W, H = 2120, 1040
    ox, oy = 120, 250
    p = [f'<rect id="quadro-fundo" width="{W}" height="{H}" fill="#EFE9E1"/>',
         f'<text id="quadro-titulo" x="120" y="130" {F} font-size="64" font-weight="800" fill="{TEXTO}" letter-spacing="-1.5">Compartilhamento e ícones do site</text>',
         f'<text id="quadro-subtitulo" x="120" y="176" {F} font-size="20" font-weight="500" fill="#57534E">web/public: og.png (prévia de link), icon-maskable-512.png (Android/PWA) e apple-touch-icon.png (iOS). Gerados por docs/design/compartilhamento/gerador.py.</text>',
         rot("rotulo-og", ox, oy - 40, "og.png · 1200 × 630", ""),
         f'<clipPath id="cOg"><rect x="{ox}" y="{oy}" width="1200" height="630"/></clipPath>',
         f'<g id="og" clip-path="url(#cOg)"><rect id="og-fundo" x="{ox}" y="{oy}" width="1200" height="630" fill="{FUNDO}"/>',
         s_path("og-simbolo-fundo", ox + 1200 + 200 - 560, oy + 35, 560, TERRA, 0.10),
         f'<g id="og-logo" transform="translate({ox + 88} {oy + 84}) scale({60 / 90:.5f})"><path id="og-logo-simbolo" d="{d_simb_logo}" fill="{TERRA}" fill-rule="evenodd"/><path id="og-logo-nome" d="{d_nome}" fill="{TEXTO}"/></g>',
         f'<text id="og-titulo" {F} font-size="72" font-weight="800" letter-spacing="-2.5" fill="{TEXTO}"><tspan x="{ox + 88}" y="{oy + 84 + 60 + 64 + 62}">A reunião acabou.</tspan><tspan x="{ox + 88}" y="{oy + 84 + 60 + 64 + 142}" fill="{TERRA}">O resumo já está pronto.</tspan></text>',
         f'<text id="og-texto" {F} font-size="28" font-weight="500" letter-spacing="-0.3" fill="{TEXTO_2}"><tspan x="{ox + 88}" y="{oy + 84 + 60 + 64 + 160 + 28 + 30}">Transcrição em português com quem falou o quê,</tspan><tspan x="{ox + 88}" y="{oy + 84 + 60 + 64 + 160 + 28 + 70}">resumo, decisões e tarefas.</tspan></text>',
         '</g>']
    mx = ox + 1200 + 80
    p.append(rot("rotulo-maskable", mx, oy - 40, "icon-maskable-512.png · 512 × 512", ""))
    p.append(f'<g id="maskable"><rect id="maskable-fundo" x="{mx}" y="{oy}" width="512" height="512" fill="{TERRA}"/>'
             + s_path("maskable-simbolo", mx + 128, oy + 128, 256, FUNDO)
             + f'<circle id="maskable-area-segura" cx="{mx + 256}" cy="{oy + 256}" r="204.8" fill="none" stroke="{FUNDO}" stroke-width="2" stroke-dasharray="10 8" opacity="0.7"/></g>')
    p.append(f'<text id="maskable-nota" x="{mx}" y="{oy + 548}" {F} font-size="15" font-weight="500" fill="#57534E">Fundo sangra até a borda; símbolo com 50% do lado,</text>'
             f'<text id="maskable-nota-2" x="{mx}" y="{oy + 572}" {F} font-size="15" font-weight="500" fill="#57534E">dentro da área segura (círculo de 80%, tracejado).</text>')
    ax = mx + 512 + 80
    p.append(rot("rotulo-apple", ax, oy - 40, "apple-touch-icon.png · 180", ""))
    p.append(f'<g id="apple-touch"><rect id="apple-touch-fundo" x="{ax}" y="{oy}" width="180" height="180" fill="{TERRA}"/>'
             + s_path("apple-touch-simbolo", round(ax + 90 - 50.4, 1), round(oy + 90 - 50.4, 1), 100.8, FUNDO) + '</g>')
    p.append(f'<g id="apple-touch-previa"><rect id="apple-touch-previa-fundo" x="{ax}" y="{oy + 220}" width="180" height="180" rx="40" fill="{TERRA}"/>'
             + s_path("apple-touch-previa-simbolo", round(ax + 90 - 50.4, 1), round(oy + 220 + 90 - 50.4, 1), 100.8, FUNDO) + '</g>')
    p.append(f'<text id="apple-touch-nota" x="{ax}" y="{oy + 436}" {F} font-size="15" font-weight="500" fill="#57534E">Quadrado sangrando;</text>'
             f'<text id="apple-touch-nota-2" x="{ax}" y="{oy + 460}" {F} font-size="15" font-weight="500" fill="#57534E">o iOS arredonda (prévia).</text>'
             f'<text id="apple-touch-nota-3" x="{ax}" y="{oy + 484}" {F} font-size="15" font-weight="500" fill="#57534E">Símbolo com 56% do lado.</text>')
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}">\n' + "\n".join(p) + "\n</svg>\n")
    destino = os.path.join(os.path.dirname(os.path.abspath(__file__)), "compartilhamento-e-icones.svg")
    with open(destino, "w", encoding="utf-8") as f:
        f.write(svg)
    print("ok", os.path.relpath(destino, RAIZ))


if __name__ == "__main__" and "--svg" in sys.argv:
    quadro_svg()
    sys.exit(0)


if __name__ == "__main__" and "--og" in sys.argv:
    # Só a imagem de compartilhamento na direção D (os ícones trocam de cor numa etapa própria).
    fotografar(og_d(), 1200, 630, os.path.join(SAIDA, "og.png"))
    sys.exit(0)


if __name__ == "__main__":
    fotografar(og_d(), 1200, 630, os.path.join(SAIDA, "og.png"))
    # Maskable: área segura é o círculo central de 80% do lado; o símbolo fica com 50%.
    fotografar(icone(512, 0.50), 512, 512, os.path.join(SAIDA, "icon-maskable-512.png"))
    fotografar(icone(180, 0.56), 180, 180, os.path.join(SAIDA, "apple-touch-icon.png"))
