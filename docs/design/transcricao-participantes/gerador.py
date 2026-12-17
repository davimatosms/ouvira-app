"""Transcrição para quem participou (#317): página pública /t/#token, só com a transcrição. Paleta D.

Uso: python3 -I docs/design/transcricao-participantes/gerador.py && python3 -I docs/design/combinar.py docs/design/transcricao-participantes "Transcrição para participantes" 2
Cada tela sai em 1440 e 390. Reaproveita a barra, os cards e as falas do gerador de docs/design/compartilhar.
Os estados de erro e carregamento são os mesmos da página do link compartilhado (03 a 06 de lá).
"""
import importlib.util
import os

AQUI = os.path.dirname(os.path.abspath(__file__))
_spec = importlib.util.spec_from_file_location("compartilhar", os.path.join(AQUI, "..", "compartilhar", "gerador.py"))
cp = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(cp)
ui, v2, C = cp.ui, cp.v2, cp.C


def salvar(nome, h, partes, w):
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{round(h)}" viewBox="0 0 {w} {round(h)}">\n'
           f'<defs>{ui.defs()}</defs>\n'
           f'<rect id="fundo-pagina" x="0" y="0" width="{w}" height="{round(h)}" fill="{C["fundo"]}"/>\n'
           + "\n".join(partes) + "\n</svg>\n")
    with open(os.path.join(AQUI, nome), "w", encoding="utf-8") as f:
        f.write(svg)
    print(nome, w, round(h), round(len(svg) / 1024), "KB")


def nav(larg, mob):
    mx = 16 if mob else 60
    t = "Quero testar"
    bw = ui.botao_larg(t, "sm")
    return ui.grupo("nav", ui.retangulo(0, 0, larg, 64, 0, "#FFFFFF", id="nav-fundo"), ui.divisor(0, 64, larg, "nav-divisor"),
                    v2.simbolo(mx, 18, 28, C["primaria"], "nav-simbolo"),
                    ui.txt(mx + 36, 40, "Ouvira", 22, 800, C["texto"], ls=-0.6, id="nav-nome"),
                    ui.botao(larg - mx - bw, 16, t, "primario", "sm", id="nav-cta"))


def chamada(x, y, w, mob, fim, pre):
    """Faixa navy com a chamada para a lista de espera (topo e fim da página)."""
    titulo = "Quer isso nas suas reuniões?" if fim else "Esta reunião foi transcrita pelo Ouvira"
    texto = ("O Ouvira entra nas suas chamadas do Meet, Teams e Zoom, separa quem falou e entrega resumo, "
             "decisões e tarefas em português.")
    bt = "Entrar na lista de espera"
    bw = ui.botao_larg(bt, "md")
    tw = w - 88 if mob else w - 88 - bw - 24
    ls = ui.quebrar(texto, 14, tw)
    h = 24 + 22 + 21 * len(ls) + (24 + 48 + 24 if mob else 24)
    h = max(h, 112)
    p = [ui.retangulo(x, y, w, h, 24, C["texto"], id=f"{pre}-fundo"),
         v2.simbolo(x + 24, y + 26, 28, "#FFFFFF", f"{pre}-simbolo"),
         ui.txt(x + 64, y + 44, titulo, 16, 700, "#FFFFFF", id=f"{pre}-titulo"),
         ui.txt(x + 64, y + 68, "\n".join(ls), 14, 400, "#FFFFFF", lh=1.5, op=0.75, id=f"{pre}-texto")]
    if mob:
        p.append(ui.botao(x + 24, y + h - 24 - 48, bt, "primario", "md", w=w - 48, id=f"{pre}-botao"))
    else:
        p.append(ui.botao(x + w - 24 - bw, y + (h - 48) / 2, bt, "primario", "md", id=f"{pre}-botao"))
    return ui.grupo(pre, *p), h


def pagina(mob):
    ui.reiniciar_ids()
    larg = cp.MW if mob else cp.W
    cw = larg - 32 if mob else 800
    x = 16 if mob else (larg - cw) / 2
    p = [nav(larg, mob)]
    y = 104 if mob else 120
    selo = "TRANSCRIÇÃO DA REUNIÃO"
    sw = round(ui.larg_texto(selo, 12, 700) + 28)
    p += [ui.retangulo(x, y, sw, 26, 13, C["primaria_suave"], C["primaria_borda"], 1, id="selo-fundo"),
          ui.txt(x + sw / 2, y + 17.5, selo, 12, 700, C["primaria_escura"], "middle", ls=0.6, id="selo-texto")]
    y += 26 + (44 if mob else 56)
    tam = 30 if mob else 40
    ls = ui.quebrar("Planejamento do Projeto X", tam, cw, 800)
    p.append(ui.txt(x, y, "\n".join(ls), tam, 800, C["texto"], lh=1.15, ls=-1, id="titulo"))
    y += tam * 1.15 * (len(ls) - 1) + 30
    p.append(ui.icone("relogio", x, y - 15, 18, C["texto_sec"], 1.9, "meta-icone"))
    p.append(ui.txt(x + 26, y, "1 de dezembro de 2026 · 1 h 13 min · 3 falantes", 14 if mob else 15, 400, C["texto_sec"], id="meta"))
    y += 28
    g, h = chamada(x, y, cw, mob, False, "chamada-topo")
    p.append(g)
    y += h + 24
    iw = cw - 48
    hs = [ui.turno_h(iw, f[3]) for f in cp.FALAS]
    s, cy = cp.secao_card(x, y, cw, "Transcrição", "balao", sum(hs) + 8, "transcricao")
    for k, (n, c, t, f) in enumerate(cp.FALAS):
        s.append(ui.turno_transcricao(x + 24, cy, iw, n, c, t, f, id=f"turno-{k + 1}"))
        cy += hs[k]
    p.append(ui.grupo("transcricao", *s))
    y += sum(hs) + 8 + 72 + 32
    g, h = chamada(x, y, cw, mob, True, "chamada-fim")
    p.append(g)
    y += h + 48
    salvar(f"01-transcricao-publica-{'b-390' if mob else 'a-1440'}.svg", max(cp.MH if mob else cp.H, y), p, larg)


if __name__ == "__main__":
    pagina(False)
    pagina(True)
