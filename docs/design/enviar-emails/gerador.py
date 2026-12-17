"""Agenda: e-mails dos participantes no "Enviar robô agora" (issue #317).

Abaixo do link da reunião, um campo opcional "E-mails dos participantes". Quem está na lista e o robô
viu na chamada recebe a transcrição por e-mail depois da reunião; quem não entrou não recebe.
Telas desktop (1440 de largura), tiradas do card "Enviar robô agora" de web/components/app/AgendaView.tsx:
  1  campo preenchido, pronto para enviar
  2  e-mail inválido: o aviso aponta o que conferir e o robô não sai

Reaproveita os helpers de docs/design/agenda-robo/gerador.py (página 18).

Uso: python3 -I docs/design/enviar-emails/gerador.py
Depois: python3 -I docs/design/combinar.py docs/design/enviar-emails "40 · Agenda: e-mails dos participantes no Enviar robô" 2
Só usa a Paleta D. Sem gradiente nem filtro próprios.
"""
import importlib.util
import os

AQUI = os.path.dirname(os.path.abspath(__file__))
_spec = importlib.util.spec_from_file_location("agenda_robo", os.path.join(AQUI, "..", "agenda-robo", "gerador.py"))
ar = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(ar)

ui, C = ar.ui, ar.C
T, R, btn = ar.T, ar.R, ar.btn
W, X0, CW = ar.W, ar.X0, ar.CW
DICA = ("Separe por vírgula ou linha. Depois da reunião, quem está nesta lista e o robô viu na chamada recebe "
        "a transcrição por e-mail. Quem não entrar na reunião não recebe.")


def salvar(nome, partes, h):
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{h}" viewBox="0 0 {W} {h}">\n'
           f'<rect id="fundo-pagina" width="{W}" height="{h}" fill="{C["fundo"]}"/>\n'
           + "\n".join(partes).replace("<text ", '<text font-variant-numeric="tabular-nums" ') + "\n</svg>\n")
    open(os.path.join(AQUI, nome), "w", encoding="utf-8").write(svg)
    print(nome, round(len(svg) / 1024), "KB")


def card_enviar(y, link, emails, erro=None):
    p, hh = ar.cabeca(y, "Enviar robô agora")
    yy = y + hh + 20
    p.append(T(X0 + 20, yy + 13, "Cole o link da reunião (Google Meet ou Microsoft Teams) que já está acontecendo ou vai começar.",
               12, 400, C["texto_mudo"]))
    yy += 26
    bw = round(ui.larg_texto("Enviar robô", 13, 500) + 28)
    iw = CW - 40 - 8 - bw
    p.append(R(X0 + 20.5, yy + .5, iw - 1, 35, 6, "#FFFFFF", C["borda_forte"]))
    p.append(T(X0 + 32, yy + 23, link, 14, 400, C["texto"]))
    b, _ = btn(0, 0, "Enviar robô", "pri", h=36)
    p.append(ar.em(X0 + 20 + iw + 8, yy, b))
    yy += 36 + 16
    p.append(T(X0 + 20, yy + 13, "E-mails dos participantes", 12, 500, C["texto_sec"]) +
             T(X0 + 20 + ui.larg_texto("E-mails dos participantes ", 12, 500), yy + 13, "(opcional)", 12, 400, C["texto_mudo"]))
    yy += 22
    lw = CW - 40
    borda = C["erro"] if erro else C["primaria"]
    p.append(R(X0 + 20.5, yy + .5, lw - 1, 59, 6, "#FFFFFF", borda))
    t, _ = ar.linhas(X0 + 32, yy + 24, emails, lw - 24, 14, C["texto"])
    p.append(t)
    yy += 60 + 8
    t, n = ar.linhas(X0 + 20, yy + 13, DICA, lw)
    p.append(t)
    yy += n * 18 + 4
    if erro:
        a, ah = ar.aviso_erro(X0 + 20, yy + 6, lw, erro)
        p.append(a)
        yy += 6 + ah
    h = yy - y + 20
    return [ar.cartao(y, h)] + p, h


LINK = "https://meet.google.com/xyz-abcd-efg"


def tela_preenchida():
    return ar.pagina([lambda y: card_enviar(y, LINK, "ana@cliente.com, bruno@cliente.com, carla@fornecedor.com.br")])


def tela_erro():
    return ar.pagina([lambda y: card_enviar(y, LINK, "ana@cliente.com, bruno@, carla", "Confira estes e-mails: bruno@, carla")])


TELAS = [("1-emails-preenchidos", tela_preenchida), ("2-email-invalido", tela_erro)]

if __name__ == "__main__":
    for nome, fn in TELAS:
        partes, h = fn()
        salvar(nome + ".svg", partes, h)
