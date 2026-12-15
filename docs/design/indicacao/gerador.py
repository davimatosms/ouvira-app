"""Indicação na lista de espera da Ouvira (issue 124).

Telas desktop (1440 de largura):
  01  vaga confirmada com o link de indicação: posição na fila, "Copiar link" e indicações confirmadas
  02  vaga confirmada de quem já foi convidado: o link continua, sem posição na fila
  03  landing: mensagem de sucesso do formulário, que agora fala do link de indicação

Reaproveita os helpers de docs/design/app-web-pro/gerador.py.

Uso: python3 -I docs/design/indicacao/gerador.py
Depois: python3 -I docs/design/combinar.py docs/design/indicacao "18 · Lista de espera: indicação"
Só usa a Paleta D.
"""
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.normpath(os.path.join(AQUI, "..", "app-web-pro")))
import gerador as pro  # noqa: E402

ui = pro.ui
C = ui.COR
T, TT, R, btn, pill = pro.T, pro.TT, pro.R, pro.btn, pro.pill
W = 1440


def salvar(nome, partes, h=1000):
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{h}" viewBox="0 0 {W} {h}">\n'
           f'<rect id="fundo-pagina" width="{W}" height="{h}" fill="{C["fundo"]}"/>\n'
           + "\n".join(partes).replace("<text ", '<text font-variant-numeric="tabular-nums" ') + "\n</svg>\n")
    open(os.path.join(AQUI, nome), "w", encoding="utf-8").write(svg)
    print(nome, round(len(svg) / 1024), "KB")


def em(x, y, b):
    return f'<g transform="translate({x} {y})">{b}</g>'


def paragrafo(x, y, texto, largura, tam=15, cor=None, anc="start"):
    linhas = ui.quebrar(texto, tam, largura)
    return ui.txt(x, y, "\n".join(linhas), tam, 400, cor or C["texto_sec"], anc, lh=1.5), len(linhas)


def confirmada(posicao, indicacoes, id_marca):
    cw, cx = 580, (W - 580) // 2
    ix, iw = cx + 40, cw - 80
    texto = ("Sua vaga já estava garantida desde a inscrição. Agora você tem um link de indicação "
             "para subir na fila. O convite do beta chega neste mesmo e-mail.")
    dica = "Cada amigo que entrar pelo seu link e confirmar o e-mail coloca você mais perto do convite."
    n_txt = len(ui.quebrar(texto, 15, iw))
    n_dica = len(ui.quebrar(dica, 14, iw - 40))
    painel = 20 + 26 + 22 + 22 + n_dica * 21 + 14 + 36 + 16 + 18 + 20
    ch = 48 + 64 + 28 + 22 + 28 + 28 + 12 + n_txt * 23 + 28 + painel + 24 + 44 + 40
    cy = (1000 - ch) // 2
    p = [R(cx + .5, cy + .5, cw - 1, ch - 1, 16, "#FFFFFF", C["borda"])]
    y = cy + 48
    p.append(ui.simbolo((W - 64) // 2, y, 64, id_marca))
    y += 64 + 28
    badge, bw = pill(0, 0, "E-mail confirmado", "ok")
    p.append(em((W - bw) // 2, y, badge))
    y += 22 + 28 + 28
    titulo = "Seu link de indicação está pronto"
    p.append(TT(round((W - ui.larg_texto(titulo, 26, 800)) / 2), y, titulo, 26))
    y += 12 + 16
    par, _ = paragrafo(W // 2, y, texto, iw, 15, None, "middle")
    p.append(par)
    y += n_txt * 23 + 16
    # painel de indicação
    p.append(R(ix + .5, y + .5, iw - 1, painel - 1, 12, C["fundo"], C["borda"]))
    px, py = ix + 20, y + 20
    if posicao is None:
        p.append(T(px, py + 18, "O convite do beta já foi enviado para este e-mail.", 15, 400, C["texto"]))
    else:
        ini = "Você está na posição "
        p.append(T(px, py + 18, ini, 15, 400, C["texto"]))
        x2 = px + ui.larg_texto(ini, 15, 400)
        num = f"{posicao}º"
        p.append(TT(x2, py + 19, num, 20))
        p.append(T(x2 + ui.larg_texto(num, 20, 800) + 5, py + 18, "da fila do beta.", 15, 400, C["texto"]))
    py += 26 + 22
    p.append(T(px, py, "Indique amigos e suba na fila", 15, 600))
    py += 22
    d, _ = paragrafo(px, py, dica, iw - 40, 14)
    p.append(d)
    py += n_dica * 21 + 14
    b, bwid = btn(0, 0, "Copiar link", "pri", None, 36)
    campo = iw - 40 - bwid - 8
    p.append(R(px + .5, py + .5, campo - 1, 35, 10, "#FFFFFF", C["borda"]))
    p.append(T(px + 12, py + 23, "https://ouvira.matosstudio.tech/?ref=k7m3q9xa", 13.5, 400, C["texto"]))
    p.append(em(px + campo + 8, py, b))
    py += 36 + 16
    rodape = ("Nenhuma indicação confirmada ainda." if indicacoes == 0 else
              f"{indicacoes} {'indicação confirmada' if indicacoes == 1 else 'indicações confirmadas'}.")
    p.append(T(px, py + 12, rodape, 13, 400, C["texto_mudo"]))
    y += painel + 24
    p.append(R(ix + .5, y + .5, iw - 1, 43, 8, "#FFFFFF", C["borda_forte"]) + T(W // 2, y + 27.5, "Conhecer a Ouvira", 15, 500, C["texto"], "middle"))
    return p


def landing_sucesso():
    h = 64
    w = 680
    x, y = (W - w) // 2, 120
    p = [T(W // 2, 80, "Formulário da lista de espera, depois de enviar o e-mail", 14, 500, C["texto_mudo"], "middle")]
    p.append(R(x + .5, y + .5, w - 1, h - 1, h / 2, "#FFFFFF", C["primaria_borda"]))
    p.append(ui.circulo(x + 34, y + h / 2, 17, C["sucesso"]))
    p.append(f'<path id="form-sucesso-check" d="M{x + 26} {y + h / 2}L{x + 32} {y + h / 2 + 6}L{x + 43} {y + h / 2 - 6}" '
             f'fill="none" stroke="#FFFFFF" stroke-width="3" stroke-linecap="round" stroke-linejoin="round"/>')
    p.append(T(x + 62, y + h / 2 + 6, "Vaga garantida! Confirme o e-mail para ganhar seu link de indicação.", 16, 700, C["texto"]))
    return p


def main():
    salvar("01-confirmada-com-indicacao.svg", confirmada(12, 1, "marca-indicacao-fila"))
    salvar("02-confirmada-ja-convidada.svg", confirmada(None, 3, "marca-indicacao-convidada"))
    salvar("03-landing-form-sucesso.svg", landing_sucesso(), h=260)


if __name__ == "__main__":
    main()
