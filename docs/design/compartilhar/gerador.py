"""Compartilhar (v0.2): página pública /c/#token, estados de erro e o ShareModal do app. Paleta D.

Uso: python3 -I docs/design/compartilhar/gerador.py && python3 -I docs/design/combinar.py docs/design/compartilhar "11 · Compartilhar" 2
Cada tela sai em 1440 (esquerda) e 390 (direita). Contrato: docs/api-contrato.md, seção Compartilhar.
Substitui docs/design/compartilhada (paleta antiga, token no path).
"""
import importlib.util
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.normpath(os.path.join(AQUI, "..", "componentes")))
import ui  # noqa: E402

_spec = importlib.util.spec_from_file_location("betagerador", os.path.join(AQUI, "..", "beta", "gerador.py"))
beta = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(beta)
v2, v1, Col = beta.v2, beta.v1, beta.Col

C = ui.COR
W, H = 1440, 900
MW, MH = 390, 844

FAL = [("Ana", 0), ("Bruno", 1), ("Carla", 2)]
RESUMO = ("Planejamento da entrega do Projeto X. O time revisou o escopo do MVP, combinou adiar a integração com o ERP e "
          "fechou a nova data de entrega com o cliente.")
TOPICOS = ["Escopo do MVP fechado em 4 telas", "Integração com o ERP fica para a fase 2", "Risco: homologação depende do cliente"]
DECISOES = [("A entrega vai para 26 de dezembro.", "12:40"), ("A integração com o ERP sai do MVP.", "31:05")]
TAREFAS = [("Confirmar a data com o cliente", "BR", "5 dez", 1), ("Revisar o protótipo das 4 telas", "CA", "8 dez", 2),
           ("Abrir chamado de acesso ao ambiente", "AN", None, 0)]
FALAS = [("Ana", 0, "00:12", "Bom dia! Hoje a ideia é fechar o escopo do MVP e a data de entrega do Projeto X."),
         ("Bruno", 1, "00:41", "Falei com o cliente ontem. Eles topam 26 de dezembro se a integração com o ERP ficar para depois."),
         ("Carla", 2, "01:20", "Por mim faz sentido. O protótipo das quatro telas fica pronto até segunda."),
         ("Ana", 0, "02:05", "Então fechado: 26 de dezembro, sem ERP no MVP.")]


def salvar(nome, h, partes, w=W, fundo=None):
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{round(h)}" viewBox="0 0 {w} {round(h)}">\n'
           f'<defs>{ui.defs()}</defs>\n'
           f'<rect id="fundo-pagina" x="0" y="0" width="{w}" height="{round(h)}" fill="{fundo or C["fundo"]}"/>\n'
           + "\n".join(partes) + "\n</svg>\n")
    with open(os.path.join(AQUI, nome), "w", encoding="utf-8") as f:
        f.write(svg)
    print(nome, w, round(h), round(len(svg) / 1024), "KB")


# ---------------------------------------------------------------- página pública
def nav(larg, mob):
    """Barra da página pública: marca à esquerda e CTA discreto à direita (sem login)."""
    mx = 16 if mob else 60
    p = [ui.retangulo(0, 0, larg, 64, 0, "#FFFFFF", id="nav-fundo"), ui.divisor(0, 64, larg, "nav-divisor"),
         v2.simbolo(mx, 18, 28, C["primaria"], "nav-simbolo"),
         ui.txt(mx + 36, 40, "Ouvira", 22, 800, C["texto"], ls=-0.6, id="nav-nome")]
    t = "Conheça o Ouvira"
    bw = ui.botao_larg(t, "sm")
    p.append(ui.botao(larg - mx - bw, 16, t, "fantasma", "sm", id="nav-conheca"))
    return ui.grupo("nav", *p)


def secao_card(x, y, w, titulo, icone, conteudo_h, id):
    p = [ui.card(x, y, w, conteudo_h + 72, 20, None, id=id + "-card"),
         ui.icone(icone, x + 24, y + 24, 20, C["primaria"], 2, id + "-icone"),
         ui.txt(x + 54, y + 40, titulo, 18, 800, C["texto"], ls=-0.3, id=id + "-titulo")]
    return p, y + 64


def pagina(mob, transcricao=True):
    ui.reiniciar_ids()
    larg = MW if mob else W
    cw = larg - 32 if mob else 800
    x = 16 if mob else (larg - cw) / 2
    p = [nav(larg, mob)]
    y = 104 if mob else 120
    sw = round(ui.larg_texto("RESUMO COMPARTILHADO", 12, 700) + 28)
    p += [ui.retangulo(x, y, sw, 26, 13, C["primaria_suave"], C["primaria_borda"], 1, id="selo-fundo"),
          ui.txt(x + sw / 2, y + 17.5, "RESUMO COMPARTILHADO", 12, 700, C["primaria_escura"], "middle", ls=0.6, id="selo-texto")]
    y += 26 + (44 if mob else 56)
    tam = 30 if mob else 40
    ls = ui.quebrar("Planejamento do Projeto X", tam, cw, 800)
    p.append(ui.txt(x, y, "\n".join(ls), tam, 800, C["texto"], lh=1.15, ls=-1, id="titulo"))
    y += tam * 1.15 * (len(ls) - 1) + 30
    meta = "1 de dezembro de 2026 · 1 h 13 min · 3 falantes"
    p.append(ui.icone("relogio", x, y - 15, 18, C["texto_sec"], 1.9, "meta-icone"))
    p.append(ui.txt(x + 26, y, meta, 14 if mob else 15, 400, C["texto_sec"], id="meta"))
    y += 20
    fx = x
    for k, (n, c) in enumerate(FAL):
        p.append(ui.falante(fx, y, n, c, editavel=False, id=f"falante-{k + 1}"))
        fx += ui.falante_larg(n) + 8
    y += 28 + 32
    iw = cw - 48
    # resumo
    ls = ui.quebrar(RESUMO, 15, iw)
    ch = 15 * 1.6 * len(ls) + 12 + 30 * len(TOPICOS)
    s, cy = secao_card(x, y, cw, "Resumo", "lista", ch, "resumo")
    s.append(ui.txt(x + 24, cy + 16, "\n".join(ls), 15, 400, C["texto"], lh=1.6, id="resumo-texto"))
    ty = cy + 15 * 1.6 * len(ls) + 18
    for k, t in enumerate(TOPICOS):
        s.append(ui.circulo(x + 30, ty + 6, 3, C["primaria"], id=f"resumo-topico-{k + 1}-ponto"))
        s.append(ui.txt(x + 44, ty + 11, "\n".join(ui.quebrar(t, 15, iw - 20))[:80], 15, 500, C["texto"], id=f"resumo-topico-{k + 1}"))
        ty += 30
    p.append(ui.grupo("resumo", *s))
    y += ch + 72 + 20
    # decisões
    if mob:
        linhas = [ui.quebrar(d, 15, iw - 30) for d, _ in DECISOES]
        dh = sum(24 * len(l) + 16 for l in linhas)
        s, cy = secao_card(x, y, cw, "Decisões", "flag", dh, "decisoes")
        for k, l in enumerate(linhas):
            s.append(ui.icone("flag", x + 24, cy + 2, 16, C["primaria"], 2, f"decisao-{k + 1}-icone"))
            s.append(ui.txt(x + 50, cy + 15, "\n".join(l), 15, 500, C["texto"], lh=1.6, id=f"decisao-{k + 1}"))
            cy += 24 * len(l) + 16
        p.append(ui.grupo("decisoes", *s))
        y += dh + 72 + 20
    else:
        hs = [ui.decisao_h(iw, d) for d, _ in DECISOES]
        s, cy = secao_card(x, y, cw, "Decisões", "flag", sum(hs) + 10 * (len(hs) - 1), "decisoes")
        for k, (d, o) in enumerate(DECISOES):
            s.append(ui.item_decisao(x + 24, cy, iw, d, o, id=f"decisao-{k + 1}"))
            cy += hs[k] + 10
        p.append(ui.grupo("decisoes", *s))
        y += sum(hs) + 10 * (len(hs) - 1) + 72 + 20
    # tarefas (somente leitura)
    nomes = {"BR": "Bruno", "CA": "Carla", "AN": "Ana"}
    if mob:
        linhas = [ui.quebrar(t, 15, iw - 32) for t, *_ in TAREFAS]
        th = sum(24 * len(l) + 40 for l in linhas)
        s, cy = secao_card(x, y, cw, "Tarefas", "tarefas", th, "tarefas")
        for k, (t, r, pz, c) in enumerate(TAREFAS):
            l = linhas[k]
            s.append(ui.checkbox(x + 24, cy, None, False, id=f"tarefa-{k + 1}-check"))
            s.append(ui.txt(x + 56, cy + 15, "\n".join(l), 15, 500, C["texto"], lh=1.6, id=f"tarefa-{k + 1}"))
            meta = nomes[r] + (f" · até {pz}" if pz else "")
            s.append(ui.txt(x + 56, cy + 15 + 24 * len(l), meta, 13, 600, ui.FALANTES[c], id=f"tarefa-{k + 1}-meta"))
            cy += 24 * len(l) + 40
    else:
        th = 56 * len(TAREFAS) + 10 * (len(TAREFAS) - 1)
        s, cy = secao_card(x, y, cw, "Tarefas", "tarefas", th, "tarefas")
        for k, (t, r, pz, c) in enumerate(TAREFAS):
            s.append(ui.item_tarefa(x + 24, cy, iw, t, r, pz, False, c, id=f"tarefa-{k + 1}"))
            cy += 66
    p.append(ui.grupo("tarefas", *s))
    y += th + 72 + 20
    # transcrição
    if transcricao:
        hs = [ui.turno_h(iw, f[3]) for f in FALAS]
        s, cy = secao_card(x, y, cw, "Transcrição", "balao", sum(hs) + 8, "transcricao")
        for k, (n, c, t, f) in enumerate(FALAS):
            s.append(ui.turno_transcricao(x + 24, cy, iw, n, c, t, f, id=f"turno-{k + 1}"))
            cy += hs[k]
        p.append(ui.grupo("transcricao", *s))
        y += sum(hs) + 8 + 72 + 20
    else:
        t = "Quem compartilhou incluiu só o resumo, as decisões e as tarefas. A transcrição não faz parte deste link."
        ls = ui.quebrar(t, 14, cw - 80)
        h = 58 + 21 * len(ls)
        p.append(ui.grupo("sem-transcricao", ui.retangulo(x, y, cw, h, 20, C["neutro_bg"], C["borda"], 1.5, dash="6 5", id="sem-transcricao-fundo"),
                          ui.icone("cadeado", x + 22, y + 22, 20, C["texto_sec"], 2, "sem-transcricao-icone"),
                          ui.txt(x + 54, y + 37, "Transcrição não incluída", 15, 700, C["texto"], id="sem-transcricao-titulo"),
                          ui.txt(x + 54, y + 60, "\n".join(ls), 14, 400, C["texto_sec"], lh=1.5, id="sem-transcricao-texto")))
        y += h + 20
    # rodapé: validade e CTA discreto
    y += 12
    p.append(ui.txt(x, y + 14, "Este link vale até 31 de dezembro de 2026.", 13, 400, C["texto_mudo"], id="validade"))
    y += 40
    p.append(ui.divisor(x, y, cw, "rodape-divisor"))
    y += 28
    p.append(v2.simbolo(x, y, 24, C["primaria"], "rodape-simbolo"))
    lt = "Feito com Ouvira: transcrição e resumo de reuniões em português."
    lsr = ui.quebrar(lt, 14, cw - 36 - (0 if mob else 200))
    p.append(ui.txt(x + 34, y + 17, "\n".join(lsr), 14, 400, C["texto_sec"], lh=1.5, id="rodape-texto"))
    ct = "Entrar na lista de espera"
    if mob:
        y += 21 * len(lsr) + 14
        p.append(ui.txt(x + 34, y + 10, ct + " →", 14, 700, C["primaria_escura"], id="rodape-cta"))
    else:
        p.append(ui.txt(x + cw, y + 17, ct + " →", 14, 700, C["primaria_escura"], "end", id="rodape-cta"))
    y += 52
    nome = f"0{2 if not transcricao else 1}-publica-{'sem' if not transcricao else 'com'}-transcricao-{'b-390' if mob else 'a-1440'}.svg"
    salvar(nome, max(MH if mob else H, y + 24), p, larg)


def estado_publico(nome, mob, icone, tom, titulo, texto, botao=None, nota=None, suporte=False):
    """Telas de erro da página pública: mesmo cabeçalho, card central, CTA discreto no rodapé."""
    ui.reiniciar_ids()
    larg = MW if mob else W
    cw = MW - 32 if mob else 520
    x = 16 if mob else (larg - cw) / 2
    col = Col(x + 32, 0, cw - 64, "e")
    col.esp(40)
    col.icone_estado(icone, tom)
    col.titulo(titulo, 24 if mob else 28)
    col.texto(texto)
    if botao:
        col.esp(12)
        col.botao(botao, "secundario")
    if nota:
        col.esp(4)
        col.texto(nota, 13, C["texto_mudo"])
    if suporte:
        col.esp(4)
        col.suporte()
    col.esp(28)
    ch = col.y
    top = 120 if mob else max(120, (H - ch) / 2 - 20)
    p = [nav(larg, mob), ui.grupo("cartao", ui.card(x, 0, cw, ch, 28, "m", id="cartao-fundo"), *col.p, transform=f"translate(0 {round(top)})")]
    y = top + ch + 40
    ls = ui.quebrar("Ouvira transcreve e resume reuniões em português.", 14, cw)
    p.append(ui.txt(larg / 2, y, "\n".join(ls), 14, 400, C["texto_sec"], "middle", lh=1.5, id="rodape-texto"))
    y += 21 * len(ls) + 8
    p.append(ui.txt(larg / 2, y, "Conheça o Ouvira →", 14, 700, C["primaria_escura"], "middle", id="rodape-cta"))
    salvar(f"{nome}-{'b-390' if mob else 'a-1440'}.svg", max(MH if mob else H, y + 60), p, larg)


def carregando(mob):
    ui.reiniciar_ids()
    larg = MW if mob else W
    cw = larg - 32 if mob else 800
    x = 16 if mob else (larg - cw) / 2
    p = [nav(larg, mob)]
    y = 104 if mob else 120
    sk = C["neutro_bg"]
    p += [ui.retangulo(x, y, 180, 26, 13, sk, id="sk-selo"), ui.retangulo(x, y + 60, cw * 0.7, 34, 10, sk, id="sk-titulo"),
          ui.retangulo(x, y + 112, cw * 0.5, 14, 7, sk, id="sk-meta")]
    for k in range(3):
        p.append(ui.retangulo(x + k * 96, y + 142, 84, 28, 14, sk, id=f"sk-falante-{k + 1}"))
    y += 202
    for k, hh in enumerate((180, 150, 210)):
        p.append(ui.card(x, y, cw, hh, 20, None, id=f"sk-card-{k + 1}"))
        p.append(ui.retangulo(x + 24, y + 26, 140, 16, 8, sk, id=f"sk-card-{k + 1}-t"))
        for j in range(3):
            p.append(ui.retangulo(x + 24, y + 64 + j * 26, (cw - 48) * (0.95 - j * 0.15), 12, 6, sk, id=f"sk-card-{k + 1}-l{j + 1}"))
        y += hh + 20
    p.append(ui.txt(larg / 2, y + 20, "Carregando o resumo…", 14, 500, C["texto_mudo"], "middle", id="carregando-texto"))
    salvar(f"06-carregando-{'b-390' if mob else 'a-1440'}.svg", max(MH if mob else H, y + 60), p, larg)


# ---------------------------------------------------------------- ShareModal no app
VALIDADES = ("1 dia", "7 dias", "30 dias", "Sem validade")


def modal_share(x, y, w, estado, pre="sh"):
    """estado: criar | ativo | copiado | gerando | processando | erro | revogado."""
    col = Col(x + 28, y, w - 56, pre)
    col.esp(28)
    col.p.append(ui.txt(col.x, col.y + 22, "Compartilhar reunião", 22, 800, C["texto"], ls=-0.6, id=col.id("titulo")))
    col.p.append(ui.icone("x", col.x + col.w - 22, col.y + 4, 22, C["texto_mudo"], 2, col.id("fechar")))
    col.esp(38)
    col.texto("Planejamento do Projeto X · quem tiver o link vê sem precisar de conta.", 14, centro=False)
    col.esp(8)
    tem_link = estado in ("ativo", "copiado")
    if estado == "processando":
        col.aviso("A reunião ainda está sendo processada. Quando ela ficar pronta, você pode gerar o link.", "aviso", "Ainda não dá para compartilhar")
    if tem_link:
        col.p.append(ui.txt(col.x, col.y + 14, "Link ativo", 14, 700, C["texto"], id=col.id("link-rotulo")))
        col.esp(24)
        rot = "Copiado" if estado == "copiado" else "Copiar"
        bw = ui.botao_larg(rot, "md", "check" if estado == "copiado" else "link")
        lw = col.w - bw - 10
        i = col.id("link")
        url = "ouvira.app/c/#Zx3kP9…" if col.w < 400 else "ouvira.app/c/#Zx3kP9mQ2vL8tR…"
        col.p.append(ui.grupo(i, ui.retangulo(col.x, col.y, lw, 44, 12, C["fundo"], C["borda"], 1.5, id=i + "-campo"),
                              ui.txt(col.x + 14, col.y + 28, url, 14, 500, C["texto"], id=i + "-texto"),
                              ui.botao(col.x + col.w - bw, col.y + 2, rot, "primario", "md", "check" if estado == "copiado" else "link", id=i + "-copiar")))
        col.esp(56)
        col.p.append(ui.txt(col.x, col.y + 12, "Expira em 9 de dezembro · sem a transcrição", 13, 600, C["texto_sec"], id=col.id("link-meta")))
        col.esp(30)
        col.p.append(ui.divisor(col.x, col.y, col.w, col.id("divisor")))
        col.esp(20)
        col.p.append(ui.txt(col.x, col.y + 14, "Gerar outro link", 14, 700, C["texto"], id=col.id("novo-rotulo")))
        col.esp(28)
    dis = estado == "processando"
    i = col.id("transcricao")
    tw = col.w - 60
    ls = ui.quebrar("Desligado, o link mostra só o resumo, as decisões e as tarefas.", 13, tw)
    col.p.append(ui.grupo(i, ui.txt(col.x, col.y + 14, "Incluir transcrição", 15, 700, C["desabilitado_txt"] if dis else C["texto"], id=i + "-titulo"),
                          ui.txt(col.x, col.y + 34, "\n".join(ls), 13, 400, C["texto_sec"], lh=1.5, id=i + "-texto"),
                          ui.toggle(col.x + col.w - 44, col.y + 2, False, None, dis, id=i + "-toggle")))
    col.esp(34 + 19.5 * len(ls) + 12)
    col.p.append(ui.txt(col.x, col.y + 14, "O link vale por", 15, 700, C["desabilitado_txt"] if dis else C["texto"], id=col.id("validade-rotulo")))
    col.esp(26)
    cx, cy0 = col.x, col.y
    for k, v in enumerate(VALIDADES):
        cwv = ui.chip_larg(v)
        if cx + cwv > col.x + col.w:
            cx, col.y = col.x, col.y + 40
        col.p.append(ui.chip(cx, col.y, v, k == 1 and not dis, id=col.id(f"validade-{k + 1}")))
        cx += cwv + 8
    col.esp(46)
    if tem_link:
        col.aviso("Gerar um link novo desativa o atual: quem tiver o link antigo não consegue mais abrir.", "aviso")
    if estado == "erro":
        col.aviso("Não foi possível gerar o link agora. Tente de novo em instantes. Código para o suporte: req-0042", "erro")
    if estado == "revogado":
        col.aviso("Link revogado. Quem abrir o endereço antigo vê “Link indisponível”.", "ok")
    if not tem_link and estado not in ("processando",):
        col.texto("O áudio nunca é compartilhado: só o texto vai no link.", 13, C["texto_mudo"], False)
        col.esp(6)
    col.esp(6)
    if tem_link:
        rw = ui.botao_larg("Revogar link", "md")
        i = col.id("revogar")
        col.p.append(ui.grupo(i, ui.retangulo(col.x, col.y, rw, 40, 20, "#FFFFFF", "#F2B8B8", 1.5, id=i + "-fundo"),
                              ui.txt(col.x + rw / 2, col.y + 25, "Revogar link", 15, 600, C["erro"], "middle", id=i + "-texto")))
        gw = ui.botao_larg("Gerar link novo", "md")
        col.p.append(ui.botao(col.x + col.w - gw, col.y, "Gerar link novo", "secundario", "md", id=col.id("gerar-novo")))
        col.esp(40)
    else:
        rot = {"gerando": "Gerando link…", "erro": "Tentar de novo"}.get(estado, "Gerar link")
        col.p.append(ui.botao(col.x, col.y, rot, "primario", "lg", None if estado == "gerando" else "link", "desabilitado" if dis else "normal", w=col.w, id=col.id("gerar")))
        if estado == "gerando":
            col.p.append(ui.circulo(col.cx - ui.larg_texto(rot, 16, 600) / 2 - 18, col.y + 24, 7, "none", "#FFFFFF", 2.2, op=0.9, id=col.id("spinner")))
        col.esp(48)
    col.esp(28)
    h = col.y - y
    return ui.grupo(f"{pre}-modal", ui.sombra(x, y, w, h, 28, "g", f"{pre}-modal-sombra"), ui.retangulo(x, y, w, h, 28, "#FFFFFF", id=f"{pre}-modal-fundo"), *col.p), h


def app_fundo(h):
    """Tela da reunião com o botão Compartilhar ativo (sem o selo Em breve)."""
    p = beta.app_reuniao_fundo(h)
    bw = ui.botao_larg("Compartilhar", "md", "compartilhar")
    p.append(ui.botao(W - 32 - bw, 44, "Compartilhar", "primario", "md", "compartilhar", id="botao-compartilhar"))
    return p


def mob_fundo():
    return [v2.mobile_status(), ui.txt(16, 128, "Planejamento do Projeto X", 22, 800, C["texto"], ls=-0.6, id="titulo-reuniao"),
            ui.botao(MW - 16 - ui.botao_larg("Compartilhar", "sm", "compartilhar"), 46, "Compartilhar", "primario", "sm", "compartilhar", id="botao-compartilhar"),
            v2.mobile_nav(0, 0), ui.scrim(0, 0, MW, MH, "scrim")]


def tela_modal(nome, estado):
    ui.reiniciar_ids()
    p = app_fundo(H) + [ui.scrim(0, 0, W, H, "scrim")]
    m, h = modal_share(W / 2 - 270, 0, 540, estado)
    p.append(ui.grupo("modal", m, transform=f"translate(0 {round((H - h) / 2)})"))
    salvar(f"{nome}-a-1440.svg", H, p)
    ui.reiniciar_ids()
    m, h = modal_share(0, 0, MW, estado, "shm")
    hh = max(MH, h + 80)
    p = mob_fundo() + [ui.grupo("folha", m, transform=f"translate(0 {hh - h + 28})")]
    salvar(f"{nome}-b-390.svg", hh, p, MW)


def tela_modal_estados():
    ui.reiniciar_ids()
    p = [ui.txt(60, 70, "ShareModal: estados", 28, 800, C["texto"], ls=-0.8, id="titulo-estados")]
    hs = []
    for k, (e, rot) in enumerate((("gerando", "GERANDO"), ("copiado", "COPIADO"), ("erro", "ERRO (req id)"))):
        x = 60 + k * 460
        p.append(ui.txt(x, 124, rot, 13, 700, C["texto_sec"], ls=1.2, id=f"estado-{e}-rotulo"))
        m, h = modal_share(x, 144, 420, e, f"sh{k}")
        p.append(m)
        hs.append(h)
    nota, nh = v2.nota(60, 144 + max(hs) + 40, 1320, "CONTRATO E FLAG",
                       ["GET /share ao abrir: 200 mostra o link ativo; 404 (sem link ou expirado) mostra o formulário. POST gera token novo; DELETE revoga.",
                        "Padrões: transcrição desligada, validade 7 dias. “Sem validade” manda expiresInDays: null. 409 = reunião não está pronta.",
                        "NEXT_PUBLIC_FEATURE_SHARE ligado por padrão (a API tem as rotas desde o PR #18); =false volta o selo Em breve."], "nota-contrato")
    p.append(nota)
    salvar("09-modal-estados-a-1440.svg", 144 + max(hs) + 40 + nh + 60, p)
    ui.reiniciar_ids()
    m, h = modal_share(0, 0, MW, "revogado", "shm")
    hh = max(MH, h + 80)
    p = mob_fundo() + [ui.grupo("folha", m, transform=f"translate(0 {hh - h + 28})")]
    salvar("09-modal-estados-b-390.svg", hh, p, MW)


if __name__ == "__main__":
    for f in os.listdir(AQUI):
        if f.endswith(".svg"):
            os.remove(os.path.join(AQUI, f))
    for mob in (False, True):
        pagina(mob, True)
        pagina(mob, False)
        estado_publico("03-link-expirado", mob, "relogio", "aviso", "Este link expirou",
                       "Quem compartilhou definiu uma validade para ele. Peça um link novo para a pessoa que enviou.")
        estado_publico("04-link-indisponivel", mob, "link", "info", "Link indisponível",
                       "Este link não existe ou não está mais ativo. Confira se copiou o endereço inteiro ou peça um link novo para quem enviou.",
                       suporte=True)
        estado_publico("05-muitas-tentativas", mob, "alerta", "aviso", "Muitas tentativas",
                       "Este endereço foi aberto muitas vezes em pouco tempo. Espere um minuto e tente de novo.",
                       "Tentar de novo", suporte=True)
        carregando(mob)
    tela_modal("07-modal-gerar", "criar")
    tela_modal("08-modal-link-ativo", "ativo")
    tela_modal_estados()
    tela_modal("10-modal-processando", "processando")
