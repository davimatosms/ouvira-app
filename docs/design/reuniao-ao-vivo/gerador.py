"""Reunião ao vivo no app web da Ouvira (issue 140).

Telas desktop (1440x900):
  01  ao vivo: transcrição chegando trecho a trecho, notas da IA e o botão "Parar gravação"
  02  ao vivo no começo: nenhum trecho e nenhuma nota ainda
  03  confirmação de "Parar gravação"
  04  lista de reuniões com o selo "Ao vivo"

Reaproveita os helpers de docs/design/app-web-pro/gerador.py.

Uso: python3 -I docs/design/reuniao-ao-vivo/gerador.py
Depois: python3 -I docs/design/combinar.py docs/design/reuniao-ao-vivo "23 · Reunião ao vivo"
Só usa a Paleta D. Falantes nunca em azul (a transcrição ao vivo ainda não tem falantes).
"""
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.normpath(os.path.join(AQUI, "..", "app-web-pro")))
import gerador as pro  # noqa: E402

ui = pro.ui
C = ui.COR
W, H, SB = pro.W, pro.H, pro.SB
T, TT, R, I, LN, card, btn = pro.T, pro.TT, pro.R, pro.I, pro.LN, pro.card, pro.btn
X0 = SB + 28
TITULO = "Daily do time de produto"


def salvar(nome, partes):
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}">\n'
           f'<rect id="fundo-pagina" width="{W}" height="{H}" fill="{C["fundo"]}"/>\n'
           + "\n".join(partes).replace("<text ", '<text font-variant-numeric="tabular-nums" ') + "\n</svg>\n")
    open(os.path.join(AQUI, nome), "w", encoding="utf-8").write(svg)
    print(nome, round(len(svg) / 1024), "KB")


def em(x, y, b):
    return f'<g transform="translate({x} {y})">{b}</g>'


def selo_ao_vivo(x, y):
    """Selo "Ao vivo": céu claro com texto azul escuro e ponto que pulsa no app (igual ao "Gravando" da agenda)."""
    w = round(ui.larg_texto("Ao vivo", 12, 500) + 24)
    return R(x, y, w, 22, 4, C["primaria_suave"]) + ui.circulo(x + 10, y + 11, 3, C["primaria_escura"]) + \
        T(x + 18, y + 15.5, "Ao vivo", 12, 500, C["primaria_escura"]), w


def btn_perigo(x, y, label, w=None, h=36):
    w = w or round(ui.larg_texto(label, 13, 600) + 32)
    return R(x, y, w, h, 6, C["erro"]) + T(x + w / 2, y + h / 2 + 4.5, label, 13, 600, "#FFFFFF", "middle"), w


def cabecalho():
    p = [T(X0, 82, "Reuniões", 13, 400, C["texto_mudo"]) + I("chevron", X0 + 58, 70, 14, C["texto_mudo"]) +
         T(X0 + 78, 82, TITULO, 13, 400, C["texto_sec"])]
    p.append(TT(X0, 114, TITULO, 22))
    s, sw = selo_ao_vivo(X0, 126)
    p.append(s + T(X0 + sw + 12, 141, "Começou hoje às 14:00", 13, 400, C["texto_sec"]))
    return p


TRECHOS = [
    ("00:12", "Bom dia, pessoal. Hoje a pauta é curta: o lançamento do beta e o que ficou da semana passada."),
    ("00:41", "O formulário da lista de espera já salva no banco, então a gente pode divulgar o link a partir de amanhã."),
    ("01:18", "Falta revisar o texto do e-mail de confirmação. Eu fico com isso até quinta."),
    ("01:52", "E sobre a agenda, o Google Calendar entra primeiro e o Outlook logo depois, com o mesmo fluxo."),
    ("02:30", "Combinado. Alguém consegue olhar o painel de métricas antes da reunião de sexta?"),
    ("03:04", "Eu olho. Quero ver quantas pessoas chegaram pela indicação e quantas pelo post."),
]

NOTAS = [
    ("h", "Assuntos"),
    ("li", "Lançamento do beta: a lista de espera já salva no banco."),
    ("li", "Agenda: Google Calendar primeiro, Outlook em seguida."),
    ("h", "Tarefas"),
    ("li", "Revisar o e-mail de confirmação até quinta."),
    ("li", "Olhar o painel de métricas antes de sexta."),
]


def corpo(trechos, notas, pausado=False):
    p = []
    x0, y0 = X0, 172
    wl, wr = 760, W - SB - 56 - 760 - 16
    hl = 640
    # transcrição
    p.append(card(x0, y0, wl, hl))
    p.append(T(x0 + 20, y0 + 32, "Transcrição ao vivo", 14, 600))
    p.append(T(x0 + wl - 20, y0 + 32, "03:31 transcritos" if trechos else "Aguardando o primeiro trecho", 12, 400, C["texto_mudo"], "end"))
    p.append(LN(x0, y0 + 48, wl))
    p.append(R(x0 + 1, y0 + 49, wl - 2, 32, 0, C["ceu_2"]) + I("relogio", x0 + 20, y0 + 57, 14, C["texto_sec"]) +
             T(x0 + 42, y0 + 69.5, "O texto chega em blocos, a cada 2 minutos, com até uns 2 minutos e meio de atraso. Os nomes dos falantes aparecem no resumo final.",
               12, 400, C["texto_sec"]))
    p.append(LN(x0, y0 + 81, wl))
    estado = ("A transcrição ao vivo está em pausa. A reunião continua sendo gravada e o texto completo sai no fim."
              if pausado else "Ouvindo a reunião. O próximo bloco aparece em até 2 minutos.")
    if not pausado:
        p.append(R(x0 + 20, y0 + 98, 8, 8, 4, "#2459E8"))
    p.append(T(x0 + (20 if pausado else 36), y0 + 106, estado, 13 if pausado else 12, 400,
               C["texto"] if pausado else C["texto_mudo"]))
    if trechos:
        y = y0 + 142
        for tempo, texto in trechos:
            linhas = ui.quebrar(texto, 14, wl - 40 - 64)
            p.append(T(x0 + 20, y, tempo, 12, 400, C["texto_mudo"]))
            p.append(ui.txt(x0 + 84, y, "\n".join(linhas), 14, 400, C["texto"], "start", lh=1.55))
            y += len(linhas) * 22 + 14
    else:
        msg = ui.quebrar("Ainda não chegou nenhum trecho. Assim que a extensão mandar os primeiros 2 minutos de áudio, o texto aparece aqui.", 13, 360)
        p.append(ui.txt(x0 + wl / 2, y0 + 340, "\n".join(msg), 13, 400, C["texto_mudo"], "middle", lh=1.55))
    # notas
    xr = x0 + wl + 16
    hn = 320 if notas else 150
    p.append(card(xr, y0, wr, hn))
    p.append(T(xr + 20, y0 + 32, "Notas ao vivo", 14, 600))
    if notas:
        p.append(T(xr + wr - 20, y0 + 32, "Atualizadas às 14:03", 12, 400, C["texto_mudo"], "end"))
    p.append(LN(xr, y0 + 48, wr))
    y = y0 + 76
    if notas:
        for tipo, texto in notas:
            if tipo == "h":
                y += 4
                p.append(T(xr + 20, y, texto, 13, 600))
                y += 24
            else:
                linhas = ui.quebrar(texto, 13, wr - 60)
                p.append(ui.circulo(xr + 26, y - 4, 2, C["texto_sec"]))
                p.append(ui.txt(xr + 36, y, "\n".join(linhas), 13, 400, C["texto_sec"], "start", lh=1.55))
                y += len(linhas) * 20 + 6
    else:
        msg = ui.quebrar("A IA escreve as notas a cada poucos minutos de conversa. A primeira versão aparece aqui.", 13, wr - 40)
        p.append(ui.txt(xr + 20, y, "\n".join(msg), 13, 400, C["texto_mudo"], "start", lh=1.55))
    # parar
    ys = y0 + hn + 16
    p.append(card(xr, ys, wr, 150))
    p.append(T(xr + 20, ys + 30, "Terminou a reunião?", 13, 600))
    msg = ui.quebrar("Pare a gravação para gerar o resumo completo, com falantes, decisões e tarefas.", 13, wr - 40)
    p.append(ui.txt(xr + 20, ys + 54, "\n".join(msg), 13, 400, C["texto_sec"], "start", lh=1.5))
    p.append(btn_perigo(xr + 20, ys + 94, "Parar gravação", wr - 40)[0])
    return p


def tela_ao_vivo():
    return pro.casca(0) + cabecalho() + corpo(TRECHOS, NOTAS)


def tela_comeco():
    return pro.casca(0) + cabecalho() + corpo([], [])


def tela_pausada():
    return pro.casca(0) + cabecalho() + corpo(TRECHOS, NOTAS, pausado=True)


def tela_confirmar():
    p = tela_ao_vivo()
    mw, mh = 460, 196
    mx, my = (W - mw) // 2, (H - mh) // 2
    p.append(ui.scrim(0, 0, W, H, "veu-modal"))
    p.append(R(mx, my, mw, mh, 8, "#FFFFFF", C["borda"]))
    p.append(TT(mx + 24, my + 38, "Parar a gravação ao vivo?", 20) + I("x", mx + mw - 40, my + 20, 18, C["texto_mudo"]) + LN(mx, my + 60, mw))
    msg = ui.quebrar("A extensão deixa de mandar áudio e a reunião entra na fila para o resumo completo. "
                     "Não dá para retomar esta gravação depois.", 14, mw - 48)
    p.append(ui.txt(mx + 24, my + 90, "\n".join(msg), 14, 400, C["texto_sec"], "start", lh=1.5))
    b, bw = btn_perigo(0, 0, "Parar gravação")
    s, sw = btn(0, 0, "Continuar gravando", "sec", h=36)
    p.append(em(mx + mw - 24 - bw, my + mh - 56, b))
    p.append(em(mx + mw - 24 - bw - 8 - sw, my + mh - 56, s))
    return p


def tela_lista():
    p = pro.casca(0)
    p += pro.cabecalho("Reuniões", "4 reuniões")
    x0, y0, w = X0, 136, W - SB - 56
    linhas = [(TITULO, "hoje, 14:00", "–", "–", "vivo"), ("Planejamento Q1 – Produto", "03 dez, 14:00", "47:12", "4", "ok"),
              ("1:1 com a Marina", "02 dez, 10:30", "28:40", "2", "ok"), ("Review de design", "01 dez, 16:00", "52:05", "5", "ok")]
    p.append(card(x0, y0, w, 48 + 64 * len(linhas)))
    cols = [x0 + 20, x0 + 520, x0 + 700, x0 + 820, x0 + 940]
    for cx, nome in zip(cols, ["Título", "Data", "Duração", "Falantes", "Status"]):
        p.append(T(cx, y0 + 30, nome, 12, 500, C["texto_mudo"]))
    for i, (t, d, dur, f, st) in enumerate(linhas):
        y = y0 + 48 + i * 64
        p.append(LN(x0, y, w))
        p.append(T(cols[0], y + 37, t, 14, 600) + T(cols[1], y + 37, d, 13, 400, C["texto_sec"]) +
                 T(cols[2], y + 37, dur, 13, 400, C["texto_sec"]) + T(cols[3], y + 37, f, 13, 400, C["texto_sec"]))
        selo = selo_ao_vivo(cols[4], y + 21)[0] if st == "vivo" else pro.pill(cols[4], y + 21, "Pronta", "ok")[0]
        p.append(selo + I("chevron", x0 + w - 36, y + 24, 16, C["texto_mudo"]))
    return p


TELAS = [("01-ao-vivo", tela_ao_vivo), ("02-ao-vivo-comeco", tela_comeco), ("03-parar-gravacao", tela_confirmar),
         ("04-lista-com-ao-vivo", tela_lista),
         ("05-ao-vivo-em-pausa", tela_pausada)]

if __name__ == "__main__":
    for nome, fn in TELAS:
        ui.reiniciar_ids()
        salvar(nome + ".svg", fn())
