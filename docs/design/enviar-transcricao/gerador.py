"""Janela "Enviar transcrição" (#503): reunião pronta sem robô, o dono informa os e-mails dos participantes.

Reaproveita os helpers de docs/design/app-web-novos/gerador.py.

Uso: python3 -I docs/design/enviar-transcricao/gerador.py
Depois: python3 -I docs/design/combinar.py docs/design/enviar-transcricao "Enviar transcrição" 2
"""
import importlib.util
import os

AQUI = os.path.dirname(os.path.abspath(__file__))
_spec = importlib.util.spec_from_file_location("novos", os.path.join(AQUI, "..", "app-web-novos", "gerador.py"))
n = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(n)
C, R, T = n.C, n.R, n.T

MW = 520


def formulario():
    p, x, y = n.modal("Enviar transcrição", MW, 340)
    p.append(T(x + 24, y + 92, "E-mails dos participantes", 13, 600))
    p.append(R(x + 24.5, y + 104.5, MW - 49, 79, 6, "#FFFFFF", C["borda"]))
    p.append(T(x + 36, y + 128, "ana@cliente.com, bruno@cliente.com", 13, 400, C["texto_mudo"]))
    p.append(T(x + 24, y + 204, "Separe por vírgula ou linha, até 50. Informe só quem participou da reunião.", 12, 400, C["texto_mudo"]))
    p.append(R(x + 24.5, y + 220.5, MW - 49, 51, 6, C["fundo"], C["borda"]))
    p.append(T(x + 38, y + 242, "Cada pessoa vai receber por e-mail um link com a transcrição completa", 13, 500))
    p.append(T(x + 38, y + 260, "desta reunião, sem o áudio. O link vale até a reunião ser apagada.", 13, 500))
    _, w = n.btn(0, 0, "Enviar transcrição", "pri")
    p.append(n.btn(x + MW - 24 - w, y + 292, "Enviar transcrição", "pri")[0])
    _, wc = n.btn(0, 0, "Cancelar")
    p.append(n.btn(x + MW - 24 - w - 8 - wc, y + 292, "Cancelar")[0])
    return p


def enviado():
    p, x, y = n.modal("Enviar transcrição", MW, 232)
    p.append(R(x + 24.5, y + 80.5, MW - 49, 41, 6, C["fundo"], C["borda"]))
    p.append(T(x + 38, y + 105, "Pedido de envio registrado para 2 pessoas.", 13, 600))
    p.append(T(x + 24, y + 148, "Os e-mails saem em seguida. Quem se descadastrou não recebe, sem a Ouvira informar quem.", 12, 400, C["texto_mudo"]))
    _, w = n.btn(0, 0, "Fechar", "pri")
    p.append(n.btn(x + MW - 24 - w, y + 180, "Fechar", "pri")[0])
    return p


if __name__ == "__main__":
    n.AQUI = AQUI
    n.salvar("01-enviar-transcricao.svg", formulario())
    n.salvar("02-transcricao-enviada.svg", enviado())
