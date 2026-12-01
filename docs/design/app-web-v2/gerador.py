"""Telas v2 do app web da Ouvira (fluxos e estados): 16 telas, desktop 1440 px e mobile 390 px.

Uso: python3 -I docs/design/app-web-v2/gerador.py
Reaproveita o gerador da v1 (sem editá-lo): importa as funções e captura as telas prontas.
"""
import importlib.util
import os
import re
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.normpath(os.path.join(AQUI, "..", "componentes")))
import ui  # noqa: E402

_spec = importlib.util.spec_from_file_location("v1gerador", os.path.join(AQUI, "..", "app-web", "gerador.py"))
v1 = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(v1)

C = ui.COR
W, SB, CX, CW = v1.W, v1.SB, v1.CX, v1.CW


def salvar(nome, H, partes, w=W):
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{H}" viewBox="0 0 {w} {H}">\n'
           f'<defs>{ui.defs()}</defs>\n'
           f'<rect id="fundo-pagina" x="0" y="0" width="{w}" height="{H}" fill="{C["fundo"]}"/>\n'
           + "\n".join(partes) + "\n</svg>\n")
    with open(os.path.join(AQUI, nome), "w", encoding="utf-8") as f:
        f.write(svg)
    print(nome, w, H, round(len(svg) / 1024), "KB")


# ------------------------------------------------------------ utilitários
def capturar(fn):
    """Roda uma tela da v1 sem gravar em disco e devolve (altura, svg)."""
    got = {}
    v1.salvar = lambda nome, H, partes: got.update(H=H, partes=partes)
    fn()
    return got["H"], "\n".join(got["partes"])


def _fim_grupo(s, ini):
    d = 0
    for m in re.finditer(r"<g\b|</g>", s[ini:]):
        d += 1 if m.group(0) == "<g" else -1
        if d == 0:
            return ini + m.end()
    raise ValueError


def achar_grupo(s, gid):
    ini = s.index(f'<g id="{gid}"')
    return s[ini:_fim_grupo(s, ini)]


def tirar_grupo(s, gid, por=""):
    ini = s.index(f'<g id="{gid}"')
    return s[:ini] + por + s[_fim_grupo(s, ini):]


def unico(s, suf):
    """Sufixa os ids de camada de um trecho (para repetir o mesmo trecho em outra seção)."""
    ids = set(re.findall(r'\bid="([^"]+)"', s))
    s = re.sub(r'\bid="([^"]+)"', lambda m: f'id="{m.group(1)}{suf}"', s)
    s = re.sub(r"url\(#([^)]+)\)", lambda m: f"url(#{m.group(1)}{suf})" if m.group(1) in ids else m.group(0), s)
    return s


def secao(id, y0, H, conteudo, w=W):
    return (f'<g id="{id}" transform="translate(0 {y0})"><rect id="{id}-fundo" x="0" y="0" width="{w}" height="{H}" fill="{C["fundo"]}"/>'
            + conteudo + "</g>")


def faixa(id, y, rotulo, w=W):
    return (f'<rect id="{id}" x="0" y="{y}" width="{w}" height="48" fill="{C["neutro_bg"]}"/>'
            + ui.txt(w / 2, y + 30, rotulo, 13, 700, C["texto_sec"], "middle", ls=1.2, id=id + "-texto"))


def com_busca_topo(titulo, acao, icone, valor, placeholder="Buscar nas reuniões", foco=True):
    """Barra de topo da v1 com o campo de busca preenchido."""
    t = v1.topo(titulo, False, acao, icone)
    cx = W - 68 - 16 - ui.botao_larg(acao, "md", icone) - 16
    bw = 440
    b = ui.busca(cx - bw, 12, bw, placeholder, valor, "foco" if foco else "normal", id="topo-busca-preenchida")
    if valor:
        b += ui.icone("x", cx - 36, 22, 18, C["texto_mudo"], 2, "topo-busca-limpar")
    return t + b


def trecho(x, y, texto, palavra, tam=14, id="trecho", cor=None):
    """Linha de texto com a palavra buscada em negrito terracota (um só <text>, sem depender de medidas)."""
    cor = cor or C["texto_sec"]
    return marcar(x, y, [texto], palavra, tam, 400, cor, 1.4, id)


def marcar(x, y, linhas, palavra, tam, peso, cor, lh, id):
    ts = ""
    for i, l in enumerate(linhas):
        partes = re.split("(" + re.escape(palavra) + ")", l, flags=re.I)
        inner = "".join(f'<tspan font-weight="800" fill="{C["primaria_escura"]}">{p}</tspan>' if p.lower() == palavra.lower() else p for p in partes)
        ts += f'<tspan x="{x}" y="{round(y + i * tam * lh, 1)}">{inner}</tspan>'
    return (f'<text id="{id}" font-family="{ui.FONTE}" font-size="{tam}" font-weight="{peso}" fill="{cor}">{ts}</text>')


def estado_vazio_btn(x, y, w, h, titulo, texto, rotulo, pose="sentado", id="vazio", sec=None):
    """Estado vazio com botão primário próprio (sem o ícone '+')."""
    g = ui.estado_vazio(x, y, w, h, titulo, texto, None, "vazio", id=id, pose=pose)
    mw = 112 if pose == "sentado" else 150
    mh = round(mw * (ui.ASPECTO_SENTADO if pose == "sentado" else ui.ASPECTO_MASCOTE))
    ty = y + 30 + mh + 38
    fim = ty + 30 + 22.5 * len(ui.quebrar(texto, 15, min(w - 80, 420)))
    bw = ui.botao_larg(rotulo, "lg")
    cx = x + w / 2
    if sec:
        sw = ui.botao_larg(sec, "lg")
        tot = bw + 12 + sw
        return g + ui.botao(cx - tot / 2, fim + 16, sec, "secundario", "lg", id=id + "-sec") + ui.botao(cx - tot / 2 + sw + 12, fim + 16, rotulo, "primario", "lg", id=id + "-acao")
    return g + ui.botao(cx - bw / 2, fim + 16, rotulo, "primario", "lg", id=id + "-acao")


# ============================================================ 02 onboarding
def onb_secao(passo, y0, H=840):
    ui.reiniciar_ids()
    cw, ch = 720, 700
    cx0, cy0 = (W - cw) // 2, 90
    mx = W / 2
    p = [ui.imagem(48, 28, 36, 36, "icon-48.png", "onb-logo"),
         ui.txt(94, 54, "Ouvira", 22, 800, C["texto"], ls=-0.6, id="onb-nome"),
         ui.card(cx0, cy0, cw, ch, 28, "m", id="onb-card"),
         ui.txt(mx, cy0 + 48, f"PASSO {passo} DE 3", 12, 700, C["texto_sec"], "middle", ls=1.2, id="onb-passo")]
    for i in range(3):
        cor = C["primaria"] if i + 1 == passo else (C["primaria_borda"] if i + 1 < passo else C["borda"])
        p.append(ui.retangulo(mx - 92 + i * 64, cy0 + 62, 56, 6, 3, cor, id=f"onb-indicador-{i + 1}"))
    if passo < 3:
        p.append(ui.txt(W - 48, 52, "Pular", 14, 600, C["texto_sec"], "end", id="onb-pular"))
    by = cy0 + ch - 28 - 48
    if passo == 1:
        p.append(ui.circulo(mx, cy0 + 190, 130, "url(#gHalo)", id="onb-halo"))
        p.append(ui.mascote(mx - 60, cy0 + 100, 120, "onb-guara", "sentado"))
        p.append(ui.txt(mx, cy0 + 328, "Bem-vindo à Ouvira, Davi", 30, 800, C["texto"], "middle", ls=-0.8, id="onb-titulo"))
        p.append(ui.txt(mx, cy0 + 360, "Você grava a reunião. A gente transcreve, resume e organiza.", 16, 400, C["texto_sec"], "middle", id="onb-sub"))
        itens = [("microfone", "Transcreve e separa quem falou", "Em português, com um nome para cada voz."),
                 ("lista", "Resume, lista decisões e tarefas", "Em segundos, sem ninguém tomando nota."),
                 ("balao", "Responde sobre o histórico", "Pergunte e veja de qual reunião veio a resposta.")]
        for i, (ic, t, d) in enumerate(itens):
            y = cy0 + 400 + i * 62
            p.append(ui.retangulo(cx0 + 48, y, 40, 40, 12, C["primaria_suave"], id=f"onb-beneficio-{i + 1}-fundo"))
            p.append(ui.icone(ic, cx0 + 58, y + 10, 20, C["primaria"], 1.9, f"onb-beneficio-{i + 1}-icone"))
            p.append(ui.txt(cx0 + 104, y + 17, t, 15, 700, C["texto"], id=f"onb-beneficio-{i + 1}-titulo"))
            p.append(ui.txt(cx0 + 104, y + 36, d, 13, 400, C["texto_sec"], id=f"onb-beneficio-{i + 1}-desc"))
        p.append(ui.botao(cx0 + 48, by, "Começar", "primario", "lg", w=cw - 96, id="onb-continuar"))
    elif passo == 2:
        p.append(ui.circulo(mx, cy0 + 130, 36, C["primaria_suave"], C["primaria_borda"], 1.5, id="onb-icone-fundo"))
        p.append(ui.icone("usuario", mx - 18, cy0 + 112, 36, C["primaria"], 1.8, "onb-icone"))
        p.append(ui.txt(mx, cy0 + 224, "Avise quem está na reunião", 30, 800, C["texto"], "middle", ls=-0.8, id="onb-titulo"))
        p.append(ui.txt(mx, cy0 + 256, "Gravar com ciência de todos evita mal-entendidos. Copie a mensagem e mande antes de começar.", 15, 400, C["texto_sec"], "middle", id="onb-sub"))
        bx, bw_, bh = cx0 + 48, cw - 96, 196
        by2 = cy0 + 290
        p.append(ui.retangulo(bx, by2, bw_, bh, 18, C["fundo"], C["borda"], 1.5, id="onb-msg-fundo"))
        p.append(ui.txt(bx + 24, by2 + 32, "MENSAGEM PRONTA", 12, 700, C["texto_sec"], ls=1.0, id="onb-msg-rotulo"))
        msg = ("Oi, pessoal! Vou gravar esta reunião para gerar a transcrição e o resumo com a Ouvira. "
               "O áudio é apagado depois do processamento e o texto fica só comigo. Alguém se opõe?")
        p.append(ui.txt(bx + 24, by2 + 62, "\n".join(ui.quebrar(msg, 16, bw_ - 48)), 16, 400, C["texto"], lh=1.55, id="onb-msg-texto"))
        p.append(ui.botao(bx + bw_ - 24 - ui.botao_larg("Copiar mensagem", "sm", "link"), by2 + bh - 24 - 32, "Copiar mensagem", "secundario", "sm", "link", id="onb-msg-copiar"))
        p.append(ui.checkbox(bx, by2 + bh + 28, "Combinei com os participantes antes de gravar", True, id="onb-checkbox"))
        p.append(ui.icone("info", bx, by2 + bh + 66, 18, C["texto_mudo"], 2, "onb-dica-icone"))
        p.append(ui.txt(bx + 28, by2 + bh + 80, "Dica: cole a mensagem no convite da reunião ou no chat, no começo da chamada.", 13, 400, C["texto_sec"], id="onb-dica"))
        p.append(ui.botao(cx0 + 48, by, "Voltar", "fantasma", "lg", id="onb-voltar"))
        p.append(ui.botao(cx0 + cw - 48 - ui.botao_larg("Continuar", "lg"), by, "Continuar", "primario", "lg", id="onb-continuar"))
    else:
        p.append(ui.circulo(mx, cy0 + 130, 36, C["primaria_suave"], C["primaria_borda"], 1.5, id="onb-icone-fundo"))
        p.append(ui.icone("upload", mx - 18, cy0 + 112, 36, C["primaria"], 1.8, "onb-icone"))
        p.append(ui.txt(mx, cy0 + 224, "Envie seu primeiro áudio", 30, 800, C["texto"], "middle", ls=-0.8, id="onb-titulo"))
        p.append(ui.txt(mx, cy0 + 256, "Escolha um jeito de começar. Dá para fazer o outro depois.", 15, 400, C["texto_sec"], "middle", id="onb-sub"))
        aw = (cw - 96 - 16) // 2
        for k, (ic, t, d, bt, prim) in enumerate((
                ("upload", "Enviar um áudio", "MP3, WAV, M4A ou MP4, com até 2 horas. Apagamos o arquivo depois.", "Escolher arquivo", True),
                ("link", "Instalar a extensão", "Grave reuniões do Meet direto no Chrome, sem baixar nada.", "Avisar quando sair", False))):
            ax = cx0 + 48 + k * (aw + 16)
            ay = cy0 + 296
            p.append(ui.retangulo(ax, ay, aw, 250, 20, C["primaria_suave"] if prim else "#FFFFFF", C["primaria"] if prim else C["borda"], 2 if prim else 1.5, id=f"onb-opcao-{k + 1}-fundo"))
            p.append(ui.retangulo(ax + 24, ay + 24, 44, 44, 12, "#FFFFFF" if prim else C["primaria_suave"], id=f"onb-opcao-{k + 1}-icone-fundo"))
            p.append(ui.icone(ic, ax + 35, ay + 35, 22, C["primaria"], 1.9, f"onb-opcao-{k + 1}-icone"))
            p.append(ui.txt(ax + 24, ay + 100, t, 17, 700, C["texto"], id=f"onb-opcao-{k + 1}-titulo"))
            p.append(ui.txt(ax + 24, ay + 126, "\n".join(ui.quebrar(d, 13, aw - 48)), 13, 400, C["texto_sec"], lh=1.5, id=f"onb-opcao-{k + 1}-desc"))
            p.append(ui.botao(ax + 24, ay + 250 - 24 - 40, bt, "primario" if prim else "secundario", "md", "upload" if prim else None, id=f"onb-opcao-{k + 1}-botao"))
            if not prim:
                tw = round(24 + ui.larg_texto("Em breve", 12, 700))
                p.append(ui.retangulo(ax + aw - 24 - tw, ay + 24, tw, 24, 12, C["neutro_bg"], id="onb-em-breve-fundo"))
                p.append(ui.txt(ax + aw - 24 - tw / 2, ay + 40, "Em breve", 12, 700, C["texto_sec"], "middle", id="onb-em-breve"))
        p.append(ui.botao(cx0 + 48, by, "Voltar", "fantasma", "lg", id="onb-voltar"))
        p.append(ui.botao(cx0 + cw - 48 - ui.botao_larg("Ir para minhas reuniões", "lg"), by, "Ir para minhas reuniões", "fantasma", "lg", id="onb-pular-tudo"))
    return secao(f"passo-{passo}", y0, H, "".join(p))


def tela_onboarding():
    H = 840
    partes = [onb_secao(i, (i - 1) * H, H) for i in (1, 2, 3)]
    # divisores entre os passos
    partes = [unico(s, f"-p{i + 1}") for i, s in enumerate(partes)]
    salvar("02-onboarding.svg", H * 3, partes)


# ============================================================ 05 busca
def item_busca(x, y, w, titulo, meta, estado, falantes, snippet, palavra, tempo, n, id):
    box = ui.retangulo(x, y, w, 128, 16, C["neutro_bg"], C["borda"], 1.5, id=id + "-caixa")
    it = ui.item_reuniao(x, y, w, titulo, meta, estado, falantes, id=id)
    rod = (ui.icone("balao", x + 74, y + 88, 16, C["texto_mudo"], 2, id + "-trecho-icone")
           + trecho(x + 98, y + 101, snippet, palavra, 14, id=id + "-trecho")
           + ui.txt(x + w - 20, y + 101, f"{tempo}" + (f" · +{n} trechos" if n else ""), 13, 600, C["primaria_escura"], "end", id=id + "-tempo"))
    return box + it + rod


def tela_busca():
    ui.reiniciar_ids()
    H1 = 900
    s1 = [v1.menu(H1, 0), com_busca_topo("", "Enviar áudio", "upload", "homologação")]
    s1.append(ui.txt(CX, 120, "3 reuniões com “homologação”", 22, 800, C["texto"], ls=-0.5, id="busca-titulo"))
    s1.append(ui.txt(CX, 146, "A busca olha títulos, transcrições, decisões e tarefas.", 14, 400, C["texto_sec"], id="busca-sub"))
    x = CX
    for i, (t, s) in enumerate((("Tudo · 3", True), ("Transcrições · 3", False), ("Decisões · 1", False), ("Tarefas · 2", False))):
        s1.append(ui.chip(x, 166, t, s, id=f"busca-filtro-{i + 1}"))
        x += ui.chip_larg(t) + 8
    res = [("Planejamento do Projeto X", "Ter, 24 nov · 1 h 12 min · 3 falantes", (0, 1, 2),
            "…ainda depende da homologação, que só sai na semana que vem.", "00:21", 3),
           ("Reunião com cliente · Marlin", "Ontem, 16:00 · 52 min · 3 falantes", (0, 1, 4),
            "Vamos pedir a homologação do ambiente até quinta-feira.", "12:30", 1),
           ("Retro da sprint 12", "Qua, 18 nov · 1 h 05 min · 5 falantes", (0, 1, 2, 3, 4),
            "A homologação atrasou duas vezes e travou o deploy.", "31:05", 0)]
    for i, (t, m, f, sn, tm, n) in enumerate(res):
        s1.append(item_busca(CX, 222 + i * 144, CW, t, m, "pronta", f, sn, "homologação", tm, n, f"resultado-{i + 1}"))
    sec1 = "".join(s1)
    # seção 2: sem resultado
    ui.reiniciar_ids(500)
    s2 = [v1.menu(H1, 0), com_busca_topo("", "Enviar áudio", "upload", "orçamento 2027")]
    s2.append(estado_vazio_btn(CX, 100, CW, 560, "Nenhum resultado para “orçamento 2027”",
                               "Confira a ortografia ou tente uma palavra mais curta. A busca olha títulos, transcrições, decisões e tarefas.",
                               "Limpar busca", id="busca-vazio"))
    sec2 = "".join(s2)
    sec1 = secao("busca-com-resultado", 0, H1, sec1)
    sec2 = secao("busca-sem-resultado", H1 + 48, H1, unico(sec2, "-b"))
    salvar("05-busca.svg", H1 * 2 + 48, [sec1, faixa("faixa-sem-resultado", H1, "SEM RESULTADO"), sec2])


# ============================================================ 07 erros de envio
def modal_envio(x, y, w, h, tipo, id):
    p = [ui.sombra(x, y, w, h, 28, "g", id + "-sombra"),
         ui.retangulo(x, y, w, h, 28, "#FFFFFF", C["borda"], 1.5, id=id + "-fundo"),
         ui.txt(x + 28, y + 52, "Enviar áudio", 22, 800, C["texto"], ls=-0.5, id=id + "-titulo"),
         ui.icone("x", x + w - 48, y + 28, 20, C["texto_mudo"], 2, id + "-fechar")]
    arq = {"formato": ("ata-reuniao.docx", "184 KB · Documento do Word"),
           "tamanho": ("reuniao-completa.wav", "1,2 GB · 3 h 05 min"),
           "limite": ("planejamento-projeto-x.m4a", "62 MB · 1 h 12 min")}[tipo]
    fy = y + 80
    erro_arq = tipo != "limite"
    p.append(ui.retangulo(x + 28, fy, w - 56, 76, 16, C["erro_bg"] if erro_arq else "#FFFFFF", "#F2B8B8" if erro_arq else C["borda"], 1.5, id=id + "-arquivo-fundo"))
    p.append(ui.retangulo(x + 44, fy + 16, 44, 44, 12, "#FFFFFF" if erro_arq else C["primaria_suave"], id=id + "-arquivo-icone-fundo"))
    p.append(ui.icone("alerta" if erro_arq else "microfone", x + 55, fy + 27, 22, C["erro"] if erro_arq else C["primaria"], 1.9, id + "-arquivo-icone"))
    p.append(ui.txt(x + 104, fy + 33, arq[0], 15, 600, C["texto"], id=id + "-arquivo-nome"))
    p.append(ui.txt(x + 104, fy + 54, arq[1], 13, 400, C["texto_sec"], id=id + "-arquivo-detalhe"))
    p.append(ui.icone("x", x + w - 28 - 34, fy + 28, 18, C["texto_mudo"], 2, id + "-arquivo-remover"))
    ey = fy + 100
    if tipo == "formato":
        tit, msg = "Esse formato não é aceito", "Aceitamos MP3, WAV, M4A e MP4. Se for um vídeo ou outro tipo de áudio, converta antes de enviar."
        dica = ("Formatos aceitos", ["MP3", "WAV", "M4A", "MP4"])
    elif tipo == "tamanho":
        tit, msg = "O arquivo é grande demais", "O limite é de 500 MB e 2 horas por reunião. Este tem 1,2 GB e 3 h 05 min."
        dica = ("Como resolver", ["Exportar em MP3", "Dividir em 2 partes"])
    else:
        tit, msg = "Você usou as 10 h grátis do mês", "O contador zera em 1º de dezembro. Esta reunião tem 1 h 12 min e passaria do limite."
        dica = None
    p.append(ui.icone("alerta", x + 28, ey, 20, C["erro"], 2, id + "-erro-icone"))
    p.append(ui.txt(x + 58, ey + 16, tit, 16, 700, C["erro"], id=id + "-erro-titulo"))
    ls_ = ui.quebrar(msg, 14, w - 56 - 30)
    p.append(ui.txt(x + 58, ey + 42, "\n".join(ls_), 14, 400, C["texto_sec"], lh=1.55, id=id + "-erro-texto"))
    yy = ey + 42 + 22 * len(ls_) + 14
    if dica:
        p.append(ui.txt(x + 28, yy + 16, dica[0].upper(), 12, 700, C["texto_sec"], ls=1.0, id=id + "-dica-rotulo"))
        cx = x + 28
        for i, t in enumerate(dica[1]):
            p.append(ui.chip(cx, yy + 28, t, False, "check" if tipo == "formato" else None, id=f"{id}-dica-{i + 1}"))
            cx += ui.chip_larg(t, "check" if tipo == "formato" else None) + 8
    else:
        p.append(ui.txt(x + 28, yy + 14, "Uso em novembro", 13, 600, C["texto_sec"], id=id + "-uso-rotulo"))
        p.append(ui.txt(x + w - 28, yy + 14, "10 h de 10 h", 13, 700, C["texto"], "end", id=id + "-uso-valor"))
        p.append(ui.barra_progresso(x + 28, yy + 26, w - 56, 100, None, id=id + "-uso-barra"))
        p.append(ui.retangulo(x + 28, yy + 54, w - 56, 62, 14, C["fundo"], C["borda"], 1.5, id=id + "-opcao-fundo"))
        p.append(ui.icone("relogio", x + 44, yy + 74, 20, C["primaria"], 2, id + "-opcao-icone"))
        p.append(ui.txt(x + 76, yy + 82, "Guardar e processar em 1º de dezembro", 14, 600, C["texto"], id=id + "-opcao-texto"))
        p.append(ui.txt(x + 76, yy + 100, "Avisamos por e-mail quando estiver pronta.", 12, 400, C["texto_sec"], id=id + "-opcao-sub"))
    by = y + h - 28 - 40
    if tipo == "limite":
        b1, b2 = "Agendar para dezembro", "Fechar"
        bw1 = ui.botao_larg(b1, "md")
        p.append(ui.botao(x + w - 28 - bw1, by, b1, "primario", "md", id=id + "-botao-1"))
        p.append(ui.botao(x + w - 28 - bw1 - 12 - ui.botao_larg(b2, "md"), by, b2, "secundario", "md", id=id + "-botao-2"))
    else:
        b1 = "Escolher outro arquivo"
        p.append(ui.botao(x + w - 28 - ui.botao_larg(b1, "md", "upload"), by, b1, "primario", "md", "upload", id=id + "-botao-1"))
        p.append(ui.botao(x + w - 28 - ui.botao_larg(b1, "md", "upload") - 12 - ui.botao_larg("Cancelar", "md"), by, "Cancelar", "secundario", "md", id=id + "-botao-2"))
    return ui.grupo(id, *p)


def tela_envio_erros():
    ui.reiniciar_ids()
    H = 700
    mw, mh, gap = 420, 470, 48
    x0 = (W - (3 * mw + 2 * gap)) // 2
    p = [ui.txt(W / 2, 64, "Erros ao enviar áudio", 26, 800, C["texto"], "middle", ls=-0.6, id="titulo-tela"),
         ui.txt(W / 2, 92, "Os três bloqueios do envio. Cada um diz o que houve e o que fazer em seguida.", 15, 400, C["texto_sec"], "middle", id="subtitulo-tela")]
    for i, (t, r) in enumerate((("formato", "1 · Formato inválido"), ("tamanho", "2 · Arquivo grande demais"), ("limite", "3 · Limite do mês atingido"))):
        x = x0 + i * (mw + gap)
        rw = round(32 + ui.larg_texto(r, 13, 700))
        p.append(ui.retangulo(x, 128, rw, 28, 14, C["primaria_suave"], C["primaria_borda"], 1.5, id=f"rotulo-{i + 1}-fundo"))
        p.append(ui.txt(x + 16, 147, r, 13, 700, C["primaria_escura"], id=f"rotulo-{i + 1}"))
        p.append(modal_envio(x, 176, mw, mh, t, f"modal-erro-{t}"))
    salvar("07-envio-erros.svg", H, p)


# ============================================================ base da reunião (abas 09, 10, 12)
def cab_reuniao(estado, sub=None):
    p = v1.cabecalho_reuniao(estado)
    if sub:
        p[1] = ui.txt(CX, 140, sub, 15, 400, C["texto_sec"], id="reuniao-data")
    return "".join(p)


_PLAYER = None


def player():
    global _PLAYER
    if _PLAYER is None:
        _, s = capturar(v1.tela_reuniao)
        _PLAYER = achar_grupo(s, "player-linha-do-tempo")
    return _PLAYER


def seta_cima(x, y, id):
    return ui.grupo(id, ui.botao_icone(x, y, "chevron_baixo", "secundario", "sm", id=id + "-botao"), transform=f"translate(0 {2 * (y + 16)}) scale(1 -1)")


def tela_transcricao():
    ui.reiniciar_ids()
    pl = player()
    p = [cab_reuniao("pronta"), pl, ui.tabs(CX, 276, ["Resumo", "Transcrição", ("Tarefas", 4)], 1, "sublinhado", w=CW, id="abas")]
    y = 340
    p.append(ui.busca(CX, y, 380, "Buscar na transcrição", "homologação", "foco", id="busca-transcricao"))
    p.append(ui.txt(CX + 400, y + 26, "2 de 4", 14, 700, C["texto"], id="busca-contagem"))
    p.append(ui.botao_icone(CX + 462, y + 4, "chevron_baixo", "secundario", "sm", id="busca-proximo"))
    p.append(seta_cima(CX + 502, y + 4, "busca-anterior"))
    bx = CX + CW - ui.botao_larg("Copiar texto", "sm", "link")
    p.append(ui.botao(bx, y + 4, "Copiar texto", "fantasma", "sm", "link", id="botao-copiar"))
    p.append(ui.botao(bx - 12 - ui.botao_larg("Exportar .txt", "sm", "upload"), y + 4, "Exportar .txt", "fantasma", "sm", "upload", id="botao-exportar"))
    fy = y + 56
    p.append(ui.chip(CX, fy, "Todos os falantes", True, None, id="filtro-todos"))
    fx = CX + ui.chip_larg("Todos os falantes") + 16
    for i, (n, ci) in enumerate((("Davi Matos", 0), ("Maria Alves", 1), ("Carlos Lima", 2))):
        p.append(ui.falante(fx, fy + 2, n, ci, "normal", False, id=f"filtro-falante-{i + 1}"))
        fx += ui.falante_larg(n, False) + 8
    p.append(ui.txt(CX + CW, fy + 21, "4 trechos em 3 falantes", 13, 400, C["texto_mudo"], "end", id="filtro-resumo"))
    turnos = [("Davi Matos", 0, "00:00", "Bom dia, pessoal. Vamos revisar o prazo do Projeto X. Hoje a entrega está marcada para 12 de dezembro."),
              ("Maria Alves", 1, "00:21", "Eu acho difícil. A integração com o sistema do cliente ainda depende da homologação, que só sai na semana que vem."),
              ("Carlos Lima", 2, "00:48", "Se a homologação atrasar, a gente empurra para 26 de dezembro e congela o escopo até o dia 5, para não acumular mudança em cima de uma base que ainda pode mexer."),
              ("Davi Matos", 0, "01:12", "Fechado. Então a decisão é mover a entrega para 26 de dezembro. Você confirma com o cliente?"),
              ("Maria Alves", 1, "01:30", "Confirmo ainda hoje. Mando o e-mail até o fim da tarde e aviso vocês. Também vou perguntar se a homologação pode ser antecipada para quinta-feira."),
              ("Carlos Lima", 2, "01:52", "Ótimo. Eu atualizo o backlog e travo as histórias novas hoje mesmo. Se der, adianto a parte de relatórios, que não depende do cliente."),
              ("Davi Matos", 0, "02:20", "Mais alguma coisa antes de fechar? Lembrando que o acompanhamento semanal continua na terça, às dez."),
              ("Maria Alves", 1, "02:31", "Só um aviso: na sexta eu estou fora, então qualquer dúvida sobre a homologação fala com o Carlos.")]
    top = fy + 56
    tw = CW - 32
    alt = 20 + sum(ui.turno_h(tw, t[3]) + 8 for t in turnos) + 12
    p.append(ui.card(CX, top, CW, alt, 24, "p", id="transcricao-card"))
    yy = top + 20
    for i, (n, ci, tm, tx) in enumerate(turnos):
        g = ui.turno_transcricao(CX + 16, yy, tw, n, ci, tm, tx, i == 2, id=f"turno-{i + 1}")
        if "homologação" in tx:
            linhas = ui.quebrar(tx, 15, tw - 56)
            g = re.sub(r'<text id="turno-%d-texto".*?</text>' % (i + 1), lambda m: marcar(CX + 16 + 56, yy + 40, linhas, "homologação", 15, 400, C["texto"], 1.6, f"turno-{i + 1}-texto"), g, flags=re.S)
        p.append(g)
        yy += ui.turno_h(tw, tx) + 8
    H = int(max(900, top + alt + 48))
    salvar("09-transcricao.svg", H, [v1.menu(H, 0), v1.topo("", False, "Compartilhar", "compartilhar", migalha="Minhas reuniões")] + p)


# ============================================================ 10 tarefas da reunião
def tela_tarefas_reuniao():
    ui.reiniciar_ids()
    H = 900
    p = [cab_reuniao("pronta"), player(), ui.tabs(CX, 276, ["Resumo", "Transcrição", ("Tarefas", 4)], 2, "sublinhado", w=CW, id="abas")]
    y = 340
    p.append(ui.retangulo(CX, y, CW, 52, 14, C["primaria_suave"], C["primaria_borda"], 1.5, id="aviso-sugeridas-fundo"))
    p.append(ui.icone("info", CX + 18, y + 16, 20, C["primaria"], 2, "aviso-sugeridas-icone"))
    p.append(ui.txt(CX + 50, y + 31, "A Ouvira sugeriu estas tarefas e os responsáveis a partir da conversa. Revise antes de compartilhar.", 14, 600, C["primaria_escura"], id="aviso-sugeridas-texto"))
    p.append(v1.titulo_secao(CX, y + 96, "Tarefas da reunião", 4, "tarefas-titulo"))
    p.append(ui.txt(CX + CW - 156, y + 96, "3 abertas · 1 concluída", 13, 400, C["texto_sec"], "end", id="tarefas-resumo"))
    p.append(ui.botao(CX + CW - ui.botao_larg("Adicionar", "sm", "mais"), y + 72, "Adicionar", "fantasma", "sm", "mais", id="botao-adicionar"))
    itens = [("Confirmar nova data com o cliente", "MA", "Hoje", False, 1, "01:12"),
             ("Enviar ata para o time", "DM", "Amanhã", False, 0, "02:20"),
             ("Congelar escopo no backlog", "CL", "5 dez", False, 2, "00:48"),
             ("Revisar plano de testes", "MA", "10 dez", True, 1, "01:30")]
    yy = y + 116
    for i, (t, r, pz, f, ci, tm) in enumerate(itens):
        p.append(ui.item_tarefa(CX, yy, CW, t, r, pz, f, ci, id=f"tarefa-{i + 1}"))
        ox = CX + 54 + 440
        p.append(ui.icone("play", ox, yy + 21, 14, C["primaria"], 1.6, f"tarefa-{i + 1}-link-icone"))
        p.append(ui.txt(ox + 22, yy + 33, f"Ouvir o trecho · {tm}", 13, 600, C["primaria_escura"], id=f"tarefa-{i + 1}-link", deco="underline"))
        yy += 66
    p.append(ui.retangulo(CX, yy + 2, CW, 56, 16, "none", C["borda_forte"], 2, dash="8 7", id="nova-tarefa-tracejado"))
    p.append(ui.icone("mais", CX + 20, yy + 20, 20, C["texto_mudo"], 2, "nova-tarefa-icone"))
    p.append(ui.txt(CX + 54, yy + 36, "Escreva uma nova tarefa e aperte Enter", 15, 400, C["texto_mudo"], id="nova-tarefa-texto"))
    salvar("10-tarefas-reuniao.svg", H, [v1.menu(H, 0), v1.topo("", False, "Compartilhar", "compartilhar", migalha="Minhas reuniões")] + p)


# ============================================================ 12 falha
def tela_falha():
    ui.reiniciar_ids()
    H = 900
    # Selo abaixo da linha de data (ao lado do título ele dependia da largura medida do texto e caía em cima do título).
    cab = v1.cabecalho_reuniao("erro")
    cab[1] = ui.txt(CX, 140, "Enviado hoje às 14:41 · 1 h 12 min de áudio · idioma Português (Brasil)", 15, 400, C["texto_sec"], id="reuniao-data")
    cab[-1] = selo_falha(CX, 158)
    p = ["".join(cab)]
    gy = 214
    g = ui.estado_vazio(CX, gy, 560, 470, "Não conseguimos processar esta reunião",
                        "A transcrição ficou pronta, mas a separação dos falantes falhou. Seu áudio continua guardado. É só tentar de novo.",
                        "Reprocessar", "erro", id="estado-falha")
    p.append(g)
    rx_, rw = CX + 584, CW - 584
    r = [ui.card(rx_, gy, rw, 470, 24, "p", id="falha-card"),
         ui.txt(rx_ + 28, gy + 42, "O que aconteceu", 18, 700, C["texto"], ls=-0.2, id="falha-titulo")]
    et = [("Enviado", "Áudio recebido às 14:41", "ok"), ("Transcrevendo", "Texto completo, 1 h 12 min", "ok"),
          ("Separando falantes", "Falhou às 14:58 · tente de novo", "erro"), ("Resumindo", "Espera a etapa anterior", "esp")]
    for i, (t, d, st) in enumerate(et):
        yy = gy + 72 + i * 60
        cor = {"ok": C["sucesso"], "erro": C["erro"], "esp": C["borda_forte"]}[st]
        r.append(ui.circulo(rx_ + 46, yy + 20, 14, cor if st != "esp" else "#FFFFFF", cor if st == "esp" else None, 2, id=f"falha-etapa-{i + 1}-bolinha"))
        if st != "esp":
            r.append(ui.icone("check" if st == "ok" else "x", rx_ + 39, yy + 13, 14, "#FFFFFF", 2.6, f"falha-etapa-{i + 1}-icone"))
        if i < 3:
            r.append(ui.retangulo(rx_ + 45, yy + 36, 2, 28, 1, C["borda"], id=f"falha-etapa-{i + 1}-linha"))
        r.append(ui.txt(rx_ + 76, yy + 17, t, 15, 700, C["erro"] if st == "erro" else (C["texto_mudo"] if st == "esp" else C["texto"]), id=f"falha-etapa-{i + 1}-titulo"))
        r.append(ui.txt(rx_ + 76, yy + 37, d, 13, 400, C["texto_sec"], id=f"falha-etapa-{i + 1}-desc"))
    cy = gy + 72 + 4 * 60 + 8
    r.append(ui.retangulo(rx_ + 24, cy, rw - 48, 64, 14, C["fundo"], C["borda"], 1.5, id="falha-nota-fundo"))
    r.append(ui.icone("cadeado", rx_ + 40, cy + 22, 20, C["texto_sec"], 2, "falha-nota-icone"))
    r.append(ui.txt(rx_ + 72, cy + 28, "Reprocessar não gasta sua cota do mês.", 13, 600, C["texto"], id="falha-nota-1"))
    r.append(ui.txt(rx_ + 72, cy + 47, "O áudio é apagado assim que der certo. Código: DIAR-502", 12, 400, C["texto_sec"], id="falha-nota-2"))
    r.append(ui.botao(rx_ + 24, gy + 470 - 24 - 32, "Excluir reunião", "fantasma", "sm", "lixeira", id="falha-excluir"))
    r.append(ui.botao(rx_ + rw - 24 - ui.botao_larg("Falar com o suporte", "sm"), gy + 470 - 24 - 32, "Falar com o suporte", "secundario", "sm", id="falha-suporte"))
    p.append(ui.grupo("falha-detalhes", *r))
    salvar("12-falha.svg", H, [v1.menu(H, 0), v1.topo("", False, None, None, migalha="Minhas reuniões")] + p)


# ============================================================ 13 e 14 (sobre a tela da reunião da v1)
def reuniao_base():
    H, s = capturar(v1.tela_reuniao)
    s = tirar_grupo(s, "popover-nomear-falante")
    top = 340
    fy = top + 80
    sp_x = CX + 24 + ui.falante_larg("Davi Matos", True) + 8
    s = tirar_grupo(s, "falante-2-editando", ui.falante(sp_x, fy, "SPEAKER_02", 1, "normal", True, id="falante-2"))
    return H, s


def tela_editando():
    ui.reiniciar_ids(900)
    H, s = reuniao_base()
    top = 340
    rx_, rw = CX + 624, CW - 624
    s = tirar_grupo(s, "painel-resumo")
    resumo = "A equipe revisou o cronograma do Projeto X e concluiu que a homologação do cliente coloca em risco a entrega de 12 de dezembro. O grupo decidiu adiar a entrega para 26 de dezembro e congelar o escopo."
    ls_ = ui.quebrar(resumo, 15, rw - 56)
    pontos = ["Homologação do cliente prevista para a próxima semana", "Escopo congelado a partir de 5 de dezembro", "Maria avisa o cliente ainda hoje"]
    pl_ = [ui.quebrar(t, 14, rw - 76) for t in pontos]
    rh = 64 + 24 * len(ls_) + 16 + sum(22 * len(l) + 10 for l in pl_) + 16
    r = [ui.card(rx_, top, rw, rh, 24, "p", id="edicao-card"),
         ui.retangulo(rx_ - 2, top - 2, rw + 4, rh + 4, 26, "none", C["primaria"], 2, op=0.5, id="edicao-realce"),
         ui.txt(rx_ + 24, top + 40, "Editando o resumo", 18, 700, C["texto"], ls=-0.2, id="edicao-titulo"),
         ui.botao(rx_ + rw - 20 - ui.botao_larg("Salvar", "sm", "check"), top + 14, "Salvar", "primario", "sm", "check", id="edicao-salvar"),
         ui.botao(rx_ + rw - 20 - ui.botao_larg("Salvar", "sm", "check") - 8 - ui.botao_larg("Cancelar", "sm"), top + 14, "Cancelar", "secundario", "sm", id="edicao-cancelar"),
         ui.retangulo(rx_ + 14, top + 56, rw - 28, rh - 66, 14, "#FFFFFF", C["primaria"], 2, id="edicao-campo"),
         ui.txt(rx_ + 28, top + 82, "\n".join(ls_), 15, 400, C["texto"], lh=1.6, id="edicao-texto")]
    yy = top + 82 + 24 * (len(ls_) - 1) + 32
    for i, l in enumerate(pl_):
        r.append(ui.circulo(rx_ + 36, yy - 5, 3.5, C["primaria"], id=f"edicao-ponto-{i + 1}"))
        r.append(ui.txt(rx_ + 50, yy, "\n".join(l), 14, 400, C["texto_sec"], lh=1.55, id=f"edicao-topico-{i + 1}"))
        yy += 22 * len(l) + 10
    cx_ = rx_ + 28 + ui.larg_texto(ls_[-1], 15) + 2
    r.append(f'<rect id="edicao-cursor" x="{round(cx_, 1)}" y="{top + 82 + 24 * (len(ls_) - 1) - 15}" width="1.8" height="20" rx="0.9" fill="{C["primaria"]}"/>')
    novo = ui.grupo("painel-resumo-edicao", *r)
    # coloca o resumo editado antes de decisões
    s = s.replace('<g id="coluna-direita">', '<g id="coluna-direita">' + novo, 1)
    salvar("13-editando-resumo.svg", H, [s])


def tela_compartilhar():
    ui.reiniciar_ids(900)
    H, s = reuniao_base()
    p = [s, ui.scrim(0, 0, W, H, "fundo-escurecido")]
    mw, mh = 600, 600
    mx, my = (W - mw) // 2, 130
    m = [ui.sombra(mx, my, mw, mh, 28, "g", "modal-sombra"),
         ui.retangulo(mx, my, mw, mh, 28, "#FFFFFF", C["borda"], 1.5, id="modal-fundo"),
         ui.txt(mx + 32, my + 56, "Compartilhar reunião", 24, 800, C["texto"], ls=-0.5, id="modal-titulo"),
         ui.txt(mx + 32, my + 82, "Planejamento do Projeto X · quem tiver o link pode abrir.", 14, 400, C["texto_sec"], id="modal-subtitulo"),
         ui.icone("x", mx + mw - 52, my + 32, 20, C["texto_mudo"], 2, "modal-fechar")]
    y = my + 112
    m.append(ui.toggle(mx + 32, y + 4, True, None, id="toggle-transcricao"))
    m.append(ui.txt(mx + 92, y + 14, "Incluir transcrição", 15, 700, C["texto"], id="toggle-titulo"))
    m.append(ui.txt(mx + 92, y + 35, "Desligado, o link mostra só o resumo, as decisões e as tarefas.", 13, 400, C["texto_sec"], id="toggle-desc"))
    y += 76
    m.append(ui.divisor(mx + 32, y, mw - 64, "modal-divisor-1"))
    m.append(ui.txt(mx + 32, y + 36, "O link vale por", 15, 700, C["texto"], id="validade-titulo"))
    x = mx + 32
    for i, (t, s_) in enumerate((("7 dias", False), ("30 dias", True), ("Sem validade", False))):
        m.append(ui.chip(x, y + 52, t, s_, id=f"validade-{i + 1}"))
        x += ui.chip_larg(t) + 8
    m.append(ui.txt(mx + mw - 32, y + 73, "Expira em 28 de dezembro", 13, 400, C["texto_sec"], "end", id="validade-expira"))
    y += 108
    m.append(ui.divisor(mx + 32, y, mw - 64, "modal-divisor-2"))
    m.append(ui.txt(mx + 32, y + 36, "Link", 15, 700, C["texto"], id="link-titulo"))
    bw = ui.botao_larg("Copiar", "md", "link")
    lw = mw - 64 - bw - 12
    m.append(ui.retangulo(mx + 32, y + 52, lw, 44, 12, C["fundo"], C["borda"], 1.5, id="link-campo"))
    m.append(ui.icone("link", mx + 46, y + 64, 20, C["texto_mudo"], 1.8, "link-icone"))
    m.append(ui.txt(mx + 76, y + 80, "ouvira.app/c/7Hq2xk9Rmv3L", 15, 500, C["texto"], id="link-texto"))
    m.append(ui.botao(mx + mw - 32 - bw, y + 52, "Copiar", "primario", "md", "link", id="link-copiar"))
    y += 116
    m.append(ui.retangulo(mx + 32, y, mw - 64, 64, 14, C["info_bg"], "#BFD4F8", 1.5, id="nota-fundo"))
    m.append(ui.icone("info", mx + 48, y + 22, 20, C["info"], 2, "nota-icone"))
    m.append(ui.txt(mx + 80, y + 28, "Quem tiver o link vê sem precisar de conta.", 14, 700, "#1E3A8A", id="nota-titulo"))
    m.append(ui.txt(mx + 80, y + 48, "O áudio nunca é compartilhado: ele já foi apagado.", 13, 400, "#1E40AF", id="nota-texto"))
    by = my + mh - 32 - 40
    m.append(ui.icone("lixeira", mx + 32, by + 10, 20, C["erro"], 2, "revogar-icone"))
    m.append(ui.txt(mx + 60, by + 26, "Revogar link", 15, 700, C["erro"], id="revogar-texto"))
    m.append(ui.botao(mx + mw - 32 - ui.botao_larg("Concluído", "md"), by, "Concluído", "secundario", "md", id="botao-concluido"))
    p.append(ui.grupo("modal-compartilhar", *m))
    salvar("14-compartilhar.svg", H, p)


# ============================================================ 15 toast
def tela_toast():
    ui.reiniciar_ids()
    H = 900
    p = [v1.menu(H, 0), v1.topo("Minhas reuniões", True, "Enviar áudio", "upload")]
    # selo de notificação no menu
    p.append(ui.retangulo(SB - 56, 100, 28, 20, 10, C["primaria"], id="menu-notificacao"))
    p.append(ui.txt(SB - 42, 114.5, "1", 12, 700, "#FFFFFF", "middle", id="menu-notificacao-n"))
    fy = 88
    x = CX
    for i, (t, s) in enumerate((("Todas · 24", True), ("Prontas · 22", False), ("Na fila · 1", False))):
        p.append(ui.chip(x, fy, t, s, id=f"filtro-{i + 1}"))
        x += ui.chip_larg(t) + 8
    p.append(v1.rotulo_grupo(CX, fy + 66, "RECENTES", "lista-rotulo"))
    ly = fy + 80
    dados = [("Daily · Time de Produto", "Hoje, 09:30 · 18 min · 4 falantes", "pronta", (0, 1, 2, 3)),
             ("Reunião com cliente · Marlin", "Ontem, 16:00 · 52 min · 3 falantes", "fila", (0, 1, 4)),
             ("Planejamento do Projeto X", "Ter, 24 nov · 1 h 12 min · 3 falantes", "pronta", (0, 1, 2)),
             ("1:1 com a Maria", "Sex, 20 nov · 34 min · 2 falantes", "pronta", (0, 1)),
             ("Entrevista · Dev Backend", "Qui, 19 nov · 48 min · 2 falantes", "pronta", (0, 5)),
             ("Retro da sprint 12", "Qua, 18 nov · 1 h 05 min · 5 falantes", "pronta", (0, 1, 2, 3, 4))]
    for i, (t, m, s, f) in enumerate(dados):
        p.append(ui.item_reuniao(CX, ly + i * 88, CW, t, m, s, f, hover=(i == 0), id=f"item-reuniao-{i + 1}"))
    nx = CX + 74 + ui.larg_texto("Daily · Time de Produto", 16, 600) + 12
    p.append(ui.retangulo(nx, ly + 19, 46, 22, 11, C["primaria"], id="item-nova-fundo"))
    p.append(ui.txt(nx + 23, ly + 34.5, "Nova", 12, 700, "#FFFFFF", "middle", id="item-nova"))
    tw = ui.toast(0, 0, "sucesso", "Sua reunião está pronta", "Daily · Time de Produto · 18 min", "Abrir")
    wt = re.search(r'width="([\d.]+)"', tw).group(1)
    p.append(ui.toast(W - 32 - int(float(wt)), 80, "sucesso", "Sua reunião está pronta", "Daily · Time de Produto · 18 min", "Abrir", id="toast-pronta"))
    salvar("15-toast-pronta.svg", H, p)


# ============================================================ 17 tarefas vazio
def tela_tarefas_vazio():
    ui.reiniciar_ids()
    H = 900
    p = [v1.menu(H, 1, uso=(0, 10, "0 h de 10 h", 0), tarefas=0), v1.topo("Tarefas", "Buscar tarefas"),
         ui.txt(CX, 112, "Todas as tarefas", 30, 800, C["texto"], ls=-0.8, id="titulo-pagina"),
         ui.txt(CX, 140, "Reunidas de todas as suas reuniões. Marque como feita e a reunião de origem é atualizada.", 15, 400, C["texto_sec"], id="subtitulo-pagina")]
    x = CX
    for i, t in enumerate(("Abertas · 0", "Concluídas · 0", "Só as minhas · 0")):
        p.append(ui.chip(x, 168, t, i == 0, id=f"filtro-{i + 1}"))
        x += ui.chip_larg(t) + 8
    p.append(estado_vazio_btn(CX, 228, CW, 460, "Nenhuma tarefa por aqui",
                              "As tarefas aparecem sozinhas quando a Ouvira encontra combinados na conversa, como “eu envio a ata até amanhã”.",
                              "Ver minhas reuniões", id="estado-vazio"))
    p.append(ui.txt(CX + CW / 2, 730, "Você também pode adicionar tarefas à mão, dentro de cada reunião.", 14, 400, C["texto_sec"], "middle", id="nota"))
    salvar("17-tarefas-vazio.svg", H, p)


# ============================================================ 19 perguntar vazio e pensando
def tela_perguntar_vazio():
    cw = 800
    cx0 = SB + (W - SB - cw) // 2
    H = 900
    ui.reiniciar_ids()
    s1 = [v1.menu(H, 2), v1.topo("Perguntar", False)]
    s1.append(ui.circulo(cx0 + cw / 2, 220, 140, "url(#gHalo)", id="halo"))
    s1.append(ui.mascote(cx0 + cw / 2 - 56, 120, 112, "guara", "sentado"))
    s1.append(ui.txt(cx0 + cw / 2, 338, "O que você quer saber?", 30, 800, C["texto"], "middle", ls=-0.8, id="titulo"))
    s1.append(ui.txt(cx0 + cw / 2, 370, "Pergunte sobre qualquer reunião. A resposta vem com o trecho de origem.", 16, 400, C["texto_sec"], "middle", id="sub"))
    s1.append(ui.txt(cx0, 432, "EXPERIMENTE PERGUNTAR", 12, 700, C["texto_sec"], ls=1.0, id="sugestoes-rotulo"))
    sug = ["O que ficou decidido sobre o prazo do Projeto X?", "Quais tarefas estão com o Carlos?", "Resuma a última reunião com o cliente", "Quem falou sobre orçamento?"]
    sw = (cw - 16) // 2
    for i, t in enumerate(sug):
        sx, sy = cx0 + (i % 2) * (sw + 16), 448 + (i // 2) * 84
        s1.append(ui.card(sx, sy, sw, 68, 18, "p", id=f"sugestao-{i + 1}"))
        s1.append(ui.icone("balao", sx + 20, sy + 24, 20, C["primaria"], 1.9, f"sugestao-{i + 1}-icone"))
        s1.append(ui.txt(sx + 52, sy + 31, "\n".join(ui.quebrar(t, 14, sw - 76, 600)), 14, 600, C["texto"], lh=1.35, id=f"sugestao-{i + 1}-texto"))
    iy = 770
    s1 += [ui.sombra(cx0, iy, cw, 64, 32, "p", "entrada-sombra"), ui.retangulo(cx0, iy, cw, 64, 32, "#FFFFFF", C["borda_forte"], 1.5, id="entrada-caixa"),
           ui.icone("balao", cx0 + 24, iy + 21, 22, C["texto_mudo"], 1.8, "entrada-icone"),
           ui.txt(cx0 + 60, iy + 39, "Pergunte sobre qualquer reunião…", 16, 400, C["texto_mudo"], id="entrada-placeholder"),
           ui.botao_icone(cx0 + cw - 12 - 40, iy + 12, "chevron", "primario", "md", "desabilitado", id="entrada-enviar")]
    ui.reiniciar_ids(700)
    s2 = [v1.menu(H, 2), v1.topo("Perguntar", False)]
    s2.append(ui.chip(cx0, 92, "Todas as reuniões", True, None, id="escopo-1"))
    s2.append(ui.chip(cx0 + ui.chip_larg("Todas as reuniões") + 8, 92, "Últimos 30 dias", False, None, id="escopo-2"))
    q = "O que ficou decidido sobre o prazo do projeto X?"
    s2.append(ui.bolha_chat(cx0, 160, cw, q, "usuario", id="chat-usuario"))
    ay = 160 + ui.bolha_chat_h(cw, q) + 20
    s2.append(ui.imagem(cx0, ay, 32, 32, "icon-48.png", "chat-avatar"))
    s2.append(ui.retangulo(cx0 + 44, ay, 360, 92, 20, "#FFFFFF", C["borda"], 1.5, id="pensando-fundo"))
    for k in range(3):
        s2.append(ui.circulo(cx0 + 44 + 28 + k * 16, ay + 30, 5, C["primaria"], op=1 - k * 0.3, id=f"pensando-ponto-{k + 1}"))
    s2.append(ui.txt(cx0 + 44 + 24, ay + 62, "Procurando nas suas 24 reuniões…", 14, 600, C["texto"], id="pensando-texto"))
    s2.append(ui.txt(cx0 + 44 + 24, ay + 80, "Isso leva alguns segundos", 12, 400, C["texto_mudo"], id="pensando-sub"))
    s2 += [ui.sombra(cx0, iy, cw, 64, 32, "p", "entrada-sombra"), ui.retangulo(cx0, iy, cw, 64, 32, "#FFFFFF", C["borda_forte"], 1.5, id="entrada-caixa"),
           ui.icone("balao", cx0 + 24, iy + 21, 22, C["texto_mudo"], 1.8, "entrada-icone"),
           ui.txt(cx0 + 60, iy + 39, "Aguarde a resposta…", 16, 400, C["texto_mudo"], id="entrada-placeholder"),
           ui.botao_icone(cx0 + cw - 12 - 40, iy + 12, "chevron", "primario", "md", "desabilitado", id="entrada-enviar")]
    a = secao("perguntar-vazio", 0, H, "".join(s1))
    b = secao("perguntar-pensando", H + 48, H, unico("".join(s2), "-b"))
    salvar("19-perguntar-vazio.svg", H * 2 + 48, [a, faixa("faixa-pensando", H, "PENSANDO…"), b])


# ============================================================ 21 excluir conta
def tela_excluir_conta():
    ui.reiniciar_ids(900)
    H, s = capturar(v1.tela_conta)
    p = [s, ui.scrim(0, 0, W, H, "fundo-escurecido")]
    mw, mh = 600, 700
    mx, my = (W - mw) // 2, 100
    m = [ui.sombra(mx, my, mw, mh, 28, "g", "modal-sombra"),
         ui.retangulo(mx, my, mw, mh, 28, "#FFFFFF", C["borda"], 1.5, id="modal-fundo"),
         ui.circulo(mx + 28 + 22, my + 28 + 22, 22, C["erro_bg"], id="modal-icone-fundo"),
         ui.icone("alerta", mx + 28 + 11, my + 28 + 11, 22, C["erro"], 2, "modal-icone"),
         ui.txt(mx + 92, my + 56, "Excluir sua conta?", 24, 800, C["texto"], ls=-0.5, id="modal-titulo"),
         ui.txt(mx + 92, my + 82, "Isso não pode ser desfeito.", 14, 600, C["erro"], id="modal-subtitulo"),
         ui.icone("x", mx + mw - 48, my + 28, 20, C["texto_mudo"], 2, "modal-fechar")]
    y = my + 124
    m.append(ui.txt(mx + 32, y, "O QUE SERÁ APAGADO", 12, 700, C["texto_sec"], ls=1.0, id="lista-rotulo"))
    itens = [("24 reuniões", "com transcrições, resumos e falantes nomeados"), ("42 tarefas e 18 decisões", "de todas as suas reuniões"),
             ("Links compartilhados", "deixam de funcionar na hora"), ("Preferências e seu perfil", "o login com Google é desconectado")]
    m.append(ui.retangulo(mx + 32, y + 14, mw - 64, 4 * 52 + 8, 16, C["fundo"], C["borda"], 1.5, id="lista-fundo"))
    for i, (t, d) in enumerate(itens):
        yy = y + 22 + i * 52
        m.append(ui.circulo(mx + 60, yy + 22, 12, C["erro_bg"], id=f"lista-{i + 1}-bolinha"))
        m.append(ui.icone("x", mx + 54, yy + 16, 12, C["erro"], 2.6, f"lista-{i + 1}-icone"))
        m.append(ui.txt(mx + 84, yy + 20, t, 14, 700, C["texto"], id=f"lista-{i + 1}-titulo"))
        m.append(ui.txt(mx + 84, yy + 38, d, 12, 400, C["texto_sec"], id=f"lista-{i + 1}-desc"))
    y += 14 + 4 * 52 + 8 + 28
    m.append(ui.txt(mx + 32, y, "\n".join(ui.quebrar("Apagamos tudo em até 30 dias. Os áudios já foram apagados após cada processamento.", 14, mw - 64)), 14, 400, C["texto_sec"], lh=1.5, id="prazo-texto"))
    m.append(ui.icone("upload", mx + 32, y + 40, 18, C["primaria"], 2, "exportar-icone"))
    m.append(ui.txt(mx + 58, y + 54, "Quer guardar uma cópia antes? Exportar meus dados", 14, 600, C["primaria_escura"], id="exportar-link", deco="underline"))
    y += 88
    m.append(ui.campo(mx + 32, y, mw - 64, "Digite excluir para confirmar", "excluir", "foco", "exclu", None, "Faltam 2 letras para liberar o botão.", id="campo-confirmar"))
    by = my + mh - 32 - 40
    bw = ui.botao_larg("Excluir minha conta", "md", "lixeira")
    m.append(ui.botao(mx + mw - 32 - bw, by, "Excluir minha conta", "perigo", "md", "lixeira", "desabilitado", id="botao-confirmar-exclusao"))
    m.append(ui.botao(mx + mw - 32 - bw - 12 - ui.botao_larg("Cancelar", "md"), by, "Cancelar", "secundario", "md", id="botao-cancelar"))
    p.append(ui.grupo("modal-excluir-conta", *m))
    salvar("21-excluir-conta.svg", H, p)


# ============================================================ 22 404
def tela_404():
    ui.reiniciar_ids()
    H = 900
    p = [v1.menu(H, 0), v1.topo("Minhas reuniões", True, "Enviar áudio", "upload")]
    p.append(ui.txt(CX + CW / 2, 138, "ERRO 404", 12, 700, C["primaria_escura"], "middle", ls=1.4, id="codigo"))
    p.append(estado_vazio_btn(CX, 158, CW, 520, "Não encontramos esta reunião",
                              "Ela pode ter sido excluída ou o link está errado. Se alguém compartilhou com você, peça um link novo.",
                              "Voltar para minhas reuniões", pose="busto", id="estado-404", sec="Ver tarefas"))
    salvar("22-404.svg", H, p)


# ============================================================ mobile
MW, MH = 390, 844


def mobile_status(id="barra-status"):
    return ui.grupo(id, ui.txt(32, 30, "9:41", 15, 700, C["texto"], id=id + "-hora"),
                    ui.retangulo(300, 19, 24, 12, 3, C["texto"], id=id + "-bateria"),
                    ui.circulo(284, 25, 4.5, C["texto"], id=id + "-sinal"),
                    ui.retangulo(250, 22, 22, 6, 3, C["texto"], op=0.6, id=id + "-rede"))


def mobile_nav(ativo=0, tarefas=5):
    p = [ui.retangulo(0, MH - 84, MW, 84, 0, "#FFFFFF", id="nav-fundo"),
         f'<rect id="nav-divisor" x="0" y="{MH - 84}" width="{MW}" height="1" fill="{C["borda"]}"/>']
    itens = [("Reuniões", "lista"), ("Tarefas", "tarefas"), ("Perguntar", "balao"), ("Conta", "usuario")]
    for i, (r, ic) in enumerate(itens):
        cx = 49 + i * 97.3
        on = i == ativo
        cor = C["primaria_escura"] if on else C["texto_sec"]
        if on:
            p.append(ui.retangulo(cx - 28, MH - 80, 56, 30, 15, C["primaria_suave"], id=f"nav-{i + 1}-ativo"))
        p.append(ui.icone(ic, cx - 11, MH - 76, 22, cor, 1.9, f"nav-{i + 1}-icone"))
        p.append(ui.txt(cx, MH - 38, r, 11, 700 if on else 600, cor, "middle", id=f"nav-{i + 1}-rotulo"))
        if r == "Tarefas" and tarefas:
            p.append(ui.circulo(cx + 14, MH - 72, 8, C["primaria"], "#FFFFFF", 2, id="nav-tarefas-selo"))
            p.append(ui.txt(cx + 14, MH - 68.5, str(tarefas), 10, 700, "#FFFFFF", "middle", id="nav-tarefas-n"))
    p.append(ui.retangulo(MW / 2 - 67, MH - 14, 134, 5, 3, C["texto"], id="nav-indicador"))
    return ui.grupo("menu-inferior", *p)


def fab():
    bw = ui.botao_larg("Enviar áudio", "lg", "upload")
    x, y = MW - 16 - bw, MH - 84 - 16 - 48
    return ui.grupo("botao-flutuante", ui.sombra(x, y, bw, 48, 24, "m", "botao-flutuante-sombra"), ui.botao(x, y, "Enviar áudio", "primario", "lg", "upload", id="botao-flutuante-enviar"))


def item_mobile(x, y, w, titulo, meta, estado, falantes, id, hover=False):
    p = [ui.retangulo(x, y, w, 100, 16, "#FFFFFF", C["borda"], 1.5, id=id + "-fundo"),
         ui.retangulo(x + 14, y + 14, 40, 40, 12, C["primaria_suave"], id=id + "-icone-fundo"),
         ui.icone("microfone", x + 24, y + 24, 20, C["primaria"], 1.8, id + "-icone"),
         ui.txt(x + 68, y + 30, titulo, 15, 600, C["texto"], id=id + "-titulo"),
         ui.txt(x + 68, y + 50, meta, 12, 400, C["texto_sec"], id=id + "-meta"),
         ui.icone("chevron", x + w - 30, y + 20, 18, C["texto_mudo"], 2, id + "-chevron"),
         ui.status(x + 68, y + 62, estado, id + "-status")]
    n = len(falantes)
    x0 = x + w - 14 - (28 + (n - 1) * 20)
    for k, ci in enumerate(falantes):
        p.append(ui.avatar(x0 + k * 20, y + 64, 28, "ABCDE"[k], ci, f"{id}-falante-{k + 1}"))
        p.append(ui.circulo(x0 + k * 20 + 14, y + 78, 15, "none", "#FFFFFF", 2, id=f"{id}-falante-{k + 1}-anel"))
    return ui.grupo(id, *p)


def lista_mobile():
    p = [mobile_status(),
         ui.txt(16, 84, "Reuniões", 28, 800, C["texto"], ls=-0.8, id="titulo"),
         ui.avatar(MW - 16 - 36, 54, 36, "DM", 0, "avatar"),
         ui.busca(16, 104, MW - 32, "Buscar nas reuniões", id="busca")]
    x = 16
    for i, (t, s) in enumerate((("Todas", True), ("Prontas", False), ("Na fila · 1", False))):
        p.append(ui.chip(x, 160, t, s, id=f"filtro-{i + 1}"))
        x += ui.chip_larg(t) + 8
    p.append(ui.retangulo(16, 208, MW - 32, 56, 14, C["aviso_bg"], "#F3D9A4", 1.5, id="aviso-fila-fundo"))
    p.append(ui.icone("relogio", 30, 226, 20, C["aviso"], 2, "aviso-fila-icone"))
    p.append(ui.txt(58, 232, "1 reunião na fila: a cota de hoje acabou.\nProcessamos amanhã cedo.", 12, 600, "#78350F", lh=1.45, id="aviso-fila-texto"))
    dados = [("Daily · Time de Produto", "Hoje, 09:30 · 18 min", "processando", (0, 1, 2)),
             ("Reunião com cliente · Marlin", "Ontem, 16:00 · 52 min", "fila", (0, 1, 4)),
             ("Planejamento do Projeto X", "Ter, 24 nov · 1 h 12 min", "pronta", (0, 1, 2)),
             ("1:1 com a Maria", "Sex, 20 nov · 34 min", "pronta", (0, 1)),
             ("Entrevista · Dev Backend", "Qui, 19 nov · 48 min", "pronta", (0, 5))]
    for i, (t, m, s, f) in enumerate(dados):
        p.append(item_mobile(16, 280 + i * 112, MW - 32, t, m, s, f, f"item-reuniao-{i + 1}"))
    return p


def tela_mobile_reunioes():
    ui.reiniciar_ids()
    p = lista_mobile() + [mobile_nav(0), fab()]
    salvar("23-mobile-reunioes.svg", MH, p, MW)


def tela_mobile_reuniao():
    ui.reiniciar_ids()
    w = MW - 32
    p = [mobile_status(), ui.icone("chevron", 12, 50, 22, C["texto_sec"], 2, "voltar-seta")]
    p[-1] = ui.grupo("voltar-seta", ui.icone("chevron", 12, 50, 22, C["texto_sec"], 2, "voltar-seta-icone"), transform=f"translate(46 0) scale(-1 1)")
    p.append(ui.txt(40, 67, "Reuniões", 15, 600, C["texto_sec"], id="voltar"))
    p.append(ui.botao(MW - 16 - ui.botao_larg("Compartilhar", "sm", "compartilhar"), 46, "Compartilhar", "primario", "sm", "compartilhar", id="compartilhar"))
    p.append(ui.txt(16, 118, "Planejamento do\nProjeto X", 24, 800, C["texto"], lh=1.2, ls=-0.6, id="titulo"))
    d = 29
    p.append(ui.txt(16, 144 + d, "Ter, 24 nov · 14:30 · 1 h 12 min · 3 falantes", 13, 400, C["texto_sec"], id="data"))
    p.append(ui.status(16, 158 + d, "pronta", id="status"))
    sx = 16 + ui.status_larg("pronta") + 8
    bw = round(40 + ui.larg_texto("Áudio apagado", 12, 600))
    p.append(ui.retangulo(sx, 158 + d, bw, 28, 14, C["neutro_bg"], C["borda"], 1.5, id="selo-fundo"))
    p.append(ui.icone("lixeira", sx + 10, 165 + d, 14, C["texto_sec"], 2, "selo-icone"))
    p.append(ui.txt(sx + 30, 176 + d, "Áudio apagado", 12, 600, C["texto_sec"], id="selo-texto"))
    p.append(ui.tabs(16, 204 + d, ["Resumo", "Transcrição", ("Tarefas", 4)], 0, "sublinhado", w=w, id="abas"))
    ry = 258 + d
    resumo = "A equipe revisou o cronograma do Projeto X e concluiu que a homologação do cliente coloca em risco a entrega de 12 de dezembro. O grupo decidiu adiar a entrega para 26 de dezembro."
    ls_ = ui.quebrar(resumo, 14, w - 40)
    rh = 56 + 22 * len(ls_) + 16
    p.append(ui.card(16, ry, w, rh, 20, "p", id="resumo-card"))
    p.append(ui.txt(36, ry + 34, "Resumo", 16, 700, C["texto"], id="resumo-titulo"))
    p.append(ui.icone("lapis", 16 + w - 36, ry + 18, 18, C["texto_mudo"], 2, "resumo-editar"))
    p.append(ui.txt(36, ry + 62, "\n".join(ls_), 14, 400, C["texto"], lh=1.55, id="resumo-texto"))
    dy = ry + rh + 24
    p.append(v1.titulo_secao(16, dy, "Decisões", 2, "decisoes-titulo"))
    ds = ["Entrega do Projeto X movida de 12 para 26 de dezembro.", "Escopo congelado a partir de 5 de dezembro."]
    yy = dy + 16
    for i, t in enumerate(ds):
        ln = ui.quebrar(t, 14, w - 80)
        h = 28 + 22 * len(ln) + 6
        p.append(ui.retangulo(16, yy, w, h, 16, "#FFFFFF", C["borda"], 1.5, id=f"decisao-{i + 1}-fundo"))
        p.append(ui.retangulo(30, yy + 14, 30, 30, 10, C["primaria_suave"], id=f"decisao-{i + 1}-icone-fundo"))
        p.append(ui.icone("flag", 36, yy + 20, 18, C["primaria"], 2, f"decisao-{i + 1}-icone"))
        p.append(ui.txt(74, yy + 28, "\n".join(ln), 14, 500, C["texto"], lh=1.55, id=f"decisao-{i + 1}-texto"))
        yy += h + 10
    p.append(v1.titulo_secao(16, yy + 22, "Tarefas", 4, "tarefas-titulo"))
    p.append(ui.item_tarefa(16, yy + 38, w, "Confirmar nova data com o cliente", "MA", None, False, 1, id="tarefa-1"))
    p.append(ui.retangulo(0, MH - 84, MW, 84, 0, "#FFFFFF", id="nav-cobertura"))
    p.append(mobile_nav(0))
    salvar("24-mobile-reuniao.svg", MH, p, MW)


def tela_mobile_enviar():
    ui.reiniciar_ids()
    p = lista_mobile()
    p.append(ui.scrim(0, 0, MW, MH, "fundo-escurecido"))
    sy = 96
    sh = MH - sy
    p.append(ui.sombra(0, sy, MW, sh + 40, 28, "g", "folha-sombra"))
    p.append(ui.retangulo(0, sy, MW, sh + 40, 28, "#FFFFFF", C["borda"], 1.5, id="folha-fundo"))
    p.append(ui.retangulo(MW / 2 - 20, sy + 10, 40, 5, 3, C["borda_forte"], id="folha-alca"))
    p.append(ui.txt(20, sy + 56, "Enviar áudio", 22, 800, C["texto"], ls=-0.5, id="folha-titulo"))
    p.append(ui.icone("x", MW - 20 - 20, sy + 36, 20, C["texto_mudo"], 2, "folha-fechar"))
    p.append(ui.txt(20, sy + 80, "Apagamos o arquivo assim que terminar de processar.", 13, 400, C["texto_sec"], id="folha-sub"))
    fy = sy + 100
    w = MW - 40
    p.append(ui.retangulo(20, fy, w, 84, 18, "#FFFFFF", C["borda"], 1.5, id="arquivo-fundo"))
    p.append(ui.retangulo(34, fy + 16, 44, 44, 12, C["primaria_suave"], id="arquivo-icone-fundo"))
    p.append(ui.icone("microfone", 45, fy + 27, 22, C["primaria"], 1.8, "arquivo-icone"))
    p.append(ui.txt(90, fy + 32, "planejamento-projeto-x.m4a", 14, 600, C["texto"], id="arquivo-nome"))
    p.append(ui.txt(90, fy + 50, "38 MB de 62 MB · 1 h 12 min", 12, 400, C["texto_sec"], id="arquivo-detalhe"))
    p.append(ui.barra_progresso(90, fy + 62, w - 90 - 28 + 14, 61, None, id="arquivo-progresso"))
    p.append(ui.icone("x", 20 + w - 30, fy + 14, 16, C["texto_mudo"], 2, "arquivo-remover"))
    ty = fy + 112
    p.append(ui.txt(20, ty, "Tipo de reunião", 13, 600, C["texto_sec"], id="tipo-rotulo"))
    x, yy = 20, ty + 12
    for i, (t, s) in enumerate((("Daily", False), ("1:1", False), ("Entrevista", False), ("Aula", False), ("Cliente", True))):
        cw_ = ui.chip_larg(t)
        if x + cw_ > MW - 20:
            x, yy = 20, yy + 40
        p.append(ui.chip(x, yy, t, s, id=f"tipo-{i + 1}"))
        x += cw_ + 8
    iy = yy + 52
    p.append(ui.dropdown(20, iy, w, "Idioma", "Português (Brasil)", id="campo-idioma"))
    p.append(ui.campo(20, iy + 82, w, "Título (opcional)", "Ex.: Planejamento do Projeto X", id="campo-titulo"))
    ay = iy + 164
    p.append(ui.retangulo(20, ay, w, 76, 16, C["aviso_bg"], "#F3D9A4", 1.5, id="aviso-modal-fundo"))
    p.append(ui.icone("relogio", 36, ay + 22, 22, C["aviso"], 2, "aviso-modal-icone"))
    p.append(ui.txt(70, ay + 30, "Na fila: previsão amanhã cedo.", 14, 700, "#78350F", id="aviso-modal-titulo"))
    p.append(ui.txt(70, ay + 50, "Pode fechar. Avisamos por e-mail.", 12, 400, "#92400E", id="aviso-modal-detalhe"))
    p.append(ui.botao(20, MH - 34 - 52, "Enviar para a fila", "primario", "lg", w=w, id="botao-enviar"))
    p.append(ui.retangulo(MW / 2 - 67, MH - 14, 134, 5, 3, C["texto"], id="indicador-inicio"))
    salvar("25-mobile-enviar.svg", MH, p, MW)

# ============================================================ 26-30: layout do app alinhado (PR "layout v2")
# Telas que espelham o que está em web/: selos na lista, andamento horizontal, login centralizado e linha do tempo.
SIMBOLO = "M225.28 1.85A256 256 0 0 0 225.28 510.15ZM266.24 0.2A256 256 0 0 1 266.24 511.8L266.24 393.86A138.24 138.24 0 0 0 266.24 118.14Z"


def simbolo(x, y, tam, cor, id):
    """Símbolo da marca "Fala e escuta" (web/components/ui/Logo.tsx)."""
    return f'<path id="{id}" transform="translate({round(x, 1)} {round(y, 1)}) scale({round(tam / 512, 5)})" d="{SIMBOLO}" fill="{cor}" fill-rule="evenodd"/>'


def icone_app(x, y, tam, id):
    return ui.grupo(id, ui.retangulo(x, y, tam, tam, round(tam * 0.28), C["primaria"], id=id + "-fundo"),
                    simbolo(x + tam * 0.22, y + tam * 0.22, tam * 0.56, C["fundo"], id + "-simbolo"))


def trocar_imagem(s, iid, fn):
    """Troca a <image id=iid> (mascote/ícone antigo) pelo que fn(x, y, w, h) devolver."""
    m = re.search(r'<image id="%s" x="([\d.]+)" y="([\d.]+)" width="([\d.]+)" height="([\d.]+)"[^>]*/>' % re.escape(iid), s)
    return s[:m.start()] + fn(*(float(v) for v in m.groups())) + s[m.end():] if m else s


def marca_menu(s):
    return trocar_imagem(s, "menu-logo", lambda x, y, w, h: simbolo(x, y, w, C["primaria"], "menu-logo"))


class selo_falhou:
    """O app chama o status de erro de "Falhou" (o componente da v1 diz "Erro")."""
    def __enter__(self):
        self.velho = ui._STATUS["erro"]
        ui._STATUS["erro"] = ("Falhou",) + self.velho[1:]

    def __exit__(self, *a):
        ui._STATUS["erro"] = self.velho


def tela_lista_selos():
    ui.reiniciar_ids()
    H = 900
    p = [ui.txt(CX, 76, "Minhas reuniões", 32, 800, C["texto"], ls=-1, id="titulo-pagina"),
         ui.txt(CX, 106, "Olá, Davi. Aqui está tudo o que a Ouvira ouviu por você.", 15, 400, C["texto_sec"], id="subtitulo-pagina")]
    bw = ui.botao_larg("Enviar áudio", "md")
    p.append(ui.botao(CX + CW - bw, 72, "Enviar áudio", "primario", "md", id="botao-enviar"))
    p.append(ui.busca(CX, 140, CW, "Buscar nas reuniões", id="busca"))
    x = CX
    for i, t in enumerate(("Todas", "Prontas", "Processando", "Na fila", "Com falha")):
        p.append(ui.chip(x, 204, t, i == 0, id=f"filtro-{i + 1}"))
        x += ui.chip_larg(t) + 8
    p.append(ui.retangulo(CX, 260, CW, 48, 14, C["aviso_bg"], "#F3D9A4", 1.5, id="aviso-fila-fundo"))
    p.append(ui.txt(CX + 18, 289, "1 reunião na fila: a cota gratuita de transcrição de hoje acabou. Ela será processada amanhã cedo.", 14, 400, "#78350F", id="aviso-fila-texto"))
    p.append(v1.rotulo_grupo(CX, 348, "RECENTES", "lista-rotulo"))
    dados = [("Alinhamento semanal · Operações", "Hoje, 11:15 · 41 min", "processando", ()),
             ("Revisão do orçamento 2027", "Hoje, 10:40 · 1 h 03 min", "fila", ()),
             ("Daily · Time de Produto", "Hoje, 09:30 · 18 min · 4 falantes", "pronta", (0, 1, 2, 3)),
             ("Reunião com cliente · Marlin", "Ontem, 16:00 · 52 min · 3 falantes", "pronta", (0, 1, 2)),
             ("Planejamento do Projeto X", "Qui, 26 nov · 1 h 12 min · 3 falantes", "pronta", (0, 1, 2)),
             ("Retro da sprint 12", "Sex, 20 nov · 1 h 05 min", "erro", ())]
    with selo_falhou():
        itens = [ui.item_reuniao(CX, 364 + i * 88, CW, t, m, e, f, False, id=f"item-reuniao-{i + 1}") for i, (t, m, e, f) in enumerate(dados)]
    p.append(ui.grupo("lista-reunioes", *itens))
    salvar("26-reunioes-selos.svg", H, [marca_menu(v1.menu(H, 0))] + p)


def tela_processando_horizontal():
    ui.reiniciar_ids()
    H, s = capturar(v1.tela_processando)
    s = marca_menu(s)
    s = trocar_imagem(s, "estado-ouvindo-guara", lambda x, y, w, h: simbolo(x + w / 2 - 44, y + h / 2 - 44, 88, C["primaria"], "estado-ouvindo-simbolo"))
    salvar("27-processando-andamento.svg", H, [s])


def tela_entrar_centralizado():
    ui.reiniciar_ids()
    H, s = capturar(v1.tela_entrar)
    s = trocar_imagem(s, "guara", lambda x, y, w, h: simbolo(312, 220, 96, C["primaria"], "painel-marca-simbolo"))
    s = trocar_imagem(s, "logo", lambda x, y, w, h: icone_app(x, y, w, "icone-app"))
    s = s.replace(">Receber código<", ">Enviar código<")
    salvar("28-entrar-centralizado.svg", H, [s])


def tela_mobile_entrar():
    ui.reiniciar_ids()
    w = MW - 32
    mx = MW / 2
    p = [mobile_status(),
         simbolo(mx - 72, 64, 36, C["primaria"], "logo-simbolo"),
         ui.txt(mx - 28, 92, "Ouvira", 30, 800, C["texto"], ls=-0.8, id="logo-nome")]
    cy = 128
    ch = 600
    p.append(ui.card(16, cy, w, ch, 28, "m", id="cartao-entrar"))
    p.append(ui.txt(mx, cy + 56, "Entrar na Ouvira", 26, 800, C["texto"], "middle", ls=-0.6, id="titulo-entrar"))
    p.append(ui.txt(mx, cy + 88, "Sem senha: entre com Google ou com\num código no seu e-mail.", 15, 400, C["texto_sec"], "middle", lh=1.5, id="subtitulo-entrar"))
    bx, bw = 40, w - 48
    p.append(ui.botao(bx, cy + 136, "Entrar com Google", "secundario", "lg", None, w=bw, id="botao-google"))
    tw = ui.larg_texto("Entrar com Google", 16, 600)
    p.append(v1.google_g(round(mx - tw / 2 - 32, 1), cy + 150, 20))
    p.append(ui.divisor(bx, cy + 222, bw / 2 - 24, "divisor-ou-esq"))
    p.append(ui.txt(mx, cy + 227, "ou", 13, 500, C["texto_mudo"], "middle", id="divisor-ou"))
    p.append(ui.divisor(mx + 24, cy + 222, bw / 2 - 24, "divisor-ou-dir"))
    p.append(ui.campo(bx, cy + 246, bw, "E-mail", "voce@empresa.com", id="campo-email"))
    p.append(ui.botao(bx, cy + 326, "Enviar código", "primario", "lg", None, w=bw, id="botao-codigo"))
    ny = cy + 410
    p.append(ui.retangulo(bx, ny, bw, 156, 16, C["fundo"], C["borda"], 1.5, id="nota-lgpd-fundo"))
    p.append(ui.icone("cadeado", bx + 16, ny + 18, 18, C["primaria"], 1.9, "nota-lgpd-icone"))
    p.append(ui.txt(bx + 42, ny + 32, "Seus dados, sob seu controle (LGPD)", 14, 700, C["texto"], id="nota-lgpd-titulo"))
    p.append(ui.txt(bx + 16, ny + 58, "\n".join(ui.quebrar("O áudio é apagado assim que o processamento termina. Transcrições e resumos ficam só no seu perfil, e você pode exportar ou excluir tudo quando quiser.", 13, bw - 32)), 13, 400, C["texto_sec"], lh=1.5, id="nota-lgpd-texto"))
    p.append(ui.txt(mx, cy + ch + 36, "Ao entrar, você concorda com os Termos de Uso\ne a Política de Privacidade.", 13, 400, C["texto_mudo"], "middle", lh=1.5, id="termos"))
    salvar("29-mobile-entrar.svg", MH, p, MW)


def player_v2():
    """Linha do tempo do app: tempo e falante do ponto escolhido, falas coloridas por falante (spk-1..6), cabeça, duração e selo."""
    py = 164
    pl = [ui.card(CX, py, CW, 92, 20, "p", id="player-card"),
          ui.txt(CX + 24, py + 44, "43:00", 20, 800, C["texto"], ls=-0.3, id="player-tempo"),
          ui.txt(CX + 24, py + 64, "Davi Matos", 12, 500, ui.FALANTES[0], id="player-falante")]
    bw = round(40 + ui.larg_texto("Áudio apagado após o processamento", 12, 600))
    bx = CX + CW - 24 - bw
    tx0, tx1 = CX + 124, bx - 24 - 70
    tw, ty = tx1 - tx0, py + 40
    pl.append(f'<clipPath id="cLinhaTempoV2"><rect x="{tx0}" y="{ty}" width="{tw}" height="12" rx="6"/></clipPath>')
    pl.append(ui.retangulo(tx0, ty, tw, 12, 6, C["neutro_bg"], id="linha-tempo-trilho"))
    segs = [(0, .09, 0), (.09, .21, 1), (.21, .33, 2), (.36, .47, 0), (.47, .58, 1), (.61, .74, 2), (.74, .86, 0), (.88, .99, 1)]
    sg = "".join(f'<rect id="linha-tempo-fala-{i + 1}" x="{round(tx0 + a * tw, 1)}" y="{ty}" width="{round((b - a) * tw - 1, 1)}" height="12" fill="{ui.FALANTES[c]}" opacity="0.85"/>' for i, (a, b, c) in enumerate(segs))
    pl.append(f'<g id="linha-tempo-falas" clip-path="url(#cLinhaTempoV2)">{sg}</g>')
    hx = tx0 + 0.66 * tw
    pl.append(ui.retangulo(round(hx - 1, 1), ty - 6, 2, 24, 1, C["texto"], op=0.4, id="linha-tempo-hover"))
    kx = tx0 + 0.597 * tw
    pl.append(ui.circulo(round(kx, 1), ty + 6, 9, "#FFFFFF", C["texto"], 3, id="linha-tempo-cabeca"))
    pl.append(ui.txt(tx1 + 16, ty + 10, "1:12:00", 12, 700, C["texto_sec"], id="player-duracao"))
    pl.append(ui.retangulo(bx, py + 30, bw, 32, 16, C["neutro_bg"], C["borda"], 1.5, id="selo-audio-apagado-fundo"))
    pl.append(ui.icone("lixeira", bx + 12, py + 39, 14, C["texto_sec"], 2, "selo-audio-apagado-icone"))
    pl.append(ui.txt(bx + 32, py + 50, "Áudio apagado após o processamento", 12, 600, C["texto_sec"], id="selo-audio-apagado-texto"))
    return ui.grupo("player-linha-do-tempo", *pl)


def tela_linha_do_tempo():
    ui.reiniciar_ids()
    H, s = capturar(v1.tela_reuniao)
    s = marca_menu(s)
    s = tirar_grupo(s, "player-linha-do-tempo", player_v2())
    salvar("30-linha-do-tempo.svg", H, [s])


# ============================================================ 31-34: falha por errorCode (dois cards) e linha do tempo no celular
# Mensagens iguais às de web/lib/failures.ts (contrato: docs/api-contrato.md, "Códigos de falha").
ETAPAS = ("Áudio recebido", "Transcrição", "Separação por falante", "Resumo")
FALHAS = [
    ("AUDIO_NOT_FOUND", "Não encontramos o áudio", "O arquivo desta reunião não estava mais no servidor quando fomos processar. Envie o áudio de novo.", "Enviar o áudio de novo", "enviar", 0),
    ("AUDIO_INVALID", "Não conseguimos ler o arquivo", "O áudio parece vazio ou corrompido. Confira se ele toca no seu computador e envie de novo, ou envie outro arquivo.", "Enviar outro áudio", "enviar", 0),
    ("AUDIO_TOO_LONG", "A reunião passa de 2 horas", "O limite é de 2 horas por arquivo. Corte o áudio em partes menores e envie cada parte separada.", "Enviar em partes", "enviar", 0),
    ("TRANSCRIPTION_FAILED", "A transcrição falhou", "Tentamos transcrever o áudio 3 vezes e não deu certo. Seu áudio continua guardado: é só reprocessar.", "Reprocessar", "reprocessar", 1),
    ("DIARIZATION_FAILED", "A separação por falante falhou", "A transcrição ficou pronta, mas não conseguimos separar quem falou o quê. Seu áudio continua guardado: é só reprocessar.", "Reprocessar", "reprocessar", 2),
    ("SUMMARY_FAILED", "O resumo falhou", "A transcrição e os falantes ficaram prontos, mas o resumo, as decisões e as tarefas não. Reprocesse para tentar de novo.", "Reprocessar", "reprocessar", 3),
    ("QUOTA_EXCEEDED", "A IA está no limite de uso", "O limite gratuito da IA que usamos acabou por agora. Ele é compartilhado e volta sozinho: aguarde alguns minutos e reprocesse.", "Reprocessar mais tarde", "aguardar", None),
    ("INTERNAL", "Algo deu errado", "Tivemos um problema do nosso lado ao processar esta reunião. Seu áudio continua guardado: tente reprocessar.", "Reprocessar", "reprocessar", None),
]
DICA = {"enviar": "O arquivo antigo não pode ser reprocessado.", "reprocessar": "Reprocessar não gasta sua cota do mês.", "aguardar": "A cota da IA volta em alguns minutos."}


def card_falha(x, y, w, f, id, h=None, centro=False):
    """Card principal: ícone, título curto, explicação e ação (botão primário + excluir)."""
    cod, tit, txt_, acao, tipo, _ = f
    ls_ = ui.quebrar(txt_, 15, w - 56)
    tl = ui.quebrar(tit, 22, w - 56)
    nat = 28 + 52 + 34 + 30 * (len(tl) - 1) + 18 + 23 * len(ls_) + 12 + 44 + 28 + 30
    y0 = y
    if h and h > nat and centro:
        y += (h - nat) / 2
    h = h or nat
    ty = y + 28 + 52 + 34
    by = ty + 30 * (len(tl) - 1) + 18 + 23 * len(ls_) + 12
    ic = "upload" if tipo == "enviar" else ("relogio" if tipo == "aguardar" else "alerta")
    p = [ui.card(x, y0, w, h, 24, "p", borda="#F2B8B8", id=id + "-fundo"),
         ui.retangulo(x + 28, y + 28, 52, 52, 16, C["erro_bg"], id=id + "-icone-fundo"),
         ui.icone(ic, x + 41, y + 41, 26, C["erro"], 2, id + "-icone"),
         ui.txt(x + 28, ty, "\n".join(tl), 22, 800, C["texto"], lh=1.3, ls=-0.4, id=id + "-titulo"),
         ui.txt(x + 28, ty + 30 * (len(tl) - 1) + 30, "\n".join(ls_), 15, 400, C["texto_sec"], lh=1.5, id=id + "-texto")]
    var = "secundario" if tipo == "aguardar" else "primario"
    bw = ui.botao_larg(acao, "md", "upload" if tipo == "enviar" else None)
    p.append(ui.botao(x + 28, by, acao, var, "md", "upload" if tipo == "enviar" else None, id=id + "-acao"))
    ew = ui.botao_larg("Excluir reunião", "md")
    if 28 + bw + 12 + ew + 28 <= w:
        p.append(ui.botao(x + 28 + bw + 12, by, "Excluir reunião", "secundario", "md", id=id + "-excluir"))
    p.append(ui.txt(x + 28, by + 44 + 26, DICA[tipo], 13, 400, C["texto_mudo"], id=id + "-dica"))
    return ui.grupo(id, *p), h


def card_aconteceu(x, y, w, h, f, id):
    """Card ao lado: etapas (qual falhou), código do erro e suporte."""
    cod, falhou = f[0], f[5]
    p = [ui.card(x, y, w, h, 24, "p", id=id + "-fundo"),
         ui.txt(x + 28, y + 44, "O que aconteceu", 18, 700, C["texto"], ls=-0.2, id=id + "-titulo")]
    for i, t in enumerate(ETAPAS):
        yy = y + 72 + i * 56
        if falhou is None:
            st = "ok" if i == 0 else "esp"
        else:
            st = "ok" if i < falhou else ("erro" if i == falhou else "esp")
        d = {"ok": "Concluída", "erro": "Falhou aqui", "esp": "Não chegou a rodar" if falhou is not None else "Interrompida"}[st]
        if i == 0 and st == "ok":
            d = "Arquivo enviado"
        cor = {"ok": C["sucesso"], "erro": C["erro"], "esp": C["borda_forte"]}[st]
        p.append(ui.circulo(x + 42, yy + 18, 13, cor if st != "esp" else "#FFFFFF", cor if st == "esp" else None, 2, id=f"{id}-etapa-{i + 1}-bolinha"))
        if st != "esp":
            p.append(ui.icone("check" if st == "ok" else "x", x + 35, yy + 11, 14, "#FFFFFF", 2.6, f"{id}-etapa-{i + 1}-icone"))
        if i < 3:
            p.append(ui.retangulo(x + 41, yy + 33, 2, 26, 1, C["borda"], id=f"{id}-etapa-{i + 1}-linha"))
        p.append(ui.txt(x + 70, yy + 15, t, 15, 700, C["erro"] if st == "erro" else (C["texto_mudo"] if st == "esp" else C["texto"]), id=f"{id}-etapa-{i + 1}-nome"))
        p.append(ui.txt(x + 70, yy + 34, d, 13, 400, C["texto_sec"], id=f"{id}-etapa-{i + 1}-desc"))
    ny = y + 72 + 4 * 56 + 4
    p.append(ui.retangulo(x + 24, ny, w - 48, 56, 14, C["fundo"], C["borda"], 1.5, id=id + "-codigo-fundo"))
    p.append(ui.txt(x + 40, ny + 23, "Código do erro", 12, 600, C["texto_sec"], id=id + "-codigo-rotulo"))
    p.append(ui.txt(x + 40, ny + 42, cod, 13, 700, C["texto"], id=id + "-codigo"))
    p.append(ui.botao(x + 24, y + h - 24 - 32, "Falar com o suporte", "fantasma", "sm", id=id + "-suporte"))
    return ui.grupo(id, *p)


def selo_falha(x, y, id="reuniao-status"):
    with selo_falhou():
        return ui.status(x, y, "erro", id=id)


def tela_falha_cards():
    ui.reiniciar_ids()
    H = 900
    f = FALHAS[4]
    p = [ui.txt(CX, 112, "Planejamento do Projeto X", 30, 800, C["texto"], ls=-0.8, id="reuniao-titulo"),
         ui.txt(CX, 140, "Terça, 24 de novembro de 2026 · 14:30 · 1 h 12 min", 15, 400, C["texto_sec"], id="reuniao-data"),
         selo_falha(CX, 158)]
    gy, wl = 214, 620
    wr = CW - wl - 24
    cl, h = card_falha(CX, gy, wl, f, "falha-card")
    h = max(h, 72 + 4 * 56 + 4 + 56 + 24 + 32 + 24)
    cl, _ = card_falha(CX, gy, wl, f, "falha-card", h, centro=True)
    p += [cl, card_aconteceu(CX + wl + 24, gy, wr, h, f, "falha-detalhes")]
    salvar("31-falha-dois-cards.svg", H, [marca_menu(v1.menu(H, 0)), v1.topo("", False, None, None, migalha="Minhas reuniões")] + p)


def tela_falha_mensagens():
    ui.reiniciar_ids()
    m, gap = 64, 24
    w = (W - 2 * m - gap) // 2
    p = [ui.txt(m, 84, "Mensagens de falha por errorCode", 30, 800, C["texto"], ls=-0.8, id="titulo-tela"),
         ui.txt(m, 116, "Card principal da tela de falha. Código vazio = sem falha; código desconhecido = INTERNAL.", 15, 400, C["texto_sec"], id="subtitulo-tela")]
    hs = [card_falha(0, 0, w, f, "medir")[1] for f in FALHAS]
    y = 156
    for r in range(4):
        hh = max(hs[2 * r], hs[2 * r + 1])
        for c in range(2):
            f = FALHAS[2 * r + c]
            x = m + c * (w + gap)
            p.append(ui.txt(x, y + 14, f[0], 13, 700, C["primaria_escura"], ls=0.6, id=f"codigo-{2 * r + c + 1}"))
            p.append(card_falha(x, y + 28, w, f, f"falha-{f[0].lower().replace('_', '-')}", hh)[0])
        y += 28 + hh + 32
    salvar("32-falha-mensagens.svg", y + 32, p)


def cab_mobile(titulo_linhas, meta):
    p = [mobile_status(),
         ui.grupo("voltar-seta", ui.icone("chevron", 12, 50, 22, C["texto_sec"], 2, "voltar-seta-icone"), transform="translate(46 0) scale(-1 1)"),
         ui.txt(40, 67, "Reuniões", 15, 600, C["texto_sec"], id="voltar"),
         ui.txt(16, 118, titulo_linhas, 24, 800, C["texto"], lh=1.2, ls=-0.6, id="titulo")]
    return p, 118 + 29 * titulo_linhas.count("\n")


def tela_mobile_falha():
    ui.reiniciar_ids()
    w = MW - 32
    f = FALHAS[4]
    p, ty = cab_mobile("Planejamento do\nProjeto X", None)
    p.append(ui.txt(16, ty + 26, "Ter, 24 nov · 14:30 · 1 h 12 min", 13, 400, C["texto_sec"], id="data"))
    p.append(selo_falha(16, ty + 40))
    cy = ty + 88
    cl, h = card_falha(16, cy, w, f, "falha-card")
    p.append(cl)
    hr = 72 + 4 * 56 + 4 + 56 + 24 + 32 + 24
    p.append(card_aconteceu(16, cy + h + 16, w, hr, f, "falha-detalhes"))
    H = cy + h + 16 + hr + 24 + 84
    p.append(ui.retangulo(MW / 2 - 67, H - 14, 134, 5, 3, C["texto"], id="indicador-inicio"))
    salvar("33-mobile-falha.svg", H, p, MW)


def player_mobile(y, w):
    """Linha do tempo no celular (web: AudioTimeline empilhado): tempo + falante, trilho, duração e selo embaixo."""
    x = 16
    h = 112
    pl = [ui.card(x, y, w, h, 20, "p", id="player-card"),
          ui.txt(x + 16, y + 34, "43:00", 20, 800, C["texto"], ls=-0.3, id="player-tempo"),
          ui.txt(x + 16, y + 52, "Davi Matos", 12, 500, ui.FALANTES[0], id="player-falante")]
    tx0, tx1 = x + 16 + 76 + 16, x + w - 16 - 50
    tw, ty = tx1 - tx0, y + 30
    pl.append(f'<clipPath id="cLinhaTempoMobile"><rect x="{tx0}" y="{ty}" width="{tw}" height="12" rx="6"/></clipPath>')
    pl.append(ui.retangulo(tx0, ty, tw, 12, 6, C["neutro_bg"], id="linha-tempo-trilho"))
    segs = [(0, .09, 0), (.09, .21, 1), (.21, .33, 2), (.36, .47, 0), (.47, .58, 1), (.61, .74, 2), (.74, .86, 0), (.88, .99, 1)]
    sg = "".join(f'<rect id="linha-tempo-fala-{i + 1}" x="{round(tx0 + a * tw, 1)}" y="{ty}" width="{round((b - a) * tw - 1, 1)}" height="12" fill="{ui.FALANTES[c]}" opacity="0.85"/>' for i, (a, b, c) in enumerate(segs))
    pl.append(f'<g id="linha-tempo-falas" clip-path="url(#cLinhaTempoMobile)">{sg}</g>')
    pl.append(ui.circulo(round(tx0 + 0.597 * tw, 1), ty + 6, 9, "#FFFFFF", C["texto"], 3, id="linha-tempo-cabeca"))
    pl.append(ui.txt(tx1 + 10, ty + 10, "1:12:00", 12, 700, C["texto_sec"], id="player-duracao"))
    bw = round(40 + ui.larg_texto("Áudio apagado após o processamento", 12, 600))
    pl.append(ui.retangulo(x + 16, y + 68, bw, 30, 15, C["neutro_bg"], C["borda"], 1.5, id="selo-audio-apagado-fundo"))
    pl.append(ui.icone("lixeira", x + 28, y + 76, 14, C["texto_sec"], 2, "selo-audio-apagado-icone"))
    pl.append(ui.txt(x + 48, y + 87, "Áudio apagado após o processamento", 12, 600, C["texto_sec"], id="selo-audio-apagado-texto"))
    return ui.grupo("player-linha-do-tempo", *pl), h


def tela_mobile_linha_do_tempo():
    """24-mobile-reuniao com a linha do tempo do app entre o cabeçalho e as abas (o selo "Áudio apagado" vai para o card)."""
    ui.reiniciar_ids()
    got = {}
    global salvar
    orig = salvar
    salvar = lambda nome, H, partes, w=W: got.update(p=partes)
    try:
        tela_mobile_reuniao()
    finally:
        salvar = orig
    partes = [s for s in got["p"] if not re.search(r'id="selo-(fundo|icone|texto)"', s)]
    i = next(k for k, s in enumerate(partes) if 'id="abas' in s)
    pl, h = player_mobile(233 - 8, MW - 32)
    corpo = partes[i:-2]
    out = partes[:i] + [pl, ui.grupo("conteudo", *corpo, transform=f"translate(0 {h + 16 - 8})")] + partes[-2:]
    salvar("34-mobile-linha-do-tempo.svg", MH, out, MW)


# ============================================================ 35-44: PRs #2, #5 e #6 (Em breve, fila/403/409/preferências, QA da marca)
# Espelham web/: SoonBadge e flags (lib/features.ts), queueText e toast do reprocessar (MeetingView),
# teto diário (UploadModal), PREFS só com e-mail fora do demo (AccountView), Welcome com logotipo, vazio de Tarefas.
def selo_em_breve(x, y, id, tam=11):
    """SoonBadge: pílula terra-soft com borda terra-line e "Em breve" em terra-dark."""
    w = round(16 + ui.larg_texto("Em breve", tam, 700))
    h = tam + 9
    return ui.grupo(id, ui.retangulo(x, y, w, h, h / 2, C["primaria_suave"], C["primaria_borda"], 1, id=id + "-fundo"),
                    ui.txt(x + w / 2, y + h / 2 + tam * 0.36, "Em breve", tam, 700, C["primaria_escura"], "middle", id=id + "-texto"))


def menu_v2(H, ativo, em_breve=True, uso=(1.58, 5, "1 h 35 de 5 h", 32), tarefas=0):
    """Menu lateral do app (símbolo terracota) com o selo Em breve no Perguntar (modo real, flag desligada)."""
    s = marca_menu(v1.menu(H, ativo, uso, tarefas))
    if em_breve:
        sel = selo_em_breve(SB - 16 - 14 - round(16 + ui.larg_texto("Em breve", 11, 700)), 88 + 2 * 50 + 12, "menu-item-3-em-breve")
        s = s[:s.rindex("</g>")] + sel + "</g>"
    return s


def nota(x, y, w, titulo, linhas, id):
    """Caixa de anotação (fora da tela): título e linhas com o comportamento do código."""
    h = 52 + 22 * len(linhas)
    p = [ui.retangulo(x, y, w, h, 16, "#FFFFFF", C["primaria_borda"], 1.5, dash="6 5", id=id + "-fundo"),
         ui.txt(x + 20, y + 30, titulo, 13, 700, C["primaria_escura"], ls=0.8, id=id + "-titulo")]
    for i, l in enumerate(linhas):
        p.append(ui.txt(x + 20, y + 56 + i * 22, l, 14, 400, C["texto_sec"], id=f"{id}-linha-{i + 1}"))
    return ui.grupo(id, *p), h


def cab_pagina(titulo, sub, acao=None):
    p = [ui.txt(CX, 76, titulo, 32, 800, C["texto"], ls=-1, id="titulo-pagina"),
         ui.txt(CX, 106, sub, 15, 400, C["texto_sec"], id="subtitulo-pagina")]
    if acao:
        p.append(acao)
    return p


def vazio_simbolo(cx, y, titulo, texto, botao=None, tam=96, id="estado-vazio", larg=420):
    """EmptyState do app: BrandMark (símbolo, até 96 px), título 24/800, texto 15 e ação opcional."""
    p = [simbolo(cx - tam / 2, y, tam, C["primaria"], id + "-simbolo"),
         ui.txt(cx, y + tam + 44, titulo, 24, 800, C["texto"], "middle", ls=-0.5, id=id + "-titulo")]
    ls_ = ui.quebrar(texto, 15, larg)
    p.append(ui.txt(cx, y + tam + 76, "\n".join(ls_), 15, 400, C["texto_sec"], "middle", lh=1.55, id=id + "-texto"))
    fim = y + tam + 76 + 23 * len(ls_)
    if botao:
        bw = ui.botao_larg(botao, "md")
        p.append(ui.botao(cx - bw / 2, fim + 12, botao, "primario", "md", id=id + "-acao"))
        fim += 64
    return ui.grupo(id, *p), fim


# ---------------------------------------------------------------- 35 Perguntar "Em breve" (PR #2)
def tela_perguntar_em_breve():
    ui.reiniciar_ids()
    H = 900
    sw = round(16 + ui.larg_texto("Em breve", 13, 700))
    p = cab_pagina("Perguntar", "Respostas só com base nas suas reuniões, sempre com o trecho de origem.",
                   selo_em_breve(CX + CW - sw - 8, 66, "titulo-em-breve", 13))
    g, _ = vazio_simbolo(CX + CW / 2, 220, "Perguntar chega em breve",
                         "Logo você vai poder perguntar sobre qualquer reunião e receber a resposta com o trecho de origem. "
                         "Enquanto isso, o resumo, as decisões e as tarefas de cada reunião já estão prontos.", "Ver minhas reuniões")
    p.append(g)
    salvar("35-perguntar-em-breve.svg", H, [menu_v2(H, 2)] + p)


# ---------------------------------------------------------------- 36 Compartilhar desabilitado (PR #2)
def tela_compartilhar_em_breve():
    ui.reiniciar_ids()
    H, s = reuniao_base()
    s = tirar_grupo(s, "menu-lateral", menu_v2(H, 0))
    s = tirar_grupo(s, "player-linha-do-tempo", player_v2())
    sw = round(16 + ui.larg_texto("Em breve", 11, 700))
    tw = ui.larg_texto("Compartilhar", 15, 600)
    bw = round(18 + 18 + 8 + tw + 8 + sw + 14)
    x = W - 68 - 16 - bw
    id = "barra-topo-acao"
    b = ui.grupo(id, ui.retangulo(x, 12, bw, 40, 20, C["desabilitado_bg"], id=id + "-fundo"),
                 ui.icone("compartilhar", x + 18, 23, 18, C["desabilitado_txt"], 2, id + "-icone"),
                 ui.txt(x + 44, 37, "Compartilhar", 15, 600, C["desabilitado_txt"], id=id + "-texto"),
                 selo_em_breve(round(x + 44 + tw + 8), 22, id + "-em-breve"))
    s = tirar_grupo(s, "barra-topo-acao", b)
    n, h = nota(CX, H + 24, CW, "COMPARTILHAR FORA DO DEMO (FLAG NEXT_PUBLIC_FEATURE_SHARE DESLIGADA)",
                ["Botão secundário desabilitado, com o selo Em breve e a dica “Compartilhar por link chega em breve”.",
                 "Não abre o modal nem chama a API. No demo (ou com a flag ligada), segue o quadro 14."], "nota-compartilhar")
    salvar("36-reuniao-compartilhar-em-breve.svg", H + 24 + h + 32, [s, n])


# ---------------------------------------------------------------- 37 Perguntar "Em breve" no celular (PR #2)
def mobile_nav_em_breve(ativo):
    s = mobile_nav(ativo, 0)
    cx = 49 + 2 * 97.3
    sel = selo_em_breve(round(cx + 2, 1), MH - 82, "nav-3-em-breve", 9)
    return s[:s.rindex("</g>")] + sel + "</g>"


def tela_mobile_perguntar_em_breve():
    ui.reiniciar_ids()
    p = [mobile_status(),
         ui.txt(16, 84, "Perguntar", 28, 800, C["texto"], ls=-0.8, id="titulo"),
         ui.avatar(MW - 16 - 36, 54, 36, "DM", 0, "avatar"),
         ui.txt(16, 112, "Respostas só com base nas suas reuniões,\nsempre com o trecho de origem.", 14, 400, C["texto_sec"], lh=1.45, id="subtitulo"),
         selo_em_breve(16, 144, "titulo-em-breve", 12)]
    g, _ = vazio_simbolo(MW / 2, 236, "Perguntar chega em breve",
                         "Logo você vai poder perguntar sobre qualquer reunião e receber a resposta com o trecho de origem. "
                         "Enquanto isso, o resumo, as decisões e as tarefas de cada reunião já estão prontos.", "Ver minhas reuniões", 80, larg=MW - 64)
    p.append(g)
    p.append(mobile_nav_em_breve(2))
    salvar("37-mobile-perguntar-em-breve.svg", MH, p, MW)


# ---------------------------------------------------------------- 38 Na fila com posição e previsão (PR #5)
def etapas_fila(x, y, w):
    """Na fila: "Enviado" concluído e as demais em espera (o app não destaca a etapa 2 enquanto está na fila)."""
    s = ui.etapas(x, y, w, ["Enviado", "Transcrevendo", "Separando falantes", "Resumindo"], 1, id="etapas")
    s = re.sub(r'<circle id="etapas-etapa-2-(halo|ponto)"[^>]*/>', "", s)
    s = re.sub(r'(<circle id="etapas-etapa-2" [^>]*?)fill="[^"]*"', rf'\1fill="#FFFFFF" stroke="{C["borda_forte"]}" stroke-width="2"', s)
    s = re.sub(r'(<text id="etapas-etapa-2-nome"[^>]*?)font-weight="600"([^>]*?)fill="[^"]*"', rf'\1font-weight="500"\2fill="{C["texto_mudo"]}"', s)
    return s


def fila_conteudo(pos_txt):
    p = [ui.txt(CX, 112, "Revisão do orçamento 2027", 30, 800, C["texto"], ls=-0.8, id="reuniao-titulo"),
         ui.status(CX + ui.larg_texto("Revisão do orçamento 2027", 30, 800) + 16, 90, "fila", id="reuniao-status"),
         ui.txt(CX, 140, "Enviado hoje às 10:40 · 1 h 03 min de áudio · idioma Português (Brasil)", 15, 400, C["texto_sec"], id="reuniao-data")]
    ey = 176
    p.append(ui.grupo("etapas-processamento", ui.card(CX, ey, CW, 148, 24, "p", id="andamento-card"),
                      ui.txt(CX + 32, ey + 42, "Andamento", 18, 700, C["texto"], ls=-0.2, id="andamento-titulo"),
                      ui.txt(CX + CW - 32, ey + 42, pos_txt, 14, 600, C["primaria_escura"], "end", id="andamento-previsao"),
                      etapas_fila(CX + 100, ey + 68, CW - 200)))
    gy = ey + 148 + 28
    cw_ = 560
    cx = CX + cw_ / 2
    e = [ui.card(CX, gy, cw_, 430, 28, "p", id="estado-fila-card"),
         ui.circulo(cx, gy + 140, 96, "url(#gHalo)", id="estado-fila-halo"),
         simbolo(cx - 44, gy + 96, 88, C["primaria"], "estado-fila-simbolo"),
         ui.txt(cx, gy + 252, "Na fila para processar", 22, 800, C["texto"], "middle", ls=-0.4, id="estado-fila-titulo")]
    ls_ = ui.quebrar(pos_txt + " Pode fechar a página: avisamos por e-mail quando estiver pronta.", 14, 440)
    e.append(ui.txt(cx, gy + 282, "\n".join(ls_), 14, 400, C["texto_sec"], "middle", lh=1.5, id="estado-fila-texto"))
    p.append(ui.grupo("estado-fila", *e))
    return p, gy


def tela_fila_posicao():
    ui.reiniciar_ids()
    H = 900
    H0, s = capturar(v1.tela_processando)
    prev = achar_grupo(s, "painel-previa")
    p, gy = fila_conteudo("Posição 2 na fila. Previsão: amanhã cedo.")
    n, h = nota(CX, H + 24, CW, "TEXTO DA FILA (queuePosition e etaText da API; ao vivo pelo SSE /events)",
                ["queuePosition > 0: “Posição 2 na fila. Previsão: amanhã cedo.”",
                 "queuePosition 0 ou ausente: “Sua reunião é a próxima. Previsão: em alguns minutos.”",
                 "Sem etaText: só a frase da posição. etaText vem pronto da API (em alguns minutos, em cerca de 1 hora, hoje à tarde, amanhã cedo…).",
                 "O mesmo texto aparece no Andamento e no card. Etapa e progresso chegam pelo SSE, sem recarregar; no fim, a página recarrega."], "nota-fila")
    salvar("38-fila-posicao.svg", H + 24 + h + 32, [menu_v2(H, 0), v1.topo("", False, None, None, migalha="Minhas reuniões")] + p + [prev, n])


def tela_mobile_fila():
    ui.reiniciar_ids()
    w = MW - 32
    p, ty = cab_mobile("Revisão do\norçamento 2027", None)
    p.append(ui.txt(16, ty + 26, "Hoje, 10:40 · 1 h 03 min", 13, 400, C["texto_sec"], id="data"))
    p.append(ui.status(16, ty + 40, "fila", id="reuniao-status"))
    cy = ty + 88
    p.append(ui.card(16, cy, w, 132, 20, "p", id="andamento-card"))
    p.append(ui.txt(32, cy + 34, "Andamento", 16, 700, C["texto"], id="andamento-titulo"))
    p.append(ui.txt(32, cy + 56, "Posição 2 na fila. Previsão: amanhã cedo.", 13, 600, C["primaria_escura"], id="andamento-previsao"))
    p.append(etapas_fila(52, cy + 72, w - 72).replace('font-size="13"', 'font-size="10"'))
    ey = cy + 132 + 16
    cx = MW / 2
    e = [ui.card(16, ey, w, 300, 24, "p", id="estado-fila-card"),
         ui.circulo(cx, ey + 92, 80, "url(#gHalo)", id="estado-fila-halo"),
         simbolo(cx - 36, ey + 56, 72, C["primaria"], "estado-fila-simbolo"),
         ui.txt(cx, ey + 176, "Na fila para processar", 20, 800, C["texto"], "middle", ls=-0.4, id="estado-fila-titulo"),
         ui.txt(cx, ey + 204, "\n".join(ui.quebrar("Posição 2 na fila. Previsão: amanhã cedo. Pode fechar a página: avisamos por e-mail quando estiver pronta.", 14, w - 48)), 14, 400, C["texto_sec"], "middle", lh=1.5, id="estado-fila-texto")]
    p.append(ui.grupo("estado-fila", *e))
    p.append(mobile_nav_em_breve(0))
    salvar("44-mobile-fila.svg", MH, p, MW)


# ---------------------------------------------------------------- 39 Reprocessar recusado (409) (PR #5)
def toast_app(x, y, texto, sub=None, w=380, id="toast"):
    """Toast do app (AppProvider): card branco, sino em círculo verde, texto 15/700 e fechar."""
    ls_ = ui.quebrar(texto, 15, w - 16 - 40 - 12 - 40, 700)
    h = max(72, 32 + 20 * len(ls_) + (18 if sub else 0))
    p = [ui.card(x, y, w, h, 16, "m", id=id + "-fundo"),
         ui.circulo(x + 36, y + h / 2, 20, C["sucesso_bg"], id=id + "-icone-fundo"),
         f'<path id="{id}-icone" transform="translate({x + 26} {y + h / 2 - 10}) scale({20 / 24:.4f})" d="M6 17V11a6 6 0 1 1 12 0v6l1.5 2h-15zM10 21h4" fill="none" stroke="{C["sucesso"]}" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"/>',
         ui.txt(x + 68, y + h / 2 - 10 * (len(ls_) - 1) + 5 - (9 if sub else 0), "\n".join(ls_), 15, 700, C["texto"], lh=1.35, id=id + "-texto"),
         ui.icone("x", x + w - 34, y + h / 2 - 9, 18, C["texto_mudo"], 2, id + "-fechar")]
    if sub:
        p.append(ui.txt(x + 68, y + h / 2 + 16, sub, 13, 400, C["texto_mudo"], id=id + "-sub"))
    return ui.grupo(id, *p)


def tela_reprocessar_409():
    ui.reiniciar_ids()
    H = 900
    f = FALHAS[3]
    p = [ui.txt(CX, 112, "Retro da sprint 12", 30, 800, C["texto"], ls=-0.8, id="reuniao-titulo"),
         ui.txt(CX, 140, "Sexta, 20 de novembro de 2026 · 16:00 · 1 h 05 min", 15, 400, C["texto_sec"], id="reuniao-data"),
         selo_falha(CX, 158)]
    gy, wl = 214, 620
    wr = CW - wl - 24
    _, h = card_falha(CX, gy, wl, f, "falha-card")
    h = max(h, 72 + 4 * 56 + 4 + 56 + 24 + 32 + 24)
    cl, _ = card_falha(CX, gy, wl, f, "falha-card", h, centro=True)
    p += [cl, card_aconteceu(CX + wl + 24, gy, wr, h, f, "falha-detalhes")]
    p.append(toast_app(W - 24 - 380, 80, "Não há o que reprocessar nesta reunião.", id="toast-409"))
    n, hn = nota(CX, H + 24, CW, "REPROCESSAR RECUSADO (POST /reprocess → 409)",
                 ["A mensagem da API vira o texto do toast. Ex.: “Só dá para reprocessar reuniões que falharam.” ou “Não há o que reprocessar nesta reunião.”",
                  "Sem conexão ou outro erro: “Não foi possível reprocessar. Tente de novo.” Com 202, a reunião volta para a fila (quadro 38)."], "nota-409")
    salvar("39-reprocessar-409.svg", H + 24 + hn + 32, [menu_v2(H, 0), v1.topo("", False, None, None, migalha="Minhas reuniões")] + p + [n])


# ---------------------------------------------------------------- 40 Envio: formatos novos e teto diário (403) (PR #5)
FORMATOS = ["MP3", "M4A", "WAV", "WEBM", "OGG", "MP4"]


def modal_envio_v2(x, y, w, h, tipo, id):
    p = [ui.sombra(x, y, w, h, 28, "g", id + "-sombra"),
         ui.retangulo(x, y, w, h, 28, "#FFFFFF", C["borda"], 1.5, id=id + "-fundo"),
         ui.txt(x + 28, y + 52, "Enviar áudio", 22, 800, C["texto"], ls=-0.5, id=id + "-titulo"),
         ui.icone("x", x + w - 48, y + 28, 20, C["texto_mudo"], 2, id + "-fechar")]
    by = y + h - 28 - 40
    if tipo == "normal":
        p.append(ui.upload_area(x + 28, y + 84, w - 56, 250, "normal", "Arraste o áudio para cá", "MP3, M4A, WAV, WEBM, OGG ou MP4 · até 500 MB e 2 horas", id=id + "-area"))
        p.append(ui.txt(x + w / 2, y + 362, "A Ouvira apaga o arquivo assim que terminar de processar.", 13, 400, C["texto_sec"], "middle", id=id + "-nota"))
        p.append(ui.botao(x + w - 28 - ui.botao_larg("Cancelar", "md"), by, "Cancelar", "secundario", "md", id=id + "-botao-2"))
        return ui.grupo(id, *p)
    arq = {"formato": ("ata-reuniao.docx", "184 KB · Documento do Word", True),
           "diario": ("reuniao-diretoria.m4a", "48 MB · 52 min", False)}[tipo]
    fy = y + 80
    erro_arq = arq[2]
    p.append(ui.retangulo(x + 28, fy, w - 56, 76, 16, C["erro_bg"] if erro_arq else "#FFFFFF", "#F2B8B8" if erro_arq else C["borda"], 1.5, id=id + "-arquivo-fundo"))
    p.append(ui.retangulo(x + 44, fy + 16, 44, 44, 12, "#FFFFFF" if erro_arq else C["primaria_suave"], id=id + "-arquivo-icone-fundo"))
    p.append(ui.icone("alerta" if erro_arq else "microfone", x + 55, fy + 27, 22, C["erro"] if erro_arq else C["primaria"], 1.9, id + "-arquivo-icone"))
    p.append(ui.txt(x + 104, fy + 33, arq[0], 15, 600, C["texto"], id=id + "-arquivo-nome"))
    p.append(ui.txt(x + 104, fy + 54, arq[1], 13, 400, C["texto_sec"], id=id + "-arquivo-detalhe"))
    p.append(ui.icone("x", x + w - 28 - 34, fy + 28, 18, C["texto_mudo"], 2, id + "-arquivo-remover"))
    ey = fy + 100
    if tipo == "formato":
        tit, msg = "Esse formato não é aceito", "Aceitamos MP3, M4A, WAV, WEBM, OGG e MP4. Se for outro tipo de áudio ou vídeo, converta antes de enviar."
    else:
        tit, msg = "Você chegou ao limite de hoje", "Você atingiu o limite diário de 120 minutos de áudio. Tente de novo amanhã."
    p.append(ui.icone("alerta", x + 28, ey, 20, C["erro"], 2, id + "-erro-icone"))
    p.append(ui.txt(x + 58, ey + 16, tit, 16, 700, C["erro"], id=id + "-erro-titulo"))
    ls_ = ui.quebrar(msg, 14, w - 56 - 30)
    p.append(ui.txt(x + 58, ey + 42, "\n".join(ls_), 14, 400, C["texto_sec"], lh=1.55, id=id + "-erro-texto"))
    yy = ey + 42 + 22 * len(ls_) + 14
    if tipo == "formato":
        p.append(ui.txt(x + 28, yy + 16, "FORMATOS ACEITOS", 12, 700, C["texto_sec"], ls=1.0, id=id + "-dica-rotulo"))
        cx, cy = x + 28, yy + 28
        for i, t in enumerate(FORMATOS):
            if cx + ui.chip_larg(t, "check") > x + w - 28:
                cx, cy = x + 28, cy + 44
            p.append(ui.chip(cx, cy, t, False, "check", id=f"{id}-dica-{i + 1}"))
            cx += ui.chip_larg(t, "check") + 8
    else:
        p.append(ui.txt(x + 28, yy + 14, "Uso em dezembro", 13, 600, C["texto_sec"], id=id + "-uso-rotulo"))
        p.append(ui.txt(x + w - 28, yy + 14, "1 h 35 de 5 h", 13, 700, C["texto"], "end", id=id + "-uso-valor"))
        p.append(ui.barra_progresso(x + 28, yy + 26, w - 56, 32, None, id=id + "-uso-barra"))
        p.append(ui.retangulo(x + 28, yy + 54, w - 56, 62, 14, C["fundo"], C["borda"], 1.5, id=id + "-info-fundo"))
        p.append(ui.icone("info", x + 44, yy + 74, 20, C["primaria"], 2, id + "-info-icone"))
        p.append(ui.txt(x + 76, yy + 82, "O teto diário vale para cada pessoa", 14, 600, C["texto"], id=id + "-info-texto"))
        p.append(ui.txt(x + 76, yy + 100, "A cota da IA é dividida entre todos. Ainda sobra no mês.", 12, 400, C["texto_sec"], id=id + "-info-sub"))
    b1 = "Escolher outro arquivo"
    p.append(ui.botao(x + w - 28 - ui.botao_larg(b1, "md"), by, b1, "primario", "md", id=id + "-botao-1"))
    p.append(ui.botao(x + w - 28 - ui.botao_larg(b1, "md") - 12 - ui.botao_larg("Cancelar", "md"), by, "Cancelar", "secundario", "md", id=id + "-botao-2"))
    return ui.grupo(id, *p)


def tela_envio_limite_diario():
    ui.reiniciar_ids()
    H = 720
    mw, mh, gap = 440, 480, 36
    x0 = (W - (3 * mw + 2 * gap)) // 2
    p = [ui.txt(W / 2, 64, "Enviar áudio: formatos da API e teto diário", 26, 800, C["texto"], "middle", ls=-0.6, id="titulo-tela"),
         ui.txt(W / 2, 92, "Formatos iguais aos da API (mp3, m4a, wav, webm, ogg, mp4). O 403 diz qual limite: o do mês (quadro 07) ou o teto diário.", 15, 400, C["texto_sec"], "middle", id="subtitulo-tela")]
    for i, (t, r) in enumerate((("normal", "1 · Escolher arquivo"), ("formato", "2 · Formato inválido"), ("diario", "3 · Teto diário (403)"))):
        x = x0 + i * (mw + gap)
        rw = round(32 + ui.larg_texto(r, 13, 700))
        p.append(ui.retangulo(x, 128, rw, 28, 14, C["primaria_suave"], C["primaria_borda"], 1.5, id=f"rotulo-{i + 1}-fundo"))
        p.append(ui.txt(x + 16, 147, r, 13, 700, C["primaria_escura"], id=f"rotulo-{i + 1}"))
        p.append(modal_envio_v2(x, 176, mw, mh, t, f"modal-{t}"))
    salvar("40-envio-limite-diario.svg", H, p)


# ---------------------------------------------------------------- 41 Conta fora do demo: só a preferência de e-mail (PR #5)
def tela_conta_modo_real():
    ui.reiniciar_ids()
    H, s = capturar(v1.tela_conta)
    s = tirar_grupo(s, "menu-lateral", menu_v2(H, 3))
    for k in (2, 3):
        s = tirar_grupo(s, f"preferencia-{k}-toggle")
        s = re.sub(r'<text id="preferencia-%d-(titulo|descricao)".*?</text>' % k, "", s, flags=re.S)
        s = re.sub(r'<rect id="preferencia-%d-divisor"[^>]*/>' % k, "", s)
    s = re.sub(r'<rect id="preferencia-1-divisor"[^>]*/>', "", s)
    s = s.replace(">Avisar por e-mail quando a reunião ficar pronta<", ">Me avisar por e-mail quando a reunião ficar pronta<")
    s = re.sub(r'(id="preferencias-card[^"]*"[^>]*?height=")300', r"\g<1>150", s)
    s = re.sub(r'(<rect id="preferencias-card[^"]*"[^>]*?height=")300', r"\g<1>150", s)
    s = re.sub(r'(<rect[^>]*id="preferencias-card[^"]*"[^>]*?)height="300"', r'\1height="150"', s)
    n, h = nota(CX, H + 24, CW, "PREFERÊNCIAS FORA DO DEMO",
                ["Só “Me avisar por e-mail” existe na API (PATCH /api/me { notifyEmail }).",
                 "“Resumo semanal” e “Gerar tarefas automaticamente” aparecem só no modo demo (quadro 07 da v1) até o backend ter."], "nota-preferencias")
    salvar("41-conta-modo-real.svg", H + 24 + h + 32, [s, n])


# ---------------------------------------------------------------- 42 Boas-vindas com o logotipo (PR #6)
def tela_boas_vindas_logo():
    ui.reiniciar_ids()
    s = onb_secao(1, 0)
    s = trocar_imagem(s, "onb-logo", lambda x, y, w, h: simbolo(x, y + 2, 32, C["primaria"], "onb-logo-simbolo"))
    s = re.sub(r'<circle id="onb-halo"[^>]*/>', "", s)
    s = trocar_imagem(s, "onb-guara", lambda x, y, w, h: ui.circulo(W / 2, 90 + 172, 110, "url(#gHalo)", id="onb-halo") + simbolo(W / 2 - 48, 90 + 124, 96, C["primaria"], "onb-simbolo"))
    salvar("42-boas-vindas-logotipo.svg", 840, [s])


# ---------------------------------------------------------------- 43 Tarefas: vazio de busca e de filtro (PR #6)
def tarefas_vazio_secao(termo, ativo, contagens):
    p = [menu_v2(900, 1, tarefas=4),
         ui.txt(CX, 76, "Todas as tarefas", 32, 800, C["texto"], ls=-1, id="titulo-pagina"),
         ui.txt(CX, 106, "Reunidas de todas as suas reuniões. Marque como feita e a reunião de origem é atualizada.", 15, 400, C["texto_sec"], id="subtitulo-pagina"),
         ui.busca(CX, 136, CW, "Buscar tarefas", termo or None, "foco" if termo else "normal", id="busca-tarefas")]
    x = CX
    for i, t in enumerate(contagens):
        p.append(ui.chip(x, 200, t, i == ativo, id=f"filtro-{i + 1}"))
        x += ui.chip_larg(t) + 8
    vy = 264
    p.append(ui.retangulo(CX, vy, CW, 300, 24, "#FFFFFF", C["borda"], 1.5, op=None, dash="7 6", id="vazio-fundo"))
    cx = CX + CW / 2
    p.append(simbolo(cx - 48, vy + 48, 96, C["primaria"], "vazio-simbolo"))
    tit = f"Nenhuma tarefa com “{termo}”" if termo else "Nenhuma tarefa neste filtro"
    sub = "Tente outra palavra ou limpe a busca." if termo else "Troque o filtro acima para ver as outras."
    p.append(ui.txt(cx, vy + 186, tit, 17, 700, C["texto"], "middle", id="vazio-titulo"))
    p.append(ui.txt(cx, vy + 212, sub, 14, 400, C["texto_sec"], "middle", id="vazio-texto"))
    return "".join(p)


def tela_tarefas_vazio_busca():
    ui.reiniciar_ids()
    H = 640
    a = secao("tarefas-busca", 0, H, tarefas_vazio_secao("reembolso", 0, ("Abertas · 0", "Concluídas · 0", "Só as minhas · 0")))
    ui.reiniciar_ids(500)
    b = secao("tarefas-filtro", H + 48, H, unico(tarefas_vazio_secao(None, 1, ("Abertas · 4", "Concluídas · 0", "Só as minhas · 2")), "-b"))
    salvar("43-tarefas-vazio-busca.svg", H * 2 + 48, [a, faixa("faixa-filtro", H, "FILTRO SEM TAREFAS"), b])


if __name__ == "__main__":
    tela_onboarding()
    tela_busca()
    tela_envio_erros()
    tela_transcricao()
    tela_tarefas_reuniao()
    tela_falha()
    tela_editando()
    tela_compartilhar()
    tela_toast()
    tela_tarefas_vazio()
    tela_perguntar_vazio()
    tela_excluir_conta()
    tela_404()
    tela_mobile_reunioes()
    tela_mobile_reuniao()
    tela_mobile_enviar()
    tela_lista_selos()
    tela_processando_horizontal()
    tela_entrar_centralizado()
    tela_mobile_entrar()
    tela_linha_do_tempo()
    tela_falha_cards()
    tela_falha_mensagens()
    tela_mobile_falha()
    tela_mobile_linha_do_tempo()
    tela_perguntar_em_breve()
    tela_compartilhar_em_breve()
    tela_mobile_perguntar_em_breve()
    tela_fila_posicao()
    tela_reprocessar_409()
    tela_envio_limite_diario()
    tela_conta_modo_real()
    tela_boas_vindas_logo()
    tela_tarefas_vazio_busca()
    tela_mobile_fila()
