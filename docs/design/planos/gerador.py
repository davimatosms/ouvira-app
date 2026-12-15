"""Planos da Ouvira: a página /app/planos e a seção de preços da landing.

Telas de 1440 de largura, com os textos e valores do código:
  01  /app/planos, plano Grátis ativo, cobrança anual   (web/components/app/PlansView.tsx)
  02  /app/planos, plano Pro ativo, cobrança mensal
  03  landing, seção "Planos", cobrança anual           (web/components/landing/Pricing.tsx)
  04  /app/planos no beta: checkout fechado, aviso e "Abre depois do beta" (issue 150)
Valores e benefícios de web/lib/plans.ts (PLAN_CATALOG e PLAN_FEATURES). Não muda preço nem plano.

Uso: python3 -I docs/design/planos/gerador.py
Depois: python3 -I docs/design/combinar.py docs/design/planos "17 · Planos" 2
Só usa a Paleta D (tokens de web/app/globals.css).
"""
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.normpath(os.path.join(AQUI, "..", "app-web-pro")))
import gerador as pro  # noqa: E402

ui = pro.ui
C = ui.COR
T, TT, R, I, LN, btn = pro.T, pro.TT, pro.R, pro.I, pro.LN, pro.btn
W, SB = 1440, pro.SB
X0 = SB + 28
SOBRE_NAVY = "#C3CEDC"  # --color-sobre-navy
AZUL_CLARO = C["pessego"]  # --color-azul-claro (#8FB1F7)

# web/lib/plans.ts
PLANOS = [
    ("FREE", "Grátis", 0, 0, 300, False),
    ("PRO", "Pro", 3900, 2900, 1200, True),
    ("EQUIPE", "Equipe", 5900, 4500, 2400, True),
    ("EMPRESA", "Empresa", 8900, 6900, 6000, True),
]
MIN_SEATS = {"FREE": 1, "PRO": 1, "EQUIPE": 3, "EMPRESA": 10}
FEATURES = {
    "FREE": ["300 min de reunião por mês (5 h), até 1 h cada", "Extensão e envio de arquivo", "Transcrição, resumo e tarefas",
             "Áudio guardado por 7 dias", "Perguntar sobre suas reuniões", "Link para compartilhar"],
    "PRO": ["1.200 min por mês (20 h)", "Ouvir o áudio de novo, guardado por 1 ano", "Robô por agenda e link, notas ao vivo",
            "Perguntar também em e-mails encaminhados", "Integrações completas, envio automático"],
    "EQUIPE": ["Tudo do Pro, por licença", "2.400 min por mês por licença (40 h)", "Workspace com administração",
               "Perguntar nas reuniões do workspace", "Salesforce e HubSpot", "Mínimo de 3 licenças"],
    "EMPRESA": ["Tudo do Equipe, por licença", "6.000 min por mês por licença (100 h), uso justo", "Vários administradores",
                "Retenção do áudio configurável", "Auditoria de envios", "Mínimo de 10 licenças"],
}


def brl(c):
    v = c / 100
    return f"R$ {int(v)}" if v == int(v) else f"R$ {v:.2f}".replace(".", ",")


def minutos(m):
    h = m / 60
    return f"{m:,}".replace(",", ".") + f" min ({int(h) if h == int(h) else h} h)"


def salvar(nome, partes, h=900):
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{h}" viewBox="0 0 {W} {h}">\n'
           f'<rect id="fundo-pagina" width="{W}" height="{h}" fill="{C["fundo"]}"/>\n'
           + "\n".join(partes).replace("<text ", '<text font-variant-numeric="tabular-nums" ') + "\n</svg>\n")
    open(os.path.join(AQUI, nome), "w", encoding="utf-8").write(svg)
    print(nome, round(len(svg) / 1024), "KB")


def em(x, y, b):
    return f'<g transform="translate({x} {y})">{b}</g>'


def selo(x, y, s, fg, bg, tam=12, anc="start"):
    w = round(ui.larg_texto(s, tam, 600) + 20)
    x = x - w if anc == "end" else x
    return R(x, y, w, tam + 10, (tam + 10) / 2, bg) + T(x + 10, y + tam + 3, s, tam, 600, fg), w


def linhas_texto(x, y, texto, largura, tam, cor, lh=1.5, peso=400):
    ls = ui.quebrar(texto, tam, largura, peso)
    return ui.txt(x, y, "\n".join(ls), tam, peso, cor, lh=lh), len(ls)


def chips(x, y, itens, ativo):
    p = []
    for i, s in enumerate(itens):
        w = round(ui.larg_texto(s, 13, 500) + 28)
        if i == ativo:
            p.append(R(x + .5, y + .5, w - 1, 31, 6, C["primaria_suave"], C["primaria"]) + T(x + 14, y + 20.5, s, 13, 600, C["primaria"]))
        else:
            p.append(R(x + .5, y + .5, w - 1, 31, 6, "#FFFFFF", C["borda_forte"]) + T(x + 14, y + 20.5, s, 13, 500, C["texto"]))
        x += w + 8
    return "".join(p), x


# ------------------------------------------------------------ app: /app/planos
FECHADO = "Os planos pagos abrem depois do beta. Por enquanto, todo mundo usa o plano Grátis, sem cartão."


def tela_app(atual, intervalo, fechado=False):
    pago = atual != "FREE"
    H = 1300
    pro.H = H
    try:
        p = pro.casca(3)
    finally:
        pro.H = 900
    p += pro.cabecalho("Planos", "Comece de graça, sem cartão. Troque de plano quando precisar de mais.")
    w = 1100
    y = 118
    if fechado:
        # Notice tone="info": border-line, bg-sand, text-ink-2, 13 px
        p.append(R(X0 + .5, y + .5, w - 1, 40, 6, C["neutro_bg"], C["borda"]) + T(X0 + 14, y + 25, FECHADO, 13, 400, C["texto_sec"]))
        y += 56
    # Seu plano
    ch = 150
    p.append(R(X0 + .5, y + .5, w - 1, ch - 1, 8, "#FFFFFF", C["borda"]))
    nome_atual = dict((c, n) for c, n, *_ in PLANOS)[atual]
    p.append(T(X0 + 20, y + 29, "Seu plano", 14, 600))
    s, _ = selo(X0 + 20 + ui.larg_texto("Seu plano", 14, 600) + 10, y + 13, nome_atual, C["primaria"], C["primaria_suave"])
    p.append(s)
    if pago:
        b, bw = btn(0, 0, "Gerenciar assinatura", "sec")
        p.append(em(X0 + w - 20 - bw, y + 9, b))
    p.append(LN(X0, y + 49, w))
    col = (w - 40) / 3
    usados, total = (312, 1200) if pago else (182, 300)
    blocos = [
        ("Minutos no mês", f"{usados:,} de {total:,} min".replace(",", "."), None),
        ("Áudio guardado", "1 ano" if pago else "7 dias",
         "Você pode ouvir de novo e apagar quando quiser." if pago else "Ouvir de novo é do plano Pro. Apagar é sempre possível."),
        ("Renova em" if pago else "Cobrança", "14 de janeiro de 2027" if pago else "Sem cobrança, sem cartão",
         "Cobrança mensal" if pago else None),
    ]
    for i, (rot, val, sub) in enumerate(blocos):
        bx = X0 + 20 + i * col
        p.append(T(bx, y + 78, rot, 12, 400, C["texto_mudo"]) + T(bx, y + 100, val, 14, 500))
        if i == 0:
            bw_ = col - 40
            p.append(R(bx, y + 112, bw_, 6, 3, C["neutro_bg"]) + R(bx, y + 112, round(bw_ * usados / total), 6, 3, C["primaria"]))
        if sub:
            p.append(T(bx, y + 122, sub, 12, 400, C["texto_sec"]))
    y += ch + 16
    # Escolha o plano + ciclo
    p.append(T(X0, y + 21, "Escolha o plano", 14, 600))
    ctrl, _ = chips(0, 0, ["Mensal", "Anual (economize até 25%)"], 1 if intervalo == "anual" else 0)
    cw = round(ui.larg_texto("Mensal", 13, 500) + 28 + 8 + ui.larg_texto("Anual (economize até 25%)", 13, 500) + 28)
    p.append(em(X0 + w - cw, y, ctrl))
    y += 48
    # cartões
    gap = 12
    cw = (w - 3 * gap) / 4

    def fim_lista(cod, mins, replay):
        itens = FEATURES[cod] + [("Player do áudio e download" if replay else "Sem player do áudio") + " · " + minutos(mins)]
        return 132 + sum(round(len(ui.quebrar(f, 13, cw - 62)) * 13 * 1.4) + 8 for f in itens)

    # altura igual para os quatro: lista mais longa + bloco de equipe (quando aparece) + botão
    altura = max(fim_lista(cod, mins, replay) + (150 if MIN_SEATS[cod] > 1 and not pago and not fechado and cod != atual else 0) + 80
                 for cod, _, _, _, mins, replay in PLANOS)
    for i, (cod, nome, mensal, anual, mins, replay) in enumerate(PLANOS):
        cx = X0 + i * (cw + gap)
        atual_ = cod == atual
        if atual_:
            p.append(R(cx - 2, y - 2, cw + 4, altura + 4, 14, C["primaria_suave"]))
            p.append(R(cx + .5, y + .5, cw - 1, altura - 1, 12, "#FFFFFF", C["primaria"]))
        else:
            p.append(R(cx + .5, y + .5, cw - 1, altura - 1, 12, "#FFFFFF", C["borda"]))
        p.append(TT(cx + 20, y + 38, nome, 20))
        if atual_:
            s, _ = selo(cx + cw - 20, y + 20, "Seu plano", C["primaria"], C["primaria_suave"], 11, "end")
            p.append(s)
        elif cod == "PRO":
            s, _ = selo(cx + cw - 20, y + 20, "Mais escolhido", C["texto_sec"], C["neutro_bg"], 11, "end")
            p.append(s)
        livre = cod == "FREE"
        preco = "R$ 0" if livre else brl(anual if intervalo == "anual" else mensal)
        p.append(T(cx + 20, y + 84, preco, 30, 600) + T(cx + 26 + ui.larg_texto(preco, 30, 600), y + 84, "para sempre" if livre else "por pessoa/mês", 12, 400, C["texto_mudo"]))
        sub = "Sem cartão" if livre else (f"cobrado por ano · {brl(mensal)} no mensal" if intervalo == "anual" else "cobrado todo mês")
        p.append(T(cx + 20, y + 104, sub, 12, 400, C["texto_mudo"]))
        ly = y + 132
        itens = FEATURES[cod] + [("Player do áudio e download" if replay else "Sem player do áudio") + " · " + minutos(mins)]
        for j, f in enumerate(itens):
            ultimo = j == len(itens) - 1
            icone = "check" if (not ultimo or replay) else "cadeado"
            p.append(I(icone, cx + 20, ly - 1, 14, C["primaria"] if icone == "check" else C["texto_mudo"]))
            t, n = linhas_texto(cx + 42, ly + 10, f, cw - 62, 13, C["texto_sec"], 1.4)
            p.append(t)
            ly += round(n * 13 * 1.4) + 8
        by = y + altura - 64
        if atual_:
            p.append(R(cx + 20.5, by + .5, cw - 41, 43, 8, "#FFFFFF", C["borda_forte"]) + T(cx + cw / 2, by + 27, "Plano atual", 14, 500, C["texto"], "middle"))
        elif livre:
            p.append(T(cx + cw / 2, by + 27, "Sem cartão. Você continua aqui se cancelar.", 12, 400, C["texto_mudo"], "middle"))
        elif fechado:
            p.append(R(cx + 20.5, by + .5, cw - 41, 43, 8, "#FFFFFF", C["borda_forte"]) + T(cx + cw / 2, by + 27, "Abre depois do beta", 14, 500, C["texto"], "middle"))
        elif pago:
            msg = "Para trocar de plano, use “Gerenciar assinatura”."
            p.append(ui.txt(cx + cw / 2, by + 16, "\n".join(ui.quebrar(msg, 12, cw - 40)), 12, 400, C["texto_mudo"], "middle", lh=1.5))
        else:
            if MIN_SEATS[cod] > 1:
                # equipe e licenças acima do botão
                ey = by - 128
                p.append(LN(cx + 20, ey, cw - 40))
                p.append(T(cx + 20, ey + 22, "Equipe", 12, 500, C["texto_sec"]) +
                         R(cx + 20.5, ey + 28.5, cw - 41, 31, 6, "#FFFFFF", C["borda_forte"]) + T(cx + 32, ey + 48.5, "Produto", 13) +
                         I("chevron_baixo", cx + cw - 42, ey + 36, 16, C["texto_mudo"]))
                p.append(T(cx + 20, ey + 80, f"Licenças (mínimo {MIN_SEATS[cod]})", 12, 500, C["texto_sec"]) +
                         R(cx + 20.5, ey + 86.5, cw - 41, 31, 6, "#FFFFFF", C["borda_forte"]) + T(cx + 32, ey + 106.5, str(MIN_SEATS[cod]), 13))
                tot = (anual if intervalo == "anual" else mensal) * MIN_SEATS[cod]
                p.append(T(cx + 20, ey + 134, f"Total: {brl(tot)} por mês" + (", cobrado por ano" if intervalo == "anual" else ""), 12, 400, C["texto_mudo"]))
            p.append(R(cx + 20, by, cw - 40, 44, 8, C["primaria"]) + T(cx + cw / 2, by + 27, f"Assinar o {nome}", 14, 600, "#FFFFFF", "middle"))
    y += altura + 18
    nota = ("Preços em reais, por pessoa por mês. O plano anual é cobrado de uma vez. O áudio fica guardado por 7 dias no Grátis e "
            "por 1 ano nos planos pagos; você pode apagar o áudio quando quiser, em qualquer plano. Ao voltar para o Grátis, os "
            "áudios guardados passam a vencer em 7 dias, e a transcrição e o resumo continuam.")
    t, _ = linhas_texto(X0, y + 12, nota, w, 12, C["texto_mudo"])
    p.append(t)
    return p, H


# ------------------------------------------------------------ landing: seção Planos
def tela_landing():
    H = 1180
    p = [R(0, 0, W, H, 0, "#FFFFFF")]
    cx = W / 2
    y = 96
    s, sw = selo(0, 0, "Planos", C["texto"], C["ceu"], 13)
    p.append(em(round(cx - sw / 2), y, s))
    y += 76
    for linha in ("Comece de graça.", "Pague só se precisar de mais."):
        lw = ui.larg_texto(linha, 52, 800)
        p.append(TT(round(cx - lw / 2), y, linha, 52))
        y += 60
    y += 8
    p.append(ui.txt(cx, y, "Sem cartão no plano Grátis. Preços em reais, por pessoa por mês, e você cancela quando quiser.",
                    18, 400, C["texto_sec"], "middle"))
    y += 34
    # seletor mensal/anual (anual ativo)
    m_w = round(ui.larg_texto("Mensal", 14, 600) + 40)
    a_w = round(ui.larg_texto("Anual", 14, 600) + 40 + 8 + ui.larg_texto("até 25% menos", 12, 600))
    tw = m_w + a_w + 8
    tx = round(cx - tw / 2)
    p.append(R(tx + .6, y + .6, tw - 1.2, 43.8, 22, "#FFFFFF", C["texto"]))
    p.append(T(tx + 4 + m_w / 2, y + 27, "Mensal", 14, 600, C["texto"], "middle"))
    ax = tx + 4 + m_w
    p.append(R(ax, y + 4, a_w, 36, 18, C["texto"]) + T(ax + 20, y + 27, "Anual", 14, 600, "#FFFFFF") +
             T(ax + 28 + ui.larg_texto("Anual", 14, 600), y + 27, "até 25% menos", 12, 600, AZUL_CLARO))
    y += 92
    # cartões
    x0, gap = 64, 20
    cw = (W - 2 * x0 - 3 * gap) / 4
    altura = 560
    for i, (cod, nome, mensal, anual, mins, replay) in enumerate(PLANOS):
        x = x0 + i * (cw + gap)
        dest = cod == "PRO"
        livre = cod == "FREE"
        fundo = C["texto"] if dest else C["fundo"]
        fg = "#FFFFFF" if dest else C["texto"]
        sec = SOBRE_NAVY if dest else C["texto_sec"]
        p.append(R(x, y, cw, altura, 30, fundo))
        p.append(TT(x + 28, y + 50, nome, 26, fg))
        if dest:
            s, _ = selo(x + cw - 28, y + 28, "Mais escolhido", "#FFFFFF", C["primaria"], 12, "end")
            p.append(s)
        preco = "R$ 0" if livre else brl(anual)
        p.append(TT(x + 28, y + 118, preco, 44, fg) + T(x + 34 + ui.larg_texto(preco, 44, 800), y + 118, "para sempre" if livre else "por pessoa/mês", 13, 400, sec))
        p.append(T(x + 28, y + 142, "Sem cartão" if livre else f"cobrado por ano · {brl(mensal)} no mensal", 13, 400, sec))
        ly = y + 178
        for f in FEATURES[cod]:
            p.append(I("check", x + 28, ly - 1, 16, AZUL_CLARO if dest else C["primaria"]))
            t, n = linhas_texto(x + 54, ly + 12, f, cw - 82, 14, fg, 1.4)
            p.append(t)
            ly += round(n * 14 * 1.4) + 10
        by = y + altura - 76
        rot = "Começar grátis" if livre else f"Quero o {nome}"
        if dest:
            p.append(R(x + 28, by, cw - 56, 48, 24, C["primaria"]))
            cor = "#FFFFFF"
        elif livre:
            p.append(R(x + 28, by, cw - 56, 48, 24, C["texto"]))
            cor = "#FFFFFF"
        else:
            p.append(R(x + 28.6, by + .6, cw - 57.2, 46.8, 24, "#FFFFFF", C["texto"]))
            cor = C["texto"]
        p.append(T(x + cw / 2, by + 29.5, rot, 15, 600, cor, "middle"))
    y += altura + 28
    nota = ("O áudio fica guardado por 7 dias no Grátis e por 1 ano nos planos pagos, e você pode apagar quando quiser. "
            "Ouvir o áudio de novo é do plano Pro. Estamos em beta fechado: entre na lista de espera para ganhar acesso.")
    ls = ui.quebrar(nota, 14, 760)
    p.append(ui.txt(cx, y + 14, "\n".join(ls), 14, 400, C["texto_sec"], "middle", lh=1.5))
    return p, H


def main():
    p, h = tela_app("FREE", "anual")
    salvar("01-app-planos-gratis.svg", p, h)
    p, h = tela_app("PRO", "mensal")
    salvar("02-app-planos-pro.svg", p, h)
    p, h = tela_landing()
    salvar("03-landing-planos.svg", p, h)
    p, h = tela_app("FREE", "anual", fechado=True)
    salvar("04-app-planos-beta.svg", p, h)


if __name__ == "__main__":
    main()
