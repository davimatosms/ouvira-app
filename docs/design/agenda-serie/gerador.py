"""Agenda: reunião repetida numa linha só (issue #422).

Na lista "Próximas reuniões", as datas de uma mesma série (mesmo seriesId vindo da API) viram uma linha:
título, selo neutro com a frequência (nunca azul, que é cor de ação), a próxima data, o selo do robô
da próxima data e uma chave "Ouvira entra" que vale para a série toda. "Ver as N datas" abre a lista
das datas, cada uma com a própria chave. Reunião avulsa continua como antes.

Telas desktop (1440 de largura), tiradas de web/components/app/AgendaView.tsx (SeriesRow):
  1  série fechada: uma reunião avulsa, a Daily em uma linha e o Planejamento (série de 2 datas)
  2  série aberta: escolha feita para a série toda e uma data com escolha só dela

Reaproveita os helpers de docs/design/agenda-robo/gerador.py (página 18).

Uso: python3 -I docs/design/agenda-serie/gerador.py
Depois: python3 -I docs/design/combinar.py docs/design/agenda-serie "39 · Agenda: reunião repetida numa linha só" 2
Só usa a Paleta D. Sem gradiente nem filtro próprios.
"""
import importlib.util
import os

AQUI = os.path.dirname(os.path.abspath(__file__))
_spec = importlib.util.spec_from_file_location("agenda_robo", os.path.join(AQUI, "..", "agenda-robo", "gerador.py"))
ar = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(ar)

pro, ui, C = ar.pro, ar.ui, ar.C
T, R, LN = ar.T, ar.R, ar.LN
W, X0, CW = ar.W, ar.X0, ar.CW


def salvar(nome, partes, h):
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{h}" viewBox="0 0 {W} {h}">\n'
           f'<rect id="fundo-pagina" width="{W}" height="{h}" fill="{C["fundo"]}"/>\n'
           + "\n".join(partes).replace("<text ", '<text font-variant-numeric="tabular-nums" ') + "\n</svg>\n")
    open(os.path.join(AQUI, nome), "w", encoding="utf-8").write(svg)
    print(nome, round(len(svg) / 1024), "KB")


def freq(x, y, texto):
    """Selo neutro da frequência (bg-neutral-soft, text-ink-2)."""
    w = round(ui.larg_texto(texto, 11, 500) + 16)
    return R(x, y, w, 20, 4, C["neutro_bg"]) + T(x + 8, y + 14, texto, 11, 500, C["texto_sec"]), w


def acoes(xr, ry, status, entra, abrir=False):
    """Selo do robô, "Abrir" e a chave "Ouvira entra", alinhados à direita (como EventActions)."""
    p = [ar.switch(xr - 36, ry - 4, entra)]
    xr -= 44
    p.append(T(xr, ry + 10, "Ouvira entra", 12, 400, C["texto_sec"], "end"))
    xr -= ui.larg_texto("Ouvira entra", 12) + 12
    if abrir:
        p.append(T(xr, ry + 10, "Abrir", 12, 500, C["primaria_escura"], "end"))
        xr -= ui.larg_texto("Abrir", 12, 500) + 12
    if status:
        p.append(ar.selo(xr, ry - 5, status, ancora_fim=True)[0])
    return p


def link_texto(x, y, antes, link):
    """Frase em texto mudo seguida de um botão de texto azul."""
    p = []
    if antes:
        p.append(T(x, y, antes, 12, 400, C["texto_mudo"]))
        x += ui.larg_texto(antes + " ", 12)
    p.append(T(x, y, link, 12, 500, C["primaria_escura"]))
    return "".join(p), x + ui.larg_texto(link, 12, 500)


def avulsa(y, titulo, quando, plat, status, entra):
    p = [T(X0 + 20, y + 28, titulo, 14, 500), T(X0 + 20, y + 47, f"{quando} · {plat}", 12, 400, C["texto_mudo"])]
    p += acoes(X0 + CW - 20, y + 25, status, entra)
    return p, 68


def serie(y, titulo, frequencia, proxima, plat, status, entra, n, aberta=False, escolha_serie=False, datas=()):
    p = [T(X0 + 20, y + 28, titulo, 14, 500)]
    f, _ = freq(X0 + 20 + ui.larg_texto(titulo, 14, 500) + 8, y + 14, frequencia)
    p.append(f)
    p.append(T(X0 + 20, y + 47, f"Próxima: {proxima} · {plat}", 12, 400, C["texto_mudo"]))
    p += acoes(X0 + CW - 20, y + 25, status, entra)
    yy = y + 70
    x = X0 + 20
    t, x = link_texto(x, yy, None, "Esconder as datas" if aberta else f"Ver as {n} datas")
    p.append(t)
    if escolha_serie:
        p.append(link_texto(x + 12, yy, "Escolha feita para a série toda.", "Voltar à regra geral")[0])
    yy += 14
    if aberta:
        lx, lw = X0 + 20, CW - 40
        y0 = yy
        yy += 0
        corpo = []
        for i, (quando, st, on, so_esta) in enumerate(datas):
            if i:
                corpo.append(LN(lx + 1, yy, lw - 2))
            corpo.append(T(lx + 16, yy + 26, f"{quando} · {plat}", 13, 400, C["texto_sec"]))
            corpo += acoes(lx + lw - 16, yy + 21, st, on)
            yh = 44
            if so_esta:
                corpo.append(link_texto(lx + 16, yy + 54, "Escolha feita só nesta data.",
                                        "Voltar à escolha da série" if escolha_serie else "Voltar à regra geral")[0])
                yh += 22
            yy += yh
        p.append(R(lx + .5, y0 + .5, lw - 1, yy - y0 - 1, 6, "#FFFFFF", C["borda"]))
        p += corpo
        yy += 14
    else:
        yy += 2
    return p, yy - y


def card(y, linhas):
    p, hh = ar.cabeca(y, "Próximas reuniões")
    yy = y + hh
    for i, fn in enumerate(linhas):
        if i:
            p.append(LN(X0 + 1, yy, CW - 2))
        q, h = fn(yy)
        p += q
        yy += h
    h = yy - y + 4
    return [ar.cartao(y, h)] + p, h


DAILY = [("Hoje, 09:38", "AGENDADO", True, False), ("Amanhã, 09:30", None, True, False),
         ("sex, 19 de dez, 09:30", None, False, True), ("seg, 22 de dez, 09:30", None, True, False),
         ("ter, 23 de dez, 09:30", None, True, False)]


def tela_fechada():
    return ar.pagina([lambda y: ar.card_regra(y), lambda y: card(y, [
        lambda yy: avulsa(yy, "Revisão semanal do time", "Hoje, 14:48", "Google Meet", "GRAVANDO", True),
        lambda yy: serie(yy, "Daily · Time de Produto", "Dias úteis", "Hoje, 09:38", "Google Meet · você organiza",
                         "AGENDADO", True, 5),
        lambda yy: avulsa(yy, "Reunião com cliente · Marlin", "Hoje, 17:00", "Microsoft Teams · convidados de fora", None, True),
        lambda yy: serie(yy, "Planejamento do trimestre", "Semanal", "Amanhã, 17:00", "Google Meet · você organiza",
                         None, True, 2),
    ])])


def tela_aberta():
    return ar.pagina([lambda y: card(y, [
        lambda yy: avulsa(yy, "Revisão semanal do time", "Hoje, 14:48", "Google Meet", "GRAVANDO", True),
        lambda yy: serie(yy, "Daily · Time de Produto", "Dias úteis", "Hoje, 09:38", "Google Meet · você organiza",
                         "AGENDADO", True, 5, aberta=True, escolha_serie=True, datas=DAILY),
        lambda yy: avulsa(yy, "Reunião com cliente · Marlin", "Hoje, 17:00", "Microsoft Teams · convidados de fora", None, True),
    ])])


TELAS = [("1-serie-fechada", tela_fechada), ("2-serie-aberta", tela_aberta)]

if __name__ == "__main__":
    for nome, fn in TELAS:
        partes, h = fn()
        salvar(nome + ".svg", partes, h)
