"""Sentimento, engajamento e Coaching Trends, no estilo profissional do app web.

Telas desktop (1440 de largura), tiradas de web/components/app/Insights.tsx, da aba "Tempo de fala" e da aba
"Coach de fala" (MeetingView.tsx) e do card "Coaching Trends" (AccountExtras.tsx):
  01  reunião, aba Tempo de fala: "A reunião no geral" (clima, engajamento, por assunto) e os selos de cada pessoa
  02  reunião, aba Coach de fala: o mesmo resumo e, em cada pessoa, clima, engajamento e o detalhe da nota
  03  Conta e uso, card Coaching Trends: 6 métricas por semana (12 semanas), com uma semana sem reunião
As abas, a coluna da transcrição e a conta vêm de docs/design/app-web-novos/gerador.py (sem regravar as telas de lá).
Os números são de exemplo; os textos e o formato (+0,4, "Engajamento alto 74", "Nota 82/100.") são os do código.

Uso: python3 -I docs/design/insights/gerador.py
Depois: python3 -I docs/design/combinar.py docs/design/insights "20 · Sentimento e engajamento"
Só usa a Paleta D. O vermelho escuro do selo "Negativo" (--color-err-dark) vira o erro do kit.
"""
import importlib.util
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.normpath(os.path.join(AQUI, "..", "app-web-pro")))
import gerador as pro  # noqa: E402

_spec = importlib.util.spec_from_file_location("novos", os.path.join(AQUI, "..", "app-web-novos", "gerador.py"))
novos = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(novos)

ui = pro.ui
C = ui.COR
T, TT, R, I, LN = pro.T, pro.TT, pro.R, pro.I, pro.LN
W, SB = 1440, pro.SB
X0 = SB + 28
NOMES = pro.NOMES

# menu como o do app (web/components/app/Shell.tsx)
ui._ICONES.setdefault("calendario", "M5 5h14v15H5z M5 10h14 M9 3v4 M15 3v4")
ui._ICONES.setdefault("cartao", "M3 6h18v12H3z M3 10h18 M7 15h4")
pro.MENU = [("lista", "Reuniões"), ("calendario", "Agenda"), ("tarefas", "Tarefas"), ("balao", "Perguntar"),
            ("cartao", "Planos"), ("usuario", "Conta e uso")]

HUMOR = {"positivo": ("Positivo", C["sucesso"], C["sucesso_bg"]), "neutro": ("Neutro", C["texto_sec"], C["neutro_bg"]),
         "negativo": ("Negativo", C["erro"], C["erro_bg"])}
NIVEL = {"alto": (C["sucesso"], C["sucesso_bg"]), "médio": (C["aviso"], C["aviso_bg"]), "baixo": (C["erro"], C["erro_bg"])}

# exemplo da reunião "Planejamento Q1 – Produto" (as falas e os nomes são os da página 14)
GERAL = {
    "clima": ("positivo", 0.3, "Alinhamento produtivo, com tensão sobre o atraso da integração de pagamentos."),
    "assuntos": [("Lançamento", "positivo", 0.5), ("Pagamentos", "negativo", -0.4), ("Orçamento", "neutro", 0.0)],
    "engaj": (72, "alto", ["4 pessoas falaram", "Fala concentrada em uma pessoa", "6 perguntas na reunião"]),
    "nota": "Estimativas a partir do que foi dito, sem vídeo. Ironia e o silêncio de quem só ouve não aparecem.",
}
PESSOAS = [  # clima, motivo, engajamento, turnos, respondeu a outros, motivos
    (("positivo", 0.5, "Animada com o lançamento da versão 2."), 84, 21, True,
     ["Falou bastante (45% da fala)", "Fez 3 perguntas", "Respondeu em 1,2 s, em média"]),
    (("negativo", -0.3, "Preocupado com o atraso na integração de pagamentos."), 68, 14, True,
     ["Participação equilibrada (27% da fala)", "Fez 2 perguntas", "Interrompeu 3 vezes"]),
    (("neutro", 0.1, "Falou de forma objetiva, sem emoção marcada."), 52, 9, True,
     ["Falou pouco (15% da fala)", "Fez 1 pergunta", "3 respostas curtas de concordância"]),
    (("neutro", 0.0, "Comentou só os números de suporte."), 34, 7, False,
     ["Falou pouco (13% da fala)", "Não fez perguntas"]),
]
TEMPO = [(0, "21:14", 45, 21), (1, "12:44", 27, 14), (2, "07:05", 15, 9), (3, "06:09", 13, 7)]


def salvar(nome, partes, h=900):
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{h}" viewBox="0 0 {W} {h}">\n'
           f'<rect id="fundo-pagina" width="{W}" height="{h}" fill="{C["fundo"]}"/>\n'
           + "\n".join(partes).replace("<text ", '<text font-variant-numeric="tabular-nums" ') + "\n</svg>\n")
    open(os.path.join(AQUI, nome), "w", encoding="utf-8").write(svg)
    print(nome, round(len(svg) / 1024), "KB")


def sinal(n, casas=1):
    s = f"{abs(n):.{casas}f}".replace(".", ",")
    return ("+" if n > 0 else "-" if n < 0 else "") + s


def nivel(score):
    return "alto" if score >= 70 else "médio" if score >= 40 else "baixo"


def linhas(x, y, texto, larg, tam=12, cor=None, peso=400):
    ls = ui.quebrar(texto, tam, larg, peso)
    return ui.txt(x, y, "\n".join(ls), tam, peso, cor or C["texto_mudo"], lh=1.5), len(ls)


def _selo(x, y, forte, fraco, fg, bg):
    """Selo arredondado de 11 px: parte forte (semibold) e o número (medium, mais claro)."""
    w1 = ui.larg_texto(forte + " ", 11, 600)
    w = round(w1 + ui.larg_texto(fraco, 11, 500) + 16)
    return (R(x, y, w, 20, 10, bg) + T(x + 8, y + 14, forte, 11, 600, fg) +
            T(x + 8 + w1, y + 14, fraco, 11, 500, fg).replace("<text ", '<text opacity="0.8" ')), w


def selo_humor(x, y, label, score, prefixo=None):
    txt, fg, bg = HUMOR[label]
    return _selo(x, y, (prefixo + " " if prefixo else "") + txt, sinal(score), fg, bg)


def selo_engaj(x, y, score):
    lv = nivel(score)
    fg, bg = NIVEL[lv]
    return _selo(x, y, f"Engajamento {lv}", str(score), fg, bg)


def barra_geral(x, y, w):
    """MeetingMoodBar: caixa com borda, fundo névoa. Devolve partes e altura."""
    p = []
    lab, sc, motivo = GERAL["clima"]
    p.append(T(x + 14, y + 26, "A reunião no geral", 12, 600, C["texto_sec"]))
    xx = x + 14 + ui.larg_texto("A reunião no geral", 12, 600) + 8
    s, sw = selo_humor(xx, y + 12, lab, sc, "Clima")
    p.append(s)
    xx += sw + 8
    s, sw = selo_engaj(xx, y + 12, GERAL["engaj"][0])
    if xx + sw > x + w - 14:  # quebra a linha como o flex-wrap
        xx = x + 14
        p.append(selo_engaj(xx, y + 38, GERAL["engaj"][0])[0])
        yy = y + 62
    else:
        p.append(s)
        yy = y + 36
    t, n = linhas(x + 14, yy + 16, motivo, w - 28, 12, C["texto_sec"])
    p.append(t)
    yy += 6 + n * 18
    t, n = linhas(x + 14, yy + 14, " · ".join(GERAL["engaj"][2]) + ".", w - 28)
    p.append(t)
    yy += 4 + n * 18
    # por assunto
    p.append(T(x + 14, yy + 22, "Por assunto:", 12, 400, C["texto_mudo"]))
    xx = x + 14 + ui.larg_texto("Por assunto: ", 12) + 2
    ly = yy + 8
    for tit, lb, sc_ in GERAL["assuntos"]:
        s, sw = selo_humor(0, 0, lb, sc_, tit)
        if xx + sw > x + w - 14:
            xx, ly = x + 14, ly + 26
        p.append(selo_humor(xx, ly, lb, sc_, tit)[0])
        xx += sw + 6
    yy = ly + 20 + 8
    t, n = linhas(x + 14, yy + 14, GERAL["nota"], w - 28, 11)
    p.append(t)
    yy += n * 16.5 + 12
    h = yy - y
    return [R(x + .5, y + .5, w - 1, h - 1, 6, C["fundo"], C["borda"])] + p, h


def tab_tempo(xr, y0, wr):
    p = [novos.rotulo(xr + 20, y0 + 76, "TEMPO DE FALA POR PESSOA")]
    b, bh = barra_geral(xr + 20, y0 + 90, wr - 40)
    p += b
    y = y0 + 90 + bh + 28
    for (idx, tm, pct, falas), (hum, eng, *_r) in zip(TEMPO, PESSOAS):
        cor = ui.FALANTES[idx]
        p.append(ui.circulo(xr + 24, y - 4, 4, cor) + T(xr + 36, y, NOMES[idx], 13, 500))
        p.append(T(xr + wr - 20, y, f"{tm} · {pct}% · {falas} falas", 13, 400, C["texto_mudo"], "end"))
        s1, w1 = selo_humor(xr + 20, y + 8, hum[0], hum[1])
        s2, _ = selo_engaj(xr + 20 + w1 + 6, y + 8, eng)
        p.append(s1 + s2)
        p.append(R(xr + 20, y + 34, wr - 40, 4, 2, C["neutro_bg"]) + R(xr + 20, y + 34, round((wr - 40) * pct / 100), 4, 2, cor))
        y += 70
    return p


COACH = [(0, "21:14", 45, "148", "5,1", "12", "1:42", "2", "4", [("tipo", 7), ("né", 5)]),
         (1, "12:44", 27, "162", "3,2", "7", "1:05", "3", "2", [("então", 5), ("tipo", 2)])]


def tab_coach(xr, y0, wr):
    p = [novos.rotulo(xr + 20, y0 + 76, "COACH DE FALA")]
    t, n = linhas(xr + 20, y0 + 96, "Calculado só da transcrição, sem IA: ritmo, vícios de linguagem, monólogos e interrupções "
                  "de cada pessoa. Clima e engajamento são estimativas da fala.", wr - 40)
    p.append(t)
    y = y0 + 96 + n * 18 + 4
    b, bh = barra_geral(xr + 20, y, wr - 40)
    p += b
    y += bh + 16
    # o painel rola; no quadro cabe a primeira pessoa inteira
    for (idx, tm, pct, wpm, fpm, ft, mono, im, ir, fl), (hum, eng, turnos, respondeu, motivos) in zip(COACH[:1], PESSOAS):
        q, cy = [], y
        q.append(T(xr + 34, cy + 24, NOMES[idx], 13, 600) +
                 T(xr + 34 + ui.larg_texto(NOMES[idx], 13, 600) + 4, cy + 24, f"· {tm} de fala ({pct}%)", 13, 400, C["texto_mudo"]))
        itens = [("Ritmo", f"{wpm} palavras/min"), ("Vícios de linguagem", f"{ft} ({fpm}/min)"),
                 ("Maior monólogo", mono), ("Interrupções", f"{im} feitas · {ir} recebidas")]
        cw = (wr - 40 - 28 - 8) / 2
        for k, (a, v) in enumerate(itens):
            bx, by = xr + 34 + (k % 2) * (cw + 8), cy + 36 + (k // 2) * 48
            q.append(R(bx, by, cw, 42, 6, C["fundo"]) + T(bx + 12, by + 17, a, 12, 400, C["texto_mudo"]) + T(bx + 12, by + 34, v, 13, 600))
        cy += 36 + 96 + 6
        q.append(T(xr + 34, cy + 14, "Mais usados: " + ", ".join(f"“{t_}” {n_}x" for t_, n_ in fl) + ".", 12, 400, C["texto_sec"]))
        cy += 26
        q.append(LN(xr + 34, cy, wr - 40 - 28))
        s1, w1 = selo_humor(xr + 34, cy + 10, hum[0], hum[1], "Clima")
        q.append(s1 + selo_engaj(xr + 34 + w1 + 6, cy + 10, eng)[0])
        cy += 36
        t, n = linhas(xr + 34, cy + 14, hum[2], wr - 40 - 28, 12, C["texto_sec"])
        q.append(t)
        cy += n * 18 + 4
        det = f"Nota {eng}/100."
        resto = " " + " · ".join(motivos) + "."
        cauda = f" {turnos} turnos" + ("" if respondeu else ", sem respostas a outros falantes") + "."
        ls = ui.quebrar(det + resto + cauda, 12, wr - 40 - 28)
        # primeira linha: "Nota" em semibold; o resto em texto_sec; a cauda em mudo (simplificado: cauda na última linha)
        for k, l in enumerate(ls):
            ly = cy + 14 + k * 18
            if k == 0 and l.startswith(det):
                q.append(T(xr + 34, ly, det, 12, 600, C["texto_sec"]) +
                         T(xr + 34 + ui.larg_texto(det + " ", 12, 600), ly, l[len(det):].strip(), 12, 400, C["texto_sec"]))
            else:
                q.append(T(xr + 34, ly, l, 12, 400, C["texto_sec"]))
        cy += len(ls) * 18 + 14
        p.append(R(xr + 20.5, y + .5, wr - 41, cy - y - 1, 6, "#FFFFFF", C["borda"]))
        p += q
        y = cy + 12
    return p


def tela_tempo():
    return novos.reuniao(5, tab_tempo)


def tela_coach():
    return novos.reuniao(6, tab_coach)


# ------------------------------------------------------------ Coaching Trends (Conta e uso)
SEMANAS = [None] * 4 + [
    (138, 1.9, 240, 3.3, 61, 0.1), (134, 1.7, 225, 3.0, 63, 0.15), None, (131, 1.5, 205, 2.5, 66, 0.2),
    (128, 1.4, 198, 2.6, 69, 0.1), (126, 1.2, 190, 2.1, 71, 0.3), (124, 1.1, 184, 2.3, 73, 0.25), (122, 0.9, 176, 1.8, 74, 0.35)]


def relogio(s):
    return f"{s // 60}:{s % 60:02d}"


METRICAS = [("Ritmo", "palavras por minuto", lambda v: f"{v:.0f} pal/min"),
            ("Vícios de linguagem", "por minuto; menos é melhor", lambda v: f"{v:.1f}/min".replace(".", ",")),
            ("Maior monólogo", "menos é melhor", lambda v: relogio(round(v))),
            ("Interrupções feitas", "por reunião", lambda v: f"{v:.1f}".replace(".", ",")),
            ("Engajamento", "0 a 100, estimado pela fala", lambda v: f"{v:.0f}"),
            ("Sentimento", "-1 a 1, estimado pela fala", lambda v: ("+" if v > 0 else "") + f"{v:.2f}".replace(".", ","))]


def sparkline(x, y, pts):
    """Igual ao Sparkline do app: 220 x 48, margem 4, semanas vazias quebram a linha, último ponto maior."""
    vals = [v for v in pts if v is not None]
    lo, hi = min(vals), max(vals)
    span = (hi - lo) or 1
    px = lambda i: x + 4 + i * (220 - 8) / (len(pts) - 1)  # noqa: E731
    py = lambda v: y + 48 - 4 - (v - lo) / span * (48 - 8)  # noqa: E731
    d, caneta, ultimo = "", False, max(i for i, v in enumerate(pts) if v is not None)
    pontos = []
    for i, v in enumerate(pts):
        if v is None:
            caneta = False
            continue
        d += f"{'L' if caneta else 'M'}{px(i):.1f} {py(v):.1f} "
        caneta = True
        pontos.append(ui.circulo(round(px(i), 1), round(py(v), 1), 3 if i == ultimo else 1.8, C["primaria"]))
    return ui.caminho(d.strip(), C["primaria"], 2) + "".join(pontos)


def tela_trends():
    pro.H = 900
    subnav, topo = [], []
    for i, t in enumerate(["Perfil", "Uso do mês", "Preferências", "Integrações", "Equipes", "Coach de fala", "Dados e privacidade"]):
        y = 118 + i * 32
        on = i == 5
        if on:
            subnav.append(R(X0 - 8, y, 188, 30, 6, C["primaria_suave"]))
        subnav.append(T(X0 + 4, y + 19.5, t, 13, 600 if on else 500, C["primaria"] if on else C["texto_sec"]))
    cx, cw, y = X0 + 220, 900, 112
    topo.append(T(cx + 20, y + 29, "Coaching Trends", 14, 600))
    bx = cx + cw - 20
    for per in (26, 12, 4):
        lab = f"{per} semanas"
        bw = round(ui.larg_texto(lab, 12, 600) + 20)
        bx -= bw
        if per == 12:
            topo.append(R(bx, y + 10, bw, 28, 6, C["texto"]) + T(bx + 10, y + 28.5, lab, 12, 600, "#FFFFFF"))
        else:
            topo.append(T(bx + 10, y + 28.5, lab, 12, 600, C["texto_sec"]))
        bx -= 4
    yy = y + 48
    corpo = []
    t, n = linhas(cx + 20, yy + 30, "Você foi identificado em 20 de 23 reuniões; nas outras, vale a média de todos. Renomeie seu falante "
                  "com o seu nome para ver só os seus números. Só você vê estes números; engajamento e sentimento são estimativas a "
                  "partir da fala.", cw - 40)
    corpo.append(t)
    yy += 16 + n * 18 + 12
    gw = (cw - 40 - 24) / 3
    for k, (tit, dica, fmt) in enumerate(METRICAS):
        gx, gy = cx + 20 + (k % 3) * (gw + 12), yy + (k // 3) * (114 + 12)
        pts = [None if s is None else s[k] for s in SEMANAS]
        ult = [v for v in pts if v is not None][-1]
        corpo.append(R(gx, gy, gw, 114, 6, C["fundo"]) + T(gx + 12, gy + 24, tit, 12, 600, C["texto_sec"]) +
                     T(gx + gw - 12, gy + 24, fmt(ult), 14, 600, C["texto"], "end"))
        corpo.append(sparkline(gx + (gw - 220) / 2, gy + 34, pts))
        corpo.append(T(gx + 12, gy + 100, dica, 11, 400, C["texto_mudo"]))
    yy += 2 * 114 + 12 + 12
    corpo.append(T(cx + 20, yy + 14, "Um ponto por semana (segunda-feira), de 21 de set de 2026 até 14 de dez de 2026. "
                   "Semana sem reunião fica em branco.", 11, 400, C["texto_mudo"]))
    yy += 34
    # o card vai antes do conteúdo; título e botões de período ficam por cima dele
    return (pro.casca(5) + pro.cabecalho("Conta e uso") + subnav +
            [R(cx + .5, y + .5, cw - 1, yy - y - 1, 8, "#FFFFFF", C["borda"]), LN(cx + 1, y + 47, cw - 2)] + topo + corpo)


TELAS = [("01-reuniao-tempo-de-fala-clima", tela_tempo), ("02-reuniao-coach-clima", tela_coach), ("03-conta-coaching-trends", tela_trends)]

if __name__ == "__main__":
    for nome, fn in TELAS:
        salvar(nome + ".svg", fn())
