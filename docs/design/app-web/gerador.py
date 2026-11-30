"""Gera as telas do app web da Ouvira (página "04 · App web"), desktop 1440 px.

Uso: python3 -I docs/design/app-web/gerador.py
Saída: SVGs em docs/design/app-web/
"""
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.normpath(os.path.join(AQUI, "..", "componentes")))
import ui  # noqa: E402

C = ui.COR
W = 1440
SB = 272          # largura do menu lateral
CX = SB + 32      # início do conteúdo
CW = W - CX - 32  # largura do conteúdo (1104)
LOGIN = "Davi Matos"


def salvar(nome, H, partes):
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}">\n'
           f'<defs>{ui.defs()}</defs>\n'
           f'<rect id="fundo-pagina" x="0" y="0" width="{W}" height="{H}" fill="{C["fundo"]}"/>\n'
           + "\n".join(partes) + "\n</svg>\n")
    with open(os.path.join(AQUI, nome), "w", encoding="utf-8") as f:
        f.write(svg)
    print(nome, W, H, round(len(svg) / 1024), "KB")


# ------------------------------------------------------------ peças compartilhadas
def menu(H, ativo, uso=(3.33, 10, "3 h 20 de 10 h", 33), tarefas=5):
    itens = [("Reuniões", "lista"), ("Tarefas", "tarefas"), ("Perguntar", "balao"), ("Conta", "usuario")]
    p = [ui.retangulo(0, 0, SB, H, 0, "#FFFFFF", id="menu-lateral-fundo"),
         f'<rect id="menu-lateral-divisor" x="{SB - 1}" y="0" width="1" height="{H}" fill="{C["borda"]}"/>',
         ui.imagem(20, 18, 36, 36, "icon-48.png", "menu-logo"),
         ui.txt(66, 44, "Ouvira", 22, 800, C["texto"], ls=-0.6, id="menu-nome")]
    iy = 88
    for i, (rot, ic) in enumerate(itens):
        on = i == ativo
        if on:
            p.append(ui.retangulo(12, iy, SB - 24, 44, 12, C["primaria_suave"], id=f"menu-item-{i + 1}-ativo"))
        cor = C["primaria_escura"] if on else C["texto_sec"]
        p.append(ui.icone(ic, 28, iy + 12, 20, cor, 1.9, f"menu-item-{i + 1}-icone"))
        p.append(ui.txt(60, iy + 28, rot, 15, 600 if on else 500, cor, id=f"menu-item-{i + 1}-texto"))
        if rot == "Tarefas" and tarefas:
            p.append(ui.retangulo(SB - 56, iy + 12, 28, 20, 10, C["primaria_suave"] if not on else "#FFFFFF", id="menu-contagem-tarefas"))
            p.append(ui.txt(SB - 42, iy + 26.5, str(tarefas), 12, 700, C["primaria_escura"], "middle", id="menu-contagem-tarefas-n"))
        iy += 50
    # uso do mês
    cy = H - 84 - 16 - 96
    p.append(ui.retangulo(16, cy, SB - 32, 96, 16, C["fundo"], C["borda"], 1.5, id="menu-uso-fundo"))
    p.append(ui.txt(32, cy + 28, "Uso do mês", 12, 700, C["texto_sec"], ls=0.6, id="menu-uso-rotulo"))
    p.append(ui.txt(32, cy + 52, uso[2], 16, 700, C["texto"], id="menu-uso-valor"))
    p.append(ui.barra_progresso(32, cy + 66, SB - 64, uso[3], None, id="menu-uso-barra"))
    p.append(ui.divisor(20, H - 84, SB - 40, "menu-divisor-usuario"))
    p.append(ui.avatar(20, H - 62, 40, "DM", 0, "menu-avatar"))
    p.append(ui.txt(70, H - 46, LOGIN, 14, 600, C["texto"], id="menu-usuario"))
    p.append(ui.txt(70, H - 28, "davi@exemplo.com", 12, 400, C["texto_sec"], id="menu-email"))
    p.append(ui.icone("sair", SB - 40, H - 52, 20, C["texto_mudo"], 1.9, "menu-sair"))
    return ui.grupo("menu-lateral", *p)


def topo(titulo, busca=True, acao=None, icone_acao=None, migalha=None):
    x = SB
    w = W - SB
    p = [ui.retangulo(x, 0, w, 64, 0, C["fundo"], id="barra-topo-fundo"),
         f'<rect id="barra-topo-divisor" x="{x}" y="63" width="{w}" height="1" fill="{C["borda"]}"/>']
    if migalha:
        p.append(ui.grupo("barra-topo-voltar-seta", ui.icone("chevron", x + 24, 22, 20, C["texto_sec"], 2, "barra-topo-voltar-seta-icone"), transform=f"translate({2 * (x + 34)} 0) scale(-1 1)"))
        p.append(ui.txt(x + 52, 38, migalha, 15, 600, C["texto_sec"], id="barra-topo-voltar"))
    else:
        p.append(ui.txt(x + 32, 40, titulo, 20, 800, C["texto"], ls=-0.4, id="barra-topo-titulo"))
    ax = W - 32 - 36
    p.append(ui.avatar(ax, 14, 36, "DM", 0, "barra-topo-avatar"))
    cx = ax - 16
    if acao:
        bw = ui.botao_larg(acao, "md", icone_acao)
        cx -= bw
        p.append(ui.botao(cx, 12, acao, "primario", "md", icone_acao, id="barra-topo-acao"))
        cx -= 16
    if busca:
        p.append(ui.busca(cx - 320, 12, 320, busca if isinstance(busca, str) else "Buscar nas reuniões", id="barra-topo-busca"))
    return ui.grupo("barra-topo", *p)


def titulo_secao(x, y, s, n=None, id=None):
    out = [ui.txt(x, y, s, 18, 700, C["texto"], ls=-0.2, id=id)]
    if n is not None:
        tx = x + ui.larg_texto(s, 18, 700) + 10
        out.append(ui.retangulo(tx, y - 16, 26, 22, 11, C["neutro_bg"], id=(id or "t") + "-contagem-fundo"))
        out.append(ui.txt(tx + 13, y - 0.5, str(n), 12, 700, C["texto_sec"], "middle", id=(id or "t") + "-contagem"))
    return "".join(out)


def rotulo_grupo(x, y, s, id=None):
    return ui.txt(x, y, s, 12, 700, C["texto_sec"], ls=1.0, id=id)


def google_g(x, y, s=20):
    k = s / 24
    return (f'<g id="logo-google" transform="translate({x} {y}) scale({round(k, 4)})">'
            '<path d="M22.56 12.25c0-.78-.07-1.53-.2-2.25H12v4.26h5.92c-.26 1.37-1.04 2.53-2.21 3.31v2.77h3.57c2.08-1.92 3.28-4.74 3.28-8.09z" fill="#4285F4"/>'
            '<path d="M12 23c2.97 0 5.46-.98 7.28-2.66l-3.57-2.77c-.98.66-2.23 1.06-3.71 1.06-2.86 0-5.29-1.93-6.16-4.53H2.18v2.84C3.99 20.53 7.7 23 12 23z" fill="#34A853"/>'
            '<path d="M5.84 14.09c-.22-.66-.35-1.36-.35-2.09s.13-1.43.35-2.09V7.07H2.18C1.43 8.55 1 10.22 1 12s.43 3.45 1.18 4.93l3.66-2.84z" fill="#FBBC05"/>'
            '<path d="M12 5.38c1.62 0 3.06.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.18 7.07l3.66 2.84c.87-2.6 3.3-4.53 6.16-4.53z" fill="#EA4335"/></g>')


# ------------------------------------------------------------ 01 entrar
def tela_entrar():
    ui.reiniciar_ids()
    H = 900
    p = []
    # painel da marca (esquerda)
    p.append(ui.retangulo(0, 0, 720, H, 0, C["primaria_suave"], id="painel-marca-fundo"))
    p.append(ui.circulo(360, 360, 300, "url(#gHalo)", id="painel-marca-halo"))
    p.append(ui.mascote(275, 182, 170, "guara", pose="sentado"))
    p.append(ui.txt(360, 520, "Suas reuniões,\nresumidas.", 44, 800, C["texto"], "middle", lh=1.15, ls=-1.2, id="frase"))
    p.append(ui.txt(360, 622, "Transcrição em português, quem falou o quê,\ndecisões e tarefas. Sem ninguém tomando nota.", 17, 400, C["texto_sec"], "middle", lh=1.5, id="frase-apoio"))
    # benefícios
    bx, by = 150, 724
    for i, t in enumerate(("Separa cada falante", "Resume e lista tarefas", "Responde sobre o histórico")):
        w = round(40 + ui.larg_texto(t, 13, 600))
        p.append(ui.retangulo(bx, by, w, 32, 16, "#FFFFFF", C["primaria_borda"], 1.5, id=f"beneficio-{i + 1}-fundo"))
        p.append(ui.icone("check", bx + 12, by + 8, 16, C["primaria"], 2.4, f"beneficio-{i + 1}-icone"))
        p.append(ui.txt(bx + 34, by + 21, t, 13, 600, C["primaria_escura"], id=f"beneficio-{i + 1}-texto"))
        bx += w + 8
        if i == 1:
            pass
    # cartão de login (direita)
    cx0, cw, cy0, ch = 800, 540, 110, 680
    p.append(ui.card(cx0, cy0, cw, ch, 28, "m", id="cartao-entrar"))
    mx = cx0 + cw / 2
    p.append(ui.imagem(mx - 28, cy0 + 44, 56, 56, "icon-128.png", "logo"))
    p.append(ui.txt(mx, cy0 + 142, "Entrar na Ouvira", 28, 800, C["texto"], "middle", ls=-0.6, id="titulo-entrar"))
    p.append(ui.txt(mx, cy0 + 174, "Sem senha: entre com Google ou com um código no seu e-mail.", 15, 400, C["texto_sec"], "middle", id="subtitulo-entrar"))
    bw, bx0, byy = 420, mx - 210, cy0 + 214
    p.append(ui.botao(bx0, byy, "Entrar com Google", "secundario", "lg", None, w=bw, id="botao-google"))
    tw = ui.larg_texto("Entrar com Google", 16, 600)
    p.append(google_g(round(mx - tw / 2 - 32, 1), byy + 14, 20))
    p.append(ui.divisor(cx0 + 60, cy0 + 296, 190, "divisor-ou-esq"))
    p.append(ui.txt(mx, cy0 + 301, "ou", 13, 500, C["texto_mudo"], "middle", id="divisor-ou"))
    p.append(ui.divisor(cx0 + cw - 250, cy0 + 296, 190, "divisor-ou-dir"))
    p.append(ui.campo(bx0, cy0 + 318, bw, "E-mail", "voce@empresa.com", id="campo-email"))
    p.append(ui.botao(bx0, cy0 + 396, "Receber código", "primario", "lg", None, w=bw, id="botao-codigo"))
    p.append(ui.divisor(cx0 + 60, cy0 + 480, cw - 120, "divisor-lgpd"))
    # nota LGPD
    p.append(ui.retangulo(cx0 + 40, cy0 + 508, cw - 80, 132, 16, C["fundo"], C["borda"], 1.5, id="nota-lgpd-fundo"))
    p.append(ui.icone("cadeado", cx0 + 60, cy0 + 530, 20, C["primaria"], 1.9, "nota-lgpd-icone"))
    p.append(ui.txt(cx0 + 92, cy0 + 546, "Seus dados, sob seu controle (LGPD)", 14, 700, C["texto"], id="nota-lgpd-titulo"))
    p.append(ui.txt(cx0 + 60, cy0 + 574,
                    "\n".join(ui.quebrar("O áudio é apagado assim que o processamento termina. Transcrições e resumos ficam só no seu perfil, e você pode exportar ou excluir tudo quando quiser.", 13, cw - 120)),
                    13, 400, C["texto_sec"], lh=1.5, id="nota-lgpd-texto"))
    p.append(ui.txt(mx, cy0 + ch + 36, "Ao entrar, você concorda com os Termos de Uso e a Política de Privacidade.", 13, 400, C["texto_sec"], "middle", id="termos"))
    salvar("01-entrar.svg", H, p)


def tela_codigo():
    ui.reiniciar_ids()
    H = 900
    p = []
    p.append(ui.retangulo(0, 0, 720, H, 0, C["primaria_suave"], id="painel-marca-fundo"))
    p.append(ui.circulo(360, 360, 300, "url(#gHalo)", id="painel-marca-halo"))
    p.append(ui.mascote(275, 182, 170, "guara", pose="sentado"))
    p.append(ui.txt(360, 520, "Suas reuniões,\nresumidas.", 44, 800, C["texto"], "middle", lh=1.15, ls=-1.2, id="frase"))
    p.append(ui.txt(360, 622, "Transcrição em português, quem falou o quê,\ndecisões e tarefas. Sem ninguém tomando nota.", 17, 400, C["texto_sec"], "middle", lh=1.5, id="frase-apoio"))
    cx0, cw, cy0, ch = 800, 540, 190, 520
    p.append(ui.card(cx0, cy0, cw, ch, 28, "m", id="cartao-codigo"))
    mx = cx0 + cw / 2
    p.append(ui.imagem(mx - 28, cy0 + 44, 56, 56, "icon-128.png", "logo"))
    p.append(ui.txt(mx, cy0 + 142, "Digite o código", 28, 800, C["texto"], "middle", ls=-0.6, id="titulo-codigo"))
    p.append(ui.txt(mx, cy0 + 174, "Enviamos um código de 6 dígitos para", 15, 400, C["texto_sec"], "middle", id="subtitulo-codigo"))
    p.append(ui.txt(mx, cy0 + 196, "ana@empresa.com", 15, 700, C["texto"], "middle", id="email-codigo"))
    bx0 = mx - (6 * 56 + 5 * 12) / 2
    for i in range(6):
        x = bx0 + i * 68
        foco = i == 3
        p.append(ui.retangulo(x, cy0 + 230, 56, 68, 14, "#FFFFFF", C["primaria"] if foco else C["borda"], 2 if foco else 1.5, id=f"codigo-caixa-{i + 1}"))
        if i < 3:
            p.append(ui.txt(x + 28, cy0 + 274, "482"[i], 28, 700, C["texto"], "middle", id=f"codigo-digito-{i + 1}"))
    p.append(ui.botao(mx - 210, cy0 + 330, "Entrar", "primario", "lg", None, w=420, id="botao-entrar-codigo"))
    p.append(ui.txt(mx, cy0 + 410, "Reenviar em 0:42", 14, 500, C["texto_sec"], "middle", id="reenviar"))
    p.append(ui.botao(mx - 100, cy0 + 432, "Trocar e-mail", "fantasma", "md", None, w=200, id="botao-trocar-email"))
    p.append(ui.txt(mx, cy0 + ch + 36, "O código vale por 10 minutos. Confira também a caixa de spam.", 13, 400, C["texto_sec"], "middle", id="nota-codigo"))
    salvar("01b-codigo.svg", H, p)


# ------------------------------------------------------------ 02 reuniões
REUNIOES = [
    ("Daily · Time de Produto", "Hoje, 09:30 · 18 min · 4 falantes", "processando", (0, 1, 2, 3), False),
    ("Reunião com cliente · Marlin", "Ontem, 16:00 · 52 min · 3 falantes", "fila", (0, 1, 4), False),
    ("Planejamento do Projeto X", "Ter, 24 nov · 1 h 12 min · 3 falantes", "pronta", (0, 1, 2), True),
    ("1:1 com a Maria", "Sex, 20 nov · 34 min · 2 falantes", "pronta", (0, 1), False),
    ("Entrevista · Dev Backend", "Qui, 19 nov · 48 min · 2 falantes", "pronta", (0, 5), False),
    ("Retro da sprint 12", "Qua, 18 nov · 1 h 05 min · 5 falantes", "pronta", (0, 1, 2, 3, 4), False),
]


def lista_reunioes(y0):
    p = []
    p.append(ui.retangulo(CX, y0, CW, 48, 14, C["aviso_bg"], "#F3D9A4", 1.5, id="aviso-fila-fundo"))
    p.append(ui.icone("relogio", CX + 18, y0 + 14, 20, C["aviso"], 2, "aviso-fila-icone"))
    p.append(ui.txt(CX + 50, y0 + 30, "1 reunião na fila: a cota gratuita de transcrição de hoje acabou. Ela será processada amanhã cedo.", 14, 600, "#78350F", id="aviso-fila-texto"))
    p.append(ui.txt(CX + CW - 18, y0 + 30, "Entender a cota", 14, 600, C["primaria_escura"], "end", id="aviso-fila-link", deco="underline"))
    fy = y0 + 64
    x = CX
    for i, (t, sel) in enumerate((("Todas · 24", True), ("Prontas · 21", False), ("Processando · 1", False), ("Na fila · 1", False))):
        p.append(ui.chip(x, fy, t, sel, id=f"filtro-{i + 1}"))
        x += ui.chip_larg(t) + 8
    p.append(ui.txt(CX + CW - 20, fy + 21, "Mais recentes", 14, 600, C["texto_sec"], "end", id="ordenar-texto"))
    p.append(ui.icone("chevron_baixo", CX + CW - 18, fy + 7, 18, C["texto_sec"], 2, "ordenar-seta"))
    p.append(rotulo_grupo(CX, fy + 66, "RECENTES", "lista-rotulo"))
    ly = fy + 80
    itens = []
    for i, (t, m, s, f, h) in enumerate(REUNIOES):
        itens.append(ui.item_reuniao(CX, ly + i * 88, CW, t, m, s, f, h, id=f"item-reuniao-{i + 1}"))
    p.append(ui.grupo("lista-reunioes", *itens))
    return p, ly + len(REUNIOES) * 88


def tela_reunioes():
    ui.reiniciar_ids()
    H = 900
    corpo, _ = lista_reunioes(88)
    salvar("02-reunioes.svg", H, [menu(H, 0), topo("Minhas reuniões", True, "Enviar áudio", "upload")] + corpo)


def tela_vazio():
    ui.reiniciar_ids()
    H = 900
    p = [menu(H, 0, uso=(0, 10, "0 h de 10 h", 0), tarefas=0), topo("Minhas reuniões", True, "Enviar áudio", "upload")]
    p.append(ui.estado_vazio(CX, 100, CW, 560, "Nenhuma reunião ainda",
                             "Envie seu primeiro áudio e a Ouvira transcreve, separa quem falou e resume. O áudio é apagado depois.",
                             "Enviar seu primeiro áudio", "vazio", id="estado-vazio"))
    p.append(ui.txt(CX + CW / 2, 700, "Aceitamos MP3, WAV, M4A e MP4 · até 2 horas por reunião · 10 horas por mês grátis", 14, 400, C["texto_sec"], "middle", id="formatos"))
    salvar("02b-reunioes-vazio.svg", H, p)


# ------------------------------------------------------------ 03 enviar áudio
def tela_enviar():
    ui.reiniciar_ids()
    H = 900
    p = [menu(H, 0), topo("Minhas reuniões", True, "Enviar áudio", "upload")]
    corpo, _ = lista_reunioes(88)
    p += corpo
    p.append(ui.scrim(0, 0, W, H, "fundo-escurecido"))
    mw, mh = 720, 676
    mx, my = (W - mw) // 2, 100
    m = [ui.sombra(mx, my, mw, mh, 28, "g", "modal-sombra"),
         ui.retangulo(mx, my, mw, mh, 28, "#FFFFFF", C["borda"], 1.5, id="modal-fundo"),
         ui.txt(mx + 32, my + 56, "Enviar áudio", 24, 800, C["texto"], ls=-0.5, id="modal-titulo"),
         ui.txt(mx + 32, my + 82, "A Ouvira apaga o arquivo assim que terminar de processar.", 14, 400, C["texto_sec"], id="modal-subtitulo"),
         ui.icone("x", mx + mw - 52, my + 32, 20, C["texto_mudo"], 2, "modal-fechar")]
    # área de arrastar
    dy = my + 108
    m.append(ui.retangulo(mx + 32, dy, mw - 64, 112, 20, C["primaria_suave"], C["primaria_borda"], 2, dash="8 7", id="area-arrastar"))
    m.append(ui.circulo(mx + 32 + 48, dy + 56, 24, "#FFFFFF", C["primaria_borda"], 1.5, id="area-arrastar-icone-fundo"))
    m.append(ui.icone("upload", mx + 32 + 36, dy + 44, 24, C["primaria"], 1.9, "area-arrastar-icone"))
    m.append(ui.txt(mx + 32 + 90, dy + 50, "Arraste outro áudio para cá", 16, 700, C["texto"], id="area-arrastar-titulo"))
    m.append(ui.txt(mx + 32 + 90, dy + 74, "MP3, WAV, M4A ou MP4 · até 2 horas · 500 MB", 13, 400, C["texto_sec"], id="area-arrastar-sub"))
    m.append(ui.botao(mx + mw - 32 - 24 - ui.botao_larg("Escolher arquivo", "sm"), dy + 40, "Escolher arquivo", "secundario", "sm", id="botao-escolher"))
    # arquivo em progresso
    fy = dy + 132
    m.append(ui.retangulo(mx + 32, fy, mw - 64, 84, 18, "#FFFFFF", C["borda"], 1.5, id="arquivo-fundo"))
    m.append(ui.retangulo(mx + 50, fy + 18, 44, 44, 12, C["primaria_suave"], id="arquivo-icone-fundo"))
    m.append(ui.icone("microfone", mx + 61, fy + 29, 22, C["primaria"], 1.8, "arquivo-icone"))
    m.append(ui.txt(mx + 110, fy + 32, "planejamento-projeto-x.m4a", 15, 600, C["texto"], id="arquivo-nome"))
    m.append(ui.txt(mx + 110, fy + 52, "38 MB de 62 MB · 1 h 12 min", 13, 400, C["texto_sec"], id="arquivo-detalhe"))
    m.append(ui.barra_progresso(mx + 110, fy + 62, mw - 64 - 110 + 32 - 56, 61, None, id="arquivo-progresso"))
    m.append(ui.txt(mx + mw - 32 - 56, fy + 32, "61%", 14, 700, C["texto"], "end", id="arquivo-pct"))
    m.append(ui.icone("x", mx + mw - 32 - 36, fy + 18, 18, C["texto_mudo"], 2, "arquivo-remover"))
    # tipo
    ty = fy + 112
    m.append(ui.txt(mx + 32, ty, "Tipo de reunião", 13, 600, C["texto_sec"], id="tipo-rotulo"))
    x = mx + 32
    for i, (t, s) in enumerate((("Daily", False), ("1:1", False), ("Entrevista", False), ("Aula", False), ("Cliente", True))):
        m.append(ui.chip(x, ty + 12, t, s, id=f"tipo-{i + 1}"))
        x += ui.chip_larg(t) + 8
    m.append(ui.txt(mx + 32 + 440, ty + 33, "Ajusta o formato do resumo", 13, 400, C["texto_mudo"], id="tipo-dica"))
    # idioma + título
    iy = ty + 60
    m.append(ui.dropdown(mx + 32, iy, 220, "Idioma", "Português (Brasil)", id="campo-idioma"))
    m.append(ui.campo(mx + 32 + 220 + 16, iy, mw - 64 - 236, "Título (opcional)", "Ex.: Planejamento do Projeto X", id="campo-titulo"))
    # aviso de fila
    ay = iy + 84
    m.append(ui.retangulo(mx + 32, ay, mw - 64, 68, 16, C["aviso_bg"], "#F3D9A4", 1.5, id="aviso-fila-fundo-modal"))
    m.append(ui.circulo(mx + 32 + 34, ay + 34, 18, "#FFFFFF", id="aviso-fila-icone-fundo"))
    m.append(ui.icone("relogio", mx + 32 + 23, ay + 23, 22, C["aviso"], 2, "aviso-fila-icone-modal"))
    m.append(ui.txt(mx + 32 + 66, ay + 30, "Na fila — a cota de hoje acabou. Previsão: amanhã cedo.", 14, 700, "#78350F", id="aviso-fila-titulo"))
    m.append(ui.txt(mx + 32 + 66, ay + 50, "Pode fechar esta janela. Enviamos um e-mail quando estiver pronta.", 13, 400, "#92400E", id="aviso-fila-detalhe"))
    # botões
    by = my + mh - 32 - 40
    bw2 = ui.botao_larg("Enviar para a fila", "md")
    m.append(ui.botao(mx + mw - 32 - bw2, by, "Enviar para a fila", "primario", "md", id="botao-enviar"))
    m.append(ui.botao(mx + mw - 32 - bw2 - 12 - ui.botao_larg("Cancelar", "md"), by, "Cancelar", "secundario", "md", id="botao-cancelar"))
    p.append(ui.grupo("modal-enviar-audio", *m))
    salvar("03-enviar-audio.svg", H, p)


# ------------------------------------------------------------ 04 reunião
def cabecalho_reuniao(estado):
    p = [ui.txt(CX, 112, "Planejamento do Projeto X", 30, 800, C["texto"], ls=-0.8, id="reuniao-titulo"),
         ui.txt(CX, 140, "Terça, 24 de novembro de 2026 · 14:30 · 1 h 12 min · 3 falantes", 15, 400, C["texto_sec"], id="reuniao-data")]
    sx = CX + ui.larg_texto("Planejamento do Projeto X", 30, 800) + 16
    p.append(ui.status(sx, 90, estado, id="reuniao-status"))
    return p


def tela_reuniao():
    ui.reiniciar_ids()
    p = []
    p += cabecalho_reuniao("pronta")
    # player só com linha do tempo
    py = 164
    pl = [ui.card(CX, py, CW, 92, 20, "p", id="player-card"),
          ui.txt(CX + 24, py + 36, "12:40", 20, 800, C["texto"], ls=-0.3, id="player-tempo"),
          ui.txt(CX + 24, py + 58, "no resumo", 12, 500, C["texto_mudo"], id="player-tempo-sub")]
    tx0 = CX + 110
    tx1 = CX + CW - 24 - 290 - 90
    tw = tx1 - tx0
    ty = py + 50
    pl.append(f'<clipPath id="cLinhaTempo"><rect x="{tx0}" y="{ty}" width="{tw}" height="12" rx="6"/></clipPath>')
    pl.append(ui.retangulo(tx0, ty, tw, 12, 6, C["neutro_bg"], id="linha-tempo-trilho"))
    segs = [(0, .16, 0), (.16, .30, 1), (.30, .42, 2), (.42, .55, 0), (.55, .66, 1), (.66, .80, 2), (.80, .90, 0), (.90, 1, 1)]
    sg = "".join(f'<rect id="linha-tempo-fala-{i + 1}" x="{round(tx0 + a * tw, 1)}" y="{ty}" width="{round((b - a) * tw - 2, 1)}" height="12" fill="{ui.FALANTES[c]}" opacity="0.85"/>'
                 for i, (a, b, c) in enumerate(segs))
    pl.append(f'<g id="linha-tempo-falas" clip-path="url(#cLinhaTempo)">{sg}</g>')
    for i, f in enumerate((0.17, 0.62)):
        pl.append(ui.icone("flag", round(tx0 + f * tw - 7, 1), ty - 22, 14, C["primaria"], 2, f"linha-tempo-decisao-{i + 1}"))
    mxp = tx0 + 0.176 * tw
    pl.append(ui.retangulo(round(mxp - 1.5, 1), ty - 6, 3, 24, 1.5, C["texto"], id="linha-tempo-marcador"))
    pl.append(ui.circulo(round(mxp, 1), ty + 6, 8, "#FFFFFF", C["texto"], 3, id="linha-tempo-cabeca"))
    pl.append(ui.txt(tx1 + 14, ty + 11, "1:12:08", 13, 600, C["texto_sec"], id="player-duracao"))
    bw = round(40 + ui.larg_texto("Áudio apagado após o processamento", 13, 600))
    bx = CX + CW - 24 - bw
    pl.append(ui.retangulo(bx, py + 30, bw, 32, 16, C["neutro_bg"], C["borda"], 1.5, id="selo-audio-apagado-fundo"))
    pl.append(ui.icone("lixeira", bx + 12, py + 38, 16, C["texto_sec"], 2, "selo-audio-apagado-icone"))
    pl.append(ui.txt(bx + 34, py + 50, "Áudio apagado após o processamento", 13, 600, C["texto_sec"], id="selo-audio-apagado-texto"))
    p.append(ui.grupo("player-linha-do-tempo", *pl))
    # abas
    ay = 276
    p.append(ui.tabs(CX, ay, ["Resumo", "Transcrição", ("Tarefas", 4)], 0, "sublinhado", w=CW, id="abas"))
    top = ay + 64
    # coluna esquerda: transcrição
    lw, rx_, rw = 600, CX + 600 + 24, CW - 600 - 24
    turnos = [
        ("Davi Matos", 0, "00:00", "Bom dia, pessoal. Vamos revisar o prazo do Projeto X. Hoje a entrega está marcada para 12 de dezembro.", False),
        ("SPEAKER_02", 1, "00:21", "Eu acho difícil. A integração com o sistema do cliente ainda depende da homologação, que só sai na semana que vem.", False),
        ("Carlos Lima", 2, "00:48", "Se a homologação atrasar, a gente empurra para 26 de dezembro e congela o escopo até o dia 5.", False),
        ("Davi Matos", 0, "01:12", "Fechado. Então a decisão é mover a entrega para 26 de dezembro. Você confirma com o cliente?", True),
        ("SPEAKER_02", 1, "01:30", "Confirmo ainda hoje. Mando o e-mail até o fim da tarde e aviso vocês.", False),
        ("Carlos Lima", 2, "01:44", "Ótimo. Eu atualizo o backlog e travo as histórias novas hoje mesmo.", False),
    ]
    ty0 = top + 282
    tl = []
    y = ty0
    for i, (n, ci, t, tx, d) in enumerate(turnos):
        tl.append(ui.turno_transcricao(CX + 16, y, lw - 32, n, ci, t, tx, d, id=f"turno-{i + 1}"))
        y += ui.turno_h(lw - 32, tx) + 8
    lh = (y - top) + 12
    esq = [ui.card(CX, top, lw, lh, 24, "p", id="painel-transcricao-card"),
           ui.txt(CX + 24, top + 40, "Transcrição", 18, 700, C["texto"], ls=-0.2, id="painel-transcricao-titulo"),
           ui.botao(CX + lw - 24 - ui.botao_larg("Buscar", "sm", "busca"), top + 20, "Buscar", "fantasma", "sm", "busca", id="botao-buscar-transcricao"),
           ui.txt(CX + 24, top + 70, "Falantes", 12, 700, C["texto_sec"], ls=0.8, id="falantes-rotulo")]
    fx = CX + 24
    fy = top + 80
    # pílulas dos falantes
    esq.append(ui.falante(fx, fy, "Davi Matos", 0, "normal", True, id="falante-1"))
    fx += ui.falante_larg("Davi Matos", True) + 8
    sp_x = fx
    esq.append(ui.falante(fx, fy, "SPEAKER_02", 1, "editando", True, id="falante-2-editando"))
    fx += ui.falante_larg("SPEAKER_02", False) + 14 + 8
    esq.append(ui.falante(fx, fy, "Carlos Lima", 2, "normal", True, id="falante-3"))
    esq.append(ui.divisor(CX + 24, top + 268, lw - 48, "transcricao-divisor"))
    esq.append(ui.grupo("lista-turnos", *tl))
    # popover de nomear falante
    pw, ph = 330, 150
    pxx, pyy = sp_x - 10, fy + 40
    pop = [ui.sombra(pxx, pyy, pw, ph, 18, "m", "popover-sombra"),
           ui.retangulo(pxx, pyy, pw, ph, 18, "#FFFFFF", C["borda"], 1.5, id="popover-fundo"),
           ui.txt(pxx + 20, pyy + 30, "Quem é este falante?", 14, 700, C["texto"], id="popover-titulo"),
           ui.retangulo(pxx + 20, pyy + 42, pw - 40, 40, 12, "#FFFFFF", ui.FALANTES[1], 2, id="popover-campo"),
           ui.txt(pxx + 34, pyy + 67, "Digite o nome…", 15, 400, C["texto_mudo"], id="popover-campo-placeholder"),
           ui.chip(pxx + 20, pyy + 96, "Maria?", True, "usuario", id="popover-sugestao"),
           ui.txt(pxx + 20 + ui.chip_larg("Maria?", "usuario") + 10, pyy + 117, "sugerido pelo contexto", 12, 400, C["texto_mudo"], id="popover-sugestao-dica"),
           ]
    esq.append(ui.grupo("popover-nomear-falante", *pop))
    p.append(ui.grupo("painel-transcricao", *esq))
    # coluna direita
    ry = top
    dr = []
    # resumo
    resumo = "A equipe revisou o cronograma do Projeto X e concluiu que a homologação do cliente coloca em risco a entrega de 12 de dezembro. O grupo decidiu adiar a entrega para 26 de dezembro e congelar o escopo."
    ls_ = ui.quebrar(resumo, 15, rw - 56)
    pontos = ["Homologação do cliente prevista para a próxima semana", "Escopo congelado a partir de 5 de dezembro", "Maria avisa o cliente ainda hoje"]
    pl_ = [ui.quebrar(t, 14, rw - 76) for t in pontos]
    rh = 64 + 24 * len(ls_) + 16 + sum(22 * len(l) + 10 for l in pl_) + 16
    rs = [ui.card(rx_, ry, rw, rh, 24, "p", id="painel-resumo-card"),
          ui.txt(rx_ + 24, ry + 40, "Resumo", 18, 700, C["texto"], ls=-0.2, id="painel-resumo-titulo"),
          ui.retangulo(rx_ + rw - 24 - 130, ry + 18, 130, 30, 15, C["neutro_bg"], id="resumo-editavel-fundo"),
          ui.icone("lapis", rx_ + rw - 24 - 130 + 12, ry + 25, 16, C["texto_sec"], 2, "resumo-editavel-icone"),
          ui.txt(rx_ + rw - 24 - 130 + 34, ry + 38, "Clique p/ editar", 12, 600, C["texto_sec"], id="resumo-editavel-texto"),
          ui.txt(rx_ + 28, ry + 76, "\n".join(ls_), 15, 400, C["texto"], lh=1.6, id="resumo-texto")]
    yy = ry + 64 + 24 * len(ls_) + 20
    for i, l in enumerate(pl_):
        rs.append(ui.circulo(rx_ + 34, yy - 5 + 0, 3.5, C["primaria"], id=f"resumo-ponto-{i + 1}"))
        rs.append(ui.txt(rx_ + 48, yy, "\n".join(l), 14, 400, C["texto_sec"], lh=1.55, id=f"resumo-topico-{i + 1}"))
        yy += 22 * len(l) + 10
    dr.append(ui.grupo("painel-resumo", *rs))
    # decisões
    dy = ry + rh + 32
    dec = [titulo_secao(rx_, dy, "Decisões", 2, "decisoes-titulo")]
    ds = ["Entrega do Projeto X movida de 12 para 26 de dezembro.", "Escopo congelado a partir de 5 de dezembro."]
    yy = dy + 18
    for i, (t, o) in enumerate(zip(ds, ("01:12", "00:48"))):
        dec.append(ui.item_decisao(rx_, yy, rw, t, o, id=f"item-decisao-{i + 1}"))
        yy += ui.decisao_h(rw, t) + 10
    dr.append(ui.grupo("painel-decisoes", *dec))
    # tarefas
    ty_ = yy + 22
    tar = [titulo_secao(rx_, ty_, "Tarefas", 4, "tarefas-titulo"),
           ui.botao(rx_ + rw - ui.botao_larg("Adicionar", "sm", "mais"), ty_ - 24, "Adicionar", "fantasma", "sm", "mais", id="botao-adicionar-tarefa")]
    yy = ty_ + 18
    for i, (t, r, pz, f, ci) in enumerate((("Confirmar nova data com o cliente", "MA", "Hoje", False, 1), ("Enviar ata para o time", "DM", "Amanhã", False, 0),
                                           ("Congelar escopo no backlog", "CL", "5 dez", False, 2), ("Revisar plano de testes", "MA", "10 dez", True, 1))):
        tar.append(ui.item_tarefa(rx_, yy, rw, t, r, pz, f, ci, id=f"item-tarefa-{i + 1}"))
        yy += 66
    dr.append(ui.grupo("painel-tarefas", *tar))
    p.append(ui.grupo("coluna-direita", *dr))
    H = max(900, int(max(top + lh, yy) + 48))
    p = [menu(H, 0), topo("", False, "Compartilhar", "compartilhar", migalha="Minhas reuniões")] + p
    salvar("04-reuniao.svg", H, p)


# ------------------------------------------------------------ 04b processando
def tela_processando():
    ui.reiniciar_ids()
    H = 900
    p = cabecalho_reuniao("processando")
    p[-1] = ui.status(CX + ui.larg_texto("Planejamento do Projeto X", 30, 800) + 16, 90, "processando", id="reuniao-status")
    p[1] = ui.txt(CX, 140, "Enviado hoje às 14:41 · 1 h 12 min de áudio · idioma Português (Brasil)", 15, 400, C["texto_sec"], id="reuniao-data")
    # etapas
    ey = 176
    e = [ui.card(CX, ey, CW, 148, 24, "p", id="andamento-card"),
         ui.txt(CX + 32, ey + 42, "Andamento", 18, 700, C["texto"], ls=-0.2, id="andamento-titulo"),
         ui.txt(CX + CW - 32, ey + 42, "Etapa 2 de 4 · faltam cerca de 6 min", 14, 600, C["primaria_escura"], "end", id="andamento-previsao"),
         ui.etapas(CX + 100, ey + 68, CW - 200, ["Enviado", "Transcrevendo", "Separando falantes", "Resumindo"], 1, id="etapas")]
    p.append(ui.grupo("etapas-processamento", *e))
    # guará ouvindo
    gy = ey + 148 + 28
    p.append(ui.estado_vazio(CX, gy, 560, 430, "Ouvindo sua reunião…",
                             "Estamos transcrevendo o áudio em português. Pode fechar a página: avisamos por e-mail quando estiver pronta.",
                             None, "ouvindo", id="estado-ouvindo"))
    # coluna direita: o que vem
    rx_, rw = CX + 560 + 24, CW - 560 - 24
    r = [ui.card(rx_, gy, rw, 430, 24, "p", id="previa-card"),
         ui.txt(rx_ + 28, gy + 42, "O que você vai receber", 18, 700, C["texto"], ls=-0.2, id="previa-titulo")]
    itens = [("Resumo", "lista", 3), ("Decisões", "flag", 2), ("Tarefas", "tarefas", 3)]
    yy = gy + 72
    for i, (t, ic, n) in enumerate(itens):
        r.append(ui.retangulo(rx_ + 24, yy, rw - 48, 104 if i == 0 else 80, 16, C["fundo"], C["borda"], 1.5, id=f"previa-{i + 1}-fundo"))
        r.append(ui.retangulo(rx_ + 40, yy + 16, 32, 32, 10, C["primaria_suave"], id=f"previa-{i + 1}-icone-fundo"))
        r.append(ui.icone(ic, rx_ + 47, yy + 23, 18, C["primaria"], 2, f"previa-{i + 1}-icone"))
        r.append(ui.txt(rx_ + 86, yy + 38, t, 15, 700, C["texto"], id=f"previa-{i + 1}-titulo"))
        for k in range(3 if i == 0 else 1):
            wl = (rw - 48 - 72) * (0.92 if k < 2 else 0.55) if i == 0 else (rw - 48 - 72) * 0.62
            r.append(ui.retangulo(rx_ + 40 + 46, yy + 52 + k * 16, round(wl - 46, 1), 8, 4, C["neutro_bg"], id=f"previa-{i + 1}-linha-{k + 1}"))
        yy += (104 if i == 0 else 80) + 12
    r.append(ui.icone("cadeado", rx_ + 28, yy + 14, 18, C["texto_sec"], 2, "previa-nota-icone"))
    r.append(ui.txt(rx_ + 54, yy + 28, "\n".join(ui.quebrar("Quando terminar, apagamos o áudio e mantemos só o texto no seu perfil.", 13, rw - 84)), 13, 400, C["texto_sec"], lh=1.5, id="previa-nota"))
    p.append(ui.grupo("painel-previa", *r))
    p = [menu(H, 0), topo("", False, None, None, migalha="Minhas reuniões")] + p
    salvar("04b-reuniao-processando.svg", H, p)


# ------------------------------------------------------------ 05 tarefas
def tela_tarefas():
    ui.reiniciar_ids()
    p = []
    x = CX
    p.append(ui.txt(CX, 112, "Todas as tarefas", 30, 800, C["texto"], ls=-0.8, id="titulo-pagina"))
    p.append(ui.txt(CX, 140, "Reunidas de todas as suas reuniões. Marque como feita e a reunião de origem é atualizada.", 15, 400, C["texto_sec"], id="subtitulo-pagina"))
    fy = 168
    for i, (t, s) in enumerate((("Abertas · 7", True), ("Concluídas · 12", False), ("Só as minhas · 3", False))):
        p.append(ui.chip(x, fy, t, s, id=f"filtro-{i + 1}"))
        x += ui.chip_larg(t) + 8
    grupos = [
        ("HOJE", [("Confirmar nova data com o cliente", "MA", "Hoje", 1, "Planejamento do Projeto X · 01:12"),
                  ("Responder dúvidas da homologação", "CL", "Hoje", 2, "Reunião com cliente · Marlin · 22:08")]),
        ("ESTA SEMANA", [("Enviar ata para o time", "DM", "Amanhã", 0, "Planejamento do Projeto X · 01:30"),
                         ("Congelar escopo no backlog", "CL", "5 dez", 2, "Planejamento do Projeto X · 00:48"),
                         ("Preparar roteiro da próxima entrevista", "DM", "4 dez", 0, "Entrevista · Dev Backend · 41:15")]),
        ("SEM PRAZO", [("Mapear riscos do módulo de relatórios", "LA", None, 4, "Retro da sprint 12 · 31:05"),
                       ("Pedir acesso ao ambiente de testes", "MA", None, 1, "1:1 com a Maria · 12:40")]),
    ]
    y = 244
    for gi, (g, ts) in enumerate(grupos):
        gp = [rotulo_grupo(CX, y, f"{g} · {len(ts)}", f"grupo-{gi + 1}-rotulo")]
        y += 16
        for i, (t, r, pz, ci, orig) in enumerate(ts):
            gp.append(ui.item_tarefa(CX, y, CW, t, r, pz, False, ci, id=f"grupo-{gi + 1}-tarefa-{i + 1}"))
            ox = CX + 54 + 440
            gp.append(ui.icone("link", ox, y + 20, 16, C["primaria"], 2, f"grupo-{gi + 1}-tarefa-{i + 1}-link-icone"))
            gp.append(ui.txt(ox + 24, y + 33, orig, 13, 600, C["primaria_escura"], id=f"grupo-{gi + 1}-tarefa-{i + 1}-link", deco="underline"))
            y += 66
        p.append(ui.grupo(f"grupo-tarefas-{gi + 1}", *gp))
        y += 26
    p.append(ui.botao(CX, y, "Ver concluídas (12)", "fantasma", "sm", "chevron_baixo", id="botao-ver-concluidas"))
    H = max(900, int(y + 80))
    salvar("05-tarefas.svg", H, [menu(H, 1, tarefas=7), topo("Tarefas", "Buscar tarefas")] + p)


# ------------------------------------------------------------ 06 perguntar
def tela_perguntar():
    ui.reiniciar_ids()
    H = 900
    p = []
    cw = 800
    cx0 = SB + (W - SB - cw) // 2
    p.append(ui.chip(cx0, 92, "Todas as reuniões", True, None, id="escopo-1"))
    p.append(ui.chip(cx0 + ui.chip_larg("Todas as reuniões") + 8, 92, "Últimos 30 dias", False, None, id="escopo-2"))
    p.append(ui.txt(cx0 + cw, 113, "Respostas só com base nas suas reuniões", 13, 400, C["texto_mudo"], "end", id="escopo-nota"))
    q = "O que ficou decidido sobre o prazo do projeto X?"
    p.append(ui.bolha_chat(cx0, 160, cw, q, "usuario", id="chat-usuario"))
    a = ("O prazo de entrega do Projeto X foi adiado de 12 para 26 de dezembro. No planejamento do dia 24, o grupo decidiu congelar o escopo a partir de 5 de dezembro para absorver o atraso na homologação. Na reunião com o cliente, a data de 26 de dezembro foi confirmada.")
    ay = 160 + ui.bolha_chat_h(cw, q) + 20
    p.append(ui.bolha_chat(cx0, ay, cw, a, "ouvira", ("Planejamento do Projeto X · 01:12", "Reunião com cliente · 22:08", "Alinhamento semanal · 07:15"), id="chat-ouvira"))
    yb = ay + ui.bolha_chat_h(cw, a, "ouvira", (1,)) + 10
    p.append(ui.txt(cx0 + 44, yb + 22, "Baseado em 3 reuniões · toque numa citação para abrir no horário", 12, 500, C["texto_mudo"], id="chat-fontes-nota"))
    # sugestões
    sy = 640
    p.append(ui.txt(cx0, sy, "SUGESTÕES", 12, 700, C["texto_sec"], ls=1.0, id="sugestoes-rotulo"))
    sug = ["Quais tarefas estão com o Carlos?", "Resuma a última reunião com o cliente", "Quem falou sobre orçamento?", "O que ficou pendente da retro?"]
    x, y = cx0, sy + 14
    sg = []
    for i, s in enumerate(sug):
        w = ui.chip_larg(s)
        if x + w > cx0 + cw:
            x, y = cx0, y + 40
        sg.append(ui.chip(x, y, s, False, None, id=f"sugestao-{i + 1}"))
        x += w + 8
    p.append(ui.grupo("sugestoes-perguntas", *sg))
    # entrada
    iy = 770
    en = [ui.sombra(cx0, iy, cw, 64, 32, "p", "entrada-sombra"),
          ui.retangulo(cx0, iy, cw, 64, 32, "#FFFFFF", C["borda_forte"], 1.5, id="entrada-caixa"),
          ui.icone("balao", cx0 + 24, iy + 21, 22, C["texto_mudo"], 1.8, "entrada-icone"),
          ui.txt(cx0 + 60, iy + 39, "Pergunte sobre qualquer reunião…", 16, 400, C["texto_mudo"], id="entrada-placeholder"),
          ui.botao_icone(cx0 + cw - 12 - 40, iy + 12, "chevron", "primario", "md", id="entrada-enviar")]
    p.append(ui.grupo("entrada-pergunta", *en))
    salvar("06-perguntar.svg", H, [menu(H, 2), topo("Perguntar", False)] + p)


# ------------------------------------------------------------ 07 conta
def tela_conta():
    ui.reiniciar_ids()
    H = 900
    p = []
    lx, lw = CX, 560
    rx_, rw = CX + lw + 32, CW - lw - 32
    # perfil
    y = 96
    pf = [ui.card(lx, y, lw, 148, 24, "p", id="perfil-card"),
          ui.avatar(lx + 28, y + 34, 80, "DM", 0, "perfil-avatar"),
          ui.txt(lx + 128, y + 62, LOGIN, 22, 800, C["texto"], ls=-0.4, id="perfil-nome"),
          ui.txt(lx + 128, y + 88, "davi@exemplo.com", 15, 400, C["texto_sec"], id="perfil-email"),
          ui.retangulo(lx + 128, y + 102, 122, 26, 13, C["neutro_bg"], id="perfil-google-fundo"),
          google_g(lx + 138, y + 106, 18),
          ui.txt(lx + 162, y + 120, "Conta Google", 12, 600, C["texto_sec"], id="perfil-google")]
    p.append(ui.grupo("perfil", *pf))
    # preferências
    y2 = y + 148 + 24
    pr = [ui.card(lx, y2, lw, 300, 24, "p", id="preferencias-card"),
          ui.txt(lx + 28, y2 + 44, "Preferências", 18, 700, C["texto"], ls=-0.2, id="preferencias-titulo")]
    rows = [("Avisar por e-mail quando a reunião ficar pronta", "Receba um link assim que o resumo estiver disponível.", True),
            ("Resumo semanal de tarefas", "Toda segunda-feira, com o que vence na semana.", False),
            ("Gerar tarefas automaticamente", "A Ouvira sugere tarefas e responsáveis; você revisa.", True)]
    yy = y2 + 70
    for i, (t, d, on) in enumerate(rows):
        pr.append(ui.toggle(lx + lw - 28 - 44, yy + 6, on, None, id=f"preferencia-{i + 1}-toggle"))
        pr.append(ui.txt(lx + 28, yy + 20, t, 15, 600, C["texto"], id=f"preferencia-{i + 1}-titulo"))
        pr.append(ui.txt(lx + 28, yy + 42, d, 13, 400, C["texto_sec"], id=f"preferencia-{i + 1}-descricao"))
        if i < 2:
            pr.append(ui.divisor(lx + 28, yy + 62, lw - 56, f"preferencia-{i + 1}-divisor"))
        yy += 74
    p.append(ui.grupo("preferencias", *pr))
    # uso
    us = [ui.card(rx_, y, rw, 252, 24, "p", id="uso-card"),
          ui.txt(rx_ + 28, y + 44, "Uso do mês", 18, 700, C["texto"], ls=-0.2, id="uso-titulo"),
          ui.txt(rx_ + rw - 28, y + 44, "Novembro de 2026", 13, 500, C["texto_sec"], "end", id="uso-mes"),
          ui.txt(rx_ + 28, y + 100, "3 h 20", 40, 800, C["texto"], ls=-1.2, id="uso-valor"),
          ui.txt(rx_ + 28 + ui.larg_texto("3 h 20", 40, 800) + 10, y + 100, "de 10 h", 18, 500, C["texto_sec"], id="uso-limite"),
          ui.barra_progresso(rx_ + 28, y + 124, rw - 56, 33, None, id="uso-barra"),
          ui.txt(rx_ + 28, y + 164, "Restam 6 h 40 neste mês. O contador zera em 1º de dezembro.", 14, 400, C["texto_sec"], id="uso-restante"),
          ui.retangulo(rx_ + 28, y + 184, rw - 56, 44, 12, C["aviso_bg"], "#F3D9A4", 1.5, id="uso-aviso-fundo"),
          ui.icone("relogio", rx_ + 42, y + 196, 20, C["aviso"], 2, "uso-aviso-icone"),
          ui.txt(rx_ + 72, y + 211, "Cota diária da transcrição esgotada hoje", 13, 600, "#78350F", id="uso-aviso-texto")]
    p.append(ui.grupo("uso-do-mes", *us))
    # zona de perigo
    z = y + 252 + 24
    zh = 348
    zp = [ui.sombra(rx_, z, rw, zh, 24, "p", "zona-perigo-sombra"),
          ui.retangulo(rx_, z, rw, zh, 24, "#FFFFFF", "#F2B8B8", 1.5, id="zona-perigo-fundo"),
          ui.icone("alerta", rx_ + 28, z + 26, 22, C["erro"], 2, "zona-perigo-icone"),
          ui.txt(rx_ + 60, z + 43, "Zona de perigo", 18, 700, C["erro"], ls=-0.2, id="zona-perigo-titulo"),
          ui.txt(rx_ + 28, z + 82, "Seus dados são seus (LGPD). Exporte tudo ou apague quando quiser.", 14, 400, C["texto_sec"], id="zona-perigo-nota"),
          ui.divisor(rx_ + 28, z + 104, rw - 56, "zona-perigo-divisor-1"),
          ui.txt(rx_ + 28, z + 138, "Exportar meus dados", 15, 600, C["texto"], id="exportar-titulo"),
          ui.txt(rx_ + 28, z + 160, "\n".join(ui.quebrar("Baixe transcrições, resumos, decisões e tarefas em JSON e Markdown.", 13, rw - 56 - 150)), 13, 400, C["texto_sec"], lh=1.5, id="exportar-descricao"),
          ui.botao(rx_ + rw - 28 - ui.botao_larg("Exportar", "md", "upload"), z + 128, "Exportar", "secundario", "md", "upload", id="botao-exportar"),
          ui.divisor(rx_ + 28, z + 206, rw - 56, "zona-perigo-divisor-2"),
          ui.txt(rx_ + 28, z + 240, "Excluir conta", 15, 600, C["erro"], id="excluir-titulo"),
          ui.txt(rx_ + 28, z + 262, "\n".join(ui.quebrar("Apaga reuniões, transcrições, resumos e tarefas em até 30 dias. Não dá para desfazer.", 13, rw - 56 - 150)), 13, 400, C["texto_sec"], lh=1.5, id="excluir-descricao"),
          ui.botao(rx_ + rw - 28 - ui.botao_larg("Excluir conta", "md", "lixeira"), z + 230, "Excluir conta", "perigo", "md", "lixeira", id="botao-excluir"),
          ui.txt(rx_ + 28, z + 322, "Pediremos confirmação antes de excluir.", 12, 400, C["texto_mudo"], id="excluir-nota")]
    p.append(ui.grupo("zona-de-perigo", *zp))
    salvar("07-conta.svg", H, [menu(H, 3), topo("Conta", False)] + p)


if __name__ == "__main__":
    tela_entrar()
    tela_codigo()
    tela_reunioes()
    tela_vazio()
    tela_enviar()
    tela_reuniao()
    tela_processando()
    tela_tarefas()
    tela_perguntar()
    tela_conta()
