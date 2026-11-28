#!/usr/bin/env python3
"""Gera as 4 telas da página compartilhada (05). Uso: python3 -I docs/design/compartilhada/gerador.py"""
import os, sys
AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(AQUI, "..", "componentes"))
import ui

C = ui.COR
TITULO = "Planejamento do primeiro trimestre"
DATA = "Qui, 26 de novembro de 2026 · 14:00"
DURACAO = "48 min"
PARTICIPANTES = ["Davi Matos", "Marina Souza", "Rafael Lima", "Beatriz Alves"]
RESUMO = ("A equipe revisou os resultados do trimestre e definiu as prioridades do primeiro trimestre de 2027. "
          "O foco será reduzir o tempo de implantação para novos clientes e lançar o plano anual com desconto. "
          "Marina apresentou o funil comercial, que cresceu 18% em novembro, mas com queda na conversão de "
          "propostas enviadas por e-mail. Rafael alertou que o suporte está no limite e pediu reforço antes da "
          "campanha de janeiro. Ficou combinado revisar o orçamento na próxima reunião de diretoria.")
DECISOES = [
    ("Lançar o plano anual com 15% de desconto a partir de 12 de janeiro.", "12:40"),
    ("Contratar uma pessoa de suporte antes da campanha de janeiro.", "27:05"),
    ("Mover as propostas comerciais para o fluxo com chamada de apresentação.", "36:18"),
]
TAREFAS = [
    ("Preparar a página do plano anual", "MS", 1, "Sex, 4 dez"),
    ("Abrir a vaga de suporte e definir o perfil", "RL", 2, "Ter, 8 dez"),
    ("Revisar o orçamento do Q1 com a diretoria", "DM", 0, "Qui, 10 dez"),
    ("Montar o roteiro da chamada de apresentação", "BA", 5, "Sex, 18 dez"),
]
TURNOS = [
    ("Davi Matos", 0, "00:12", "Bom dia, pessoal. Hoje a ideia é fechar as prioridades do primeiro trimestre e sair com responsáveis claros."),
    ("Marina Souza", 1, "01:30", "O funil cresceu 18% em novembro, mas a conversão das propostas por e-mail caiu bastante. Acho que falta uma conversa antes do envio."),
    ("Rafael Lima", 2, "02:41", "No suporte já estamos no limite. Se a campanha de janeiro funcionar, não damos conta sem mais uma pessoa na equipe."),
    ("Beatriz Alves", 5, "03:55", "Posso montar o roteiro da apresentação até meados de dezembro, se o Davi me passar os casos de clientes."),
]


class Pagina:
    def __init__(self, w):
        self.w, self.p = w, []

    def add(self, s):
        self.p.append(s)

    def svg(self, h, rotulo):
        return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{self.w}" height="{h}" viewBox="0 0 {self.w} {h}" '
                f'role="img" aria-label="{rotulo}"><defs>{ui.defs()}</defs>'
                f'<rect id="fundo-pagina" width="{self.w}" height="{h}" fill="{C["fundo"]}"/>' + "".join(self.p) + "</svg>")


def cabecalho(pg, x0, cw, mobile):
    pg.add(ui.retangulo(0, 0, pg.w, 72, 0, "#FFFFFF", id="cabecalho-fundo"))
    pg.add(ui.retangulo(0, 71, pg.w, 1, 0, C["borda"], id="cabecalho-linha"))
    pg.add(ui.imagem(x0, 18, 36, 36, "icon-128.png", id="logo-ouvira"))
    pg.add(ui.txt(x0 + 46, 43, "Ouvira", 21, 800, C["texto"], ls=-0.5, id="logo-nome"))
    ax = x0 + cw - 32
    if mobile:
        pg.add(ui.avatar(ax, 20, 32, "DM", 0, id="autor-avatar"))
    else:
        t = "Compartilhado por Davi"
        tw = ui.larg_texto(t, 14, 500)
        pg.add(ui.avatar(ax, 20, 32, "DM", 0, id="autor-avatar"))
        pg.add(ui.txt(ax - 12, 41, t, 14, 500, C["texto_sec"], "end", id="autor-texto"))


def titulo_secao(pg, x, y, icone, texto, id):
    pg.add(ui.retangulo(x, y, 30, 30, 9, C["primaria_suave"], id=id + "-icone-fundo"))
    pg.add(ui.icone(icone, x + 6, y + 6, 18, C["primaria"], 2, id=id + "-icone"))
    pg.add(ui.txt(x + 42, y + 22, texto, 20, 800, C["texto"], ls=-0.3, id=id + "-titulo"))
    return y + 30 + 16


def cabecalho_reuniao(pg, x0, cw, y, mobile):
    tam = 26 if mobile else 38
    linhas = ui.quebrar(TITULO, tam, cw, 800)
    pg.add(ui.txt(x0, y + tam, "\n".join(linhas), tam, 800, C["texto"], ls=-0.8, lh=1.2, id="reuniao-titulo"))
    y += tam * 1.2 * len(linhas) + 8
    pg.add(ui.icone("relogio", x0, y + 4, 16, C["texto_sec"], 1.8, id="meta-icone-data"))
    pg.add(ui.txt(x0 + 24, y + 17, DATA if not mobile else "Qui, 26 nov 2026 · 14:00", 14, 500, C["texto_sec"], id="meta-data"))
    dx = x0 + 24 + ui.larg_texto(DATA if not mobile else "Qui, 26 nov 2026 · 14:00", 14, 500) + 16
    if mobile:
        dx = x0 + 24 + ui.larg_texto("Qui, 26 nov 2026 · 14:00", 14, 500) + 12
    pg.add(ui.retangulo(dx, y + 3, 1, 16, 0, C["borda_forte"], id="meta-separador"))
    pg.add(ui.txt(dx + 13, y + 17, f"Duração {DURACAO}", 14, 500, C["texto_sec"], id="meta-duracao"))
    y += 22 + 18
    fx, fy = x0, y
    for i, n in enumerate(PARTICIPANTES):
        w = ui.falante_larg(n, False)
        if fx + w > x0 + cw:
            fx, fy = x0, fy + 36
        pg.add(ui.falante(fx, fy, n, i if i != 3 else 5, "normal", False, id=f"participante-{i + 1}"))
        fx += w + 8
    return fy + 28 + 36


def secao_resumo(pg, x0, cw, y, mobile):
    y = titulo_secao(pg, x0, y, "lista", "Resumo", "secao-resumo")
    pad = 20 if mobile else 28
    tam = 15 if mobile else 16
    linhas = ui.quebrar(RESUMO, tam, cw - 2 * pad)
    h = round(2 * pad + len(linhas) * tam * 1.7 - 6)
    pg.add(ui.card(x0, y, cw, h, 20, "p", id="card-resumo"))
    pg.add(ui.txt(x0 + pad, y + pad + tam, "\n".join(linhas), tam, 400, C["texto"], lh=1.7, id="resumo-texto"))
    return y + h + 40


def decisao_mobile(pg, x, y, w, texto, origem, id):
    linhas = ui.quebrar(texto, 15, w - 78, 500)
    h = 16 + len(linhas) * 24 + 8 + 26 + 16
    pg.add(ui.retangulo(x, y, w, h, 16, "#FFFFFF", C["borda"], 1.5, id=id + "-fundo"))
    pg.add(ui.retangulo(x + 16, y + 16, 32, 32, 10, C["primaria_suave"], id=id + "-icone-fundo"))
    pg.add(ui.icone("flag", x + 23, y + 23, 18, C["primaria"], 2, id=id + "-icone"))
    pg.add(ui.txt(x + 62, y + 32, "\n".join(linhas), 15, 500, C["texto"], lh=1.6, id=id + "-texto"))
    ty = y + 16 + len(linhas) * 24 + 8
    tw = round(26 + ui.larg_texto(origem, 13, 600))
    pg.add(ui.retangulo(x + 62, ty, tw, 26, 13, C["neutro_bg"], id=id + "-origem-fundo"))
    pg.add(ui.icone("play", x + 70, ty + 7, 12, C["texto_sec"], 1.4, id=id + "-origem-icone"))
    pg.add(ui.txt(x + 86, ty + 18, origem, 13, 600, C["texto_sec"], id=id + "-origem"))
    return h


def secao_decisoes(pg, x0, cw, y, mobile=False):
    y = titulo_secao(pg, x0, y, "flag", "Decisões", "secao-decisoes")
    for i, (t, o) in enumerate(DECISOES):
        if mobile:
            h = decisao_mobile(pg, x0, y, cw, t, o, f"decisao-{i + 1}")
        else:
            h = ui.decisao_h(cw, t)
            pg.add(ui.item_decisao(x0, y, cw, t, o, id=f"decisao-{i + 1}"))
        y += h + 10
    return y + 30


def tarefa_mobile(pg, x, y, w, texto, ini, cor, prazo, id):
    linhas = ui.quebrar(texto, 15, w - 36, 500)
    h = 18 + len(linhas) * 22 + 14 + 28 + 16
    pg.add(ui.retangulo(x, y, w, h, 16, "#FFFFFF", C["borda"], 1.5, id=id + "-fundo"))
    pg.add(ui.txt(x + 18, y + 33, "\n".join(linhas), 15, 500, C["texto"], lh=22 / 15, id=id + "-texto"))
    ry = y + 18 + len(linhas) * 22 + 6
    pg.add(ui.avatar(x + 18, ry, 28, ini, cor, id + "-avatar"))
    pw = round(24 + ui.larg_texto(prazo, 13, 600))
    px = x + 56
    pg.add(ui.retangulo(px, ry, pw, 28, 14, C["neutro_bg"], id=id + "-prazo-fundo"))
    pg.add(ui.icone("relogio", px + 8, ry + 7, 14, C["texto_sec"], 2, id=id + "-prazo-icone"))
    pg.add(ui.txt(px + 26, ry + 19, prazo, 13, 600, C["texto_sec"], id=id + "-prazo"))
    return h


def secao_tarefas(pg, x0, cw, y, mobile):
    y = titulo_secao(pg, x0, y, "tarefas", "Tarefas", "secao-tarefas")
    for i, (t, ini, cor, prazo) in enumerate(TAREFAS):
        if mobile:
            h = tarefa_mobile(pg, x0, y, cw, t, ini, cor, prazo, f"tarefa-{i + 1}")
        else:
            h = 56
            pg.add(ui.item_tarefa(x0, y, cw, t, ini, prazo, False, cor, id=f"tarefa-{i + 1}"))
        y += h + 10
    return y + 30


def secao_transcricao(pg, x0, cw, y, mobile):
    y = titulo_secao(pg, x0, y, "balao", "Transcrição", "secao-transcricao")
    pad = 12 if mobile else 20
    tw = cw - 2 * pad
    n = 3 if mobile else 4
    hs = [ui.turno_h(tw, t[3]) for t in TURNOS[:n]]
    h = pad * 2 + sum(hs) + 4 * (n - 1) + (0 if mobile else 0)
    pg.add(ui.card(x0, y, cw, h, 20, "p", id="card-transcricao"))
    ty = y + pad
    for i, (nome, cor, tempo, texto) in enumerate(TURNOS[:n]):
        pg.add(ui.turno_transcricao(x0 + pad, ty, tw, nome, cor, tempo, texto, id=f"turno-{i + 1}"))
        ty += hs[i] + 4
    y += h + 20
    bw = ui.botao_larg("Ver transcrição completa", "md", "chevron")
    bw = cw if mobile else bw
    pg.add(ui.botao(x0 if mobile else x0, y, "Ver transcrição completa", "secundario", "md", "chevron", w=bw if mobile else None, id="botao-ver-transcricao"))
    return y + 40 + 40


def nota_sem_transcricao(pg, x0, cw, y, mobile):
    t = "O autor compartilhou só o resumo."
    w = round(cw if mobile else 52 + ui.larg_texto(t, 14, 500) + 8)
    pg.add(ui.retangulo(x0, y, w, 44, 14, C["neutro_bg"], id="nota-fundo"))
    pg.add(ui.icone("cadeado", x0 + 16, y + 13, 18, C["texto_sec"], 1.8, id="nota-icone"))
    pg.add(ui.txt(x0 + 44, y + 27, t, 14, 500, C["texto_sec"], id="nota-texto"))
    return y + 44 + 48


def rodape(pg, x0, cw, y, mobile, mascote=True):
    pg.add(ui.retangulo(0, y, pg.w, 1, 0, C["borda"], id="rodape-linha"))
    pg.add(ui.retangulo(0, y + 1, pg.w, 1, 0, "#FFFFFF", op=0.0, id="rodape-folga"))
    y += 36
    cta = "Quer resumos assim? Entre na lista."
    if mobile:
        cx = pg.w / 2
        pg.add(ui.mascote(cx - 22, y, 44, id="rodape-guara", pose="sentado"))
        pg.add(ui.txt(cx, y + 84, "Feito com Ouvira", 16, 800, C["texto"], "middle", ls=-0.2, id="rodape-feito-com"))
        pg.add(ui.txt(cx, y + 118, cta, 14, 500, C["texto_sec"], "middle", id="rodape-cta"))
        pg.add(ui.campo(x0, y + 132 - 22, cw, "", "seu@email.com", id="rodape-email"))
        pg.add(ui.botao(x0, y + 132 + 56, "Entrar na lista", "primario", "md", w=cw, id="rodape-botao"))
        return y + 132 + 56 + 40 + 40
    pg.add(ui.mascote(x0, y, 48, id="rodape-guara", pose="sentado"))
    pg.add(ui.txt(x0 + 64, y + 30, "Feito com Ouvira", 16, 800, C["texto"], ls=-0.2, id="rodape-feito-com"))
    pg.add(ui.txt(x0 + 64, y + 52, "Transcrição e resumo de reuniões em português.", 13, 400, C["texto_sec"], id="rodape-descricao"))
    ex = x0 + 400
    pg.add(ui.txt(ex, y + 12, cta, 14, 500, C["texto_sec"], id="rodape-cta"))
    ew = x0 + cw - ex - 150 - 10
    pg.add(ui.campo(ex, y + 20 - 22 + 6, ew, "", "seu@email.com", id="rodape-email"))
    pg.add(ui.botao(x0 + cw - 150, y + 28 + 6, "Entrar na lista", "primario", "md", w=150, id="rodape-botao"))
    return y + 70 + 40


def pagina_resumo(mobile, transcricao):
    W = 390 if mobile else 1440
    cw = 350 if mobile else 880
    x0 = (W - cw) // 2
    pg = Pagina(W)
    cabecalho(pg, x0, cw, mobile)
    y = 72 + (40 if mobile else 56)
    if mobile:
        pg.add(ui.txt(x0, y - 8, "Compartilhado por Davi", 13, 500, C["texto_sec"], id="autor-texto"))
        y += 20
    y = cabecalho_reuniao(pg, x0, cw, y, mobile)
    y = secao_resumo(pg, x0, cw, y, mobile)
    y = secao_decisoes(pg, x0, cw, y, mobile)
    y = secao_tarefas(pg, x0, cw, y, mobile)
    if transcricao:
        y = secao_transcricao(pg, x0, cw, y, mobile)
    else:
        y = nota_sem_transcricao(pg, x0, cw, y - 6, mobile)
    y = rodape(pg, x0, cw, y, mobile)
    return pg.svg(round(y), "Página compartilhada da reunião"), y


def pagina_expirada():
    pg = Pagina(1440)
    cabecalho_expirado(pg)
    cw, ch = 520, 316
    x, y = (1440 - cw) // 2, 230
    pg.add(ui.estado_vazio(x, y, cw, ch, "Este link expirou",
                           "O prazo do link terminou ou o autor o desativou. Peça um novo link a quem compartilhou.",
                           None, "erro", id="estado-link-expirado"))
    pg.add(ui.txt(720, y + ch + 44, "Feito com Ouvira", 14, 700, C["texto_sec"], "middle", id="rodape-feito-com"))
    pg.add(ui.txt(720, y + ch + 66, "Quer resumos assim? Entre na lista.", 13, 500, C["primaria_escura"], "middle", deco="underline", id="rodape-cta"))
    return pg.svg(900, "Link compartilhado expirado")


def cabecalho_expirado(pg):
    pg.add(ui.retangulo(0, 0, 1440, 72, 0, "#FFFFFF", id="cabecalho-fundo"))
    pg.add(ui.retangulo(0, 71, 1440, 1, 0, C["borda"], id="cabecalho-linha"))
    pg.add(ui.imagem(280, 18, 36, 36, "icon-128.png", id="logo-ouvira"))
    pg.add(ui.txt(326, 43, "Ouvira", 21, 800, C["texto"], ls=-0.5, id="logo-nome"))


def main():
    for nome, (svg, _) in {
        "01-resumo-desktop.svg": pagina_resumo(False, True),
        "02-resumo-mobile.svg": pagina_resumo(True, True),
        "03-sem-transcricao.svg": pagina_resumo(False, False),
    }.items():
        open(os.path.join(AQUI, nome), "w", encoding="utf-8").write(svg)
    open(os.path.join(AQUI, "04-link-expirado.svg"), "w", encoding="utf-8").write(pagina_expirada())
    for nome in sorted(os.listdir(AQUI)):
        if nome.endswith(".svg"):
            print(nome, os.path.getsize(os.path.join(AQUI, nome)) // 1024, "KB")


main()
