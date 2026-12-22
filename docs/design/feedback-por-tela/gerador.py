"""Feedback por tela: botão "O que achou?" no cabeçalho, pergunta de cada tela e a seção Feedback do painel do admin.

Uso: python3 -I docs/design/feedback-por-tela/gerador.py
Depois: python3 -I docs/design/combinar.py docs/design/feedback-por-tela "19 · Feedback por tela" 2
Só usa a Paleta D. Sem gradiente, filtro nem clipPath próprios.
"""
import importlib.util
import os

AQUI = os.path.dirname(os.path.abspath(__file__))
_spec = importlib.util.spec_from_file_location("agenda_calendario", os.path.join(AQUI, "..", "agenda-calendario", "gerador.py"))
ac = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(ac)
ac.AQUI = AQUI
pro, C, T, TT, R, I, LN, G = ac.pro, ac.C, ac.T, ac.TT, ac.R, ac.I, ac.LN, ac.G
ac.ui._ICONES.setdefault("feedback", "M4 5h16v11H10l-4 4v-4H4z M8 9h8 M8 12h5")
ac.ui._ICONES.setdefault("fechar", "M6 6l12 12 M18 6L6 18")
NOTAS = ("Ruim", "Fraco", "Ok", "Bom", "Ótimo")


def botao(xr, yc):
    """Botão do cabeçalho: 130 de largura e 44 de alvo; o desenho visível tem 32 de altura."""
    x, y = xr - 130, yc - 16
    return G("botao-o-que-achou", R(x + .5, y + .5, 129, 31, 6, C["primaria_suave"], C["primaria_borda"]),
             I("feedback", x + 11, y + 8, 16, C["primaria"]), T(x + 33, y + 20.5, "O que achou?", 13, 500, C["primaria"]))


def pergunta(x, y, w, linhas, h, cel=False):
    m = 24
    p = [R(x, y, w, h, 12, "#FFFFFF", C["borda"])]
    yy = y + 44
    for s in linhas:
        p.append(TT(x + m, yy, s, 20))
        yy += 28
    p.append(I("fechar", x + w - m - 18, y + 28, 18, C["texto_mudo"]))
    for s in (("Dê uma nota, escreva ou faça os dois. Cada", "resposta vira ajuste no beta.") if cel
              else ("Dê uma nota, escreva ou faça os dois. Cada resposta vira ajuste no beta.",)):
        p.append(T(x + m, yy, s, 14, 400, C["texto_sec"]))
        yy += 20
    yy += 18
    p.append(T(x + m, yy, "Sua nota", 13, 600, C["texto_sec"]))
    cw = (w - 2 * m - 32) / 5
    for i, n in enumerate(NOTAS):
        cx, on = x + m + i * (cw + 8), i == 3
        p.append(R(cx + .5, yy + 12.5, cw - 1, 55, 8, C["primaria_suave"] if on else "#FFFFFF", C["primaria"] if on else C["borda_forte"]))
        p.append(T(cx + cw / 2, yy + 36, str(i + 1), 17, 700, C["primaria"] if on else C["texto"], "middle"))
        p.append(T(cx + cw / 2, yy + 56, n, 11, 500, C["texto_sec"], "middle"))
    yy += 98
    p.append(T(x + m, yy, "O que funcionou, o que travou, o que falta? (opcional)", 13 if not cel else 12, 600, C["texto_sec"]))
    p.append(R(x + m + .5, yy + 12.5, w - 2 * m - 1, 103, 8, "#FFFFFF", C["borda_forte"]))
    p.append(T(x + m + 16, yy + 40, "Conte com suas palavras." if cel else "Conte com suas palavras. Prints e detalhes ajudam.", 14, 400, C["texto_mudo"]))
    b, bw = ac.bt(x + w - m, yy + 138, "Enviar feedback", "pri", h=40, fim=True)
    p += [b, T(x + w - m - bw - 20, yy + 163, "Cancelar", 14, 500, C["texto_sec"], "end")]
    return G("pergunta-de-feedback", *p)


def tela_agenda():
    return ac.tela_mes() + [R(ac.W - 380, 6, 164, 40, 0, "#FFFFFF"), botao(ac.W - 216, 26)]


def tela_pergunta():
    return ac.tela_mes() + [ac.veu(), pergunta(440, 220, 560, ["O que você está achando da Agenda?"], 430)]


def cel_pergunta():
    partes, h = ac.cel_mes()
    return partes + [R(56, 6, 184, 40, 0, "#FFFFFF"), botao(ac.MW - 158, 26), I("sino", ac.MW - 146, 17, 18)], round(h)


def cel_aberta():
    partes, h = ac.cel_mes()
    h = round(h)
    return partes + [ac.veu(ac.MW, h), pergunta(0, h - 500, ac.MW, ["O que você está achando da", "Agenda?"], 512, True)], h


def tela_admin():
    x, w = ac.X0, ac.XF - ac.X0
    p = [*pro.casca(-1), TT(x, 104, "Feedback", 18),
         T(x, 128, "Notas por tela no período escolhido e os comentários mais novos de sempre.", 14, 400, C["texto_sec"]),
         ac.bt(ac.XF, 96, "Atualizar", fim=True)[0], pro.card(x, 148, w, 182), T(x + 16, 176, "Por tela, no período", 14, 600)]
    for i, (a, b, c) in enumerate((("Tela", "Respostas", "Nota média"), ("Reunião", "3", "4,5"), ("Agenda", "2", "2,5"), ("Extensão", "1", "—"))):
        y, cab = 206 + i * 34, i == 0
        cor = C["texto_mudo"] if cab else C["texto"]
        p += [T(x + 16, y, a, 12 if cab else 13, 600 if cab else 400, cor), T(x + 732, y, b, 12 if cab else 13, 600 if cab else 400, cor, "end"),
              T(ac.XF - 16, y, c, 12 if cab else 13, 600, cor, "end")]
        if i:
            p.append(LN(x + 16, y - 22, w - 32))
    itens = (("Reunião", "Nota 4 (Bom)   21/12, 21:51   ana@exemplo.com", "O resumo acertou as decisões, mas trocou o nome de duas pessoas."),
             ("Agenda", "Nota 2 (Fraco)   21/12, 14:39   bruno@exemplo.com", None),
             ("Extensão 0.3.0 · meet", "Sem nota   21/12, 00:15   carla@exemplo.com", "A legenda some quando troco de aba."),
             ("Agenda", "Nota 3 (Ok)   20/12, 00:15   ana@exemplo.com", "Queria ver a semana inteira."))
    p.append(pro.card(x, 342, w, 68 * len(itens)))
    for i, (tela, meta, texto) in enumerate(itens):
        y = 342 + 68 * i
        if i:
            p.append(LN(x + 1, y, w - 2))
        p += [T(x + 16, y + 26, tela, 12, 600, C["texto_sec"]), T(x + 16 + ac.LT(tela, 12, 600) * ac.FOLGA + 12, y + 26, meta, 12, 400, C["texto_mudo"]),
              T(x + 16, y + 50, texto or "Só nota", 14, 400, C["texto"] if texto else C["texto_mudo"])]
    return p


if __name__ == "__main__":
    ac.salvar("01-botao-agenda", tela_agenda())
    ac.salvar("02-pergunta-agenda", tela_pergunta())
    ac.salvar("03-admin-feedback", tela_admin())
    for nome, fn in (("04-celular-botao", cel_pergunta), ("05-celular-pergunta", cel_aberta)):
        partes, h = fn()
        ac.salvar(nome, partes, ac.MW, h)
