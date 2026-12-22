"""Gera os e-mails da Ouvira (SVG, 680 px). Rode: python3 -I docs/design/emails/gerador.py"""
import os, sys
_AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(_AQUI, "..", "componentes"))
import ui

C = ui.COR
W, CX, CW, PAD = 680, 40, 600, 40   # moldura, cartão x, largura do cartão, margem interna
TW = CW - 2 * PAD                   # 520 de texto
X0 = CX + PAD


class Email:
    def __init__(self, arq, assunto, pre):
        self.arq, self.assunto, self.pre = arq, assunto, pre
        self.p = []
        self.y = 0
        ui.reiniciar_ids(1)

    def add(self, s): self.p.append(s)

    def par(self, texto, tam=16, peso=400, cor=None, gap=16, lh=1.55, larg=TW, x=X0, nome=None):
        linhas = ui.quebrar(texto, tam, larg, peso) if "\n" not in texto else texto.split("\n")
        self.add(ui.txt(x, self.y + tam, "\n".join(linhas), tam, peso, cor or C["texto"], lh=lh, id=nome))
        self.y += tam * lh * (len(linhas) - 1) + tam * 1.25 + gap
        return len(linhas)

    def botao(self, texto, nome, x=None):
        w = round(ui.larg_texto(texto, 16, 600) + 56)
        x = X0 if x is None else x
        self.add(ui.grupo(nome,
            ui.retangulo(x, self.y, w, 48, 12, C["primaria"], id=nome + "-fundo"),
            ui.txt(x + w / 2, self.y + 30, texto, 16, 600, "#FFFFFF", ancora="middle", id=nome + "-texto")))
        self.y += 48

    def titulo(self, t, nome="titulo"):
        self.par(t, 28, 800, gap=14, lh=1.25, nome=nome)

    def topo(self):
        self.y = 28
        self.add(ui.txt(CX, 30, f"Assunto: {self.assunto}", 12, 600, C["texto_sec"], id="assunto"))
        self.add(ui.txt(CX, 50, f"Pré-cabeçalho: {self.pre}", 12, 400, C["texto_mudo"], id="pre-cabecalho"))
        self.cy = 68
        self.y = self.cy + 36
        self.add(ui.icone_app(X0, self.y, 40, "logo-icone"))
        self.add(ui.txt(X0 + 50, self.y + 27, "Ouvira", 22, 800, C["texto"], id="logo-nome"))
        self.y += 40 + 28
        self.add(ui.retangulo(X0, self.y, TW, 1, 0, C["borda"], id="linha-topo"))
        self.y += 32

    def rodape(self, motivo):
        self.y += 16
        self.add(ui.retangulo(X0, self.y, TW, 1, 0, C["borda"], id="linha-rodape"))
        self.y += 24
        self.par(motivo, 12, 400, C["texto_sec"], gap=8, lh=1.5, nome="rodape-motivo")
        self.add(ui.txt(X0, self.y + 12, "Cancelar inscrição", 12, 500, C["primaria_escura"], deco="underline", id="rodape-descadastro"))
        self.add(ui.txt(X0 + TW, self.y + 12, "Feito no Brasil 🇧🇷", 12, 500, C["texto_mudo"], ancora="end", id="rodape-brasil"))
        self.y += 12 + 36

    def salvar(self):
        h_cartao = self.y - self.cy
        alt = self.y + 40
        corpo = "".join(self.p)
        fundo = ui.retangulo(0, 0, W, alt, 0, C["fundo"], id="fundo-pagina")
        cartao = ui.retangulo(CX, self.cy, CW, h_cartao, 16, "#FFFFFF", C["borda"], 1, id="cartao")
        svg = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{alt}" viewBox="0 0 {W} {alt}">'
               f'<defs>{ui.defs()}</defs>{fundo}{cartao}{corpo}</svg>')
        with open(os.path.join(_AQUI, self.arq), "w", encoding="utf-8") as f:
            f.write(svg)
        return alt


def caixa(e, h, fill, nome, borda=None):
    e.add(ui.retangulo(X0, e.y, TW, h, 12, fill, borda, 1, id=nome))


def lista_itens(e, nome, rotulo, itens, fill, cor_rot):
    """Bloco com rótulo e linhas: itens = [(texto, meta|None)]"""
    linhas = [(ui.quebrar(t, 15, TW - 56), m) for t, m in itens]
    h = 20 + 18 + 14 + sum(len(l) * 22 + (20 if m else 0) + 12 for l, m in linhas) - 12 + 20
    caixa(e, h, fill, nome)
    y = e.y + 20
    e.add(ui.txt(X0 + 20, y + 12, rotulo.upper(), 12, 700, cor_rot, ls=1, id=nome + "-rotulo"))
    y += 18 + 14
    for i, (l, m) in enumerate(linhas):
        e.add(ui.circulo(X0 + 26, y + 9, 4, cor_rot, id=f"{nome}-marcador-{i+1}"))
        e.add(ui.txt(X0 + 42, y + 14, "\n".join(l), 15, 500, C["texto"], lh=22 / 15, id=f"{nome}-item-{i+1}"))
        y += len(l) * 22
        if m:
            e.add(ui.txt(X0 + 42, y + 12, m, 13, 400, C["texto_sec"], id=f"{nome}-meta-{i+1}"))
            y += 20
        y += 12
    e.y += h


def passos(e, lista):
    for i, (t, d) in enumerate(lista, 1):
        e.add(ui.circulo(X0 + 16, e.y + 16, 16, C["primaria_suave"], C["primaria_borda"], 1, id=f"passo-{i}-bolinha"))
        e.add(ui.txt(X0 + 16, e.y + 21, str(i), 14, 700, C["primaria_escura"], ancora="middle", id=f"passo-{i}-numero"))
        e.add(ui.txt(X0 + 44, e.y + 14, t, 15, 700, id=f"passo-{i}-titulo"))
        e.add(ui.txt(X0 + 44, e.y + 36, d, 14, 400, C["texto_sec"], id=f"passo-{i}-texto"))
        e.y += 60


out = []

# 01 ------------------------------------------------------------
e = Email("01-confirmar-lista.svg", "Sua vaga na lista de espera da Ouvira está garantida",
          "Confirme o e-mail para ganhar seu link de indicação e subir na fila.")
e.topo()
e.titulo("Sua vaga está garantida.")
e.par("Oi! Você pediu para entrar na lista de espera da Ouvira, o app que transcreve suas reuniões em português, separa quem falou o quê e resume tudo com decisões e tarefas.")
e.par("Quer subir na fila? Confirme seu e-mail para ganhar seu link de indicação. Cada amigo que entrar por ele e confirmar coloca você mais perto do convite.", gap=24)
e.botao("Confirmar e ganhar meu link", "botao-confirmar")
e.y += 24
caixa(e, 72, C["primaria_suave"], "caixa-depois", C["primaria_borda"])
e.add(ui.txt(X0 + 20, e.y + 28, "O que acontece depois", 14, 700, C["primaria_escura"], id="depois-titulo"))
e.add(ui.txt(X0 + 20, e.y + 50, "\n".join(ui.quebrar("Você já está na fila, mesmo sem confirmar. A gente avisa por e-mail quando sua vaga abrir. Sem spam.", 14, TW - 40)), 14, 400, C["texto"], id="depois-texto"))
e.y += 72 + 20
e.par("Se o botão não funcionar, copie este endereço no navegador:", 13, 400, C["texto_sec"], gap=4)
e.par("ouvira.app/confirmar/a1b2c3d4e5f6", 13, 500, C["primaria_escura"], gap=8)
e.rodape("Você recebeu este e-mail porque alguém usou este endereço para entrar na lista de espera da Ouvira. Não foi você? Escreva para o nosso contato e tiramos este endereço da lista.")
out.append((e.arq, e.salvar()))

# 02 ------------------------------------------------------------
e = Email("02-vaga-aberta.svg", "Sua vaga abriu! 🎉 Entre na Ouvira",
          "Seu acesso ao beta está liberado. Veja como começar em 3 passos.")
e.topo()
topo_y = e.y
e.add(ui.ilustracao(X0 + TW - 118, topo_y - 4, 118, 173, "ilustracao-marca"))
e.par("Sua vaga abriu! 🎉", 28, 800, gap=14, lh=1.25, larg=340, nome="titulo")
e.par("Chegou a sua vez. Você já pode usar a Ouvira e transformar suas reuniões em texto, resumo e tarefas.", larg=340, gap=0)
e.y = max(e.y, topo_y - 4 + 173) + 24
e.botao("Entrar na Ouvira", "botao-entrar")
e.y += 36
e.add(ui.txt(X0, e.y + 12, "COMO COMEÇAR", 12, 700, C["primaria_escura"], ls=1, id="passos-rotulo"))
e.y += 30
passos(e, [("Grave com a extensão", "No Chrome, grave a reunião. Ao parar, ela chega aqui sozinha."),
           ("Espere alguns minutos", "A Ouvira transcreve e separa quem falou. Pode fechar a aba."),
           ("Leia o resumo", "Veja decisões, tarefas e pergunte o que quiser sobre a reunião.")])
e.y += 4
e.par("Esta vaga é só sua e vale por 7 dias. O áudio fica guardado na sua conta por 1 ano.", 13, 400, C["texto_sec"], gap=8)
e.rodape("Você recebeu este e-mail porque está na lista de espera da Ouvira. Agora que sua vaga abriu, não enviaremos mais convites para este endereço.")
out.append((e.arq, e.salvar()))

# 03 ------------------------------------------------------------
e = Email("03-reuniao-pronta.svg", "Sua reunião está pronta",
          "2 decisões e 2 tarefas de “Planejamento do trimestre”.")
e.topo()
e.titulo("Sua reunião está pronta")
e.par("Planejamento do trimestre", 18, 700, C["primaria_escura"], gap=4, nome="reuniao-titulo")
e.par("27 de novembro de 2026 · 48 min · 4 falantes", 13, 400, C["texto_sec"], gap=20, nome="reuniao-meta")
e.add(ui.txt(X0, e.y + 12, "RESUMO", 12, 700, C["texto_sec"], ls=1, id="resumo-rotulo"))
e.y += 24
e.par("O time revisou as metas do trimestre e concordou em priorizar o novo onboarding. O orçamento de marketing fica para a próxima revisão, e o lançamento foi adiado para 15 de fevereiro.", 15, gap=24)
lista_itens(e, "decisoes", "Decisões", [
    ("Priorizar o novo onboarding no primeiro mês.", None),
    ("Adiar o lançamento para 15 de fevereiro.", None)], C["primaria_suave"], C["primaria_escura"])
e.y += 12
lista_itens(e, "tarefas", "Tarefas", [
    ("Revisar o fluxo de cadastro", "Marina · até 4 de dezembro"),
    ("Enviar a proposta de orçamento", "Carlos · até 10 de dezembro")], C["neutro_bg"], C["texto_sec"])
e.y += 28
e.botao("Ver reunião completa", "botao-ver")
e.y += 20
e.add(ui.icone("cadeado", X0, e.y + 1, 16, C["sucesso"], id="nota-icone"))
e.add(ui.txt(X0 + 24, e.y + 14, "O áudio segue guardado na sua conta por 1 ano. Você pode apagar quando quiser.", 13, 500, C["texto_sec"], id="nota-audio"))
e.y += 20
e.rodape("Você recebeu este e-mail porque pediu uma transcrição na Ouvira. Para parar de receber avisos de reuniões, desative-os nas configurações.")
out.append((e.arq, e.salvar()))

# 04 ------------------------------------------------------------
e = Email("04-falha.svg", "Não conseguimos processar sua reunião",
          "Deu um problema com o áudio de “Planejamento do trimestre”. Dá para tentar de novo.")
e.topo()
e.titulo("Não conseguimos processar sua reunião")
e.par("Planejamento do trimestre · enviado hoje às 14:32", 13, 400, C["texto_sec"], gap=20)
e.par("Isso acontece de vez em quando, e a culpa não é sua. Seus dados estão seguros e nada foi cobrado.")
caixa(e, 78, C["aviso_bg"], "caixa-motivo")
e.add(ui.txt(X0 + 20, e.y + 28, "Motivo provável", 14, 700, C["aviso"], id="motivo-titulo"))
e.add(ui.txt(X0 + 20, e.y + 50, "\n".join(ui.quebrar("O arquivo parece estar cortado ou o serviço de transcrição ficou fora do ar por um instante.", 14, TW - 60)), 14, 400, C["texto"], id="motivo-texto"))
e.y += 78 + 28
e.botao("Tentar de novo", "botao-tentar")
e.y += 28
e.add(ui.icone("relogio", X0, e.y + 1, 16, C["aviso"], id="aviso-icone"))
e.add(ui.txt(X0 + 24, e.y + 14, "\n".join(ui.quebrar("Seu áudio continua guardado na sua conta. É só reprocessar.", 13, TW - 24, 500)), 13, 500, C["texto_sec"], id="aviso-apagar"))
e.y += 36
e.par("Se o erro se repetir, responda este e-mail que a gente ajuda.", 13, 400, C["texto_sec"], gap=12)
e.rodape("Você recebeu este e-mail porque uma reunião sua não pôde ser processada na Ouvira.")
out.append((e.arq, e.salvar()))

# 05 ------------------------------------------------------------
e = Email("05-fila.svg", "Sua reunião está na fila",
          "A cota de hoje acabou. Processamos amanhã cedo, sem você fazer nada.")
e.topo()
e.titulo("Sua reunião está na fila")
e.par("Planejamento do trimestre · enviado hoje às 17:50", 13, 400, C["texto_sec"], gap=20)
e.par("Recebemos o áudio direitinho. Como a Ouvira é gratuita, usamos uma cota diária de transcrição compartilhada, e ela acabou por hoje.")
caixa(e, 76, C["info_bg"], "caixa-previsao")
e.add(ui.txt(X0 + 20, e.y + 28, "Previsão", 14, 700, C["info"], id="previsao-rotulo"))
e.add(ui.txt(X0 + 20, e.y + 54, "Amanhã cedo", 20, 800, C["texto"], id="previsao-valor"))
e.y += 76 + 24
e.par("Você não precisa fazer nada. Quando ficar pronta, mandamos outro e-mail com o resumo.", gap=24)
e.botao("Ver status da fila", "botao-status")
e.y += 24
e.add(ui.icone("cadeado", X0, e.y + 1, 16, C["sucesso"], id="nota-icone"))
e.add(ui.txt(X0 + 24, e.y + 14, "Áudio guardado por 1 ano · você pode apagar quando quiser.", 13, 500, C["texto_sec"], id="nota-audio"))
e.y += 20
e.rodape("Você recebeu este e-mail porque enviou uma reunião para a Ouvira.")
out.append((e.arq, e.salvar()))

# 06 ------------------------------------------------------------
# Transcrição para quem participou de uma reunião agendada (#317). Vai para quem não tem conta: tem chamada
# para a lista de espera e descadastro com um clique.
e = Email("06-transcricao-participante.svg", "Transcrição pronta: Planejamento do Projeto X",
          "Leia quem falou o quê em Planejamento do Projeto X.")
e.topo()
e.add(ui.txt(X0, e.y + 12, "TRANSCRIÇÃO PRONTA", 12, 700, C["primaria_escura"], ls=1.4, id="etiqueta"))
e.y += 12 + 14
e.titulo("Planejamento do Projeto X")
e.par("Você participou desta reunião em 1 de dezembro, e ela foi gravada com a Ouvira. A transcrição completa, com quem falou o quê, já está pronta para você ler.", gap=24)
e.botao("Ler a transcrição", "botao-transcricao")
e.y += 20
e.par("Ou abra: ouvira.app/t/#k3Jd9...", 13, 500, C["primaria_escura"], gap=24)
ch = 150
caixa(e, ch, C["texto"], "chamada-fundo")
e.add(ui.txt(X0 + 24, e.y + 38, "Quer isso nas suas reuniões?", 18, 800, "#FFFFFF", id="chamada-titulo"))
e.add(ui.txt(X0 + 24, e.y + 64, "\n".join(ui.quebrar("A Ouvira transcreve em português, separa quem falou e entrega resumo, decisões e tarefas.", 14, TW - 48)), 14, 400, C["ceu"] if "ceu" in C else "#CFE0F2", lh=1.5, id="chamada-texto"))
bt = "Entrar na lista de espera"
bw = round(ui.larg_texto(bt, 14, 700) + 44)
e.add(ui.grupo("chamada-botao",
    ui.retangulo(X0 + 24, e.y + ch - 24 - 40, bw, 40, 20, "#FFFFFF", id="chamada-botao-fundo"),
    ui.txt(X0 + 24 + bw / 2, e.y + ch - 24 - 14, bt, 14, 700, C["texto"], ancora="middle", id="chamada-botao-texto")))
e.y += ch + 12
e.rodape("Você recebeu este e-mail porque participou desta reunião. Não quer mais receber transcrições de reuniões? Use o link abaixo, com um clique.")
out.append((e.arq, e.salvar()))

# 07 ------------------------------------------------------------
# Código de login (modelo real: api/src/main/resources/templates/email/codigo-login.html; assunto em
# EmailComposer.loginCode). O código fica num texto só, para copiar inteiro com um toque.
e = Email("07-codigo-login.svg", "Seu código de acesso à Ouvira: 482913",
          "Seu código é 482913. Ele vale por 10 minutos.")
e.topo()
e.titulo("Seu código de acesso")
e.par("Use este código para entrar na Ouvira:", gap=24)
e.add(ui.retangulo(X0, e.y, TW, 86, 16, C["fundo"], C["borda"], 1.5, id="caixa-codigo"))
e.add(ui.txt(X0 + TW / 2, e.y + 24 + 38 * 0.8, "482913", 38, 700, C["texto"], ancora="middle", ls=10, id="codigo"))
e.y += 86 + 20
e.par("Ele vale por 10 minutos e só pode ser usado uma vez. Na tela de entrar, você pode colar o código inteiro de uma vez.", 14, 400, C["texto_sec"], gap=24, lh=1.5, nome="validade")
linhas = ui.quebrar("Não foi você? É só ignorar este e-mail. Sem o código, ninguém entra na sua conta.", 13, TW - 32)
h = 28 + len(linhas) * 20
e.add(ui.retangulo(X0, e.y, TW, h, 16, C["neutro_bg"], id="caixa-nao-foi"))
e.add(ui.txt(X0 + 16, e.y + 14 + 14, "\n".join(linhas), 13, 400, C["texto_sec"], lh=20 / 13, id="nao-foi-texto"))
e.y += h + 28
e.add(ui.retangulo(X0, e.y, TW, 1, 0, C["borda"], id="linha-rodape"))
e.y += 24
e.add(ui.txt(X0, e.y + 12, "Não passe este código para ninguém: a equipe da Ouvira nunca pede códigos.", 12, 400, C["texto_sec"], id="rodape-aviso"))
e.y += 18
e.add(ui.txt(X0, e.y + 12, "Contato:", 12, 400, C["texto_sec"], id="rodape-contato-rotulo"))
e.add(ui.txt(X0 + ui.larg_texto("Contato: ", 12, 400) + 2, e.y + 12, "ajuda@ouvira.app", 12, 400, C["primaria_escura"], deco="underline", id="rodape-contato"))
e.y += 12 * 1.25 + 36
out.append((e.arq, e.salvar()))

for a, h in out:
    print(a, W, h)
