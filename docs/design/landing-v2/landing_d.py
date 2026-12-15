#!/usr/bin/env python3
"""Landing D completa (página "Landing v2" no FigCraft): a direção D aprovada com todas as seções da landing.

Uso: python3 -I docs/design/landing-v2/landing_d.py
Saída (docs/design/landing-v2/landing-d/):
  desktop.svg      landing inteira no computador (1440)
  mobile.svg       landing inteira no celular (390)
  estados.svg      estados dos botões, links, menu, FAQ e do formulário da lista de espera
  animacoes.svg    quadro-nota das animações (o quê, duração, easing, gatilho)
  og.svg           prévia de link (web/public/og.png) na direção D
  quadro.svg       os quatro lado a lado (vai para o FigCraft)

Reaproveita as peças de gerador.py (carregado pelo caminho, porque -I não põe a pasta no sys.path).
Seções na mesma ordem de web/app/page.tsx: topo, fatos, frase de benefício, como funciona, vídeo de demonstração
(espaço reservado), recursos, recursos em breve, português, privacidade, dúvidas, CTA final e rodapé.
Só o MVP (v0.1) está no ar: Perguntar, extensão, e-mails, integrações e pastas aparecem com a etiqueta "Em breve".
"""
import importlib.util
import os
import textwrap
from xml.sax.saxutils import escape

AQUI = os.path.dirname(os.path.abspath(__file__))
_spec = importlib.util.spec_from_file_location("gerador_lv2", os.path.join(AQUI, "gerador.py"))
g = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(g)

OUT = os.path.join(AQUI, "landing-d")
SPK = ["#0F766E", "#86198F", "#A16207", "#C2410C"]  # docs/ouvira.md, seção 7
T, P, R, C, PATH, G, GE = g.T, g.P, g.R, g.C, g.PATH, g.G, g.GE
larg, fator, pilula, simbolo, check = g.larg, g.fator, g.pilula, g.simbolo, g.check
DISPLAY = g.FONTE_PESADA

# ---------------------------------------------------------------- textos (iguais aos de web/)
CTA_NOTES = ["Grátis no beta", "Sem cartão de crédito", "Extensão grátis para o Chrome"]
PASSOS = [
    ("Grave a reunião", "Com a extensão do Chrome, direto no Meet ou no Teams. Ao parar, ela chega na sua conta sozinha."),
    ("Separamos quem fala", "Transcrevemos em português e separamos cada falante, com horário em cada fala."),
    ("Receba o resumo", "Resumo, decisões e tarefas prontos, com aviso por e-mail quando terminar."),
]
PASSO_BREVE = "A extensão do Chrome, para gravar direto do Meet e do Teams, chega em breve."
BENEFICIO = ("Grave 1 hora de reunião.", "Leia em poucos minutos.")
BENEFICIO_TEXTO = "Você não precisa mais anotar nem rever a gravação inteira. O tempo que sobra volta para o seu dia."
NOVOS = [  # (ícone, título, texto): tudo "em breve" (v0.2 em diante)
    ("ask", "Perguntar com citações", "Pergunte em português sobre qualquer reunião e receba a resposta com o trecho original."),
    ("mail", "Recapitulação por e-mail", "Logo depois da reunião, um e-mail com o resumo, as decisões e as tarefas de cada pessoa."),
    ("semana", "Resumo da semana", "Todas as reuniões da semana num só texto: o que foi decidido e o que ficou pendente."),
    ("fala", "Tempo de fala", "Quanto cada pessoa falou na reunião, para ver se todo mundo teve espaço."),
    ("coach", "Coach de fala em PT-BR", "Dicas sobre ritmo, vícios de linguagem e interrupções, no seu jeito de falar português."),
    ("enviar", "Notion, Trello e Slack", "Mande as tarefas e o resumo para as ferramentas que o seu time já usa."),
    ("pasta", "Pastas de equipe", "Reúna as reuniões de um projeto ou time num lugar só, com quem você escolher."),
]
PRIV = [
    ("Áudio guardado por 1 ano", "O áudio fica na sua conta, você ouve de novo e apaga quando quiser. Nada é usado para treinar IA sem o seu aceite."),
    ("Tudo na sua conta", "Transcrição e resumo ficam com quem gravou. Você apaga uma reunião, ou a conta inteira, quando quiser."),
    ("IA só com o seu aceite", "Nada é usado para treinar IA. Se um dia isso mudar, só com o seu aceite, e a opção nasce desligada."),
    ("Não vendemos dados", "Seus dados não são vendidos nem repassados. E tudo conforme a LGPD."),
]
FAQ = [
    ("É de graça?", "Sim, durante o beta. A capacidade é limitada, então as vagas entram aos poucos: deixe seu e-mail na "
                    "lista de espera e avisamos quando abrir."),
    ("Precisa de bot na reunião?", ""),
    ("Funciona com Zoom?", ""),
    ("Quanto tempo leva?", ""),
    ("Meus dados estão seguros?", ""),
    ("Preciso avisar os participantes?", ""),
]
DAILY = [  # (falante, hora, [(texto, destaque)])
    (0, "00:03:12", [("Bora fechar a sprint hoje, gente. O ", 0), ("OKR", 1), (" de vendas tá no vermelho.", 0)]),
    (1, "00:03:20", [("Tô com o deploy travado, mas ", 0), ("daqui a pouco", 1), (" eu destravo, fica tranquilo.", 0)]),
    (0, "00:03:29", [("Beleza! Qualquer coisa ", 0), ("me dá um toque", 1), (" no Slack que a gente resolve.", 0)]),
]
RODAPE = ["Privacidade", "Termos", "Contato"]


def p():
    return g.PAL


def defs_comuns(suf):
    """Gradientes, sombras e blur; `suf` evita colisão entre os SVGs do quadro."""
    g.defs_grad(f"gCeu{suf}", "#B9D2EE", "#EAF2FB")
    g.defs_grad(f"gCeu2{suf}", "#CFE0F2", "#F1F6FC")
    g.defs_blur(f"fNuvem{suf}", 18)
    g.defs_sombra(f"fSombra{suf}", 30, 50, .18, p()["ink"])
    g.defs_sombra(f"fSombra2{suf}", 14, 26, .14, p()["ink"])
    g.defs_sombra("fSombraD3", 6, 16, .10, p()["ink"])  # usado por nav_pilula_D / selo_lista


def tag(x, y, s, size=14, h=32, escuro=False):
    cor = "#FFFFFF" if escuro else p()["ink"]
    return pilula(x, y, s, size, h, "none", cor, cor, 600, nome="secao-tag")


def runs(x, y, segs, size, cor, cor_dest, w=400):
    """Linha com trechos destacados (negrito no acento), num só <text> com tspans: o navegador mede."""
    sp = "".join(f'<tspan font-weight="{700 if d else w}" fill="{cor_dest if d else cor}">{escape(t)}</tspan>' for t, d in segs)
    g.D.add(f'<text id="{g.D.id("fala-linha")}" x="{x}" y="{round(y, 1)}" font-family="{p()["ui"]}" font-size="{size}" '
            f'xml:space="preserve">{sp}</text>')


def quebra(segs, size, maxw):
    """Quebra trechos (texto, destaque) em linhas de até maxw, mantendo os espaços."""
    import re
    linhas, atual, w = [], [], 0
    for txt, dest in segs:
        for pal in re.findall(r"\S+\s*", txt):
            pw = larg(pal.rstrip(), size, p()["ui"], 700 if dest else 400)
            if w + pw > maxw and atual:
                linhas.append(atual)
                atual, w = [], 0
            if atual and atual[-1][1] == dest:
                atual[-1] = (atual[-1][0] + pal, dest)
            else:
                atual.append((pal, dest))
            w += larg(pal, size, p()["ui"], 700 if dest else 400)
    if atual:
        linhas.append(atual)
    return linhas


# ---------------------------------------------------------------- peças das seções novas
def mini_passo(k, x, y, w, h):
    """Ilustração de cada passo (fundo céu claro)."""
    P_ = p()
    R(x, y, w, h, 20, P_["sky2"], nome="passo-ilustracao")
    cx, cy = x + w / 2, y + h / 2
    if k == 0:
        R(cx - 150, cy - 30, 300, 60, 16, "#FFFFFF", filt="fSombraD3", nome="passo-arquivo")
        g.icone("arquivo", cx - 138, cy - 20, 40)
        T(cx - 86, cy - 3, "daily-produto.m4a", 14, 600, nome="passo-arquivo-nome")
        T(cx - 86, cy + 16, "48 min · 23 MB", 12, 500, P_["sec"], nome="passo-arquivo-meta")
        R(cx - 86, cy + 24, 200, 0.01, 0, "none", nome="passo-arquivo-fim")
    elif k == 1:
        G("passo-onda")
        cores = P_["spk"]
        alt = [10, 20, 34, 46, 26, 14, 30, 40, 18, 12, 28, 44, 32, 16, 22, 38, 24, 12, 30, 42, 20, 14]
        for i, a in enumerate(alt):
            R(cx - 120 + i * 7.6, cy - a / 2, 4, a, 2, cores[i // 8 % 3], op=.9, nome="passo-onda-barra")
        GE()
        for i in range(3):
            R(cx + 60, cy - 38 + i * 28, 74, 22, 11, cores[i], op=.16, nome="passo-falante")
            C(cx + 72, cy - 27 + i * 28, 6, cores[i], nome="passo-falante-ponto")
    else:
        R(cx - 140, cy - 44, 280, 88, 16, "#FFFFFF", filt="fSombraD3", nome="passo-email")
        simbolo(cx - 124, cy - 30, 22, P_["ink"], P_["accent"], nome="passo-email-simbolo")
        T(cx - 94, cy - 13, "Seu resumo está pronto", 14, 700, nome="passo-email-titulo")
        T(cx - 124, cy + 12, "Planejamento do Projeto X", 12.5, 500, P_["sec"], nome="passo-email-texto")
        check(cx - 116, cy + 30, 7, P_["accent"])
        T(cx - 104, cy + 34, "2 decisões · 4 tarefas", 12, 600, P_["ink"], nome="passo-email-resumo")


def card_passo(k, x, y, w, h=372):
    P_ = p()
    R(x, y, w, h, 28, P_["bg"], nome="passo-card")
    mini_passo(k, x + 20, y + 20, w - 40, 160)
    C(x + 48, y + 236, 24, P_["ink"], nome="passo-numero-fundo")
    T(x + 48, y + 245, str(k + 1), 24, 800, "#FFFFFF", DISPLAY, "middle", nome="passo-numero")
    T(x + 86, y + 247, PASSOS[k][0], 28, 800, P_["ink"], DISPLAY, ls=-.9, nome="passo-titulo")
    n = P(x + 28, y + 296, PASSOS[k][1], 15.5, w - 56, 400, P_["sec"], lh=1.5, nome="passo-texto")
    if k == 0:
        yy = y + 296 + n * 23 + 16
        pilula(x + 28, yy - 6, "Em breve", 12, 26, P_["accent_soft"], P_["accent"], w=700, nome="passo-breve")
        P(x + 28 + 82, yy + 11, PASSO_BREVE, 14, w - 56 - 82, 500, P_["ink"], lh=1.4, nome="passo-breve-texto")


def notas_cta(cx, y, size=13.5, linhas=((0, 1, 2),), cor=None, ck=None):
    """Microcopy junto do CTA: três itens com ✓ (mesmo texto de CTA_NOTES em web/components/landing/data.ts)."""
    P_ = p()
    cor = cor or P_["sec"]
    ck = ck or P_["accent"]
    for n, linha in enumerate(linhas):
        itens = [CTA_NOTES[i] for i in linha]
        ws = [larg(t, size, P_["ui"], 500) + size + 8 for t in itens]
        total = sum(ws) + 20 * (len(itens) - 1)
        x = cx - total / 2
        yy = y + n * (size + 9)
        for t, wi in zip(itens, ws):
            check(x + 7, yy - size * .32, 7, ck)
            T(x + size + 8, yy, t, size, 500, cor, nome="cta-nota")
            x += wi + 20


def icone_novo(tipo, x, y, tam=48):
    """Ícones dos recursos em breve (mesmos traços de FeatIcon, web/components/landing/badges.tsx)."""
    P_ = p()
    u = tam / 48
    R(x, y, tam, tam, tam * .32, P_["accent_soft"], nome="icone-fundo")
    G("icone-" + tipo, f"translate({x} {y}) scale({u})")
    c, sw = P_["accent"], 2.4
    if tipo == "ask":
        R(9, 12, 30, 20, 7, "none", c, sw, nome="icone-balao")
        PATH("M17 32l-2 6 8-6M18 22h12M18 27h7", stroke=c, sw=sw, nome="icone-linhas")
    elif tipo == "mail":
        R(9, 14, 30, 21, 5, "none", c, sw, nome="icone-envelope")
        PATH("M11 18l13 9 13-9", stroke=c, sw=sw, nome="icone-aba")
    elif tipo == "semana":
        R(10, 13, 28, 25, 5, "none", c, sw, nome="icone-agenda")
        PATH("M10 21h28M17 9v7M31 9v7M17 28h4M26 28h5M17 33h8", stroke=c, sw=sw, nome="icone-dias")
    elif tipo == "fala":
        PATH("M13 36V26M21 36V16M29 36V22M37 36V12", stroke=c, sw=3.6, nome="icone-barras")
    elif tipo == "coach":
        R(18, 9, 12, 20, 6, "none", c, sw, nome="icone-microfone")
        PATH("M12 24a12 12 0 0 0 24 0M24 36v4", stroke=c, sw=sw, nome="icone-pe")
    elif tipo == "enviar":
        PATH("M12 36L36 12M36 12H20M36 12v16", stroke=c, sw=sw, nome="icone-seta")
    else:
        PATH("M9 17a3 3 0 0 1 3-3h8l4 4h12a3 3 0 0 1 3 3v14a3 3 0 0 1-3 3H12a3 3 0 0 1-3-3z", stroke=c, sw=sw, nome="icone-pasta")
    GE()


def card_novo(k, x, y, w, h, mobile=False):
    P_ = p()
    R(x, y, w, h, 26 if mobile else 30, P_["bg"], nome="novo-card")
    pad = 22 if mobile else 32
    icone_novo(NOVOS[k][0], x + pad, y + pad, 44 if mobile else 48)
    pilula(x + w - pad, y + pad + (4 if mobile else 6), "Em breve", 12, 26, P_["accent_soft"], P_["accent"], w=700,
           anchor_dir=True, nome="novo-breve")
    ty = y + (108 if mobile else 136)
    T(x + pad, ty, NOVOS[k][1], 22 if mobile else 28, 800, P_["ink"], DISPLAY, ls=-.7, nome="novo-titulo")
    P(x + pad, ty + (28 if mobile else 36), NOVOS[k][2], 14 if mobile else 15.5, w - 2 * pad, 400, P_["sec"], lh=1.45,
      nome="novo-texto")


def video_demo(x, y, w, h, mobile=False):
    """Espaço reservado do vídeo de demonstração (ainda sem vídeo real)."""
    P_ = p()
    R(x, y, w, h, 26 if mobile else 36, f"url(#gCeu{SUF})", nome="demo-fundo")
    cx, cy = x + w / 2, y + h / 2 - (14 if mobile else 30)
    r = 36 if mobile else 48
    C(cx, cy, r, P_["accent"], nome="demo-play-fundo")
    PATH(f"M{cx - r * .22} {cy - r * .38}L{cx - r * .22} {cy + r * .38}L{cx + r * .42} {cy}Z", fill="#FFFFFF", nome="demo-play")
    T(cx, cy + r + (34 if mobile else 52), "Demonstração em breve", 20 if mobile else 32, 800, P_["ink"], DISPLAY, "middle", -.8,
      nome="demo-titulo")
    T(cx, cy + r + (58 if mobile else 84), ["Um vídeo curto mostrando uma reunião real", "virando resumo, decisões e tarefas."] if not mobile
      else ["Um vídeo curto: uma reunião real", "virando resumo e tarefas."], 12.5 if mobile else 16, 400, P_["sec"],
      anchor="middle", lh=1.4, nome="demo-texto")


def card_daily(x, y, w, size=15.5):
    """Transcrição de exemplo da seção Português."""
    P_ = p()
    linhas_por = [quebra(segs, size, w - 96) for _, _, segs in DAILY]
    h = 76 + sum(32 + len(l) * size * 1.5 + 24 for l in linhas_por) + 8
    R(x, y, w, h, 24, "#FFFFFF", filt=f"fSombra{SUF}", nome="daily-fundo")
    C(x + 30, y + 38, 5, "#DC2626", nome="daily-gravando")
    T(x + 46, y + 43, "Daily do time de produto", 15, 700, nome="daily-titulo")
    R(x, y + 72, w, 1, 0, P_["line"], nome="daily-divisoria")
    yy = y + 104
    for (i, hora, _), linhas in zip(DAILY, linhas_por):
        g.avatar(x + 42, yy + 6, 16, i)
        nome = g.NOMES[i] if i else "Bruna"
        T(x + 70, yy + 11, nome, 14, 700, P_["spk"][i], nome="daily-nome")
        T(x + 70 + larg(nome, 14, P_["ui"], 700) + 10, yy + 11, hora, 12, 500, P_["sec"], nome="daily-hora")
        for k, l in enumerate(linhas):
            runs(x + 70, yy + 36 + k * size * 1.5, l, size, P_["ink"], P_["accent"])
        yy += 32 + len(linhas) * size * 1.5 + 24
    return h


def icone_cadeado(x, y, tam, fundo, cor):
    u = tam / 72
    R(x, y, tam, tam, 20 * u, fundo, nome="cadeado-fundo")
    R(x + 22 * u, y + 32 * u, 28 * u, 22 * u, 5 * u, "none", cor, 3.2 * u, nome="cadeado-corpo")
    PATH(f"M{x + 28 * u} {y + 32 * u}V{y + 26 * u}A{8 * u} {8 * u} 0 0 1 {x + 44 * u} {y + 26 * u}V{y + 32 * u}",
         stroke=cor, sw=3.2 * u, nome="cadeado-arco")


def item_priv(x, y, w, h, t, d, size=16.5):
    R(x, y, w, h, 20, "#16263D", "#24384F", nome="priv-item")
    C(x + 38, y + 38, 14, "#1E3A6E", nome="priv-check-fundo")
    PATH(f"M{x + 32} {y + 38}L{x + 36.5} {y + 42.5}L{x + 45} {y + 33.5}", stroke=p()["accent_claro"], sw=2.6, nome="priv-check")
    T(x + 64, y + 44, t, size, 700, "#FFFFFF", nome="priv-titulo")
    P(x + 24, y + 82, d, 14.5, w - 48, 400, "#C3CEDC", lh=1.5, nome="priv-texto")


def mais(cx, cy, aberto):
    P_ = p()
    C(cx, cy, 16, P_["accent"] if aberto else "#FFFFFF", None if aberto else P_["line"], nome="faq-icone-fundo")
    cor = "#FFFFFF" if aberto else P_["ink"]
    if aberto:
        PATH(f"M{cx - 6} {cy}H{cx + 6}", stroke=cor, sw=2.2, nome="faq-icone")
    else:
        PATH(f"M{cx - 6} {cy}H{cx + 6}M{cx} {cy - 6}V{cy + 6}", stroke=cor, sw=2.2, nome="faq-icone")


def faq_item(x, y, w, q, a, aberto=False, size=18, foco=False, hover=False):
    P_ = p()
    linhas = textwrap.wrap(a, max(8, int((w - 80) / (15.5 * fator(P_["ui"], 400))))) if aberto else []
    h = 72 + (len(linhas) * 23.5 + 16 if aberto else 0)
    fundo = "#FFFFFF" if aberto else (P_["soft"] if hover else P_["bg"])
    R(x, y, w, h, 22, fundo, P_["line"] if aberto else None, filt=f"fSombra2{SUF}" if aberto else None, nome="faq-item")
    if foco:
        R(x - 4, y - 4, w + 8, h + 8, 26, "none", P_["accent"], 3, nome="faq-foco")
    T(x + 32, y + 43, q, size, 700, nome="faq-pergunta")
    mais(x + w - 40, y + 36, aberto)
    if aberto:
        T(x + 32, y + 84, linhas, 15.5, 400, P_["sec"], lh=1.5, nome="faq-resposta")
    return h


def formulario(x, y, w, estado="normal", escuro=False, h=64, rotulo="Entrar na lista", empilhado=False):
    """Campo + botão. estado: normal, foco, preenchido, carregando, sucesso, erro."""
    P_ = p()
    if estado == "sucesso":
        R(x, y, w, h, h / 2, "#FFFFFF", "#BBD3F9", filt="fSombraD3", nome="form-sucesso")
        C(x + 34, y + h / 2, 17, "#15803D", nome="form-sucesso-check-fundo")
        PATH(f"M{x + 26} {y + h / 2}L{x + 32} {y + h / 2 + 6}L{x + 43} {y + h / 2 - 6}", stroke="#FFFFFF", sw=3, nome="form-sucesso-check")
        msg = "Vaga garantida! Confirme o e-mail para ganhar seu link de indicação."
        if w < 680:  # não cabe numa linha: quebra como o navegador
            T(x + 62, y + h / 2 - 4, "Vaga garantida! Confirme o e-mail para\nganhar seu link de indicação.", 16, 700, lh=1.25, nome="form-sucesso-texto")
        else:
            T(x + 62, y + h / 2 + 6, msg, 16, 700, nome="form-sucesso-texto")
        return h
    borda = {"foco": P_["accent"], "erro": "#B91C1C"}.get(estado)
    if estado == "foco":
        R(x - 4, y - 4, w + 8, h + 8, h / 2 + 4, "none", P_["accent"], 4, op=.25, nome="form-anel")
    hc = h if not empilhado else 52
    R(x, y, w, hc, hc / 2, "#FFFFFF", borda, 1.5 if borda else 1, filt="fSombraD3", nome="form-campo")
    txt = "bruna@empresa.com.br" if estado in ("preenchido", "carregando") else ("bruna@empresa" if estado == "erro" else "seu@email.com")
    T(x + 28, y + hc / 2 + 6, txt, 16, 400, P_["ink"] if estado in ("preenchido", "carregando", "erro") else "#66748A", nome="form-texto")
    if estado == "foco":
        R(x + 28 + larg("seu@email.com", 16, P_["ui"]) * 0 , y + hc / 2 - 11, 1.6, 22, 0, P_["ink"], nome="form-cursor")
    bfill = P_["ink"] if not escuro else P_["ink"]
    if empilhado:
        by, bw, bx, bh = y + hc + 10, w, x, 52
    else:
        bw = 190
        bx, by, bh = x + w - bw - 8, y + 8, h - 16
    R(bx, by, bw, bh, bh / 2, bfill, op=.75 if estado == "carregando" else None, nome="form-botao")
    if estado == "carregando":
        C(bx + bw / 2, by + bh / 2, 9, "none", "#FFFFFF", 2.4, op=.35, nome="form-spinner-trilho")
        PATH(f"M{bx + bw / 2} {by + bh / 2 - 9}A9 9 0 0 1 {bx + bw / 2 + 9} {by + bh / 2}", stroke="#FFFFFF", sw=2.4, nome="form-spinner")
    else:
        T(bx + bw / 2 - 8, by + bh / 2 + 5.5, rotulo, 16, 600, "#FFFFFF", anchor="middle", nome="form-botao-texto")
        PATH(f"M{bx + bw / 2 + 50} {by + bh / 2}H{bx + bw / 2 + 62}M{bx + bw / 2 + 57} {by + bh / 2 - 5}L{bx + bw / 2 + 62} {by + bh / 2}"
             f"L{bx + bw / 2 + 57} {by + bh / 2 + 5}", stroke="#FFFFFF", sw=2, nome="form-botao-seta")
    total = hc + (62 if empilhado else 0)
    if estado == "erro":
        T(x + 24, y + total + 26, "Digite um e-mail válido, como nome@empresa.com.", 14, 500,
          "#FFFFFF" if escuro else "#B91C1C", nome="form-erro")
    return total


def nuvens_faixa(cx, cy, esc, suf):
    g.nuvens(cx, cy, esc, f"fNuvem{suf}")


# ---------------------------------------------------------------- computador (1440)
SUF = "L"


def desktop():
    global SUF
    SUF = "L"
    P_ = p()
    defs_comuns(SUF)
    g.defs_clip("cHeroL", 24, 16, 1392, 960, 44)
    g.defs_clip("cAzulL", 848, 0, 528, 400, 32)  # y ajustado abaixo
    g.defs_clip("cCtaL", 64, 0, 1312, 440, 40)
    i_clip_azul, i_clip_cta = len(g.D.defs) - 2, len(g.D.defs) - 1
    G("landing-d-computador")
    R(0, 0, 1440, 99999, 0, "#FFFFFF", nome="pagina")
    i_fundo = len(g.D.out) - 1

    # ---- topo
    G("secao-topo", clip="cHeroL")
    R(24, 16, 1392, 960, 44, f"url(#gCeu{SUF})", nome="hero-ceu")
    for cx, cy, e in ((210, 250, 1.2), (1250, 360, 1.0), (1330, 160, .6), (140, 640, .8), (1300, 760, .9)):
        nuvens_faixa(cx, cy, e, SUF)
    GE()
    g.selo_lista(48, 44)
    g.nav_pilula_D(720, 38, g.NAV)
    pilula(1392, 44, "Entrar na lista", 15, 46, P_["ink"], "#FFFFFF", w=600, anchor_dir=True, seta=True, nome="nav-cta")
    T(720, 252, g.H1[0], 92, 800, P_["ink"], DISPLAY, "middle", -3.5, nome="hero-titulo")
    T(720, 350, g.H1[1], 92, 800, P_["ink"], DISPLAY, "middle", -3.5, nome="hero-titulo")
    T(720, 414, g.SUB, 20, 400, P_["sec"], anchor="middle", nome="hero-sub")
    formulario(470, 448, 500)
    notas_cta(720, 548, 13.5)
    T(720, 574, "Avisamos quando sua vaga abrir.", 13.5, 400, P_["sec"], anchor="middle", nome="hero-nota")
    G("hero-app", "rotate(-2 720 900)")
    g.tela_app(280, 612, .733, f"fSombra{SUF}", menu=g.MENU_MVP)
    GE()
    G("hero-resumo", "rotate(-6 260 860)")
    g.card_resumo(92, 690, 350, f"fSombra2{SUF}", borda=False)
    GE()
    G("hero-tarefas", "rotate(5 1190 820)")
    g.card_tarefas(1010, 676, 350, f"fSombra2{SUF}", borda=False)
    GE()

    # ---- fatos
    y = 1250
    G("secao-fatos")
    T(64, y, "Fatos, não promessas.", 44, 800, P_["ink"], DISPLAY, ls=-1.6, nome="fatos-titulo")
    T(1376, y, "Tudo aqui já vale para a primeira versão.", 16, 400, P_["sec"], anchor="end", nome="fatos-sub")
    for k, (ic, tit, txt) in enumerate(g.PROVAS):
        x = 64 + k * 334
        R(x, y + 40, 310, 236, 28, P_["bg"], nome="fato-card")
        g.icone(ic, x + 28, y + 68)
        T(x + 28, y + 166, tit, 30, 800, P_["ink"], DISPLAY, ls=-1, nome="fato-titulo")
        P(x + 28, y + 198, txt, 14.5, 254, 400, P_["sec"], lh=1.45, nome="fato-texto")
    GE()

    # ---- frase de benefício
    y = 1640
    G("secao-beneficio")
    R(24, y, 1392, 400, 44, f"url(#gCeu2{SUF})", nome="beneficio-ceu")
    nuvens_faixa(150, y + 70, .7, SUF)
    nuvens_faixa(1300, y + 330, .8, SUF)
    T(720, y + 170, BENEFICIO[0], 72, 800, P_["ink"], DISPLAY, "middle", -2.8, nome="beneficio-titulo")
    T(720, y + 250, BENEFICIO[1], 72, 800, P_["accent"], DISPLAY, "middle", -2.8, nome="beneficio-titulo")
    T(720, y + 312, ["Você não precisa mais anotar nem rever a gravação inteira.", "O tempo que sobra volta para o seu dia."], 19, 400, P_["sec"], anchor="middle", lh=1.45, nome="beneficio-texto")
    GE()

    # ---- como funciona
    y = 2160
    G("secao-como-funciona")
    tag(64, y, "Como funciona")
    T(64, y + 110, ["Três passos.", "Nenhum bot na call."], 64, 800, P_["ink"], DISPLAY, ls=-2.4, lh=1.02, nome="como-titulo")
    P(940, y + 82, "Ninguém novo entra na sua reunião: você envia a gravação e a Ouvira faz o resto.", 18, 430,
      400, P_["sec"], nome="como-texto")
    for k in range(3):
        card_passo(k, 64 + k * 445, y + 230, 422, 464)
    GE()

    # ---- vídeo de demonstração (espaço reservado)
    y = 2950
    G("secao-demo")
    tag(720 - larg("Veja funcionando", 14, P_["ui"], 600) / 2 - 16, y, "Veja funcionando")
    T(720, y + 110, ["Da gravação ao resumo", "em um minuto."], 64, 800, P_["ink"], DISPLAY, "middle", -2.4, lh=1.02, nome="demo-secao-titulo")
    video_demo(240, y + 250, 960, 540)
    GE()

    # ---- recursos (bento da D)
    y = 3860
    G("secao-recursos")
    tag(64, y, "Recursos")
    T(64, y + 110, ["Feito para quem passa", "o dia em reunião."], 64, 800, P_["ink"], DISPLAY, ls=-2.4, lh=1.02, nome="recursos-titulo")
    P(940, y + 82, "Grave com a extensão e receba a conversa separada por falante, com resumo, decisões e tarefas.", 18, 430,
      400, P_["sec"], nome="recursos-texto")
    y += 250
    R(64, y, 760, 400, 32, f"url(#gCeu2{SUF})", nome="bento-ceu")
    T(104, y + 62, "Quem falou o quê", 32, 800, P_["ink"], DISPLAY, ls=-1, nome="bento-ceu-titulo")
    T(104, y + 92, "Cada fala tem nome, cor e horário. Dá para renomear os falantes.", 15.5, 400, P_["sec"], nome="bento-ceu-texto")
    R(104, y + 122, 680, 246, 22, "#FFFFFF", filt="fSombraD3", nome="bento-ceu-painel")
    g.linha_tempo(128, y + 148, 632, 12)
    R(128 + 632 * .62, y + 140, 2.5, 28, 1, P_["ink"], nome="linha-cursor")
    C(128 + 632 * .62 + 1.25, y + 138, 5, P_["ink"], nome="linha-cursor-ponta")
    yy = y + 216
    for i in range(2):
        yy += g.fala(128, yy, 620, i, 14) + 4
    g.D.defs[i_clip_azul] = g.D.defs[i_clip_azul].replace('y="0"', f'y="{y}"')
    R(848, y, 528, 400, 32, P_["accent"], nome="bento-azul")
    G("bento-azul-recorte", clip="cAzulL")
    T(888, y + 66, ["Tarefas com", "dono e prazo."], 36, 800, "#FFFFFF", DISPLAY, ls=-1.2, lh=1.05, nome="bento-azul-titulo")
    G("bento-azul-tarefas", f"rotate(-4 1110 {y + 270})")
    g.card_tarefas(900, y + 156, 430, f"fSombra{SUF}", borda=False, n=3)
    GE()
    GE()
    y += 424
    R(64, y, 620, 460, 32, P_["ink"], nome="bento-navy")
    simbolo(104, y + 40, 34, "#FFFFFF", P_["accent_claro"], nome="bento-navy-simbolo")
    T(104, y + 150, ["Resumo e", "decisões."], 36, 800, "#FFFFFF", DISPLAY, ls=-1.2, lh=1.05, nome="bento-navy-titulo")
    P(104, y + 246, "Escritos a partir da transcrição. Tudo editável antes de mandar para o time.", 15.5, 200, 400,
      "#C3CEDC", nome="bento-navy-texto")
    G("bento-navy-resumo", f"rotate(3 500 {y + 236})")
    g.card_resumo(330, y + 34, 318, f"fSombra{SUF}", borda=False)
    GE()
    R(708, y, 668, 460, 32, P_["bg"], nome="bento-etapas")
    T(748, y + 62, "Da gravação ao resumo", 32, 800, P_["ink"], DISPLAY, ls=-1, nome="bento-etapas-titulo")
    T(748, y + 92, "Grave e feche a aba. A Ouvira processa uma reunião por vez.", 15.5, 400, P_["sec"], nome="bento-etapas-texto")
    R(748, y + 126, 588, 296, 22, "#FFFFFF", filt="fSombraD3", nome="etapas-fundo")
    g.icone("arquivo", 772, y + 150, 44)
    T(830, y + 170, "planejamento-projeto-x.m4a", 15, 600, nome="etapas-arquivo")
    T(830, y + 190, "1 h 12 min · gravado agora", 13, 500, P_["sec"], nome="etapas-arquivo-meta")
    pilula(1312, y + 158, "Processando", 12, 26, P_["accent_soft"], P_["accent"], w=600, anchor_dir=True, nome="etapas-status")
    R(772, y + 214, 540, 1, 0, P_["line"], nome="etapas-divisoria")
    for k, (t, feito) in enumerate(g.ETAPAS):
        ey = y + 252 + k * 42
        if feito:
            check(785, ey - 5, 10, P_["accent"])
        elif k == 2:
            C(785, ey - 5, 10, "none", P_["line"], 2.4, nome="etapa-anel")
            PATH(f"M785 {ey - 15}A10 10 0 0 1 795 {ey - 5}", stroke=P_["accent"], sw=2.4, nome="etapa-progresso")
        else:
            C(785, ey - 5, 10, "none", P_["line"], 2, nome="etapa-pendente")
        T(808, ey, t, 15, 600 if k == 2 else 500, P_["ink"] if feito or k == 2 else P_["sec"], nome="etapa")
    GE()

    # ---- recursos em breve
    y += 580
    G("secao-novos")
    tag(64, y, "O que vem por aí")
    T(64, y + 110, ["A reunião não termina", "no resumo."], 64, 800, P_["ink"], DISPLAY, ls=-2.4, lh=1.02, nome="novos-titulo")
    P(940, y + 82, "Estamos construindo estes recursos agora. Quem entra na lista vê cada um chegar primeiro.", 18, 430, 400,
      P_["sec"], nome="novos-texto")
    for k in range(len(NOVOS)):
        card_novo(k, 64 + (k % 3) * 445, y + 230 + (k // 3) * 274, 422, 250)
    GE()

    # ---- português
    y += 230 + 798 + 120
    G("secao-portugues")
    R(24, y, 1392, 620, 44, f"url(#gCeu2{SUF})", nome="pt-ceu")
    nuvens_faixa(1320, y + 90, .6, SUF)
    nuvens_faixa(180, y + 560, .7, SUF)
    tag(104, y + 110, "Feita para o português")
    T(104, y + 220, ["Entende o jeito", "que a gente fala."], 60, 800, P_["ink"], DISPLAY, ls=-2.2, lh=1.02, nome="pt-titulo")
    P(104, y + 330, "Sotaques de cada canto do Brasil, gírias, termos de trabalho e palavras em inglês no meio da frase. "
                    "A transcrição sai como foi dita.", 18, 470, 400, P_["sec"], nome="pt-texto")
    xx = 104
    for s in ("Sotaques", "Gírias", "Termos de trabalho"):
        xx += pilula(xx, y + 440, s, 14.5, 40, "#FFFFFF", P_["ink"], None, 600, nome="pt-chip") + 10
    G("pt-cartao", f"rotate(-2 1030 {y + 310})")
    card_daily(720, y + 100, 600)
    pilula(1290, y + 82, "Transcrito em PT-BR", 13.5, 34, P_["accent"], "#FFFFFF", w=700, anchor_dir=True, nome="pt-selo")
    GE()
    GE()

    # ---- privacidade
    y += 720
    G("secao-privacidade")
    R(64, y, 1312, 500, 36, P_["ink"], nome="priv-fundo")
    icone_cadeado(116, y + 64, 72, P_["accent"], "#FFFFFF")
    T(116, y + 230, ["Sua reunião", "é sua."], 56, 800, "#FFFFFF", DISPLAY, ls=-2, lh=1.02, nome="priv-titulo-secao")
    P(116, y + 330, "Tratamos o áudio como o que ele é: conversa privada. Tudo de acordo com a LGPD.", 18, 380, 400,
      "#C3CEDC", nome="priv-texto-secao")
    for k, (t, d) in enumerate(PRIV):
        item_priv(676 + (k % 2) * 330, y + 52 + (k // 2) * 206, 306, 186, t, d)
    GE()

    # ---- dúvidas
    y += 620
    G("secao-duvidas")
    tag(720 - larg("Dúvidas", 14, P_["ui"], 600) / 2 - 16, y, "Dúvidas")
    T(720, y + 100, "Perguntas frequentes", 64, 800, P_["ink"], DISPLAY, "middle", -2.4, nome="faq-titulo")
    yy = y + 160
    for k, (q, a) in enumerate(FAQ):
        yy += faq_item(290, yy, 860, q, a, aberto=k == 0) + 14
    GE()

    # ---- CTA final
    y = yy + 110
    g.D.defs[i_clip_cta] = g.D.defs[i_clip_cta].replace('y="0"', f'y="{y}"')
    G("secao-cta", clip="cCtaL")
    R(64, y, 1312, 440, 40, P_["accent"], nome="cta-fundo")
    for cx, cy, e in ((1250, y + 70, .9), (300, y + 420, 1.0), (1330, y + 400, .7)):
        E_ = g.E
        for dx, dy, rx, ry in ((0, 0, 120, 46), (-80, 18, 90, 34), (90, 14, 100, 38), (20, -26, 80, 40)):
            E_(cx + dx * e, cy + dy * e, rx * e, ry * e, "#FFFFFF", .14, f"fNuvem{SUF}")
    simbolo(150, y + 80, 280, "#FFFFFF", P_["accent_claro"], nome="cta-simbolo")
    T(560, y + 140, ["Sua próxima reunião", "merece um resumo."], 56, 800, "#FFFFFF", DISPLAY, ls=-2, lh=1.04, nome="cta-titulo")
    T(560, y + 250, "Deixe seu e-mail e a gente avisa quando sua vaga abrir.", 18, 400, "#E3ECFD", nome="cta-texto")
    formulario(560, y + 290, 560, escuro=True)
    T(560, y + 392, " · ".join(CTA_NOTES), 13.5, 400, "#E3ECFD", nome="cta-notas")
    GE()

    # ---- rodapé
    y += 520
    G("secao-rodape")
    R(64, y, 1312, 1, 0, P_["line"], nome="rodape-linha")
    g.logo(64, y + 30, 30, P_["ink"], P_["accent"])
    T(720, y + 52, "Feito no Brasil", 14, 600, P_["sec"], anchor="middle", nome="rodape-brasil")
    xx = 1376
    for s in reversed(RODAPE):
        xx -= larg(s, 14, P_["ui"], 500)
        T(xx, y + 52, s, 14, 500, P_["sec"], nome="rodape-link")
        xx -= 34
    T(64, y + 98, "© 2026 Ouvira", 13, 400, P_["sec"], nome="rodape-copyright")
    GE()
    H = y + 140
    g.D.out[i_fundo] = g.D.out[i_fundo].replace('height="99999"', f'height="{H}"')
    GE()
    return H


# ---------------------------------------------------------------- celular (390)
def mobile():
    global SUF
    SUF = "M"
    P_ = p()
    W = 390
    defs_comuns(SUF)
    g.defs_clip("cHeroM", 8, 8, W - 16, 830, 30)
    g.defs_clip("cAzulM", 16, 0, W - 32, 360, 26)
    g.defs_clip("cCtaM", 16, 0, W - 32, 610, 30)
    i_azul, i_cta = len(g.D.defs) - 2, len(g.D.defs) - 1
    G("landing-d-celular")
    R(0, 0, W, 99999, 0, "#FFFFFF", nome="celular-fundo")
    i_fundo = len(g.D.out) - 1
    G("celular-topo", clip="cHeroM")
    R(8, 8, W - 16, 830, 30, f"url(#gCeu{SUF})", nome="celular-hero-ceu")
    for cx, cy, e in ((70, 110, .5), (340, 250, .45), (60, 560, .45)):
        nuvens_faixa(cx, cy, e, SUF)
    GE()
    g.selo_lista(20, 24, 13, 40)
    R(W - 64, 24, 44, 40, 20, "#FFFFFF", filt="fSombraD3", nome="celular-menu")
    for k in range(2):
        R(W - 52, 39 + k * 8, 20, 2, 1, P_["ink"], nome="celular-menu-linha")
    T(W / 2, 148, ["A reunião", "acabou. O resumo", "já está pronto."], 44, 800, P_["ink"], DISPLAY, "middle", -1.8,
      lh=1.02, nome="celular-titulo")
    T(W / 2, 302, ["Transcrição em português com quem falou", "o quê, resumo, decisões e tarefas."], 15, 400, P_["sec"],
      anchor="middle", lh=1.45, nome="celular-sub")
    formulario(28, 350, W - 56, empilhado=True)
    notas_cta(W / 2, 490, 12, linhas=((0, 1), (2,)))
    T(W / 2, 536, "Avisamos quando sua vaga abrir.", 12, 400, P_["sec"], anchor="middle", nome="celular-nota")
    G("celular-produto", "rotate(-3 195 780)")
    hr = g.card_resumo(34, 574, W - 68, f"fSombra{SUF}", borda=False)
    GE()
    # fatos
    y = 574 + hr + 90
    T(16, y, "Fatos, não promessas.", 28, 800, P_["ink"], DISPLAY, ls=-1, nome="celular-fatos-titulo")
    for k, (ic, tit, txt) in enumerate(g.PROVAS):
        x, yy = 16 + (k % 2) * 183, y + 24 + (k // 2) * 232
        R(x, yy, 175, 220, 24, P_["bg"], nome="celular-fato")
        g.icone(ic, x + 18, yy + 18, 40)
        P(x + 18, yy + 94, tit, 21, 140, 800, P_["ink"], DISPLAY, lh=1.05, ls=-.6, nome="celular-fato-titulo")
        nt = len(textwrap.wrap(tit, max(8, int(140 / (21 * fator(DISPLAY, 800))))))
        P(x + 18, yy + 100 + nt * 22, txt, 13, 145, 400, P_["sec"], lh=1.4, nome="celular-fato-texto")
    # frase de benefício
    y += 24 + 2 * 232 + 60
    R(8, y, W - 16, 340, 30, f"url(#gCeu2{SUF})", nome="celular-beneficio-ceu")
    T(W / 2, y + 100, ["Grave 1 hora", "de reunião."], 38, 800, P_["ink"], DISPLAY, "middle", -1.4, lh=1.04, nome="celular-beneficio-titulo")
    T(W / 2, y + 190, ["Leia em poucos", "minutos."], 38, 800, P_["accent"], DISPLAY, "middle", -1.4, lh=1.04, nome="celular-beneficio-titulo")
    T(W / 2, y + 274, ["Você não precisa mais anotar nem rever", "a gravação inteira. O tempo que sobra", "volta para o seu dia."], 14,
      400, P_["sec"], anchor="middle", lh=1.45, nome="celular-beneficio-texto")
    # como funciona
    y += 340 + 60
    tag(16, y, "Como funciona", 13, 30)
    T(16, y + 76, ["Três passos.", "Nenhum bot na call."], 32, 800, P_["ink"], DISPLAY, ls=-1, lh=1.05, nome="celular-como-titulo")
    y += 128
    for k in range(3):
        card_passo(k, 16, y, W - 32, 440 if k == 0 else 380)
        y += 456 if k == 0 else 396
    # vídeo de demonstração (espaço reservado)
    y += 50
    tag(16, y, "Veja funcionando", 13, 30)
    T(16, y + 76, ["Da gravação ao resumo", "em um minuto."], 30, 800, P_["ink"], DISPLAY, ls=-1, lh=1.08, nome="celular-demo-titulo")
    video_demo(16, y + 130, W - 32, 240, mobile=True)
    y += 370
    # recursos
    y += 50
    tag(16, y, "Recursos", 13, 30)
    T(16, y + 76, ["Feito para quem passa", "o dia em reunião."], 30, 800, P_["ink"], DISPLAY, ls=-1, lh=1.08,
      nome="celular-recursos-titulo")
    y += 130
    R(16, y, W - 32, 330, 26, f"url(#gCeu2{SUF})", nome="celular-bento-ceu")
    T(36, y + 46, "Quem falou o quê", 24, 800, P_["ink"], DISPLAY, ls=-.6, nome="celular-bento-ceu-titulo")
    T(36, y + 72, "Cada fala tem nome, cor e horário.", 14, 400, P_["sec"], nome="celular-bento-ceu-texto")
    R(32, y + 96, W - 64, 214, 18, "#FFFFFF", filt="fSombraD3", nome="celular-bento-ceu-painel")
    g.linha_tempo(48, y + 118, W - 96, 10)
    g.fala(48, y + 180, W - 100, 0, 13)
    y += 346
    g.D.defs[i_azul] = g.D.defs[i_azul].replace('y="0"', f'y="{y}"')
    R(16, y, W - 32, 360, 26, P_["accent"], nome="celular-bento-azul")
    G("celular-bento-azul-recorte", clip="cAzulM")
    T(36, y + 52, ["Tarefas com", "dono e prazo."], 28, 800, "#FFFFFF", DISPLAY, ls=-.8, lh=1.05, nome="celular-bento-azul-titulo")
    G("celular-bento-azul-tarefas", f"rotate(-4 195 {y + 240})")
    g.card_tarefas(34, y + 124, W - 68, f"fSombra{SUF}", borda=False, n=3)
    GE()
    GE()
    y += 376
    R(16, y, W - 32, 9998, 26, P_["ink"], nome="celular-bento-navy")
    i_navy = len(g.D.out) - 1
    simbolo(36, y + 30, 30, "#FFFFFF", P_["accent_claro"], nome="celular-bento-navy-simbolo")
    T(36, y + 112, ["Resumo e", "decisões."], 28, 800, "#FFFFFF", DISPLAY, ls=-.8, lh=1.05, nome="celular-bento-navy-titulo")
    P(36, y + 176, "Escritos a partir da transcrição. Tudo editável antes de mandar para o time.", 14, 300, 400, "#C3CEDC",
      nome="celular-bento-navy-texto")
    G("celular-bento-navy-resumo", f"rotate(2 195 {y + 400})")
    hn = g.card_resumo(36, y + 232, W - 72, f"fSombra{SUF}", borda=False, titulo=False)
    GE()
    g.D.out[i_navy] = g.D.out[i_navy].replace('height="9998"', f'height="{round(232 + hn + 36)}"')
    y += round(232 + hn + 36) + 16
    R(16, y, W - 32, 330, 26, P_["bg"], nome="celular-bento-etapas")
    T(36, y + 46, "Da gravação ao resumo", 24, 800, P_["ink"], DISPLAY, ls=-.6, nome="celular-bento-etapas-titulo")
    T(36, y + 72, "Grave e feche a aba.", 14, 400, P_["sec"], nome="celular-bento-etapas-texto")
    R(32, y + 96, W - 64, 214, 18, "#FFFFFF", filt="fSombraD3", nome="celular-etapas-fundo")
    for k, (t, feito) in enumerate(g.ETAPAS):
        ey = y + 140 + k * 44
        if feito:
            check(62, ey - 5, 10, P_["accent"])
        elif k == 2:
            C(62, ey - 5, 10, "none", P_["line"], 2.4, nome="etapa-anel")
            PATH(f"M62 {ey - 15}A10 10 0 0 1 72 {ey - 5}", stroke=P_["accent"], sw=2.4, nome="etapa-progresso")
        else:
            C(62, ey - 5, 10, "none", P_["line"], 2, nome="etapa-pendente")
        T(84, ey, t, 14, 600 if k == 2 else 500, P_["ink"] if feito or k == 2 else P_["sec"], nome="etapa")
    # recursos em breve
    y += 400
    tag(16, y, "O que vem por aí", 13, 30)
    T(16, y + 76, ["A reunião não termina", "no resumo."], 30, 800, P_["ink"], DISPLAY, ls=-1, lh=1.08, nome="celular-novos-titulo")
    y += 130
    for k in range(len(NOVOS)):
        card_novo(k, 16, y, W - 32, 200, mobile=True)
        y += 212
    # português
    y += 40
    R(8, y, W - 16, 900, 30, f"url(#gCeu2{SUF})", nome="celular-pt-ceu")
    i_pt = len(g.D.out) - 1
    tag(28, y + 40, "Feita para o português", 13, 30)
    T(28, y + 116, ["Entende o jeito", "que a gente fala."], 34, 800, P_["ink"], DISPLAY, ls=-1.2, lh=1.04, nome="celular-pt-titulo")
    k = P(28, y + 196, "Sotaques de cada canto do Brasil, gírias, termos de trabalho e palavras em inglês no meio da frase. "
                       "A transcrição sai como foi dita.", 15, 330, 400, P_["sec"], nome="celular-pt-texto")
    yy = y + 196 + k * 22 + 20
    xx = 28
    for s in ("Sotaques", "Gírias"):
        xx += pilula(xx, yy, s, 13, 34, "#FFFFFF", P_["ink"], None, 600, nome="celular-pt-chip") + 8
    pilula(28, yy + 42, "Termos de trabalho", 13, 34, "#FFFFFF", P_["ink"], None, 600, nome="celular-pt-chip")
    yy += 122
    hd = card_daily(24, yy, W - 48, 14)
    pilula(W - 36, yy - 16, "Transcrito em PT-BR", 12, 30, P_["accent"], "#FFFFFF", w=700, anchor_dir=True, nome="celular-pt-selo")
    g.D.out[i_pt] = g.D.out[i_pt].replace('height="900"', f'height="{round(yy + hd + 32 - y)}"')
    # privacidade
    y = yy + hd + 72
    R(16, y, W - 32, 1000, 30, P_["ink"], nome="celular-priv-fundo")
    i_priv = len(g.D.out) - 1
    icone_cadeado(40, y + 40, 60, P_["accent"], "#FFFFFF")
    T(40, y + 164, ["Sua reunião", "é sua."], 38, 800, "#FFFFFF", DISPLAY, ls=-1.4, lh=1.04, nome="celular-priv-titulo")
    k = P(40, y + 236, "Tratamos o áudio como o que ele é: conversa privada. Tudo de acordo com a LGPD.", 15, 300, 400,
          "#C3CEDC", nome="celular-priv-texto")
    yy = y + 236 + k * 22 + 16
    for t, d in PRIV:
        item_priv(32, yy, W - 64, 156, t, d, 15.5)
        yy += 168
    g.D.out[i_priv] = g.D.out[i_priv].replace('height="1000"', f'height="{round(yy + 8 - y)}"')
    # dúvidas
    y = yy + 80
    tag(W / 2 - larg("Dúvidas", 13, P_["ui"], 600) / 2 - 15, y, "Dúvidas", 13, 30)
    T(W / 2, y + 80, ["Perguntas", "frequentes"], 34, 800, P_["ink"], DISPLAY, "middle", -1.2, lh=1.04, nome="celular-faq-titulo")
    yy = y + 150
    for k, (q, a) in enumerate(FAQ):
        yy += faq_item(16, yy, W - 32, q, a, aberto=k == 0, size=15.5) + 10
    # CTA final
    y = yy + 70
    g.D.defs[i_cta] = g.D.defs[i_cta].replace('y="0"', f'y="{y}"')
    G("celular-cta", clip="cCtaM")
    R(16, y, W - 32, 610, 30, P_["accent"], nome="celular-cta-fundo")
    simbolo(W / 2 - 60, y + 44, 120, "#FFFFFF", P_["accent_claro"], nome="celular-cta-simbolo")
    T(W / 2, y + 230, ["Sua próxima", "reunião merece", "um resumo."], 34, 800, "#FFFFFF", DISPLAY, "middle", -1.2, lh=1.04,
      nome="celular-cta-titulo")
    T(W / 2, y + 362, ["Deixe seu e-mail e a gente avisa", "quando sua vaga abrir."], 15, 400, "#E3ECFD", anchor="middle",
      lh=1.45, nome="celular-cta-texto")
    formulario(36, y + 404, W - 72, escuro=True, empilhado=True)
    T(W / 2, y + 560, ["Grátis no beta · Sem cartão de crédito", "Extensão grátis para o Chrome"], 12.5, 400,
      "#E3ECFD", anchor="middle", lh=1.5, nome="celular-cta-notas")
    GE()
    # rodapé
    y += 660
    R(16, y, W - 32, 1, 0, P_["line"], nome="celular-rodape-linha")
    g.logo(16, y + 26, 26, P_["ink"], P_["accent"])
    xx = 16
    for s in RODAPE:
        T(xx, y + 100, s, 15, 500, P_["sec"], nome="celular-rodape-link")
        xx += larg(s, 15, P_["ui"], 500) + 34
    T(16, y + 140, "Feito no Brasil", 14, 600, P_["sec"], nome="celular-rodape-brasil")
    T(16, y + 166, "© 2026 Ouvira", 13, 400, P_["sec"], nome="celular-rodape-copyright")
    H = round(y + 200)
    g.D.out[i_fundo] = g.D.out[i_fundo].replace('height="99999"', f'height="{H}"')
    GE()
    return H


# ---------------------------------------------------------------- estados
def botao(x, y, rotulo, estado, tipo="primario", w=None, h=48):
    """tipo: primario (navy), secundario (contorno), claro (sobre azul). estado: normal, hover, pressionado, foco, desabilitado."""
    P_ = p()
    cores = {
        "primario": {"normal": P_["ink"], "hover": "#1B2B44", "pressionado": "#08111D", "foco": P_["ink"], "desabilitado": "#8794A6"},
        "azul": {"normal": P_["accent"], "hover": "#1D4ED0", "pressionado": "#1A43B5", "foco": P_["accent"], "desabilitado": "#9DB5F2"},
        "secundario": {"normal": "#FFFFFF", "hover": P_["soft"], "pressionado": "#E1E9F3", "foco": "#FFFFFF", "desabilitado": "#FFFFFF"},
    }[tipo]
    fg = P_["ink"] if tipo == "secundario" else "#FFFFFF"
    if tipo == "secundario" and estado == "desabilitado":
        fg = "#8794A6"
    w = w or larg(rotulo, 15, P_["ui"], 600) + 56
    dy = -1 if estado == "hover" else 0
    esc = .98 if estado == "pressionado" else 1
    gx, gy = x + w * (1 - esc) / 2, y + dy + h * (1 - esc) / 2
    if estado == "foco":
        R(x - 4, y - 4, w + 8, h + 8, h / 2 + 4, "none", P_["accent"] if tipo != "azul" else P_["ink"], 3, nome="botao-foco")
    filt = "fSombraD3" if estado == "hover" else None
    R(gx, gy, w * esc, h * esc, h * esc / 2, cores[estado], P_["line"] if tipo == "secundario" else None, filt=filt, nome="botao-fundo")
    T(x + w / 2, gy + h * esc / 2 + 5.4, rotulo, 15, 600, fg, anchor="middle", nome="botao-texto")
    return w


def estados():
    global SUF
    SUF = "E"
    P_ = p()
    defs_comuns(SUF)
    W = 1440
    G("landing-d-estados")
    R(0, 0, W, 99999, 0, "#FFFFFF", nome="estados-fundo")
    i_fundo = len(g.D.out) - 1
    T(64, 96, "Estados · botões, links e formulário", 48, 800, P_["ink"], DISPLAY, ls=-1.6, nome="estados-titulo")
    T(64, 132, "Transições de 200 ms em cubic-bezier(.22, 1, .36, 1). Foco visível em tudo: anel de 3 px em azul vivo "
               "(navy sobre o azul, #8FB1F7 sobre o navy), 3 px afastado.", 16, 400, P_["sec"], nome="estados-sub")
    cols = ["Normal", "Hover", "Pressionado", "Foco (teclado)", "Desabilitado"]
    regras = ["", "sobe 1 px, fundo mais claro, sombra", "escala 0,98, fundo mais escuro", "anel 3 px, offset 3 px", "opacidade do texto"]
    x0, cw = 300, 220
    y = 200
    for k, c in enumerate(cols):
        T(x0 + k * cw, y, c, 14, 700, nome="estados-coluna")
        T(x0 + k * cw, y + 20, regras[k], 12, 500, P_["sec"], nome="estados-coluna-regra")
    linhas = [("Botão principal", "navy · CTA do menu, formulário", "primario", "Entrar na lista"),
              ("Botão azul", "acento · selo, ação secundária forte", "azul", "Entrar na lista"),
              ("Botão de contorno", "branco · menu do celular", "secundario", "Como funciona")]
    y = 270
    for nome, uso, tipo, rot in linhas:
        T(64, y + 22, nome, 16, 700, nome="estados-linha")
        T(64, y + 44, uso, 13, 500, P_["sec"], nome="estados-linha-uso")
        for k, est in enumerate(["normal", "hover", "pressionado", "foco", "desabilitado"]):
            botao(x0 + k * cw, y, rot, est, tipo, w=180)
        y += 100
    # links
    T(64, y + 22, "Links", 16, 700, nome="estados-linha")
    T(64, y + 44, "menu, rodapé", 13, 500, P_["sec"], nome="estados-linha-uso")
    for k, est in enumerate(["normal", "hover", "pressionado", "foco"]):
        x = x0 + k * cw
        cor = P_["accent"] if est in ("hover", "pressionado") else P_["ink"]
        T(x, y + 30, "Como funciona", 15.5, 500, cor, nome="link-texto")
        lw = larg("Como funciona", 15.5, P_["ui"], 500)
        if est in ("hover", "pressionado"):
            R(x, y + 36, lw, 2, 1, P_["accent"], nome="link-sublinhado")
        if est == "foco":
            R(x - 8, y + 6, lw + 16, 36, 10, "none", P_["accent"], 3, nome="link-foco")
    y += 110
    # menu em pílula
    T(64, 0 + y + 22, "Menu em pílula", 16, 700, nome="estados-linha")
    T(64, y + 44, "topo × depois de rolar 24 px", 13, 500, P_["sec"], nome="estados-linha-uso")
    R(x0 - 16, y - 16, 1100, 104, 24, f"url(#gCeu{SUF})", nome="estados-menu-ceu")
    nw = 74 + sum(larg(it, 15.5, P_["ui"], 500) + 30 for it in g.NAV)
    R(x0, y, nw, 58, 29, "#FFFFFF", op=.55, nome="menu-topo")
    C(x0 + 31, y + 29, 21, P_["ink"], nome="menu-topo-simbolo-fundo")
    simbolo(x0 + 19, y + 17, 24, "#FFFFFF", P_["accent_claro"], nome="menu-topo-simbolo")
    xx = x0 + 68
    for it in g.NAV:
        T(xx, y + 35, it, 15.5, 500, nome="menu-topo-item")
        xx += larg(it, 15.5, P_["ui"], 500) + 30
    T(x0, y + 82, "Topo: branco 55%, sem sombra", 12, 600, P_["sec"], nome="menu-legenda")
    g.nav_pilula_D(x0 + 540 + nw / 2, y, g.NAV)
    T(x0 + 540, y + 82, "Rolado: branco 92% + desfoque + sombra (300 ms)", 12, 600, P_["sec"], nome="menu-legenda")
    y += 150
    # FAQ
    T(64, y + 22, "Item do FAQ", 16, 700, nome="estados-linha")
    T(64, y + 44, "fechado, hover, foco, aberto", 13, 500, P_["sec"], nome="estados-linha-uso")
    faq_item(x0, y, 520, "Funciona com Zoom?", "", size=16)
    faq_item(x0 + 560, y, 520, "Funciona com Zoom?", "", size=16, hover=True)
    faq_item(x0, y + 96, 520, "Funciona com Zoom?", "", size=16, foco=True)
    faq_item(x0 + 560, y + 96, 520, "É de graça?", FAQ[0][1], aberto=True, size=16)
    y += 300
    # formulário
    T(64, y, "Formulário da lista de espera", 28, 800, P_["ink"], DISPLAY, ls=-.8, nome="estados-form-titulo")
    T(64, y + 28, "POST /api/waitlist. Valida no cliente; o servidor tem a palavra final (400, 429, rede).", 14, 500,
      P_["sec"], nome="estados-form-sub")
    y += 70
    est = [("Normal", "normal", "placeholder #66748A (4,6:1)"), ("Foco", "foco", "borda azul + anel 4 px a 25%"),
           ("Preenchido", "preenchido", "texto navy"), ("Carregando", "carregando", "campo e botão desabilitados, spinner"),
           ("Sucesso", "sucesso", "check desenha em 500 ms, role=status"),
           ("Erro", "erro", "borda #B91C1C, mensagem role=alert")]
    for k, (rot, e, nota) in enumerate(est):
        x = 64 + (k % 2) * 680
        yy = y + (k // 2) * 150
        T(x, yy, rot, 15, 700, nome="estados-form-rotulo")
        T(x + larg(rot, 15, P_["ui"], 700) + 12, yy, nota, 13, 500, P_["sec"], nome="estados-form-nota")
        formulario(x, yy + 18, 600, e)
    y += 3 * 150 + 10
    # sobre azul (CTA final) e celular
    R(64, y, 600, 270, 28, P_["accent"], nome="estados-cta-fundo")
    T(92, y + 40, "Sobre o azul (CTA final)", 14, 700, "#FFFFFF", nome="estados-cta-rotulo")
    formulario(92, y + 64, 544, "foco", escuro=True)
    formulario(92, y + 150, 544, "erro", escuro=True)
    T(704, y + 18, "Celular (empilhado)", 14, 700, nome="estados-celular-rotulo")
    formulario(704, y + 36, 320, "normal", empilhado=True)
    formulario(1048, y + 36, 320, "carregando", empilhado=True)
    formulario(704, y + 170, 320, "erro", empilhado=True)
    y += 320
    # menu do celular aberto
    T(64, y, "Menu do celular aberto", 15, 700, nome="estados-menu-celular")
    T(64, y + 20, "entra de cima (-12 px, escala 0,97 → 1) em 350 ms; Esc fecha", 13, 500, P_["sec"], nome="estados-menu-celular-nota")
    R(64, y + 40, 360, 330, 28, P_["bg"], nome="menu-celular-fundo")
    R(80, y + 56, 328, 290, 26, "#FFFFFF", filt=f"fSombra2{SUF}", nome="menu-celular-cartao")
    for k, it in enumerate(g.NAV):
        if k == 1:
            R(92, y + 68 + k * 52, 304, 48, 16, P_["soft"], nome="menu-celular-hover")
        T(110, y + 99 + k * 52, it, 17, 600, nome="menu-celular-item")
    pilula(92, y + 282, "Entrar na lista ↗", 16, 52, P_["ink"], "#FFFFFF", w=600, larg_fixa=304, nome="menu-celular-cta")
    H = y + 420
    g.D.out[i_fundo] = g.D.out[i_fundo].replace('height="99999"', f'height="{H}"')
    GE()
    return H


# ---------------------------------------------------------------- animações (quadro-nota)
ANIMS = [
    ("Topo em sequência", "selo, menu, título (2 linhas), subtítulo, formulário e nota sobem 26 px e aparecem", "900 ms, +90 ms por item",
     "cubic-bezier(.22, 1, .36, 1)", "ao carregar a página"),
    ("Cards do produto entram", "tela do app e cards inclinados sobem 40 px com escala 0,94 → 1", "1100 ms, atraso 450–650 ms",
     "cubic-bezier(.22, 1, .36, 1)", "ao carregar a página"),
    ("Cards flutuando", "sobe e desce 8 px, cada card num ritmo", "6 s, 7 s e 8 s, em loop", "ease-in-out", "sempre (depois da entrada)"),
    ("Parallax dos cards", "cards laterais andam até 40 px e a tela do app 16 px, contra a rolagem", "contínuo (rAF)", "linear",
     "rolagem, só enquanto o topo está na tela"),
    ("Nuvens", "deslizam de lado, 30–60 px, ida e volta", "50 s a 80 s, em loop", "ease-in-out", "sempre"),
    ("Entrada das seções", "títulos, cards e itens sobem 24 px e aparecem, em cascata", "700 ms, +90 ms por item",
     "cubic-bezier(.22, 1, .36, 1)", "8% do bloco entra na tela (IntersectionObserver), uma vez"),
    ("Linha do tempo tocando", "os trechos de cada falante crescem da esquerda e o cursor percorre a barra",
     "trechos 900 ms (+50 ms cada); cursor 2,4 s", "cubic-bezier(.22, 1, .36, 1)", "ao entrar na tela, uma vez"),
    ("Menu ganha fundo", "pílula vai de branco 55% sem sombra para branco 92% com desfoque e sombra", "300 ms",
     "cubic-bezier(.22, 1, .36, 1)", "scrollY > 24 px"),
    ("Botões e links", "hover sobe 1 px; pressionado escala 0,98; link fica azul e sublinha", "200 ms",
     "cubic-bezier(.22, 1, .36, 1)", "hover, pointerdown, foco"),
    ("FAQ", "abre com altura e opacidade; o + vira − e o fundo fica azul", "450 ms", "cubic-bezier(.22, 1, .36, 1)", "clique ou Enter"),
    ("Formulário", "spinner gira; no sucesso o check se desenha", "spinner 800 ms em loop; check 500 ms", "linear; ease-out",
     "envio; resposta 2xx"),
    ("Rolagem para âncoras", "rolagem suave até a seção, 100 px abaixo do menu", "1,1 s", "easeOutQuart (Lenis)", "clique no menu"),
    ("Menos movimento", "prefers-reduced-motion: tudo aparece parado, sem nuvens, flutuação, parallax nem rolagem suave", "0", "—",
     "preferência do sistema"),
]


def animacoes():
    global SUF
    SUF = "A"
    P_ = p()
    W = 1440
    G("landing-d-animacoes")
    R(0, 0, W, 99999, 0, P_["bg"], nome="anim-fundo")
    i_fundo = len(g.D.out) - 1
    T(64, 96, "Animações · nota", 48, 800, P_["ink"], DISPLAY, ls=-1.6, nome="anim-titulo")
    T(64, 132, "Implementadas com CSS + IntersectionObserver (web/components/landing). Nenhuma lib nova: motion só no FAQ e no menu.",
      16, 400, P_["sec"], nome="anim-sub")
    cols = [("O quê", 64, 230), ("Como", 300, 400), ("Duração", 716, 230), ("Easing", 962, 190), ("Gatilho", 1168, 210)]
    y = 190
    R(40, y - 30, 1360, 48, 14, P_["ink"], nome="anim-cabecalho")
    for t, x, _ in cols:
        T(x, y, t, 14, 700, "#FFFFFF", nome="anim-coluna")
    y += 40
    for k, linha in enumerate(ANIMS):
        alturas = [len(textwrap.wrap(v, max(8, int(cw / (14 * fator(P_["ui"], 400)))))) for v, (_, _, cw) in zip(linha, cols)]
        h = max(alturas) * 20 + 24
        R(40, y - 6, 1360, h, 12, "#FFFFFF" if k % 2 == 0 else P_["soft"], nome="anim-linha")
        for v, (_, x, cw) in zip(linha, cols):
            P(x, y + 16, v, 14, cw, 700 if x == 64 else 400, P_["ink"] if x == 64 else P_["sec"], lh=1.43, nome="anim-celula")
        y += h + 4
    H = y + 60
    g.D.out[i_fundo] = g.D.out[i_fundo].replace('height="99999"', f'height="{H}"')
    GE()
    return H


# ---------------------------------------------------------------- og.png (prévia de link)
def og():
    """Mesmo layout de web/public/og.png (docs/design/compartilhamento/gerador.py, og_d)."""
    global SUF
    SUF = "O"
    P_ = p()
    g.defs_grad("gCeuO", "#B9D2EE", "#EAF2FB")
    g.defs_blur("fNuvemO", 18)
    g.defs_clip("cOg", 0, 0, 1200, 630, 0)
    G("og-png", clip="cOg")
    R(0, 0, 1200, 630, 0, "url(#gCeuO)", nome="og-ceu")
    for cx, cy, e in ((985, 105, 1.1), (90, 530, 1.0), (1020, 520, .8)):
        nuvens_faixa(cx, cy, e, SUF)
    G("og-simbolo-fundo")
    g.D.add(f'<g id="{g.D.id("og-simbolo")}" opacity=".45">')
    simbolo(830, 55, 520, "#FFFFFF", nome="og-simbolo-forma")
    GE()
    GE()
    import re
    with open(os.path.join(AQUI, "..", "..", "icone", "marca", "ouvira-logo-terracota.svg")) as fl:
        lg = fl.read()
    d_simb = re.search(r'id="logo-simbolo" d="([^"]+)"', lg).group(1)
    d_nome = re.search(r'id="logo-nome" d="([^"]+)"', lg).group(1)
    k = d_simb.index("M", 1)
    G("og-logo", f"translate(88 84) scale({60 / 90:.5f})")
    PATH(d_simb[:k], fill=P_["ink"], nome="og-logo-fala")
    PATH(d_simb[k:], fill=P_["accent"], nome="og-logo-escuta")
    PATH(d_nome, fill=P_["ink"], nome="og-logo-nome")
    GE()
    T(88, 290, g.H1, 80, 800, P_["ink"], DISPLAY, ls=-3.2, lh=1.05, nome="og-titulo")
    T(88, 432, ["Transcrição em português com quem falou o quê,", "resumo, decisões e tarefas."], 28, 500, P_["sec"], lh=1.43, nome="og-texto")
    GE()
    return 630


# ---------------------------------------------------------------- montagem
def novo(pref):
    g.PAL = dict(g.DIRECOES["D"])
    # Cores de falante do produto (spk-1..4 de web/app/globals.css): sem azul, para não confundir com a ação.
    # O quadro de exploração "Direção D · A + C" (gerador.py) fica com as cores da época.
    g.PAL["spk"] = SPK
    g.D = g.Doc(pref)
    return g.D


def main():
    os.makedirs(OUT, exist_ok=True)
    pecas = []
    for nome, pref, fn, w in (("desktop", "ld", desktop, 1440), ("mobile", "lm", mobile, 390),
                              ("estados", "le", estados, 1440), ("animacoes", "la", animacoes, 1440),
                              ("og", "lo", og, 1200)):
        doc = novo(pref)
        h = fn()
        with open(os.path.join(OUT, f"{nome}.svg"), "w") as f:
            f.write(g.svg(doc, w, h))
        pecas.append((nome, doc, w, h))
        print(f"{nome}: {w}×{round(h)}")
    # quadro único para o FigCraft: computador | celular | estados + animações
    rot = {"desktop": "Landing D · computador (1440)", "mobile": "Landing D · celular (390)",
           "estados": "Landing D · estados", "animacoes": "Landing D · animações", "og": "og.png · 1200 × 630"}
    pos = {"desktop": (80, 200), "mobile": (1640, 200), "estados": (2150, 200)}
    he = next(h for n, _, _, h in pecas if n == "estados")
    pos["animacoes"] = (2150, 200 + he + 220)
    ha = next(h for n, _, _, h in pecas if n == "animacoes")
    pos["og"] = (2150, pos["animacoes"][1] + ha + 220)
    W = 2150 + 1440 + 80
    H = max(pos[n][1] + h for n, _, _, h in pecas) + 120
    partes, defs, vistos = [f'<rect id="qd-fundo" width="{W}" height="{round(H)}" fill="#E9EBEE"/>'], [], set()
    for nome, doc, w, h in pecas:
        x, y = pos[nome]
        partes.append(f'<text id="qd-rotulo-{nome}" x="{x}" y="{y - 50}" font-family="Inter" font-size="40" font-weight="800" '
                      f'fill="#111827">{escape(rot[nome])}</text>')
        partes.append(f'<g id="qd-{nome}" transform="translate({x} {y})">' + "\n".join(doc.out) + "</g>")
        for d in doc.defs:
            i = d.split('id="')[1].split('"')[0]
            if i not in vistos:
                vistos.add(i)
                defs.append(d)
    with open(os.path.join(OUT, "quadro.svg"), "w") as f:
        f.write(f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{round(H)}" viewBox="0 0 {W} {round(H)}">\n'
                f'<defs>{"".join(defs)}</defs>\n' + "\n".join(partes) + "\n</svg>\n")
    print("ok:", OUT)


if __name__ == "__main__":
    main()
