"""Imagem de compartilhamento (og.png) e ícones do site com a marca "Fala e escuta".

Lê os SVGs-mestre de docs/icone/marca, monta cada arte em HTML e fotografa com o
Chrome headless (Python sem dependências; precisa do Google Chrome instalado).

    python3 -I docs/design/compartilhamento/gerador.py

Saída em web/public:
  og.png               1200x630  símbolo + "Ouvira" + frase da landing (Inter)
  icon-maskable-512.png 512x512  fundo terracota sangrando, símbolo dentro da área segura
  apple-touch-icon.png 180x180   fundo terracota sangrando (o iOS arredonda), símbolo a 56%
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


if __name__ == "__main__":
    fotografar(og(), 1200, 630, os.path.join(SAIDA, "og.png"))
    # Maskable: área segura é o círculo central de 80% do lado; o símbolo fica com 50%.
    fotografar(icone(512, 0.50), 512, 512, os.path.join(SAIDA, "icon-maskable-512.png"))
    fotografar(icone(180, 0.56), 180, 180, os.path.join(SAIDA, "apple-touch-icon.png"))
