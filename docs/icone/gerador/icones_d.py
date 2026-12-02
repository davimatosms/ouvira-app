"""Ícones da Ouvira na paleta D: símbolo "Fala e escuta" em navy + azul vivo.

Fala (metade cheia) em navy #0E1A2B, escuta (anel aberto) em azul #2459E8, como no logotipo da landing.
No ícone de app o fundo é navy, a fala fica branca e a escuta azul.
A geometria vem de docs/design/logo-abstrato/gerador.py (variantes de 16, 32 e grande).

    python3 -I docs/icone/gerador/icones_d.py

Grava:
  docs/icone/marca/ouvira-{simbolo,logo,app-icone,favicon}-d*.svg   mestres vetoriais (logo também em branco)
  web/public/icon.svg                     favicon vetorial (no tema escuro a fala vira branca)
  web/public/icon-16/32.png               favicon em PNG, fundo transparente
  web/public/icon-192/512.png             ícone de app (squircle navy, cantos transparentes)
  web/public/icon-maskable-512.png        fundo navy sangrando, símbolo com 50% (área segura de 80%)
  web/public/apple-touch-icon.png         180, fundo navy sangrando, símbolo com 56%
  extension/public/icons/icon-16/48/128   16 transparente; 48 e 128 em squircle navy
Os PNGs são fotografados com o Chrome headless (fundo transparente).
"""
import importlib.util
import os
import shutil
import subprocess
import sys
import tempfile

AQUI = os.path.dirname(os.path.abspath(__file__))
RAIZ = os.path.abspath(os.path.join(AQUI, "..", "..", ".."))
spec = importlib.util.spec_from_file_location("logo", os.path.join(RAIZ, "docs", "design", "logo-abstrato", "gerador.py"))
L = importlib.util.module_from_spec(spec)
spec.loader.exec_module(L)

NAVY, AZUL, BRANCO = "#0E1A2B", "#2459E8", "#FFFFFF"
MARCA = os.path.join(RAIZ, "docs", "icone", "marca")
WEB = os.path.join(RAIZ, "web", "public")
EXT = os.path.join(RAIZ, "extension", "public", "icons")


def simbolo(id_, lado_final, x, y, lado, fala, escuta, cls=False):
    cheio, aberto = L.marca_para(lado_final)
    c1 = ' class="fala"' if cls else ""
    return (f'<path id="{id_}-fala" d="{L.caminho([cheio], x, y, lado)}" fill="{fala}"{c1}/>'
            f'<path id="{id_}-escuta" d="{L.caminho([aberto], x, y, lado)}" fill="{escuta}"/>')


def svg(w, h, corpo, extra=""):
    return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{L.num(w)}" height="{L.num(h)}" '
            f'viewBox="0 0 {L.num(w)} {L.num(h)}">{extra}{corpo}</svg>\n')


def favicon(lado, escuro_auto=False):
    """Símbolo solto, fundo transparente. Com escuro_auto, a fala fica branca no tema escuro (abas escuras)."""
    css = "<style>@media (prefers-color-scheme: dark){.fala{fill:#FFFFFF}}</style>" if escuro_auto else ""
    return svg(lado, lado, simbolo("favicon", lado, 0, 0, lado, NAVY, AZUL, cls=escuro_auto), css)


def app(lado, sangra=False, frac=0.56, claro=False):
    """Ícone de app: squircle navy (ou quadrado sangrando, para maskable/apple-touch). claro: névoa com navy + azul."""
    cor = "#F4F7FB" if claro else NAVY
    if sangra:
        fundo = f'<rect id="icone-fundo" width="{lado}" height="{lado}" fill="{cor}"/>'
    else:
        fundo = f'<path id="icone-fundo" d="{L.squircle(0, 0, lado)}" fill="{cor}"/>'
        frac = 0.56
    d = lado * frac
    m = (lado - d) / 2
    return svg(lado, lado, f'<g id="icone">{fundo}{simbolo("icone-simbolo", d, m, m, d, NAVY if claro else BRANCO, AZUL)}</g>')


def logo(tam=100, fala=NAVY, escuta=AZUL, nome=NAVY):
    D = L.LOGO["simbolo"] * tam
    base = D / 2 + L.CAP * tam / 2
    xt = D + L.LOGO["espaco"] * tam
    corpo = (f'<g id="logo">{simbolo("logo-simbolo", D, 0, 0, D, fala, escuta)}'
             f'<path id="logo-nome" d="{L.nome_d(xt, base, tam)}" fill="{nome}"/></g>')
    return svg(L.logo_largura(tam), D, corpo)


def gravar(caminho, conteudo):
    with open(caminho, "w") as f:
        f.write(conteudo)
    print("ok", os.path.relpath(caminho, RAIZ))


CHROME = ["/Applications/Google Chrome.app/Contents/MacOS/Google Chrome",
          shutil.which("google-chrome") or "", shutil.which("chromium") or ""]


def fotografar(svg_txt, lado, destino):
    chrome = next((c for c in CHROME if c and os.path.exists(c)), None)
    if not chrome:
        sys.exit("Google Chrome não encontrado.")
    html = (f'<!doctype html><html><head><style>*{{margin:0}}html,body{{width:{lado}px;height:{lado}px;'
            f'background:transparent;overflow:hidden}}svg{{display:block}}</style></head><body>{svg_txt}</body></html>')
    with tempfile.TemporaryDirectory() as tmp:
        arq = os.path.join(tmp, "i.html")
        with open(arq, "w") as f:
            f.write(html)
        subprocess.run([chrome, "--headless=new", "--disable-gpu", "--hide-scrollbars", "--force-device-scale-factor=1",
                        "--default-background-color=00000000", f"--user-data-dir={tmp}/perfil",
                        f"--window-size={lado},{lado}", f"--screenshot={destino}", "file://" + arq],
                       check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    print("ok", os.path.relpath(destino, RAIZ))


if __name__ == "__main__":
    gravar(os.path.join(MARCA, "ouvira-simbolo-d.svg"), svg(512, 512, simbolo("simbolo", 512, 0, 0, 512, NAVY, AZUL)))
    gravar(os.path.join(MARCA, "ouvira-logo-d.svg"), logo())
    gravar(os.path.join(MARCA, "ouvira-logo-d-branco.svg"), logo(fala=BRANCO, escuta="#8FB1F7", nome=BRANCO))
    gravar(os.path.join(MARCA, "ouvira-app-icone-d.svg"), app(1024))
    gravar(os.path.join(MARCA, "ouvira-app-icone-d-claro.svg"), app(1024, claro=True))
    gravar(os.path.join(MARCA, "favicon-d.svg"), favicon(32))
    gravar(os.path.join(MARCA, "favicon-16-d.svg"), favicon(16))
    gravar(os.path.join(WEB, "icon.svg"), favicon(32, escuro_auto=True))
    for lado in (16, 32):
        fotografar(favicon(lado), lado, os.path.join(WEB, f"icon-{lado}.png"))
    for lado in (192, 512):
        fotografar(app(lado), lado, os.path.join(WEB, f"icon-{lado}.png"))
    fotografar(app(512, sangra=True, frac=0.50), 512, os.path.join(WEB, "icon-maskable-512.png"))
    fotografar(app(180, sangra=True, frac=0.56), 180, os.path.join(WEB, "apple-touch-icon.png"))
    fotografar(favicon(16), 16, os.path.join(EXT, "icon-16.png"))
    for lado in (48, 128):
        fotografar(app(lado), lado, os.path.join(EXT, f"icon-{lado}.png"))
