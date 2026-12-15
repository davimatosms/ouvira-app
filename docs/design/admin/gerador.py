"""Painel do admin da Ouvira (/app/admin): lista de espera com os e-mails.

Tela desktop (1440 de largura):
  01  painel do admin: quadro "Lista de espera" nas métricas e a tabela com os e-mails, mais recentes primeiro
      (e-mail, inscrição em horário de Brasília, origem com campanha/meio/site, equipe ou externo, convite)
      e o resumo "Inscrições por origem", e a coluna "Indicações" (indicações confirmadas de cada inscrição) (sem a equipe, confirmados entre parênteses)
O item "Admin" do menu só aparece para quem está em ADMIN_EMAILS.

Reaproveita os helpers de docs/design/app-web-pro/gerador.py.

Uso: python3 -I docs/design/admin/gerador.py
Depois: python3 -I docs/design/combinar.py docs/design/admin "17 · App web: painel do admin"
Só usa a Paleta D.
"""
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.normpath(os.path.join(AQUI, "..", "app-web-pro")))
import gerador as pro  # noqa: E402

ui = pro.ui
C = ui.COR
T, TT, R, I, LN, btn, pill = pro.T, pro.TT, pro.R, pro.I, pro.LN, pro.btn, pro.pill
W, SB = 1440, pro.SB
X0 = SB + 28
H = 1180


def salvar(nome, partes, h=H):
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{h}" viewBox="0 0 {W} {h}">\n'
           f'<rect id="fundo-pagina" width="{W}" height="{h}" fill="{C["fundo"]}"/>\n'
           + "\n".join(partes).replace("<text ", '<text font-variant-numeric="tabular-nums" ') + "\n</svg>\n")
    open(os.path.join(AQUI, nome), "w", encoding="utf-8").write(svg)
    print(nome, round(len(svg) / 1024), "KB")


def em(x, y, b):
    return f'<g transform="translate({x} {y})">{b}</g>'


def selo(x, y, label, externo):
    w = round(ui.larg_texto(label, 12, 600) + 16)
    fundo, cor = (C["ceu"], C["texto"]) if externo else (C["neutro_bg"], C["texto_sec"])
    return R(x, y, w, 20, 10, fundo) + T(x + 8, y + 14, label, 12, 600, cor)


def casca_admin():
    """Casca do app com a altura desta tela e o item "Admin" (ativo) no fim do menu."""
    p = [R(0, 0, W, H, 0, C["fundo"])]
    p.append(R(0, 0, SB, H, 0, "#FFFFFF") + R(SB - 1, 0, 1, H, 0, C["borda"]))
    p.append(ui.simbolo(20, 17, 20, "logo-simbolo") + TT(46, 33, "Ouvira", 18))
    p.append(T(20, 76, "MENU", 11, 600, C["texto_mudo"], ls=0.8))
    menu = pro.MENU + [("info", "Admin")]
    for i, (ic, nome) in enumerate(menu):
        y = 88 + i * 34
        on = nome == "Admin"
        if on:
            p.append(R(12, y, SB - 24, 30, 6, C["primaria_suave"]))
        cor = C["primaria"] if on else C["texto_sec"]
        p.append(I(ic, 22, y + 7, 16, cor) + T(48, y + 19.5, nome, 13, 600 if on else 500, C["primaria"] if on else C["texto"]))
    p.append(LN(0, H - 72, SB - 1))
    p.append(ui.circulo(36, H - 36, 14, C["ceu"]) + T(36, H - 31.5, "DM", 11, 700, C["texto"], "middle"))
    p.append(T(58, H - 40, "Davi Matos", 13, 600) + T(58, H - 24, "davi@exemplo.com", 12, 400, C["texto_mudo"]))
    p.append(R(SB, 0, W - SB, pro.TOP, 0, "#FFFFFF") + R(SB, pro.TOP - 1, W - SB, 1, 0, C["borda"]))
    return p


def tela_lista_espera():
    p = casca_admin()
    p += pro.cabecalho("Métricas do beta", "Últimos 7 dias")
    # quadros das métricas (resumidos), com o da lista de espera em destaque
    cw = (W - X0 - 28 - 3 * 16) // 4
    quadros = [("Contas novas", "12", "3 com a equipe"), ("Reuniões processadas", "37", "2 com erro"),
               ("Minutos de áudio", "418", "Groq hoje: 52 de 480 min"),
               ("Lista de espera", "48", "2 com a equipe. Último de fora: 15/12, 09:12 (Brasília)")]
    for i, (rot, val, sub) in enumerate(quadros):
        x = X0 + i * (cw + 16)
        p.append(R(x + .5, 124.5, cw - 1, 107, 10, "#FFFFFF", C["borda"]))
        p.append(T(x + 18, 152, rot, 13, 500, C["texto_sec"]) + TT(x + 18, 190, val, 28))
        linhas = ui.quebrar(sub, 12, cw - 36)
        p.append(ui.txt(x + 18, 212, "\n".join(linhas[:2]), 12, 400, C["texto_mudo"], "start", lh=1.4))
    # seção lista de espera
    y = 272
    p.append(T(X0, y, "Lista de espera", 17, 600))
    p.append(T(X0, y + 24, "48 e-mails, mais recentes primeiro. Horário de Brasília.", 14, 400, C["texto_sec"]))
    b, bw = btn(0, 0, "Atualizar", "sec", None, 28)
    p.append(em(W - 28 - bw, y - 14, b))
    tx, tw = X0, W - X0 - 28
    # resumo por origem
    oy = y + 44
    p.append(R(tx + .5, oy + .5, tw - 1, 92, 10, "#FFFFFF", C["borda"]))
    p.append(T(tx + 16, oy + 26, "Inscrições por origem", 14, 600))
    p.append(T(tx + 16, oy + 44, "Sem os e-mails da equipe. Confirmados entre parênteses.", 12, 400, C["texto_mudo"]))
    cx = tx + 16
    for nome, total, conf in [("tabnews", 21, 14), ("linkedin", 12, 9), ("direto", 8, 5), ("x", 3, 2), ("hero", 2, 1)]:
        rot = f"{nome} {total} ({conf})"
        w = round(ui.larg_texto(rot, 13, 500) + 24)
        p.append(R(cx, oy + 56, w, 24, 12, C["fundo"]))
        p.append(T(cx + 12, oy + 72.5, nome, 13, 600) + T(cx + 12 + ui.larg_texto(nome + " ", 13, 600), oy + 72.5, f"{total}", 13)
                 + T(cx + 12 + ui.larg_texto(f"{nome} {total} ", 13, 600), oy + 72.5, f"({conf})", 13, 400, C["texto_mudo"]))
        cx += w + 8
    ty = oy + 108
    linhas = [("marina.costa@exemplo.com", "15/12/2026, 09:12", "tabnews", "beta-dez · post · tabnews.com.br", True, "—"),
              ("joao.pereira@exemplo.com", "15/12/2026, 08:57", "linkedin", "beta-dez · post", True, "—"),
              ("davi+teste@exemplo.com", "15/12/2026, 08:41", "direto", "", False, "—"),
              ("carla.mendes@exemplo.com", "15/12/2026, 08:40", "x", "", True, "Pendente"),
              ("rafael.lima@exemplo.com", "14/12/2026, 22:18", "linkedin", "beta-dez · post", True, "Usado"),
              ("bruna.alves@exemplo.com", "14/12/2026, 19:03", "direto", "", True, "Expirado"),
              ("tiago.rocha@exemplo.com", "14/12/2026, 16:45", "news.ycombinator.com", "", True, "—"),
              ("ana.souza@exemplo.com", "14/12/2026, 11:30", "—", "", True, "Usado")]
    rh = 52
    th = 40 + len(linhas) * rh
    p.append(R(tx + .5, ty + .5, tw - 1, th - 1, 10, "#FFFFFF", C["borda"]))
    cols = [tx + 16, tx + 320, tx + 490, tx + 790, tx + 920, tx + 1040]
    for cx, rot in zip(cols, ["E-MAIL", "INSCRIÇÃO", "ORIGEM", "INDICAÇÕES", "QUEM", "CONVITE"]):
        p.append(T(cx, ty + 25, rot, 12, 600, C["texto_mudo"], ls=0.5))
    p.append(LN(tx, ty + 40, tw))
    for i, (email, quando, origem, detalhe, externo, convite) in enumerate(linhas):
        yy = ty + 40 + i * rh
        if i:
            p.append(LN(tx, yy, tw))
        base = yy + 31
        p.append(T(cols[0], base, email, 13) + T(cols[1], base, quando, 13))
        if detalhe:
            p.append(T(cols[2], yy + 23, origem, 13, 400, C["texto_sec"]) + T(cols[2], yy + 40, detalhe, 12, 400, C["texto_mudo"]))
        else:
            p.append(T(cols[2], base, origem, 13, 400, C["texto_sec"]))
        ind = [2, 0, 0, 1, 0, 0, 3, 0][i]
        p.append(T(cols[3], base, str(ind) if ind else "—", 13, 400, C["texto"] if ind else C["texto_sec"]))
        p.append(selo(cols[4], yy + 16, "Externo" if externo else "Equipe", externo))
        p.append(T(cols[5], base, convite, 13, 400, C["texto_sec"]))
    b, _ = btn(0, 0, "Mostrar mais (40 restantes)", "sec", None, 28)
    p.append(em(tx, ty + th + 12, b))
    # convites (resumo: a seção já existe e não mudou)
    yc = ty + th + 76
    p.append(T(X0, yc, "Convites do beta", 17, 600))
    p.append(T(X0, yc + 24, "Seção que já existia, sem mudança: convidar as próximas da lista, reenviar e revogar.", 14, 400, C["texto_mudo"]))
    return p


def main():
    salvar("01-admin-lista-espera.svg", tela_lista_espera())


if __name__ == "__main__":
    main()
