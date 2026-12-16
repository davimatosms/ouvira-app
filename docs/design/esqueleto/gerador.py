"""Listas do app: esqueleto de carregamento (issue #218).

Enquanto a API não responde, as listas mostram linhas cinza no formato das linhas reais (título, linha de
apoio e a etiqueta à direita), em vez de um bloco cinza ou do estado vazio. Sem animação para quem pediu
menos movimento. Três telas desktop (1440x900) a partir da casca da página app-web-pro:
1. Reuniões carregando.
2. Tarefas carregando.
3. Agenda carregando (agendas, próximas reuniões e robôs recentes).

Uso: python3 -I docs/design/esqueleto/gerador.py
Depois: python3 -I docs/design/combinar.py docs/design/esqueleto "29 · Listas: carregando" 3
Só usa a Paleta D. Sem gradiente nem filtro próprios.
"""
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.normpath(os.path.join(AQUI, "..", "app-web-pro")))
import gerador as pro  # noqa: E402

ui = pro.ui
C = ui.COR
T, R, card, casca, cabecalho, TT = pro.T, pro.R, pro.card, pro.casca, pro.cabecalho, pro.TT
W, H, SB = pro.W, pro.H, pro.SB
X0, LW = SB + 28, W - SB - 56
CINZA = "#EEF3F9"  # --color-soft (bg-sand no app)
LARG = [(0.46, 0.22), (0.62, 0.30), (0.38, 0.18), (0.54, 0.26), (0.44, 0.34), (0.58, 0.20)]


def salvar(nome, partes):
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}">\n'
           f'<rect id="fundo-pagina" width="{W}" height="{H}" fill="{C["fundo"]}"/>\n'
           + "\n".join(partes).replace("<text ", '<text font-variant-numeric="tabular-nums" ') + "\n</svg>\n")
    open(os.path.join(AQUI, nome), "w", encoding="utf-8").write(svg)
    print(nome, round(len(svg) / 1024), "KB")


def linhas(x, y, w, n, aside=True):
    """Linhas do esqueleto: barra de 12 px, barra de 10 px e etiqueta de 80x22 à direita; 56 px por linha."""
    p = []
    for i in range(n):
        ry = y + i * 56
        a, b = LARG[i % len(LARG)]
        miolo = w - 32 - (96 if aside else 0)
        p.append(R(x + 16, ry + 17, round(miolo * a), 12, 4, CINZA) + R(x + 16, ry + 37, round(miolo * b), 10, 4, CINZA))
        if aside:
            p.append(R(x + w - 16 - 80, ry + 17, 80, 22, 4, CINZA))
        if i < n - 1:
            p.append(R(x, ry + 55, w, 1, 0, C["borda"]))
    return p


def chips(y, itens):
    p, x = [], X0
    for i, t in enumerate(itens):
        cw = round(ui.larg_texto(t, 13, 500) + 24)
        if i == 0:
            p.append(R(x, y, cw, 30, 6, C["primaria_suave"]) + T(x + 12, y + 19.5, t, 13, 600, C["primaria"]))
        else:
            p.append(T(x + 12, y + 19.5, t, 13, 500, C["texto_sec"]))
        x += cw + 4
    return p


def nota(x, y, texto):
    return T(x, y, texto, 12, 400, C["texto_mudo"])


def tela_reunioes():
    p = casca(0) + cabecalho("Reuniões")
    p += chips(118, ["Todas", "Prontas", "Processando", "Falhas"])
    y = 164
    p.append(card(X0, y, LW, 6 * 56))
    p += linhas(X0, y, LW, 6)
    p.append(nota(X0, y + 6 * 56 + 28, "O leitor de tela ouve “Carregando reuniões…”. Sem animação com “reduzir movimento” ligado."))
    return p


def tela_tarefas():
    p = casca(1) + cabecalho("Tarefas")
    p += chips(118, ["Abertas", "Concluídas", "Todas"])
    y = 164
    p.append(card(X0, y, LW, 6 * 56))
    p += linhas(X0, y, LW, 6)
    p.append(nota(X0, y + 6 * 56 + 28, "O leitor de tela ouve “Carregando tarefas…”. “Nenhuma tarefa” só aparece depois da resposta."))
    return p


def bloco(y, titulo, n, w):
    alt = 48 + n * 56
    p = [card(X0, y, w, alt), T(X0 + 20, y + 30, titulo, 14, 600), R(X0, y + 47, w, 1, 0, C["borda"])]
    p += linhas(X0, y + 48, w, n)
    return p, alt


def tela_agenda():
    p = casca(-1) + cabecalho("Agenda")
    y = 118
    for titulo, n in (("Agendas conectadas", 2), ("Próximas reuniões", 3), ("Robôs recentes", 2)):
        b, alt = bloco(y, titulo, n, LW)
        p += b
        y += alt + 16
    p.append(nota(X0, y + 14, "“Conecte sua agenda” só aparece depois que as agendas carregam."))
    return p


if __name__ == "__main__":
    salvar("1-reunioes-carregando.svg", tela_reunioes())
    salvar("2-tarefas-carregando.svg", tela_tarefas())
    salvar("3-agenda-carregando.svg", tela_agenda())
