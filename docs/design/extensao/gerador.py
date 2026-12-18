"""Gera as telas da extensão do Chrome (popup 360 px) em docs/design/extensao/.
Rodar da raiz do projeto: python3 -I docs/design/extensao/gerador.py"""
import os, sys
_AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(_AQUI, "..", "componentes"))
import ui
from ui import COR, txt, retangulo, circulo, caminho, grupo, icone

W = 360
VERM = "#B91C1C"


def svg(w, h, corpo, titulo):
    return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" viewBox="0 0 {w} {h}">'
            f'<title>{titulo}</title><defs>{ui.defs()}</defs>{corpo}</svg>')


def salvar(nome, conteudo):
    with open(os.path.join(_AQUI, nome), "w", encoding="utf-8") as f:
        f.write(conteudo)
    print(nome, round(len(conteudo) / 1024), "KB")


def popup(nome, h, titulo, montar, logado=True, avatar="normal"):
    ui.reiniciar_ids()
    p = [ui.sombra(0, 0, W, h, 12, "p", "popup-sombra") if False else "",
         retangulo(0.5, 0.5, W - 1, h - 1, 12, COR["fundo"], COR["borda"], 1, id="popup-fundo"),
         cabecalho(logado, avatar)]
    p += montar(h)
    salvar(nome, svg(W, h, grupo("popup", *p), titulo))


def cabecalho(logado, avatar="normal"):
    """avatar: normal | aberto (confirmação de sair aberta) | bloqueado (gravando: não dá para sair, #268)."""
    p = [ui.icone_app(16, 12, 28, "cabecalho-icone"),
         txt(52, 32, "Ouvira", 17, 800, COR["texto"], ls=-0.3, id="cabecalho-nome")]
    if logado:
        if avatar == "aberto":
            p.append(circulo(330, 26, 17, "none", COR["primaria"], 2, op=0.45, id="cabecalho-avatar-foco"))
        a = ui.avatar(316, 12, 28, "DM", 0, id="cabecalho-avatar")
        p.append(f'<g id="cabecalho-avatar-bloqueado" opacity="0.55">{a}</g>' if avatar == "bloqueado" else a)
    p.append(ui.divisor(0, 52, W, id="cabecalho-divisor"))
    return grupo("cabecalho", *p)


def fonte_meet(x, y, tam=36):
    """Glifo genérico de câmera (não é a marca do Google)."""
    k = tam / 36
    return grupo("glifo-video",
                 retangulo(x, y, tam, tam, 10, COR["neutro_bg"], COR["borda"], 1, id="glifo-video-fundo"),
                 retangulo(x + 8 * k, y + 11 * k, 14 * k, 14 * k, 3 * k, COR["texto_sec"], id="glifo-video-corpo"),
                 caminho(f"M{x + 24 * k} {y + 16 * k} L{x + 29 * k} {y + 13 * k} V{y + 23 * k} L{x + 24 * k} {y + 20 * k} Z",
                         COR["texto_sec"], 1, COR["texto_sec"], id="glifo-video-lente"))


def rodape(h, texto="Ouvira · Plano gratuito"):
    return txt(W / 2, h - 16, texto, 11.5, 500, COR["texto_mudo"], "middle", id="rodape-texto")


def rodape_legal(h, pre):
    """#359: rodapé da tela Entrar, com os Termos de uso e a Política de privacidade como links (duas linhas)."""
    tam = 11.5
    linhas = [(h - 31, [("Ao entrar, você aceita os ", False, "rodape-legal-1"), ("Termos de uso", True, "rodape-termos")]),
              (h - 15, [("e a ", False, "rodape-legal-2"), ("Política de privacidade", True, "rodape-privacidade"),
                        (".", False, "rodape-legal-3")])]
    out = []
    for y, partes in linhas:
        larg = [ui.larg_texto(t, tam, 600 if lk else 500) for t, lk, _ in partes]
        x = (W - sum(larg)) / 2
        for (t, lk, i), w in zip(partes, larg):
            out.append(txt(round(x, 1), y, t, tam, 600 if lk else 500,
                           COR["primaria_escura"] if lk else COR["texto_mudo"],
                           id=f"{pre}-{i}", deco="underline" if lk else None))
            x += w
    return out


def google_g(x, y, s=20):
    k = s / 24
    return (f'<g id="logo-google" transform="translate({x} {y}) scale({round(k, 4)})">'
            '<path d="M22.56 12.25c0-.78-.07-1.53-.2-2.25H12v4.26h5.92c-.26 1.37-1.04 2.53-2.21 3.31v2.77h3.57c2.08-1.92 3.28-4.74 3.28-8.09z" fill="#4285F4"/>'
            '<path d="M12 23c2.97 0 5.46-.98 7.28-2.66l-3.57-2.77c-.98.66-2.23 1.06-3.71 1.06-2.86 0-5.29-1.93-6.16-4.53H2.18v2.84C3.99 20.53 7.7 23 12 23z" fill="#34A853"/>'
            '<path d="M5.84 14.09c-.22-.66-.35-1.36-.35-2.09s.13-1.43.35-2.09V7.07H2.18C1.43 8.55 1 10.22 1 12s.43 3.45 1.18 4.93l3.66-2.84z" fill="#FBBC05"/>'
            '<path d="M12 5.38c1.62 0 3.06.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.18 7.07l3.66 2.84c.87-2.6 3.3-4.53 6.16-4.53z" fill="#EA4335"/></g>')


# ---------------------------------------------------------------- 01
def entrar(h):
    cx = W / 2
    return [
        circulo(cx, 150, 90, "url(#gHalo)", id="entrar-halo"),
        ui.simbolo(cx - 36, 114, 72, "entrar-simbolo"),
        txt(cx, 252, "Conecte sua conta Ouvira", 20, 800, COR["texto"], "middle", ls=-0.4, id="entrar-titulo"),
        txt(cx, 282, "\n".join(ui.quebrar("Entre para gravar reuniões do Meet e do Teams e receber o resumo por e-mail.", 14, 290)),
            14, 400, COR["texto_sec"], "middle", lh=1.5, id="entrar-texto"),
        ui.botao(16, 346, "Entrar com Google", "secundario", "lg", None, w=328, id="entrar-botao"),
        google_g(round(cx - ui.larg_texto("Entrar com Google", 16, 600) / 2 - 32, 1), 360, 20),
        ui.divisor(16, 427, 140, "entrar-ou-linha-esq"),
        txt(cx, 432, "ou", 13, 500, COR["texto_mudo"], "middle", id="entrar-ou"),
        ui.divisor(204, 427, 140, "entrar-ou-linha-dir"),
        ui.botao(16, 450, "Entrar com e-mail", "fantasma", "lg", None, w=328, id="entrar-email"),
        txt(cx, 524, "Sem bot na chamada. A gente só ouve a aba.", 12, 500, COR["texto_mudo"], "middle", id="entrar-nota"),
        *rodape_legal(h, "entrar"),
    ]



def entrar_so_email(h):
    """#338: sem o client id do Google (fora do demo), a tela Entrar mostra só o e-mail."""
    cx = W / 2
    return [
        circulo(cx, 150, 90, "url(#gHalo)", id="so-email-halo"),
        ui.simbolo(cx - 36, 114, 72, "so-email-simbolo"),
        txt(cx, 252, "Conecte sua conta Ouvira", 20, 800, COR["texto"], "middle", ls=-0.4, id="so-email-titulo"),
        txt(cx, 282, "\n".join(ui.quebrar("Entre para gravar reuniões do Meet e do Teams e receber o resumo por e-mail.", 14, 290)),
            14, 400, COR["texto_sec"], "middle", lh=1.5, id="so-email-texto"),
        ui.campo(16, 342, 328, "E-mail", "voce@empresa.com", id="so-email-campo"),
        ui.botao(16, 422, "Enviar código", "primario", "lg", None, w=328, id="so-email-enviar"),
        txt(cx, 500, "Sem bot na chamada. A gente só ouve a aba.", 12, 500, COR["texto_mudo"], "middle", id="so-email-nota"),
        *rodape_legal(h, "so-email"),
    ]

def codigo(h):
    cx = W / 2
    p = [txt(cx, 112, "Digite o código", 20, 800, COR["texto"], "middle", ls=-0.4, id="codigo-titulo"),
         txt(cx, 142, "Enviamos um código para", 14, 400, COR["texto_sec"], "middle", id="codigo-texto-1"),
         txt(cx, 164, "ana@empresa.com", 14, 700, COR["texto"], "middle", id="codigo-email")]
    x0 = (W - (6 * 44 + 5 * 8)) / 2
    for i in range(6):
        x = x0 + i * 52
        foco = i == 3
        p.append(retangulo(x, 196, 44, 52, 12, "#FFFFFF", COR["primaria"] if foco else COR["borda"], 2 if foco else 1.5, id=f"codigo-caixa-{i + 1}"))
        if i < 3:
            p.append(txt(x + 22, 231, "482"[i], 22, 700, COR["texto"], "middle", id=f"codigo-digito-{i + 1}"))
    p += [ui.botao(16, 276, "Entrar", "primario", "lg", None, w=328, id="codigo-entrar"),
          txt(cx, 354, "Reenviar em 0:42", 13, 500, COR["texto_sec"], "middle", id="codigo-reenviar"),
          ui.botao(16, 376, "Trocar e-mail", "fantasma", "md", None, w=328, id="codigo-trocar"),
          rodape(h, "O código vale por 10 minutos")]
    return p


# ---------------------------------------------------------------- 02
def pronto(h):
    d = 82  # campo de título (#213) empurra o resto para baixo
    p = [
        ui.card(16, 68, 328, 64, 16, "p", id="aba-card"),
        fonte_meet(28, 82),
        txt(76, 95, "Reunião no Google Meet", 15, 700, COR["texto"], id="aba-titulo"),
        circulo(82, 111, 4, COR["sucesso"], id="aba-ponto"),
        txt(92, 115, "aba atual", 13, 500, COR["sucesso"], id="aba-sub"),
        ui.campo(16, 148, 328, "Título da reunião", "", valor="Planejamento do Q1", id="titulo-reuniao"),
        ui.dropdown(16, 148 + d, 328, "Tipo de reunião", "Reunião geral", id="tipo-reuniao"),
        ui.botao(16, 244 + d, "Começar a gravar", "primario", "lg", "microfone", w=328, id="comecar"),
        ui.divisor(16, 322 + d, 328, id="uso-divisor"),
        ui.barra_progresso(16, 340 + d, 328, 32, "Uso do mês · 3h 12min de 10h", id="uso-mes"),
        txt(16, 392 + d, "Restam 42 minutos hoje.", 12, 400, COR["texto_sec"], id="uso-hoje"),  # teto do dia (#474)
        ui.icone("cadeado", 16, 418 + d, 14, COR["texto_mudo"], 2, "privacidade-icone"),
        txt(36, 430 + d, "Só a aba é gravada. Seu microfone fica de fora.", 12, 400, COR["texto_mudo"], id="privacidade-nota"),
        # Atalho de teclado (#194): a tecla atual vem de chrome.commands.
        txt(16, 462 + d, "Atalho:", 12, 400, COR["texto_sec"], id="atalho-rotulo"),
        retangulo(62, 448 + d, 82, 20, 4, COR["neutro_bg"], COR["borda"], 1, id="atalho-tecla-fundo"),
        txt(103, 462 + d, "Alt+Shift+O", 12, 600, COR["texto"], "middle", id="atalho-tecla"),
        txt(152, 462 + d, "começa e para a gravação.", 12, 400, COR["texto_sec"], id="atalho-nota"),
    ]
    p += recentes(16, 486 + d)  # abaixo da linha do atalho (#194)
    # #473: no fim da tela, para quem testa o beta avisar quando algo dá errado.
    p.append(ui.botao(16, 660 + d, "Enviar feedback", "fantasma", "md", None, w=328, id="abrir-feedback"))
    return p


# ---------------------------------------------------------------- 02h (#473)
def feedback(h):
    texto = "A pílula sumiu quando troquei de aba no Meet e só voltou depois de recarregar."
    return [
        txt(16, 92, "Enviar feedback", 20, 800, COR["texto"], ls=-0.4, id="feedback-titulo"),
        txt(16, 118, "\n".join(ui.quebrar("Conte o que deu errado ou o que poderia ser melhor. A versão da extensão e a plataforma da reunião vão junto.", 13, 328)),
            13, 400, COR["texto_sec"], lh=1.45, id="feedback-explica"),
        txt(16, 186, "Seu feedback", 13, 600, COR["texto_sec"], id="feedback-rotulo"),
        retangulo(13, 195, 334, 134, 15, "none", COR["primaria"], 3, op=0.2, id="feedback-halo"),
        retangulo(16, 198, 328, 128, 12, "#FFFFFF", COR["primaria"], 2, id="feedback-caixa"),
        txt(30, 224, "\n".join(ui.quebrar(texto, 15, 300)), 15, 400, COR["texto"], lh=1.45, id="feedback-valor"),
        ui.botao(16, 346, "Enviar", "primario", "lg", None, w=328, id="feedback-enviar"),
        ui.botao(16, 410, "Cancelar", "fantasma", "md", None, w=328, id="feedback-cancelar"),
    ]


# Sair da conta pelo avatar (#268): um clique abre a confirmação; o foco começa em "Cancelar".
SAIR_D = 112  # altura da caixa de confirmação, que empurra a tela para baixo


def pronto_sair(h):
    caixa = grupo("sair",
                  ui.card(16, 64, 328, 100, 14, "p", id="sair-caixa"),
                  txt(32, 92, "Sair da conta davi@empresa.com?", 14, 500, COR["texto"], id="sair-pergunta"),
                  ui.botao(32, 108, "Cancelar", "secundario", "md", None, "foco", w=142, id="sair-cancelar"),
                  ui.botao(186, 108, "Sair", "primario", "md", None, w=142, id="sair-confirmar"))
    return [caixa, grupo("sair-tela-pronto", *pronto(h - SAIR_D), transform=f"translate(0 {SAIR_D})")]


def gravando_sair_bloqueado(h):
    dica = "Dá para sair da conta depois de parar a gravação"
    w = 306
    return gravando(h) + [grupo("sair-dica",
                                retangulo(W - 16 - w, 46, w, 30, 8, COR["texto"], id="sair-dica-fundo"),
                                txt(W - 16 - w / 2, 65, dica, 12, 500, "#FFFFFF", "middle", id="sair-dica-texto"))]


# Últimas reuniões (#196): título, data e status; clicar abre a reunião no app web.
RECENTES = [("Daily do time", "Hoje, 09:30", "Processando", "andamento"),
            ("1:1 com a Ana", "Ontem, 16:00", "Pronta", "ok"),
            ("Cliente · proposta", "12/12, 10:00", "Erro", "erro")]


def recentes(x, y):
    tons = {"ok": ("#DCFCE7", COR["sucesso"]), "erro": ("#FEE2E2", COR["erro"]), "andamento": (COR["neutro_bg"], COR["texto_sec"])}
    p = [txt(x, y + 14, "Últimas reuniões", 13, 600, COR["texto_sec"], id="recentes-titulo")]
    for i, (t, q, st, tom) in enumerate(RECENTES):
        yy = y + 26 + i * 48
        fundo, cor = tons[tom]
        lw = round(len(st) * 6.6 + 16)
        p += [txt(x + 10, yy + 20, t, 13, 600, COR["texto"], id=f"recente-{i + 1}-titulo"),
              txt(x + 10, yy + 37, q, 12, 400, COR["texto_mudo"], id=f"recente-{i + 1}-quando"),
              retangulo(x + 318 - lw, yy + 14, lw, 22, 11, fundo, id=f"recente-{i + 1}-status-fundo"),
              txt(x + 318 - lw / 2, yy + 29, st, 12, 600, cor, "middle", id=f"recente-{i + 1}-status")]
    return p


# ---------------------------------------------------------------- 03
MSG = "Oi! Vou gravar o áudio desta reunião com a Ouvira para gerar o resumo. Tudo bem?"


def consentimento(h):
    linhas = ui.quebrar(MSG, 14, 270)
    mh = 28 + 21 * len(linhas)
    return [
        circulo(32, 82, 16, COR["aviso_bg"], id="aviso-selo"),
        ui.icone("alerta", 24, 74, 16, COR["aviso"], 2.2, "aviso-icone"),
        txt(58, 88, "Avise os participantes", 18, 800, COR["texto"], ls=-0.3, id="aviso-titulo"),
        txt(16, 124, "\n".join(ui.quebrar("Quem está na chamada precisa saber que o áudio vai ser gravado. Cole esta mensagem no chat do Meet:", 14, 328)),
            14, 400, COR["texto_sec"], lh=1.5, id="aviso-texto"),
        retangulo(16, 192, 328, mh, 14, COR["primaria_suave"], COR["primaria_borda"], 1, id="mensagem-fundo"),
        retangulo(16, 192, 4, mh, 2, COR["primaria"], id="mensagem-barra"),
        txt(34, 218, "\n".join(linhas), 14, 500, COR["texto"], lh=1.5, id="mensagem-texto"),
        ui.botao(16, 192 + mh + 16, "Copiar mensagem", "secundario", "md", "link", w=328, id="copiar"),
        ui.checkbox(16, 192 + mh + 80, "Já avisei", False, id="ja-avisei"),
        ui.botao(16, 192 + mh + 118, "Cancelar", "fantasma", "lg", None, w=104, id="cancelar"),
        ui.botao(128, 192 + mh + 118, "Gravar", "primario", "lg", "microfone", "desabilitado", w=216, id="gravar"),
        txt(W / 2, 192 + mh + 188, "O botão Gravar libera depois que você marcar \"Já avisei\".", 12, 400, COR["texto_mudo"], "middle", id="aviso-rodape"),
    ]


# ---------------------------------------------------------------- 04
def onda(x, y, w, h, n=34):
    import math
    p = []
    gap = w / n
    for i in range(n):
        a = 0.25 + 0.75 * abs(math.sin(i * 0.55) * math.cos(i * 0.21 + 1))
        bh = max(6, h * a)
        cor = COR["primaria"] if i < n - 8 else COR["pessego"]
        p.append(retangulo(round(x + i * gap, 1), round(y + (h - bh) / 2, 1), 5, round(bh, 1), 2.5, cor,
                           op=1 if i < n - 8 else 0.8, id=f"onda-barra-{i + 1}"))
    return grupo("onda-audio", *p)


DESCARTE_D = 52   # botão "Descartar gravação" (#357) abaixo de Pausar/Parar
CONFIRMA_D = 118  # caixa de confirmação do descarte, no lugar do botão


def gravando(h, descarte=False, falhou=False):
    """descarte=True: a confirmação de descartar aberta (#357), com o foco em "Cancelar".
    falhou=True: o descarte não rodou; o aviso fica na tela Gravando, acima do botão (#357)."""
    d = CONFIRMA_D if descarte else DESCARTE_D
    topo = []
    if falhou:
        faixa, fh = aviso(16, 364, 328, "Não conseguimos descartar a gravação. Tente de novo.", "aviso", "descarte-nao-rodou")
        topo, d = [faixa], d + fh + 12
    if descarte:
        pergunta = ui.quebrar("Apagar esta gravação? Nada desta reunião vai ser guardado.", 14, 296)
        meio = [ui.card(16, 364, 328, 106, 14, "p", id="descartar-caixa"),
                txt(30, 388, "\n".join(pergunta), 14, 500, COR["texto"], lh=1.4, id="descartar-pergunta"),
                ui.botao(30, 418, "Cancelar", "secundario", "md", None, "foco", w=146, id="descartar-cancelar"),
                ui.botao(184, 418, "Apagar", "perigo", "md", None, w=146, id="descartar-apagar")]
    else:
        meio = [ui.botao(16, 364 + d - DESCARTE_D, "Descartar gravação", "fantasma", "md", None, w=328, id="descartar-gravacao")]
    return [
        circulo(W / 2 - 74, 104, 14, VERM, op=0.16, id="rec-halo-externo"),
        circulo(W / 2 - 74, 104, 9, VERM, op=0.28, id="rec-halo"),
        circulo(W / 2 - 74, 104, 5, VERM, id="rec-ponto"),
        txt(W / 2 - 58, 110, "Gravando", 17, 700, COR["texto"], id="rec-rotulo"),
        txt(W / 2 + 28, 110, "· 00:23:41", 17, 700, COR["texto_sec"], id="rec-tempo"),
        txt(W / 2, 140, "Google Meet · aba atual · Reunião geral", 13, 500, COR["texto_sec"], "middle", id="rec-origem"),
        ui.card(16, 164, 328, 112, 20, "p", id="onda-card"),
        onda(36, 184, 288, 72),
        ui.botao(16, 300, "Pausar", "secundario", "lg", None, w=140, id="pausar"),
        ui.botao(164, 300, "Parar", "primario", "lg", None, w=180, id="parar-enviar"),
        *topo,
        *meio,
        ui.icone("cadeado", 20, 377 + d, 15, COR["texto_sec"], 2, "nota-icone"),
        txt(41, 389 + d, "Áudio guardado por 1 ano ·\nvocê pode apagar quando quiser", 12.5, 400, COR["texto_sec"], lh=1.45, id="nota-apagar"),
        txt(W / 2, 440 + d, "Pode trocar de aba: a gravação continua.", 12, 400, COR["texto_mudo"], "middle", id="nota-aba"),
    ] + atalho_pausar(470 + d)


def descarte_falhou(h):
    """#357: descartou ao vivo, mas o servidor não confirmou o apagamento da parcial."""
    texto = ("Apagamos a gravação daqui, mas não conseguimos confirmar que o que já tinha ido ao vivo foi apagado. "
             "Abra a reunião no app e apague por lá.")
    faixa, fh = aviso(16, 148, 328, texto, "aviso", "descarte-falhou")
    y = 148 + fh + 16
    return [
        ui.card(16, 68, 328, 64, 16, "p", id="descarte-aba-card"),
        fonte_meet(28, 82),
        txt(76, 95, "Reunião no Google Meet", 15, 700, COR["texto"], id="descarte-aba-titulo"),
        circulo(82, 111, 4, COR["sucesso"], id="descarte-aba-ponto"),
        txt(92, 115, "aba atual", 13, 500, COR["sucesso"], id="descarte-aba-sub"),
        faixa,
        txt(32, y - 4, "Abrir a reunião", 13, 600, COR["primaria"], id="descarte-abrir"),
        ui.dropdown(16, y + 20, 328, "Tipo de reunião", "Reunião geral", id="descarte-tipo-reuniao"),
        ui.botao(16, y + 116, "Começar a gravar", "primario", "lg", "microfone", w=328, id="descarte-comecar"),
    ]


def atalho_pausar(y):
    """Atalho de pausar (#309): a tecla atual vem de chrome.commands."""
    resto = " pausa a gravação."
    x = round((W - (82 + ui.larg_texto(resto, 12, 400))) / 2)
    return [retangulo(x, y - 14, 82, 20, 4, COR["neutro_bg"], COR["borda"], 1, id="atalho-pausar-tecla-fundo"),
            txt(x + 41, y, "Alt+Shift+P", 12, 600, COR["texto"], "middle", id="atalho-pausar-tecla"),
            txt(x + 82, y, resto, 12, 400, COR["texto_mudo"], id="atalho-pausar-nota")]


MSG_SEM_SOM = "Não estamos ouvindo nada. Confira se o som da reunião está ligado."


def gravando_sem_som(h):
    """#195: 60 s seguidos sem som na aba e no microfone. O aviso some sozinho quando o som volta."""
    faixa, fh = aviso(16, 158, 328, MSG_SEM_SOM, "aviso", "sem-som")
    y = 158 + fh + 12
    return [
        circulo(W / 2 - 74, 104, 14, VERM, op=0.16, id="mudo-rec-halo-externo"),
        circulo(W / 2 - 74, 104, 9, VERM, op=0.28, id="mudo-rec-halo"),
        circulo(W / 2 - 74, 104, 5, VERM, id="mudo-rec-ponto"),
        txt(W / 2 - 58, 110, "Gravando", 17, 700, COR["texto"], id="mudo-rec-rotulo"),
        txt(W / 2 + 28, 110, "· 00:23:41", 17, 700, COR["texto_sec"], id="mudo-rec-tempo"),
        txt(W / 2, 140, "Google Meet · aba atual · Reunião geral", 13, 500, COR["texto_sec"], "middle", id="mudo-rec-origem"),
        faixa,
        ui.card(16, y, 328, 112, 20, "p", id="mudo-onda-card"),
        retangulo(36, y + 54, 288, 4, 2, COR["borda"], id="mudo-onda-linha"),
        ui.botao(16, y + 136, "Pausar", "secundario", "lg", None, w=140, id="mudo-pausar"),
        ui.botao(164, y + 136, "Parar", "primario", "lg", None, w=180, id="mudo-parar-enviar"),
        txt(W / 2, y + 220, "Pode trocar de aba: a gravação continua.", 12, 400, COR["texto_mudo"], "middle", id="mudo-nota-aba"),
    ]


def gravando_ao_vivo(h):
    """Plano pago (#141): o áudio vai em trechos enquanto grava; selo "Ao vivo" e link para a transcrição no app."""
    lw = 82
    return [
        circulo(W / 2 - 74, 104, 14, VERM, op=0.16, id="vivo-rec-halo-externo"),
        circulo(W / 2 - 74, 104, 9, VERM, op=0.28, id="vivo-rec-halo"),
        circulo(W / 2 - 74, 104, 5, VERM, id="vivo-rec-ponto"),
        txt(W / 2 - 58, 110, "Gravando", 17, 700, COR["texto"], id="vivo-rec-rotulo"),
        txt(W / 2 + 28, 110, "· 00:23:41", 17, 700, COR["texto_sec"], id="vivo-rec-tempo"),
        txt(W / 2, 140, "Google Meet · aba atual · Reunião geral", 13, 500, COR["texto_sec"], "middle", id="vivo-rec-origem"),
        grupo("selo-ao-vivo",
              retangulo(W / 2 - lw / 2, 156, lw, 26, 13, COR["primaria_suave"], COR["primaria_borda"], 1, id="selo-ao-vivo-fundo"),
              circulo(W / 2 - lw / 2 + 16, 169, 3.5, COR["primaria_escura"], id="selo-ao-vivo-ponto"),
              txt(W / 2 - lw / 2 + 26, 173.5, "Ao vivo", 12, 600, COR["primaria_escura"], id="selo-ao-vivo-texto")),
        ui.card(16, 196, 328, 112, 20, "p", id="vivo-onda-card"),
        onda(36, 216, 288, 72),
        ui.botao(16, 332, "Pausar", "secundario", "lg", None, w=140, id="vivo-pausar"),
        ui.botao(164, 332, "Parar", "primario", "lg", None, w=180, id="vivo-parar"),
        ui.botao(16, 396, "Ver a transcrição ao vivo", "fantasma", "md", None, w=328, id="vivo-ver"),
        ui.icone("cadeado", 20, 457, 15, COR["texto_sec"], 2, "vivo-nota-icone"),
        txt(41, 469, "Áudio guardado por 1 ano ·\nvocê pode apagar quando quiser", 12.5, 400, COR["texto_sec"], lh=1.45, id="vivo-nota-apagar"),
        txt(W / 2, 520, "Pode trocar de aba: a gravação continua.", 12, 400, COR["texto_mudo"], "middle", id="vivo-nota-aba"),
    ]


# ---------------------------------------------------------------- 05
def enviando(h):
    return [
        txt(16, 92, "Salvando na sua conta…", 20, 800, COR["texto"], ls=-0.4, id="envio-titulo"),
        txt(16, 116, "Reunião geral · 00:41:08", 13, 500, COR["texto_sec"], id="envio-sub"),
        ui.card(16, 140, 328, 84, 20, "p", id="envio-card"),
        ui.barra_progresso(32, 162, 296, 0, "Salvando o áudio na sua conta", indeterminado=True, id="envio-progresso"),
        txt(32, 212, "Mantenha a internet ligada até terminar.", 12, 400, COR["texto_mudo"], id="envio-dica"),
        txt(16, 262, "Próximas etapas", 13, 700, COR["texto_sec"], id="etapas-rotulo"),
        ui.etapas(44, 282, 272, ["Salvando", "Na fila", "Transcrevendo"], 0, id="envio-etapas"),
        ui.divisor(16, 366, 328, id="envio-divisor"),
        ui.icone("info", 16, 386, 18, COR["info"], 2, "envio-info-icone"),
        txt(42, 395, "\n".join(ui.quebrar("Depois de salvar você pode fechar este popup. Avisamos por e-mail quando o resumo ficar pronto.", 13, 300)),
            13, 400, COR["texto_sec"], lh=1.5, id="envio-info"),
    ]


# ---------------------------------------------------------------- 06
# Reunião enviada (#252): o popup consulta o status a cada 10 s e mostra Processando…, Pronta ou Falhou.
FASES_ENVIADA = {
    "processando": ("Processando…", COR["neutro_bg"], COR["texto_sec"], "A Ouvira está transcrevendo. Fica pronta em alguns minutos."),
    "pronta": ("Pronta", "#DCFCE7", COR["sucesso"], "A transcrição e o resumo estão prontos."),
    "falhou": ("Falhou", "#FEE2E2", COR["erro"], "Não conseguimos processar esta reunião. Veja os detalhes na Ouvira."),
}


def enviado(fase="processando"):
    def montar(h):
        cx = W / 2
        rotulo, fundo, cor, explica = FASES_ENVIADA[fase]
        pref = "ok-" + fase
        lw = round(ui.larg_texto(rotulo, 13, 600) + 24)
        p = [
            circulo(cx, 150, 90, "url(#gHalo)", id=pref + "-halo"),
            ui.simbolo(cx - 34, 116, 68, pref + "-simbolo"),
            txt(cx, 254, "Reunião enviada", 22, 800, COR["texto"], "middle", ls=-0.4, id=pref + "-titulo"),
            retangulo(cx - lw / 2, 270, lw, 24, 12, fundo, id=pref + "-status-fundo"),
            txt(cx, 287, rotulo, 13, 600, cor, "middle", id=pref + "-status"),
            txt(cx, 322, "\n".join(ui.quebrar(explica, 14, 290)), 14, 400, COR["texto_sec"], "middle", lh=1.5, id=pref + "-texto"),
        ]
        y = 370
        if fase == "pronta":
            p.append(ui.botao(16, y, "Abrir na Ouvira", "primario", "lg", None, w=328, id=pref + "-abrir"))
            y += 56
        p += [ui.botao(16, y, "Gravar outra reunião", "fantasma", "md", None, w=328, id=pref + "-outra"),
              rodape(h, "Áudio guardado por 1 ano · você pode apagar quando quiser")]
        return p
    return montar


# ---------------------------------------------------------------- 07
def erro(h):
    cx = W / 2
    passos = ["Confirme que está na aba da reunião (Meet ou Teams).",
              "Clique no ícone da Ouvira e, no aviso do Chrome, permita compartilhar o áudio da aba.",
              "Se o aviso não aparecer, recarregue a aba da reunião e tente de novo."]
    p = [circulo(cx, 118, 76, "url(#gHalo)", id="erro-halo"),
         ui.simbolo(cx - 34, 84, 68, "erro-simbolo"),
         circulo(cx + 42, 140, 16, COR["erro"], "#FFFFFF", 3, id="erro-selo"),
         ui.icone("alerta", cx + 34, 132, 16, "#FFFFFF", 2.2, "erro-selo-icone"),
         txt(cx, 206, "Não conseguimos capturar\no áudio desta aba", 19, 800, COR["texto"], "middle", lh=1.25, ls=-0.3, id="erro-titulo"),
         ui.card(16, 258, 328, 188, 16, "p", id="erro-card")]
    y = 282
    for i, s in enumerate(passos):
        l = ui.quebrar(s, 13, 260)
        p.append(circulo(40, y - 4, 11, COR["primaria_suave"], COR["primaria_borda"], 1, id=f"passo-{i + 1}-bola"))
        p.append(txt(40, y, str(i + 1), 12, 700, COR["primaria_escura"], "middle", id=f"passo-{i + 1}-num"))
        p.append(txt(62, y, "\n".join(l), 13, 400, COR["texto"], lh=1.45, id=f"passo-{i + 1}-texto"))
        y += 19 * len(l) + 18
    p.append(ui.botao(16, 466, "Tentar de novo", "primario", "lg", None, w=328, id="erro-tentar"))
    p.append(txt(cx, 536, "Ainda não deu? Ver ajuda", 13, 600, COR["primaria_escura"], "middle", deco="underline", id="erro-ajuda"))
    return p


# ---------------------------------------------------------------- 08
def pilula(arrastando=False, pausado=False, sem_som=False, recolhida=False):
    """Pílula sobre a chamada; arrastando=True no meio do arraste (#211); pausado=True parada (#212); sem_som=True com o aviso (#195);
    recolhida=True só com o ponto e o tempo, e o aviso de sem som continua à vista (#310)."""
    ui.reiniciar_ids()
    p = [retangulo(0, 0, 800, 450, 0, "#2B2B2E", id="meet-fundo")]
    nomes = ["AL", "BR", "CM", "DF", "EG", "VC"]
    tw, th, gx, gy = 244, 150, 12, 12
    x0, y0 = 16, 64
    tons = ["#4A4A4F", "#424247", "#505055", "#3E3E43", "#47474C", "#3B3B40"]
    for i, n in enumerate(nomes):
        c, r = i % 3, i // 3
        x, y = x0 + c * (tw + gx), y0 + r * (th + gy)
        p.append(retangulo(x, y, tw, th, 12, tons[i], id=f"grade-quadro-{i + 1}"))
        p.append(circulo(x + tw / 2, y + th / 2 - 8, 26, "#6B6B72", id=f"grade-avatar-{i + 1}"))
        p.append(txt(x + tw / 2, y + th / 2 + 1, n, 17, 600, "#E5E5E8", "middle", id=f"grade-iniciais-{i + 1}"))
        p.append(retangulo(x + 10, y + th - 28, 70, 18, 9, "#000000", op=0.35, id=f"grade-nome-fundo-{i + 1}"))
    p.append(retangulo(0, 0, 800, 48, 0, "#222225", id="meet-topo"))
    p.append(retangulo(16, 18, 120, 10, 5, "#4A4A4F", id="meet-topo-titulo"))
    p.append(retangulo(0, 394, 800, 56, 0, "#222225", id="meet-barra"))
    for i in range(5):
        p.append(circulo(300 + i * 52, 422, 18, "#3B3B40", id=f"meet-botao-{i + 1}"))
    p.append(retangulo(300 + 5 * 52 - 18, 404, 58, 36, 18, "#8E3A3A", id="meet-sair"))
    # pílula
    px, py, pw, ph = 408, 60, 380, 44
    if recolhida:
        pw = 122
        px = 800 - 12 - pw
        p.append(ui.sombra(px, py, pw, ph, 22, "m", "pilula-sombra"))
        p.append(retangulo(px, py, pw, ph, 22, COR["escuro"], "#44403C", 1, id="pilula-fundo"))
        p.append(ui.icone_app(px + 10, py + 11, 22, "pilula-icone"))
        p.append(circulo(px + 49, py + 22, 10, VERM, op=0.3, id="pilula-halo"))
        p.append(circulo(px + 49, py + 22, 5, VERM, id="pilula-ponto"))
        p.append(txt(px + 64, py + 27, "12:04", 14, 600, "#C9D3E0", id="pilula-tempo"))
        p.append(txt(px + pw / 2, py + ph + 20, "Clique para expandir", 12, 500, "#C9D3E0", "middle", id="pilula-expandir-nota"))
        linhas = ui.quebrar(MSG_SEM_SOM, 13, 236)
        ah = 20 + 18 * len(linhas)
        p.append(ui.sombra(524, 136, 260, ah, 12, "m", "pilula-aviso-sombra"))
        p.append(retangulo(524, 136, 260, ah, 12, COR["aviso_bg"], "#F5D98B", 1, id="pilula-aviso-fundo"))
        p.append(txt(536, 158, "\n".join(linhas), 13, 500, "#7C3F06", lh=1.4, id="pilula-aviso-texto"))
        salvar("08e-pilula-recolhida.svg", svg(800, 450, grupo("tela-meet-recolhida", *p),
                                               "Pílula da Ouvira recolhida, com o aviso de sem som à vista"))
        return
    if arrastando:
        # lugar padrão (duplo clique volta para lá) e a pílula sendo levada para baixo à esquerda
        p.append(retangulo(px, py, pw, ph, 22, "none", "#8FA0B5", 1.5, dash="6 5", id="pilula-lugar-padrao"))
        p.append(txt(px + pw / 2, py + ph + 20, "Duplo clique volta para cá", 12, 500, "#C9D3E0", "middle", id="pilula-lugar-nota"))
        px, py = 40, 326
    p.append(ui.sombra(px, py, pw, ph, 22, "g" if arrastando else "m", "pilula-sombra"))
    p.append(retangulo(px, py, pw, ph, 22, COR["escuro"], "#44403C", 1, id="pilula-fundo"))
    p.append(ui.icone_app(px + 10, py + 11, 22, "pilula-icone"))
    cinza = "#8FA0B5"
    if not pausado:
        p.append(circulo(px + 49, py + 22, 10, VERM, op=0.3, id="pilula-halo"))
    p.append(circulo(px + 49, py + 22, 5, cinza if pausado else VERM, id="pilula-ponto"))
    p.append(txt(px + 64, py + 27, "Pausado" if pausado else "Ouvira gravando", 14, 600, "#FFFFFF", id="pilula-texto"))
    # medidor de volume (#253): 4 barrinhas; acesas em céu, apagadas em navy claro, paradas quando pausada
    for b, hb in enumerate((5, 8, 11, 14)):
        acesa = not pausado and not sem_som and b < 3  # sem som: tudo apagado
        p.append(retangulo(px + 190 + b * 5, py + 29 - hb, 3, hb, 1, "#CFE0F2" if acesa else "#2A3B55",
                           id=f"pilula-medidor-{b + 1}"))
    p.append(txt(px + 216, py + 27, "12:04", 14, 600, "#C9D3E0", id="pilula-tempo"))
    # pausar/retomar (#212): fundo neutro, para não competir com o parar
    p.append(circulo(px + 290, py + 22, 14, "#2A3B55", id="pilula-pausar-fundo"))
    if pausado:
        p.append(caminho(f"M{px + 286} {py + 16} L{px + 296} {py + 22} L{px + 286} {py + 28} Z", fill="#FFFFFF", id="pilula-retomar-icone"))
    else:
        p.append(retangulo(px + 285, py + 16, 3, 12, 1, "#FFFFFF", id="pilula-pausar-barra-1"))
        p.append(retangulo(px + 292, py + 16, 3, 12, 1, "#FFFFFF", id="pilula-pausar-barra-2"))
    p.append(circulo(px + 324, py + 22, 14, VERM, id="pilula-parar-fundo"))
    p.append(retangulo(px + 319, py + 17, 10, 10, 2, "#FFFFFF", id="pilula-parar-icone"))
    # recolher (#310): seta discreta no fim; recolhida fica só o ponto e o tempo
    p.append(caminho(f"M{px + 352} {py + 17} L{px + 357} {py + 22} L{px + 352} {py + 27}", "#C9D3E0", 2, id="pilula-recolher-icone"))
    if arrastando:
        # cursor de mão fechada sobre o texto
        cx, cy = px + 120, py + 30
        p.append(caminho(f"M{cx} {cy + 4} v-7 a2 2 0 0 1 4 0 v3 v-4 a2 2 0 0 1 4 0 v4 v-3 a2 2 0 0 1 4 0 v3 v-1 a2 2 0 0 1 4 0 "
                         f"v7 a7 7 0 0 1 -7 7 h-3 a7 7 0 0 1 -6 -4 Z", "#0E1A2B", 1.4, "#FFFFFF", id="pilula-cursor"))
        salvar("08c-pilula-arrastando.svg", svg(800, 450, grupo("tela-meet-arraste", *p),
                                                "Pílula da Ouvira sendo arrastada pela videochamada"))
        return
    if pausado:
        salvar("08d-pilula-pausada.svg", svg(800, 450, grupo("tela-meet-pausada", *p), "Pílula da Ouvira com a gravação pausada"))
        return
    if sem_som:
        # #195: aviso logo abaixo da pílula, some quando o som volta.
        linhas = ui.quebrar(MSG_SEM_SOM, 13, 236)
        ah = 20 + 18 * len(linhas)
        p.append(ui.sombra(524, 112, 260, ah, 12, "m", "pilula-aviso-sombra"))
        p.append(retangulo(524, 112, 260, ah, 12, COR["aviso_bg"], "#F5D98B", 1, id="pilula-aviso-fundo"))
        p.append(txt(536, 134, "\n".join(linhas), 13, 500, "#7C3F06", lh=1.4, id="pilula-aviso-texto"))
        salvar("08b-pilula-sem-som.svg", svg(800, 450, grupo("tela-meet-sem-som", *p), "Pílula com o aviso de gravação sem som"))
        return
    salvar("08-pilula-no-meet.svg", svg(800, 450, grupo("tela-meet-generica", *p), "Pílula flutuante da Ouvira sobre uma videochamada"))


# ---------------------------------------------------------------- 00
def icones():
    ui.reiniciar_ids()
    Wc, Hc = 640, 480
    p = [retangulo(0, 0, Wc, Hc, 0, COR["fundo"], id="icones-fundo"),
         txt(32, 44, "Ícone na barra de ferramentas", 20, 800, COR["texto"], ls=-0.3, id="icones-titulo"),
         txt(32, 68, "Ícones da extensão (extension/public/icons) · linha de cima: normal · linha de baixo: com selo de gravando", 13, 400, COR["texto_sec"], id="icones-sub")]
    tams = [16, 32, 48, 128]
    xs = [48, 140, 260, 440]
    for lin, (y, selo) in enumerate(((100, False), (270, True))):
        for t, x in zip(tams, xs):
            yy = y + (128 - t) / 2 if t < 128 else y
            p.append(ui.marca_icone(x, yy, t, f"icone-{t}{'-gravando' if selo else ''}"))
            if selo:
                r = max(4.5, t * 0.17)
                cx, cy = x + t - r * 0.55, yy + t - r * 0.55
                p.append(circulo(round(cx, 1), round(cy, 1), round(r, 1), VERM, "#FFFFFF", max(1, t / 28), id=f"selo-gravando-{t}"))
            if lin == 0 or True:
                p.append(txt(x + t / 2, y + 150, f"{t} px", 12, 600, COR["texto_sec"], "middle", id=f"legenda-{t}{'-gravando' if selo else ''}"))
    p.append(txt(32, 458, "O selo vermelho aparece só enquanto a gravação está ativa.", 12, 400, COR["texto_mudo"], id="icones-nota"))
    # simulação de barra do navegador
    salvar("00-icones-toolbar.svg", svg(Wc, Hc, grupo("icones-toolbar", *p), "Ícones da extensão"))


def verificacao():
    """Janela que a extensão abre (launchWebAuthFlow) para o Turnstile antes de pedir o código: página /extensao/captcha/ do web."""
    ui.reiniciar_ids()
    Wj, Hj = 480, 520
    cx = Wj / 2
    p = [retangulo(0.5, 0.5, Wj - 1, Hj - 1, 12, COR["fundo"], COR["borda"], 1, id="janela-fundo"),
         retangulo(0.5, 0.5, Wj - 1, 36, 12, COR["neutro_bg"], id="janela-barra"),
         retangulo(0.5, 24, Wj - 1, 12, 0, COR["neutro_bg"], id="janela-barra-base"),
         txt(16, 23, "ouvira.app/extensao/captcha", 12, 500, COR["texto_sec"], id="janela-endereco"),
         ui.divisor(0, 36, Wj, id="janela-divisor"),
         retangulo(40, 72, Wj - 80, 400, 12, "#FFFFFF", COR["borda"], 1, id="verificacao-cartao"),
         ui.simbolo(cx - 22, 100, 44, "verificacao-simbolo"),
         txt(cx, 186, "Confirme que você é uma pessoa", 22, 800, COR["texto"], "middle", ls=-0.6, id="verificacao-titulo"),
         txt(cx, 218, "\n".join(ui.quebrar("Depois disso, esta janela fecha sozinha e o código chega no seu e-mail.", 15, 320)),
             15, 400, COR["texto_sec"], "middle", lh=1.5, id="verificacao-texto"),
         retangulo(cx - 150, 278, 300, 65, 8, COR["fundo"], COR["borda_forte"], 1, dash="4 4", id="verificacao-captcha"),
         txt(cx, 316, "Verificação anti-robô (Cloudflare Turnstile)", 12, 500, COR["texto_mudo"], "middle", id="verificacao-captcha-texto"),
         txt(cx, 440, "Só aparece quando o captcha está ligado na API.", 12, 400, COR["texto_mudo"], "middle", id="verificacao-nota")]
    salvar("01c-verificacao.svg", svg(Wj, Hj, grupo("verificacao", *p), "Ouvira · Verificação anti-robô da extensão"))


# ---------------------------------------------------------------- #169: sessão expirada, API fora, envio que falhou
def aviso(x, y, w, texto, tipo="info", pref="aviso"):
    """Faixa de aviso do popup (.msg): fundo suave, barra à esquerda e texto em até 3 linhas."""
    fundo, borda, barra, cor = ((COR["primaria_suave"], COR["primaria_borda"], COR["primaria"], COR["texto"]) if tipo == "info"
                                else (COR["aviso_bg"], "#F5D98B", COR["aviso"], "#7C3F06"))
    linhas = ui.quebrar(texto, 13, w - 32)
    h = 22 + 19 * len(linhas)
    return grupo(pref,
                 retangulo(x, y, w, h, 14, fundo, borda, 1, id=pref + "-fundo"),
                 retangulo(x, y, 4, h, 2, barra, id=pref + "-barra"),
                 txt(x + 16, y + 26, "\n".join(linhas), 13, 500, cor, lh=1.45, id=pref + "-texto")), h


def entrar_expirada(h):
    cx = W / 2
    faixa, fh = aviso(16, 270, 328, "Sua sessão expirou. Entre de novo.", "info", "expirou")
    return [
        circulo(cx, 150, 90, "url(#gHalo)", id="expirou-halo"),
        ui.simbolo(cx - 36, 114, 72, "expirou-simbolo"),
        txt(cx, 252, "Conecte sua conta Ouvira", 20, 800, COR["texto"], "middle", ls=-0.4, id="expirou-titulo"),
        faixa,
        ui.botao(16, 346, "Entrar com Google", "secundario", "lg", None, w=328, id="expirou-google"),
        google_g(round(cx - ui.larg_texto("Entrar com Google", 16, 600) / 2 - 32, 1), 360, 20),
        ui.divisor(16, 427, 140, "expirou-ou-linha-esq"),
        txt(cx, 432, "ou", 13, 500, COR["texto_mudo"], "middle", id="expirou-ou"),
        ui.divisor(204, 427, 140, "expirou-ou-linha-dir"),
        ui.botao(16, 450, "Entrar com e-mail", "fantasma", "lg", None, w=328, id="expirou-email"),
        *rodape_legal(h, "expirou"),
    ]


def pronto_api_fora(h):
    faixa, fh = aviso(16, 148, 328, "Não conseguimos falar com a Ouvira agora. Tente de novo em instantes. Dá para gravar: o áudio fica guardado e vai quando a conexão voltar.", "aviso", "api-fora")
    y = 148 + fh + 16
    return [
        ui.card(16, 68, 328, 64, 16, "p", id="fora-aba-card"),
        fonte_meet(28, 82),
        txt(76, 95, "Reunião no Google Meet", 15, 700, COR["texto"], id="fora-aba-titulo"),
        circulo(82, 111, 4, COR["sucesso"], id="fora-aba-ponto"),
        txt(92, 115, "aba atual", 13, 500, COR["sucesso"], id="fora-aba-sub"),
        faixa,
        ui.dropdown(16, y, 328, "Tipo de reunião", "Reunião geral", id="fora-tipo-reuniao"),
        ui.botao(16, y + 96, "Começar a gravar", "primario", "lg", "microfone", w=328, id="fora-comecar"),
        ui.icone("cadeado", 16, y + 172, 14, COR["texto_mudo"], 2, "fora-privacidade-icone"),
        txt(36, y + 184, "Só a aba é gravada. Seu microfone fica de fora.", 12, 400, COR["texto_mudo"], id="fora-privacidade-nota"),
    ]


# #251: escolher o microfone. A lista aparece quando "Incluir meu microfone" está marcado.
MICROFONES = ("Padrão do sistema", "Headset USB", "Microfone interno")


def pronto_microfone(sumiu=False):
    pref = "mic-sumiu" if sumiu else "mic"

    def montar(h):
        p = [
            ui.card(16, 68, 328, 64, 16, "p", id=pref + "-aba-card"),
            fonte_meet(28, 82),
            txt(76, 95, "Reunião no Google Meet", 15, 700, COR["texto"], id=pref + "-aba-titulo"),
            circulo(82, 111, 4, COR["sucesso"], id=pref + "-aba-ponto"),
            txt(92, 115, "aba atual", 13, 500, COR["sucesso"], id=pref + "-aba-sub"),
            ui.dropdown(16, 148, 328, "Tipo de reunião", "Reunião geral", id=pref + "-tipo-reuniao"),
            ui.checkbox(16, 232, "Incluir meu microfone", True, id=pref + "-incluir"),
        ]
        y = 352
        if sumiu:
            # O headset guardado foi desconectado: volta pro padrão e avisa.
            p.append(ui.dropdown(16, 268, 328, "Microfone", MICROFONES[0], id=pref + "-lista"))
            faixa, fh = aviso(16, 350, 328, "O microfone escolhido não está mais conectado. Voltamos para o padrão do sistema.", "aviso", pref + "-aviso")
            p.append(faixa)
            y = 350 + fh + 16
        p += [
            ui.botao(16, y, "Começar a gravar", "primario", "lg", "microfone", w=328, id=pref + "-comecar"),
            ui.icone("cadeado", 16, y + 66, 14, COR["texto_mudo"], 2, pref + "-privacidade-icone"),
            txt(36, y + 78, "A aba e o seu microfone são gravados.", 12, 400, COR["texto_mudo"], id=pref + "-privacidade-nota"),
        ]
        if not sumiu:
            # Lista aberta por cima do botão, com o headset escolhido.
            p.append(ui.dropdown(16, 268, 328, "Microfone", MICROFONES[1], aberto=True, opcoes=MICROFONES, selecionado=1, id=pref + "-lista"))
        return p
    if sumiu:
        popup("02d-microfone-sumiu.svg", 530, "Ouvira · Microfone desconectado", montar)
    else:
        popup("02c-microfone.svg", 490, "Ouvira · Escolher o microfone", montar)


def erro_envio(h, outra_conta=False):
    cx = W / 2
    topo = [
        circulo(cx, 118, 76, "url(#gHalo)", id="envio-erro-halo"),
        ui.simbolo(cx - 34, 84, 68, "envio-erro-simbolo"),
        circulo(cx + 42, 140, 16, COR["aviso"], "#FFFFFF", 3, id="envio-erro-selo"),
        ui.icone("alerta", cx + 34, 132, 16, "#FFFFFF", 2.2, "envio-erro-selo-icone"),
        txt(cx, 214, "A gravação ainda não foi salva", 19, 800, COR["texto"], "middle", ls=-0.3, id="envio-erro-titulo"),
    ]
    if outra_conta:
        # #432: outra conta logada não reenvia o áudio; baixar e descartar continuam.
        return topo + [
            txt(cx, 246, "\n".join(ui.quebrar("Daily · 00:41:08. O áudio fica guardado neste computador até ser enviado ou descartado.", 13, 300)),
                13, 400, COR["texto_sec"], "middle", lh=1.45, id="envio-erro-sub"),
            txt(cx, 300, "\n".join(ui.quebrar("Esta gravação é da conta ana@empresa.com. Entre nessa conta para enviar.", 13, 300)),
                13, 500, COR["erro"], "middle", lh=1.45, id="envio-erro-outra-conta"),
            ui.botao(16, 352, "Baixar o arquivo", "fantasma", "md", None, w=328, id="envio-erro-baixar"),
            ui.botao(16, 404, "Descartar gravação", "fantasma", "md", None, w=328, id="envio-erro-descartar"),
        ]
    return topo + [
        txt(cx, 246, "\n".join(ui.quebrar("Não conseguimos falar com a Ouvira agora. Tente de novo em instantes.", 13, 300)),
            13, 500, COR["erro"], "middle", lh=1.45, id="envio-erro-msg"),
        txt(cx, 300, "\n".join(ui.quebrar("Daily · 00:41:08. O áudio fica guardado neste computador até ser enviado ou descartado.", 13, 300)),
            13, 400, COR["texto_sec"], "middle", lh=1.45, id="envio-erro-sub"),
        ui.botao(16, 352, "Tentar de novo", "primario", "lg", None, w=328, id="envio-erro-tentar"),
        ui.botao(16, 416, "Baixar o arquivo", "fantasma", "md", None, w=328, id="envio-erro-baixar"),
        ui.botao(16, 468, "Descartar gravação", "fantasma", "md", None, w=328, id="envio-erro-descartar"),
    ]


# ---------------------------------------------------------------- 05b (#185)
def envio_adiado(h):
    return [
        txt(16, 92, "Envio adiado", 20, 800, COR["texto"], ls=-0.4, id="adiado-titulo"),
        txt(16, 116, "Reunião geral · 00:41:08", 13, 500, COR["texto_sec"], id="adiado-sub"),
        ui.card(16, 140, 328, 112, 20, "p", id="adiado-card"),
        ui.icone("relogio", 32, 158, 18, COR["aviso"], 2, "adiado-icone"),
        txt(58, 172, "Envio adiado: tento de novo em 42 s", 13, 700, COR["texto_sec"], id="adiado-quando"),
        txt(32, 200, "\n".join(ui.quebrar("A Ouvira recebeu muitos envios seus em pouco tempo. A gravação está guardada aqui e vai sozinha.", 12, 296)),
            12, 400, COR["texto_mudo"], lh=1.45, id="adiado-explica"),
        ui.divisor(16, 276, 328, id="adiado-divisor"),
        ui.icone("info", 16, 296, 18, COR["info"], 2, "adiado-info-icone"),
        txt(42, 305, "\n".join(ui.quebrar("Deixe o Chrome aberto até terminar. Você pode fechar este popup.", 13, 300)),
            13, 400, COR["texto_sec"], lh=1.5, id="adiado-info"),
    ]


if __name__ == "__main__":
    icones()
    popup("01-entrar.svg", 576, "Ouvira · Entrar", entrar, logado=False)
    popup("01e-entrar-so-email.svg", 560, "Ouvira · Entrar só com e-mail", entrar_so_email, logado=False)
    popup("01b-codigo.svg", 460, "Ouvira · Digite o código", codigo, logado=False)
    popup("01d-sessao-expirada.svg", 560, "Ouvira · Sessão expirada", entrar_expirada, logado=False)
    verificacao()
    popup("02-pronto.svg", 800, "Ouvira · Pronto para gravar", pronto)
    popup("02h-feedback.svg", 470, "Ouvira · Enviar feedback", feedback)
    popup("02f-sair-confirmar.svg", 800 + SAIR_D, "Ouvira · Sair da conta", pronto_sair, avatar="aberto")
    popup("02b-api-fora.svg", 460, "Ouvira · API fora do ar", pronto_api_fora)
    pronto_microfone()
    pronto_microfone(sumiu=True)
    popup("03-consentimento.svg", 520, "Ouvira · Consentimento", consentimento)
    popup("04-gravando.svg", 500 + DESCARTE_D, "Ouvira · Gravando", gravando)
    popup("04e-gravando-descartar.svg", 500 + CONFIRMA_D, "Ouvira · Descartar a gravação", lambda h: gravando(h, descarte=True))
    popup("04f-gravando-descarte-nao-rodou.svg", 500 + DESCARTE_D + 72, "Ouvira · Descarte que não rodou",
          lambda h: gravando(h, falhou=True))
    popup("02g-descarte-falhou.svg", 480, "Ouvira · Descarte sem confirmação do ao vivo", descarte_falhou)
    popup("04d-gravando-sair-bloqueado.svg", 500 + DESCARTE_D, "Ouvira · Gravando: sair bloqueado", gravando_sair_bloqueado, avatar="bloqueado")
    popup("04c-gravando-sem-som.svg", 470, "Ouvira · Gravando sem som", gravando_sem_som)
    popup("04b-gravando-ao-vivo.svg", 550, "Ouvira · Gravando ao vivo", gravando_ao_vivo)
    popup("05-enviando.svg", 450, "Ouvira · Enviando", enviando)
    popup("05b-envio-adiado.svg", 380, "Ouvira · Envio adiado", envio_adiado)
    popup("06-enviado.svg", 480, "Ouvira · Enviada, processando", enviado("processando"))
    popup("06b-enviado-pronta.svg", 520, "Ouvira · Reunião pronta", enviado("pronta"))
    popup("06c-enviado-falhou.svg", 480, "Ouvira · Reunião falhou", enviado("falhou"))
    popup("07-erro.svg", 560, "Ouvira · Erro de permissão", erro)
    popup("07b-erro-envio.svg", 530, "Ouvira · Envio não concluído", erro_envio)
    popup("07c-erro-envio-outra-conta.svg", 470, "Ouvira · Gravação de outra conta", lambda h: erro_envio(h, outra_conta=True))
    pilula()
    pilula(arrastando=True)
    pilula(pausado=True)
    pilula(sem_som=True)
    pilula(recolhida=True)
