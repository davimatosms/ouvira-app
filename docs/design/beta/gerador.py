"""Telas do beta fechado (etapa 10): convite, lista de espera, onboarding, feedback, e-mail de convite e páginas legais.

Uso: python3 -I docs/design/beta/gerador.py && python3 -I docs/design/combinar.py docs/design/beta "10 · Beta fechado" 2
Cada tela sai em 1440 (esquerda) e 390 (direita). Paleta D (ui.COR). Reaproveita o gerador do app-web-v2 sem editá-lo.
"""
import importlib.util
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.normpath(os.path.join(AQUI, "..", "componentes")))
import ui  # noqa: E402

_spec = importlib.util.spec_from_file_location("v2gerador", os.path.join(AQUI, "..", "app-web-v2", "gerador.py"))
v2 = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(v2)
v1 = v2.v1

C = ui.COR
W, H = 1440, 900
MW, MH = 390, 844
A_DEFINIR = "#B45309"


def salvar(nome, h, partes, w=W, fundo=None):
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" viewBox="0 0 {w} {h}">\n'
           f'<defs>{ui.defs()}</defs>\n'
           f'<rect id="fundo-pagina" x="0" y="0" width="{w}" height="{h}" fill="{fundo or C["fundo"]}"/>\n'
           + "\n".join(partes) + "\n</svg>\n")
    with open(os.path.join(AQUI, nome), "w", encoding="utf-8") as f:
        f.write(svg)
    print(nome, w, h, round(len(svg) / 1024), "KB")


class Col:
    """Coluna de conteúdo com cursor vertical (dentro de um card)."""

    def __init__(self, x, y, w, pre="c"):
        self.x, self.y, self.w, self.p, self.pre, self.n = x, y, w, [], pre, 0

    def id(self, nome):
        self.n += 1
        return f"{self.pre}-{nome}-{self.n}"

    @property
    def cx(self):
        return self.x + self.w / 2

    def esp(self, d):
        self.y += d

    def titulo(self, t, tam=28, centro=True):
        ls = ui.quebrar(t, tam, self.w, 800)
        self.p.append(ui.txt(self.cx if centro else self.x, self.y + tam, "\n".join(ls), tam, 800, C["texto"],
                             "middle" if centro else "start", lh=1.15, ls=-0.8, id=self.id("titulo")))
        self.y += tam * 1.15 * len(ls) + 10

    def texto(self, t, tam=15, cor=None, centro=True, peso=400):
        ls = ui.quebrar(t, tam, self.w - (24 if centro else 20), peso)
        self.p.append(ui.txt(self.cx if centro else self.x, self.y + tam, "\n".join(ls), tam, peso, cor or C["texto_sec"],
                             "middle" if centro else "start", lh=1.5, id=self.id("texto")))
        self.y += tam * 1.5 * len(ls) + 4

    def selo(self, t, fundo=None, cor=None, borda=None):
        w = round(ui.larg_texto(t, 12, 700) + 28)
        i = self.id("selo")
        self.p.append(ui.grupo(i, ui.retangulo(self.cx - w / 2, self.y, w, 26, 13, fundo or C["primaria_suave"], borda or C["primaria_borda"], 1, id=i + "-fundo"),
                               ui.txt(self.cx, self.y + 17.5, t, 12, 700, cor or C["primaria_escura"], "middle", ls=0.6, id=i + "-texto")))
        self.y += 26 + 18

    def icone_estado(self, nome, tom):
        fundo, cor = {"aviso": (C["aviso_bg"], C["aviso"]), "erro": (C["erro_bg"], C["erro"]), "ok": (C["sucesso_bg"], C["sucesso"]), "info": (C["primaria_suave"], C["primaria"])}[tom]
        i = self.id("icone-estado")
        self.p.append(ui.grupo(i, ui.circulo(self.cx, self.y + 32, 32, fundo, id=i + "-fundo"), ui.icone(nome, self.cx - 15, self.y + 17, 30, cor, 2, i + "-icone")))
        self.y += 64 + 20

    def simbolo(self, tam=72):
        self.p.append(v2.simbolo(self.cx - tam / 2, self.y, tam, C["primaria"], self.id("simbolo")))
        self.y += tam + 20

    def campo(self, rot, ph, estado="normal", valor=None, icone=None, msg=None):
        self.p.append(ui.campo(self.x, self.y, self.w, rot, ph, estado, valor, icone, msg, id=self.id("campo")))
        self.y += 84 if msg else 70

    def botao(self, t, var="primario", icone=None, estado="normal"):
        self.p.append(ui.botao(self.x, self.y, t, var, "lg", icone, estado, w=self.w, id=self.id("botao")))
        self.y += 48 + 12

    def google(self):
        i = self.id("google")
        tw = ui.larg_texto("Entrar com Google", 16, 600)
        self.p.append(ui.grupo(i, ui.botao(self.x, self.y, "Entrar com Google", "secundario", "lg", w=self.w, id=i + "-botao"),
                               v1.google_g(round(self.cx - tw / 2 - 32, 1), self.y + 14, 20).replace('id="logo-google"', f'id="{i}-g"')))
        self.y += 60

    def ou(self):
        i = self.id("ou")
        self.p.append(ui.grupo(i, ui.divisor(self.x, self.y + 10, self.w / 2 - 24, i + "-e"),
                               ui.txt(self.cx, self.y + 15, "ou", 13, 500, C["texto_mudo"], "middle", id=i + "-t"),
                               ui.divisor(self.cx + 24, self.y + 10, self.w / 2 - 24, i + "-d")))
        self.y += 34

    def aviso(self, t, tom="ok", titulo=None):
        fundo, borda, cor = {"ok": (C["sucesso_bg"], "#15803D", "#15803D"), "erro": ("#FEE2E2", "#F2B8B8", "#991B1B"),
                             "aviso": ("#FEF3C7", "#B45309", "#B45309"), "info": (C["neutro_bg"], C["borda"], C["texto_sec"])}[tom]
        ls = ui.quebrar(t, 14, self.w - 48)
        h = 24 + 21 * len(ls) + (22 if titulo else 0)
        i = self.id("aviso")
        p = [ui.retangulo(self.x, self.y, self.w, h, 16, fundo, borda, 1.5, id=i + "-fundo")]
        ty = self.y + 30
        if titulo:
            p.append(ui.txt(self.x + 16, ty, titulo, 14, 700, cor, id=i + "-titulo"))
            ty += 22
        p.append(ui.txt(self.x + 16, ty, "\n".join(ls), 14, 400, cor, lh=1.5, id=i + "-texto"))
        self.p.append(ui.grupo(i, *p))
        self.y += h + 14

    def suporte(self, centro=True):
        """X-Request-Id discreto (header da resposta), para o suporte achar nos logs."""
        t = "Código para o suporte: req-0042"
        self.p.append(ui.txt(self.cx if centro else self.x, self.y + 12, t, 12, 400, C["texto_mudo"], "middle" if centro else "start", id=self.id("suporte")))
        self.y += 24

    def link(self, t, cor=None):
        self.p.append(ui.txt(self.cx, self.y + 15, t, 14, 600, cor or C["primaria_escura"], "middle", id=self.id("link")))
        self.y += 30

    def lgpd(self):
        ls = ui.quebrar("O áudio fica guardado na sua conta por 1 ano e você pode apagar quando quiser. Transcrições e resumos ficam só no seu perfil.", 13, self.w - 32)
        h = 54 + 19.5 * len(ls)
        i = self.id("lgpd")
        self.p.append(ui.grupo(i, ui.retangulo(self.x, self.y, self.w, h, 16, C["fundo"], C["borda"], 1.5, id=i + "-fundo"),
                               ui.icone("cadeado", self.x + 16, self.y + 16, 18, C["primaria"], 1.9, i + "-icone"),
                               ui.txt(self.x + 42, self.y + 30, "Seus dados, sob seu controle (LGPD)", 14, 700, C["texto"], id=i + "-titulo"),
                               ui.txt(self.x + 16, self.y + 54, "\n".join(ls), 13, 400, C["texto_sec"], lh=1.5, id=i + "-texto")))
        self.y += h + 8


# ---------------------------------------------------------------- moldura do login (desktop e celular)
def painel_marca():
    p = [ui.retangulo(0, 0, 720, H, 0, "#E3ECFD", id="painel-fundo"),
         ui.circulo(360, 378, 280, "url(#gHalo)", id="painel-halo"),
         v2.simbolo(312, 200, 96, C["primaria"], "painel-simbolo"),
         ui.txt(360, 412, "Suas reuniões,", 44, 800, C["texto"], "middle", ls=-1.3, id="painel-titulo-1"),
         ui.txt(360, 462, "resumidas.", 44, 800, C["texto"], "middle", ls=-1.3, id="painel-titulo-2"),
         ui.txt(360, 512, "Transcrição em português, quem falou o quê,", 17, 400, C["texto_sec"], "middle", id="painel-texto-1"),
         ui.txt(360, 538, "decisões e tarefas. Sem ninguém tomando nota.", 17, 400, C["texto_sec"], "middle", id="painel-texto-2")]
    w = round(ui.larg_texto("BETA FECHADO · VAGAS LIMITADAS", 13, 700) + 36)
    p += [ui.retangulo(360 - w / 2, 600, w, 34, 17, "#FFFFFF", C["primaria_borda"], 1.5, id="painel-beta-fundo"),
          ui.txt(360, 622, "BETA FECHADO · VAGAS LIMITADAS", 13, 700, C["primaria_escura"], "middle", ls=1, id="painel-beta-texto")]
    return ui.grupo("painel-marca", *p)


def tela_entrar(nome, conteudo, rodape=True):
    """conteudo(col) desenha dentro do card. Gera <nome>-1440.svg e <nome>-390.svg."""
    # desktop
    ui.reiniciar_ids()
    col = Col(840 + 48, 0, 384, "d")
    col.esp(44)
    conteudo(col)
    ch = col.y + 36
    cy = max(40, (H - ch - (40 if rodape else 0)) / 2)
    corpo = ui.grupo("cartao", ui.card(840, 0, 480, ch, 28, "m", id="cartao-fundo"), *col.p, transform=f"translate(0 {round(cy, 1)})")
    p = [painel_marca(), corpo]
    if rodape:
        p.append(ui.txt(1080, cy + ch + 36, "Ao entrar, você concorda com os Termos de Uso e a Política de Privacidade.", 13, 400, C["texto_mudo"], "middle", id="termos"))
    salvar(f"{nome}-a-1440.svg", H, p)
    # celular
    ui.reiniciar_ids()
    col = Col(16 + 24, 0, MW - 32 - 48, "m")
    col.esp(36)
    conteudo(col)
    ch = col.y + 28
    p = [v2.mobile_status(), v2.simbolo(MW / 2 - 64, 60, 32, C["primaria"], "logo-simbolo"),
         ui.txt(MW / 2 - 24, 86, "Ouvira", 28, 800, C["texto"], ls=-0.8, id="logo-nome"),
         ui.grupo("cartao", ui.card(16, 0, MW - 32, ch, 28, "m", id="cartao-fundo"), *col.p, transform="translate(0 120)")]
    if rodape:
        p.append(ui.txt(MW / 2, 120 + ch + 32, "Ao entrar, você concorda com os Termos de Uso\ne a Política de Privacidade.", 13, 400, C["texto_mudo"], "middle", lh=1.5, id="termos"))
    salvar(f"{nome}-b-390.svg", max(MH, round(120 + ch + 80)), p, MW)


def entrada(c):
    c.selo("BETA FECHADO")
    c.titulo("Entre com seu convite")
    c.texto("Digite o código que chegou no seu e-mail. Se você abriu o link do convite, ele já vem preenchido.")
    c.esp(16)
    c.campo("Código do convite", "ABCD-EFGH-JKMN-PQRS", "foco", "ABCD-EF", "link")
    c.esp(6)
    c.botao("Continuar com este convite")
    c.ou()
    c.link("Já tenho conta: entrar com e-mail ou Google")
    c.link("Ainda sem convite? Entrar na lista de espera", C["texto_sec"])


def aceito(c):
    c.aviso("Entre com Google ou com o e-mail que recebeu o convite. Ele é conferido e usado quando você entra.", "ok", "Convite ABCD-EFGH-JKMN-PQRS")
    c.titulo("Entrar na Ouvira", 26)
    c.esp(8)
    c.google()
    c.ou()
    c.campo("E-mail", "voce@empresa.com", icone="email" if "email" in ui.ICONES else None, valor="ana@empresa.com")
    c.botao("Enviar código")
    c.lgpd()


def invalido(c):
    c.selo("BETA FECHADO")
    c.titulo("Entre com seu convite")
    c.texto("Digite o código que chegou no seu e-mail. Se você abriu o link do convite, ele já vem preenchido.")
    c.esp(16)
    c.campo("Código do convite", "ABCD-EFGH-JKMN-PQRS", "erro", "ABCD-EFGH-JKMN-PQRT", "link", "Este convite não é válido. Confira o código.")
    c.suporte(False)
    c.esp(6)
    c.botao("Continuar com este convite")
    c.ou()
    c.link("Já tenho conta: entrar com e-mail ou Google")
    c.link("Ainda sem convite? Entrar na lista de espera", C["texto_sec"])


def expirado(c):
    c.icone_estado("relogio", "aviso")
    c.titulo("Este convite expirou", 26)
    c.texto("Convites valem 14 dias. Peça um novo para a equipe respondendo o e-mail do convite.")
    c.esp(20)
    c.botao("Tentar outro código")
    c.botao("Já tenho conta: entrar", "secundario")
    c.esp(8)
    c.suporte()


def usado(c):
    c.icone_estado("usuario", "info")
    c.titulo("Este convite já foi usado", 26)
    c.texto("Cada convite vale para uma conta. Se foi você, entre com o mesmo e-mail ou Google que usou da primeira vez.")
    c.esp(20)
    c.botao("Entrar na minha conta")
    c.botao("Tentar outro código", "secundario")
    c.esp(8)
    c.suporte()


def beta_fechado(c):
    """INVITE_REQUIRED: mesma tela para quem não está na lista e para quem ainda não foi convidado (LGPD)."""
    c.simbolo(64)
    c.titulo("O Ouvira está em beta fechado", 26)
    c.texto("Se você estiver na lista, vai receber o convite por e-mail. Abrimos vagas aos poucos para caber na cota gratuita de IA.")
    c.esp(20)
    c.botao("Entrar na lista de espera")
    c.botao("Tenho um convite", "secundario")
    c.link("Usar outro e-mail")
    c.suporte()


def outro_email(c):
    """INVITE_EMAIL_MISMATCH: o convite foi para outro e-mail ou outra conta Google."""
    c.icone_estado("alerta", "aviso")
    c.titulo("Este convite foi enviado para outro e-mail", 26)
    c.texto("Você tentou entrar com ana.pessoal@gmail.com. Entre com o e-mail (ou a conta Google) que recebeu o convite.")
    c.esp(20)
    c.botao("Entrar com o e-mail certo")
    c.botao("Tentar outro código", "secundario")
    c.esp(8)
    c.suporte()


# ---------------------------------------------------------------- onboarding do beta (3 passos)
PASSOS = ["O que a Ouvira faz", "Sua primeira reunião", "Seu áudio fica com você"]


def onb_card(col, passo):
    if passo == 0:
        col.selo("BEM-VINDO AO BETA")
        col.titulo("Você grava. A Ouvira escreve.", 28)
        col.texto("Transcrição em português, cada falante com um nome, resumo, decisões e tarefas.")
        col.esp(10)
        col.campo("Como podemos te chamar?", "Seu nome", "foco", "Ana")
        for k, (ic, t, d) in enumerate((("balao", "Separa quem falou", "Um nome e uma cor para cada voz."), ("check", "Resume e lista tarefas", "Decisões e responsáveis, sem ninguém anotar."), ("busca", "Acha o que foi dito", "Clique numa fala e vá direto ao trecho."))):
            i = col.id("beneficio")
            col.p.append(ui.grupo(i, ui.retangulo(col.x, col.y, 40, 40, 12, C["primaria_suave"], id=i + "-fundo"), ui.icone(ic, col.x + 10, col.y + 10, 20, C["primaria"], 1.9, i + "-icone"),
                                  ui.txt(col.x + 54, col.y + 17, t, 15, 700, C["texto"], id=i + "-t"), ui.txt(col.x + 54, col.y + 37, d, 14, 400, C["texto_sec"], id=i + "-d")))
            col.esp(54)
    elif passo == 1:
        col.titulo("Grave sua primeira reunião", 28, False)
        col.texto("Dois jeitos. O mais simples é gravar com a extensão do Chrome: ao parar, a reunião chega aqui sozinha.", centro=False)
        col.esp(12)
        for k, (ic, t, d, tag) in enumerate((("microfone", "Gravar com a extensão", "Meet e Teams direto no Chrome, sem bot na chamada.", None),
                                              ("upload", "Importar um arquivo", "MP3, M4A, WAV, WEBM, OGG ou MP4. Até 2 h e 500 MB.", None))):
            i = col.id("jeito")
            hh = 96
            on = k == 0
            col.p.append(ui.grupo(i, ui.retangulo(col.x, col.y, col.w, hh, 18, C["primaria_suave"] if on else "#FFFFFF", C["primaria_borda"] if on else C["borda"], 1.5, id=i + "-fundo"),
                                  ui.icone(ic, col.x + 18, col.y + 20, 26, C["primaria"] if on else C["texto_sec"], 2, i + "-icone"),
                                  ui.txt(col.x + 58, col.y + 38, t, 16, 700, C["texto"], id=i + "-t"),
                                  ui.txt(col.x + 58, col.y + 62, "\n".join(ui.quebrar(d, 14, col.w - 76)), 14, 400, C["texto_sec"], lh=1.45, id=i + "-d")))
            if tag:
                col.p.append(v2.selo_em_breve(col.x + col.w - 82, col.y + 22, i + "-em-breve"))
            col.esp(hh + 12)
        col.aviso("Dica: avise quem está na reunião antes de gravar. Tem uma mensagem pronta no próximo passo.", "info")
    else:
        col.icone_estado("cadeado", "info")
        col.titulo("Seu áudio fica guardado por 1 ano", 26)
        col.texto("O áudio fica na sua conta, você pode ouvir de novo e apagar quando quiser. Nada treina IA sem o seu aceite.")
        col.esp(12)
        col.aviso("“Vou gravar esta reunião para gerar o resumo com a Ouvira. O áudio fica só na minha conta, por 1 ano, e o texto fica só comigo. Alguém se opõe?”", "info", "Mensagem para os participantes")
        col.p.append(ui.checkbox(col.x, col.y + 2, "Vou avisar os participantes", True, id=col.id("consentimento")))
        col.esp(36)


def onb_rodape(col, passo):
    i = col.id("acoes")
    if passo == 0:
        bw = ui.botao_larg("Continuar", "lg")
        col.p.append(ui.botao(col.x + col.w - bw, col.y, "Continuar", "primario", "lg", id=i + "-continuar"))
    elif passo == 1:
        bw = ui.botao_larg("Continuar", "lg")
        col.p.append(ui.botao(col.x, col.y, "Voltar", "fantasma", "lg", id=i + "-voltar"))
        col.p.append(ui.botao(col.x + col.w - bw, col.y, "Continuar", "primario", "lg", id=i + "-continuar"))
    else:
        col.botao("Gravar minha primeira reunião", icone="microfone")
        col.link("Ir para minhas reuniões", C["texto_sec"])
        col.esp(-12)
        return
    col.esp(48)


def tela_onboarding(passo):
    for larg, wc, pre in ((W, 600, "d"), (MW, MW - 32, "m")):
        ui.reiniciar_ids()
        mob = larg == MW
        x0 = (larg - wc) / 2
        pad = 24 if mob else 40
        col = Col(x0 + pad, 0, wc - 2 * pad, pre)
        col.esp(pad + 4)
        onb_card(col, passo)
        col.esp(16)
        onb_rodape(col, passo)
        ch = col.y + pad
        top = 150 if mob else 160
        hh = max(MH if mob else H, round(top + ch + 48))
        p = [v2.mobile_status()] if mob else []
        p += [v2.simbolo(16 if mob else 40, 52 if mob else 32, 26, C["primaria"], "logo-simbolo"),
              ui.txt((16 if mob else 40) + 34, (52 if mob else 32) + 21, "Ouvira", 22, 800, C["texto"], ls=-0.6, id="logo-nome")]
        cx = larg / 2
        p.append(ui.txt(cx, top - 50, f"PASSO {passo + 1} DE 3 · {PASSOS[passo].upper()}", 12, 700, C["primaria_escura"], "middle", ls=1.4, id="passo-rotulo"))
        for k in range(3):
            p.append(ui.retangulo(cx - 84 + k * 58, top - 32, 50, 6, 3, C["primaria"] if k <= passo else C["borda"], id=f"passo-barra-{k + 1}"))
        p.append(ui.grupo("cartao", ui.card(x0, 0, wc, ch, 28, "m", id="cartao-fundo"), *col.p, transform=f"translate(0 {top})"))
        salvar(f"07{'abc'[passo]}-onboarding-passo-{passo + 1}-{'b-390' if mob else 'a-1440'}.svg", hh, p, larg)


# ---------------------------------------------------------------- feedback no app
def modal_feedback(x, y, w, estado, reuniao=True, pre="fb"):
    col = Col(x + 32, y, w - 64, pre)
    col.esp(32)
    p = []
    if estado == "sucesso":
        col.icone_estado("check", "ok")
        col.titulo("Valeu! Recebemos seu feedback.", 24)
        col.texto("Lemos tudo o que chega no beta. Se precisarmos de detalhes, respondemos no seu e-mail.")
        col.esp(16)
        col.botao("Fechar", "secundario")
    else:
        col.p.append(ui.txt(col.x, col.y + 22, "Enviar feedback", 22, 800, C["texto"], ls=-0.6, id=col.id("titulo")))
        col.p.append(ui.icone("x", col.x + col.w - 22, col.y + 4, 22, C["texto_mudo"], 2, col.id("fechar")))
        col.esp(40)
        col.texto("Você está no beta fechado: cada comentário vira ajuste.", 14, centro=False)
        col.esp(10)
        col.p.append(ui.txt(col.x, col.y + 13, "Como está sendo usar a Ouvira? (opcional)", 13, 600, C["texto_sec"], id=col.id("nota-rotulo")))
        col.esp(24)
        bw = (col.w - 4 * 8) / 5
        for k, r in enumerate(("Ruim", "Fraco", "Ok", "Bom", "Ótimo")):
            on = k == 3
            i = col.id(f"nota-{k + 1}")
            bx = col.x + k * (bw + 8)
            col.p.append(ui.grupo(i, ui.retangulo(bx, col.y, bw, 56, 14, C["primaria"] if on else "#FFFFFF", None if on else C["borda"], 1.5, id=i + "-fundo"),
                                  ui.txt(bx + bw / 2, col.y + 25, str(k + 1), 17, 800, "#FFFFFF" if on else C["texto"], "middle", id=i + "-n"),
                                  ui.txt(bx + bw / 2, col.y + 44, r, 11, 600, "#FFFFFF" if on else C["texto_mudo"], "middle", id=i + "-r")))
        col.esp(72)
        col.p.append(ui.txt(col.x, col.y + 13, "O que funcionou, o que travou, o que falta?", 13, 600, C["texto_sec"], id=col.id("texto-rotulo")))
        col.esp(22)
        i = col.id("texto-caixa")
        dis = estado == "enviando"
        col.p.append(ui.grupo(i, ui.retangulo(col.x, col.y, col.w, 112, 14, C["desabilitado_bg"] if dis else "#FFFFFF", C["borda"], 1.5, id=i + "-fundo"),
                              ui.txt(col.x + 14, col.y + 28, "\n".join(ui.quebrar("Os nomes dos falantes ficaram trocados na metade da reunião. O resumo ficou ótimo.", 15, col.w - 28)), 15, 400, C["desabilitado_txt"] if dis else C["texto"], lh=1.5, id=i + "-valor")))
        col.esp(124)
        if reuniao:
            col.p.append(ui.checkbox(col.x, col.y, "Anexar a reunião “Daily · Time de Produto”", True, dis, id=col.id("anexar")))
            col.esp(28)
            col.p.append(ui.txt(col.x + 30, col.y + 12, "A equipe vê de qual reunião você fala, para investigar.", 13, 400, C["texto_mudo"], id=col.id("anexar-ajuda")))
            col.esp(30)
        if estado == "erro":
            col.aviso("Não conseguimos enviar agora. Seu texto continua aqui: tente de novo em instantes. Código para o suporte: req-0042", "erro")
        col.esp(6)
        rot = {"form": "Enviar feedback", "enviando": "Enviando…", "erro": "Tentar de novo"}[estado]
        bw = ui.botao_larg(rot, "lg") + (24 if estado == "enviando" else 0)
        cw = ui.botao_larg("Cancelar", "lg")
        col.p.append(ui.botao(col.x + col.w - bw - 10 - cw, col.y, "Cancelar", "fantasma", "lg", id=col.id("cancelar")))
        col.p.append(ui.botao(col.x + col.w - bw, col.y, rot, "primario", "lg", estado="normal", w=bw, id=col.id("enviar")))
        if estado == "enviando":
            col.p.append(ui.circulo(col.x + col.w - bw + 22, col.y + 24, 7, "none", "#FFFFFF", 2.2, op=0.9, id=col.id("spinner")))
        col.esp(48)
    col.esp(32)
    h = col.y - y
    return ui.grupo(f"{pre}-modal", ui.sombra(x, y, w, h, 28, "g", f"{pre}-modal-sombra"), ui.retangulo(x, y, w, h, 28, "#FFFFFF", id=f"{pre}-modal-fundo"), *col.p), h


def app_reuniao_fundo(h):
    """Tela da reunião (fundo, sem detalhes) com o botão de feedback no menu."""
    p = [v2.menu_v2(h, 0, False, tarefas=0),
         ui.txt(v1.CX, 70, "Daily · Time de Produto", 32, 800, C["texto"], ls=-1, id="titulo-pagina"),
         ui.txt(v1.CX, 100, "Hoje, 09:30 · 18 min · 4 falantes", 15, 400, C["texto_sec"], id="subtitulo-pagina")]
    for k in range(4):
        p.append(ui.card(v1.CX, 140 + k * 170, v1.CW, 150, 20, None, id=f"bloco-{k + 1}"))
        p.append(ui.retangulo(v1.CX + 24, 164 + k * 170, 260, 14, 7, C["neutro_bg"], id=f"bloco-{k + 1}-l1"))
        p.append(ui.retangulo(v1.CX + 24, 194 + k * 170, 700, 10, 5, C["neutro_bg"], id=f"bloco-{k + 1}-l2"))
        p.append(ui.retangulo(v1.CX + 24, 214 + k * 170, 560, 10, 5, C["neutro_bg"], id=f"bloco-{k + 1}-l3"))
    return p


def botao_feedback_menu(h):
    """Botão "Enviar feedback" no menu lateral, acima do uso do mês, e selo Beta ao lado do logo."""
    y = h - 236
    bw = v1.SB - 32
    return ui.grupo("menu-feedback", ui.botao(16, y, "Enviar feedback", "secundario", "md", "balao", w=bw, id="menu-feedback-botao"),
                    ui.retangulo(150, 34, 44, 22, 11, C["primaria_suave"], C["primaria_borda"], 1, id="menu-beta-fundo"),
                    ui.txt(172, 49, "Beta", 11, 700, C["primaria_escura"], "middle", id="menu-beta-texto"))


def tela_feedback():
    ui.reiniciar_ids()
    p = app_reuniao_fundo(H) + [botao_feedback_menu(H), ui.scrim(0, 0, W, H, "scrim")]
    m, h = modal_feedback(W / 2 - 280, 0, 560, "form")
    p.append(ui.grupo("modal", m, transform=f"translate(0 {round((H - h) / 2)})"))
    salvar("08-feedback-a-1440.svg", H, p)
    # celular: botão no topo e folha inferior
    ui.reiniciar_ids()
    p = [v2.mobile_status(), v2.simbolo(16, 52, 26, C["primaria"], "logo-simbolo"),
         ui.txt(50, 73, "Ouvira", 22, 800, C["texto"], ls=-0.6, id="logo-nome"),
         ui.retangulo(134, 56, 40, 20, 10, C["primaria_suave"], C["primaria_borda"], 1, id="beta-fundo"),
         ui.txt(154, 70, "Beta", 11, 700, C["primaria_escura"], "middle", id="beta-texto"),
         ui.icone("balao", MW - 96, 54, 22, C["texto_sec"], 1.9, "topo-feedback"),
         ui.icone("info", MW - 50, 54, 22, C["texto_sec"], 1.9, "topo-sino"),
         v2.mobile_nav(0, 0), ui.scrim(0, 0, MW, MH, "scrim")]
    m, h = modal_feedback(0, 0, MW, "form", pre="fbm")
    p.append(ui.grupo("folha", m, transform=f"translate(0 {MH - h + 28})"))
    salvar("08-feedback-b-390.svg", MH, p, MW)


def tela_feedback_estados():
    ui.reiniciar_ids()
    p = [ui.txt(60, 70, "Feedback: estados do modal", 28, 800, C["texto"], ls=-0.8, id="titulo-estados")]
    hs = []
    for k, (e, rot) in enumerate((("enviando", "ENVIANDO"), ("erro", "ERRO (texto mantido)"), ("sucesso", "SUCESSO"))):
        x = 60 + k * 460
        p.append(ui.txt(x, 124, rot, 13, 700, C["texto_sec"], ls=1.2, id=f"estado-{e}-rotulo"))
        m, h = modal_feedback(x, 144, 420, e, reuniao=e != "sucesso", pre=f"fb{k}")
        p.append(m)
        hs.append(h)
    nota, nh = v2.nota(60, 144 + max(hs) + 40, 1320, "FORA DE UMA REUNIÃO, LIMITE E FLAG",
                       ["Fora da tela de reunião o modal não mostra “Anexar a reunião”; o campo meetingId não vai no POST /api/feedback.",
                        "429 (mais de 10 por minuto): “Você mandou muitos feedbacks seguidos. Espere um minuto e tente de novo.”",
                        "NEXT_PUBLIC_FEATURE_FEEDBACK=false esconde o botão do menu e do topo. Ligado por padrão (a API já tem a rota)."], "nota-flag")
    p.append(nota)
    salvar("08b-feedback-estados-a-1440.svg", round(144 + max(hs) + 40 + nh + 60), p)
    # celular: sucesso como folha
    ui.reiniciar_ids()
    p = [v2.mobile_status(), v2.mobile_nav(0, 0), ui.scrim(0, 0, MW, MH, "scrim")]
    m, h = modal_feedback(0, 0, MW, "sucesso", pre="fbm")
    p.append(ui.grupo("folha", m, transform=f"translate(0 {MH - h + 28})"))
    salvar("08b-feedback-estados-b-390.svg", MH, p, MW)


# ---------------------------------------------------------------- e-mail de convite
# Símbolo do WhatsApp (Simple Icons, CC0), em branco no botão "Entrar no grupo" do convite.
WHATSAPP_D = "M17.472 14.382c-.297-.149-1.758-.867-2.03-.967-.273-.099-.471-.148-.67.15-.197.297-.767.966-.94 1.164-.173.199-.347.223-.644.075-.297-.15-1.255-.463-2.39-1.475-.883-.788-1.48-1.761-1.653-2.059-.173-.297-.018-.458.13-.606.134-.133.298-.347.446-.52.149-.174.198-.298.298-.497.099-.198.05-.371-.025-.52-.075-.149-.669-1.612-.916-2.207-.242-.579-.487-.5-.669-.51-.173-.008-.371-.01-.57-.01-.198 0-.52.074-.792.372-.272.297-1.04 1.016-1.04 2.479 0 1.462 1.065 2.875 1.213 3.074.149.198 2.096 3.2 5.077 4.487.709.306 1.262.489 1.694.625.712.227 1.36.195 1.871.118.571-.085 1.758-.719 2.006-1.413.248-.694.248-1.289.173-1.413-.074-.124-.272-.198-.57-.347m-5.421 7.403h-.004a9.87 9.87 0 01-5.031-1.378l-.361-.214-3.741.982.998-3.648-.235-.374a9.86 9.86 0 01-1.51-5.26c.001-5.45 4.436-9.884 9.888-9.884 2.64 0 5.122 1.03 6.988 2.898a9.825 9.825 0 012.893 6.994c-.003 5.45-4.437 9.884-9.885 9.884m8.413-18.297A11.815 11.815 0 0012.05 0C5.495 0 .16 5.335.157 11.892c0 2.096.547 4.142 1.588 5.945L.057 24l6.305-1.654a11.882 11.882 0 005.683 1.448h.005c6.554 0 11.89-5.335 11.893-11.893a11.821 11.821 0 00-3.48-8.413Z"


def texto_rico(col, partes, tam, nome, lh=1.5, larg=None):
    """Parágrafo com trechos de estilos diferentes (negrito, link), quebrado por palavra.
    partes = [(texto, peso, cor, deco)]. Vira um <text> só: uma linha por <tspan x y> e, dentro dela, um <tspan>
    por trecho com outro estilo, para o renderizador emendar os trechos sem medir. Uma palavra que não cabe na
    linha (endereço longo) quebra depois do "?"."""
    larg = larg or col.w
    esp = ui.larg_texto(" ", tam)
    pal = []
    for t, peso, cor, deco in partes:
        for w in t.split():
            pedacos = [w]
            if ui.larg_texto(w, tam, peso) > larg and "?" in w:
                k = w.index("?") + 1
                pedacos = [w[:k], w[k:]]
            for n, pe in enumerate(pedacos):
                pal.append((pe, n > 0, (peso, cor, deco)))
    linhas, atual, x = [], [], 0.0
    for t, cola, est in pal:
        lw = ui.larg_texto(t, tam, est[0])
        if atual and x + (0 if cola else esp) + lw > larg:
            linhas.append(atual)
            atual, x, cola = [], 0.0, True
        x += (0 if cola or not atual else esp) + lw
        atual.append((t, cola, est))
    if atual:
        linhas.append(atual)
    base = partes[0][1:] if all(pp[1:] == partes[0][1:] for pp in partes) else (400, partes[0][2], None)
    for pp in partes:
        if pp[1] == 400 and not pp[3]:
            base = pp[1:]
            break
    out = []
    for i, linha in enumerate(linhas):
        trechos = []
        for j, (t, cola, est) in enumerate(linha):
            t = ("" if j == 0 or cola else " ") + t
            if trechos and trechos[-1][1] == est:
                trechos[-1][0] += t
            else:
                trechos.append([t, est])
        corpo = ""
        for t, est in trechos:
            if est == base:
                corpo += ui.escape(t)
            else:
                at = (f' font-weight="{est[0]}"' if est[0] != base[0] else "") + (f' fill="{est[1]}"' if est[1] != base[1] else "") \
                    + (f' text-decoration="{est[2]}"' if est[2] else "")
                if t.startswith(" "):   # o espaço antes do trecho fica fora dele (sem sublinhado)
                    corpo, t = corpo + " ", t[1:]
                corpo += f"<tspan{at}>{ui.escape(t)}</tspan>"
        out.append(f'<tspan x="{col.x}" y="{round(col.y + tam + i * tam * lh, 1)}">{corpo}</tspan>')
    col.p.append(f'<text id="{nome}" font-family="{ui.FONTE}" font-size="{tam}" font-weight="{base[0]}" fill="{base[1]}" '
                 f'xml:space="preserve">{"".join(out)}</text>')
    col.y += tam * lh * (len(linhas) - 1) + tam * 1.25


def email_convite(w):
    """Convite do beta. Espelha o e-mail real: api/src/main/resources/templates/email/convite-beta.html e .txt,
    com assunto e botão do grupo do WhatsApp em EmailComposer.invite (o nome ainda vai vazio no envio)."""
    ui.reiniciar_ids()
    mob = w < 600
    pad = 24 if mob else 40
    cw = w - (0 if mob else 80)
    x0 = (w - cw) / 2
    col = Col(x0 + pad, 0, cw - 2 * pad, "e")
    p = []
    topo = 64
    link = "https://ouvira.app/entrar?convite=ABCD-EFGH-JKMN-PQRS"
    col.esp(36)
    col.p.append(ui.icone_app(col.x, col.y, 36, "email-logo-icone"))
    col.p.append(ui.txt(col.x + 46, col.y + 26, "Ouvira", 24, 800, C["texto"], ls=-0.5, id="email-logo-nome"))
    col.esp(36 + 28)
    col.p.append(ui.divisor(col.x, col.y, col.w, "email-linha-topo"))
    col.esp(32)
    col.p.append(ui.txt(col.x, col.y + 12, "CONVITE PARA O BETA FECHADO", 12, 700, C["primaria_escura"], ls=1.4, id="email-sobretitulo"))
    col.esp(26)
    col.titulo("Sua vez chegou.", 30 if not mob else 26, False)
    col.esp(4)
    col.texto("Você estava na lista de espera e agora tem uma vaga no beta da Ouvira. É grátis: a gente transcreve suas reuniões em português, separa quem falou e entrega resumo, decisões e tarefas.", 16, C["texto"], False)
    col.esp(16)
    i = col.id("codigo")
    col.p.append(ui.grupo(i, ui.retangulo(col.x, col.y, col.w, 88, 16, C["fundo"], C["borda"], 1.5, dash="6 5", id=i + "-fundo"),
                          ui.txt(col.x + 20, col.y + 30, "Seu código de convite", 13, 600, C["texto_sec"], id=i + "-rotulo"),
                          ui.txt(col.x + 20, col.y + 66, "ABCD-EFGH-JKMN-PQRS", 20 if mob else 28, 800, C["texto"], ls=1.5 if mob else 2, id=i + "-valor")))
    col.esp(88 + 24)
    bw = round(ui.larg_texto("Aceitar convite e entrar", 16, 700) + 60)
    col.p.append(ui.grupo("email-botao", ui.retangulo(col.x, col.y, bw, 52, 26, C["primaria"], id="email-botao-fundo"),
                          ui.txt(col.x + bw / 2, col.y + 32, "Aceitar convite e entrar", 16, 700, "#FFFFFF", "middle", id="email-botao-texto")))
    col.esp(52 + 20)
    texto_rico(col, [("Ou abra:", 400, C["texto_mudo"], None), (link, 400, C["primaria_escura"], "underline")], 13, "email-link")
    col.esp(8)
    col.texto("O convite vale até 16 de dezembro e é só seu: ele cria uma conta para este e-mail.", 14, C["texto_sec"], False)
    col.esp(20)
    col.texto("Fale direto com o Davi, que está criando a Ouvira: no grupo do beta no WhatsApp você tira dúvidas, conta o que achou e manda ideias.", 15, C["texto"], False)
    col.esp(10)
    gw = round(22 + 22 + 10 + ui.larg_texto("Entrar no grupo", 16, 700) + 28)
    gx = col.x + 22
    col.p.append(ui.grupo("email-grupo-botao", ui.retangulo(col.x, col.y, gw, 48, 24, C["primaria"], id="email-grupo-botao-fundo"),
                          ui.grupo("email-grupo-icone", ui.caminho(WHATSAPP_D, fill="#FFFFFF", id="email-grupo-icone-forma"),
                                   transform=f"translate({round(gx, 1)} {col.y + 13}) scale({22 / 24})"),
                          ui.txt(gx + 32, col.y + 30, "Entrar no grupo", 16, 700, "#FFFFFF", id="email-grupo-botao-texto")))
    col.esp(48 + 28)
    dados = ui.quebrar("O áudio fica guardado na sua conta por 7 dias e você pode apagar quando quiser. Transcrições e resumos ficam só no seu perfil, e nada é usado para treinar IA sem a sua permissão.", 14, col.w - 32)
    dh = round(16 + 21 + len(dados) * 21 + 16 - 4)
    col.p.append(ui.grupo("email-dados", ui.retangulo(col.x, col.y, col.w, dh, 16, C["neutro_bg"], C["borda"], 1.5, id="email-dados-fundo"),
                          ui.txt(col.x + 16, col.y + 16 + 14, "Seus dados, sob seu controle", 14, 700, C["texto_sec"], id="email-dados-titulo"),
                          ui.txt(col.x + 16, col.y + 16 + 14 + 21, "\n".join(dados), 14, 400, C["texto_sec"], lh=1.5, id="email-dados-texto")))
    col.esp(dh + 20)
    sec, nav = C["texto_sec"], C["texto"]
    texto_rico(col, [("Um aviso sobre o Google Agenda:", 700, nav, None),
                     ("ao conectar sua agenda, o Google pode mostrar \"O Google não verificou este app\". É porque a verificação do Ouvira no Google ainda está em andamento. Pode seguir com segurança: clique em", 400, sec, None),
                     ("Avançado", 700, sec, None), ("e depois em", 400, sec, None), ("Acessar ouvira.app.", 700, sec, None)], 14, "email-aviso-agenda")
    col.esp(28)
    col.p.append(ui.divisor(col.x, col.y, col.w, "email-linha-rodape"))
    col.esp(24)
    texto_rico(col, [("Você recebeu este e-mail porque entrou na lista de espera em ouvira.app. Não quer mais convites? Responda “sair”. Contato:", 400, sec, None),
                     ("ajuda@ouvira.app", 400, C["primaria_escura"], "underline")], 12, "email-rodape")
    col.esp(36)
    ch = col.y
    p.append(ui.txt(16 if mob else 40, 26, "Assunto: Seu convite para o beta da Ouvira chegou", 12, 600, C["texto_sec"], id="assunto"))
    p.append(ui.txt(16 if mob else 40, 46, "Pré-cabeçalho: Seu convite vale até 16 de dezembro.", 12, 400, C["texto_mudo"], id="pre-cabecalho"))
    p.append(ui.grupo("email", ui.retangulo(x0, 0, cw, ch, 0 if mob else 24, "#FFFFFF", C["borda"], 1 if not mob else 1.5, id="email-fundo"), *col.p, transform=f"translate(0 {topo})"))
    salvar(f"09-email-convite-{'b-390' if mob else 'a-680'}.svg", round(topo + ch + 40), p, w, C["neutro_bg"])


# ---------------------------------------------------------------- termos e privacidade
def tela_legal():
    for larg in (W, MW):
        ui.reiniciar_ids()
        mob = larg == MW
        mx = 16 if mob else (larg - 720) / 2
        tw = larg - 32 if mob else 720
        p = [ui.retangulo(0, 0, larg, 72, 0, "#FFFFFF", id="nav-fundo"), ui.divisor(0, 72, larg, "nav-divisor"),
             v2.simbolo(mx if mob else 60, 22, 28, C["primaria"], "nav-simbolo"),
             ui.txt((mx if mob else 60) + 36, 44, "Ouvira", 22, 800, C["texto"], ls=-0.6, id="nav-nome")]
        if not mob:
            p.append(ui.botao(larg - 60 - ui.botao_larg("Entrar na lista", "md"), 16, "Entrar na lista", "primario", "md", id="nav-cta"))
        y = 120 if mob else 150
        tam = 36 if mob else 52
        p.append(ui.txt(mx, y, "Política de privacidade", tam, 800, C["texto"], ls=-1.5, id="titulo-legal"))
        y += 30
        p.append(ui.txt(mx, y, "Última atualização: 17 de dezembro de 2026", 14, 400, C["texto_sec"], id="atualizado"))
        y += 44
        secs = [("Quem cuida dos seus dados", ["A Ouvira é operada por Davi Matos Marques Silva, pessoa física, em São José dos Campos/SP. Encarregado de dados (DPO): o próprio Davi, em ajuda@ouvira.app."]),
                ("Por quanto tempo o áudio fica guardado", ["7 dias no Grátis e 1 ano nos planos pagos. Você pode apagar quando quiser. Uso para treino de IA só com o seu aceite, desligado por padrão."]),
                ("Dados da sua agenda", ["Só leitura dos eventos para os quais você foi convidado, dentro do Uso Limitado do Google. Ao desconectar, apagamos o que lemos."]),
                ("Quem participa da reunião", ["Nas reuniões agendadas, quem participou recebe a transcrição por e-mail, sem o áudio, com link para descadastrar."]),
                ("Seus direitos (LGPD)", ["Acesso, exportação, correção e exclusão a qualquer momento, por ajuda@ouvira.app."])]
        for k, (t, linhas) in enumerate(secs):
            p.append(ui.txt(mx, y, t, 22 if mob else 26, 800, C["texto"], ls=-0.6, id=f"secao-{k + 1}-titulo"))
            y += 34
            for j, l in enumerate(linhas):
                ls = ui.quebrar(l, 17, tw)
                p.append(ui.txt(mx, y, "\n".join(ls), 17, 400, C["texto_sec"], lh=1.6, id=f"secao-{k + 1}-p{j}"))
                y += 17 * 1.6 * len(ls) + 8
            y += 22
        salvar(f"10-privacidade-{'b-390' if mob else 'a-1440'}.svg", max(MH if mob else H, round(y + 80)), p, larg)


if __name__ == "__main__":
    for f in os.listdir(AQUI):
        if f.endswith(".svg"):
            os.remove(os.path.join(AQUI, f))
    tela_entrar("01-convite-entrada", entrada)
    tela_entrar("02-convite-aceito", aceito)
    tela_entrar("03-convite-invalido", invalido)
    tela_entrar("04-convite-expirado", expirado, False)
    tela_entrar("05-convite-ja-usado", usado, False)
    tela_entrar("06-beta-fechado", beta_fechado, False)
    tela_entrar("06b-convite-outro-email", outro_email, False)
    for k in range(3):
        tela_onboarding(k)
    tela_feedback()
    tela_feedback_estados()
    email_convite(680)
    email_convite(MW)
    tela_legal()
