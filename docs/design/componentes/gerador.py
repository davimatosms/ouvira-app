"""Gera o quadro "03 · Componentes" da Ouvira (1440 px de largura).

Uso: python3 -I docs/design/componentes/gerador.py
Saída: docs/design/componentes/componentes.svg
"""
import os
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, AQUI)
import ui  # noqa: E402

C = ui.COR
W = 1440
L = 80
LARG = 1280
out = []
add = out.append


def rotulo(x, y, s, id=None):
    add(ui.txt(x, y, s, 13, 700, C["primaria_escura"], ls=1.2, id=id))


def secao_inicio(id, num, titulo, subtitulo, y):
    add(f'<g id="{id}">')
    add(ui.txt(L, y + 14, f"{num}", 13, 700, C["primaria"], ls=1.5, id=id + "-numero"))
    add(ui.txt(L, y + 48, titulo, 30, 800, C["texto"], ls=-0.8, id=id + "-titulo"))
    add(ui.txt(L, y + 76, subtitulo, 15, 400, C["texto_sec"], id=id + "-subtitulo"))
    add(ui.divisor(L, y + 96, LARG, id + "-divisor"))
    return y + 128


def secao_fim():
    add("</g>")


# ------------------------------------------------------------ cabeçalho
add(ui.retangulo(0, 0, W, 99999, 0, C["fundo"], id="fundo-pagina"))  # altura ajustada no fim
add('<g id="cabecalho">')
add(ui.icone_app(L, 64, 72, "cabecalho-logo"))
add(ui.txt(L + 96, 112, "Ouvira · Componentes", 48, 800, C["texto"], ls=-1.5, id="cabecalho-titulo"))
add(ui.txt(L + 96, 148, "Biblioteca de UI: tokens, botões, campos, listas, transcrição, feedback e estados vazios. Código: docs/design/componentes/ui.py", 16, 400, C["texto_sec"], id="cabecalho-subtitulo"))
add("</g>")

# ------------------------------------------------------------ 1. tokens
y = secao_inicio("secao-tokens", "01", "Tokens", "Cores, falantes, tipografia, raios, sombras e espaçamento. Fonte da verdade: docs/ouvira.md, seção 7.", 220)
rotulo(L, y, "CORES BASE", "tokens-cores-rotulo")
base = [("Primária", "primaria"), ("Primária escura", "primaria_escura"), ("Fundo", "fundo"), ("Superfície", "superficie"),
        ("Texto", "texto"), ("Texto secundário", "texto_sec"), ("Borda", "borda"), ("Primária suave", "primaria_suave")]
for i, (nome, k) in enumerate(base):
    cx = L + i * 160
    add(ui.retangulo(cx, y + 20, 132, 72, 16, C[k], C["borda"], 1.5, id=f"tokens-cor-{k}"))
    add(ui.txt(cx, y + 116, nome, 14, 600, id=f"tokens-cor-{k}-nome"))
    add(ui.txt(cx, y + 136, C[k], 13, 400, C["texto_sec"], id=f"tokens-cor-{k}-hex"))
y += 176
rotulo(L, y, "CORES DE ESTADO", "tokens-estado-rotulo")
estados = [("Sucesso", "sucesso"), ("Sucesso fundo", "sucesso_bg"), ("Erro", "erro"), ("Erro fundo", "erro_bg"),
           ("Aviso", "aviso"), ("Aviso fundo", "aviso_bg"), ("Info", "info"), ("Info fundo", "info_bg")]
for i, (nome, k) in enumerate(estados):
    cx = L + i * 160
    add(ui.retangulo(cx, y + 20, 132, 56, 16, C[k], C["borda"], 1.5, id=f"tokens-estado-{k}"))
    add(ui.txt(cx, y + 100, nome, 14, 600, id=f"tokens-estado-{k}-nome"))
    add(ui.txt(cx, y + 120, C[k], 13, 400, C["texto_sec"], id=f"tokens-estado-{k}-hex"))
y += 168

rotulo(L, y, "CORES DOS FALANTES", "tokens-falantes-rotulo")
for i in range(6):
    cx = L + i * 126
    add(ui.avatar(cx, y + 20, 48, f"F{i + 1}", i, f"tokens-falante-avatar-{i + 1}"))
    add(ui.falante(cx, y + 84, f"Falante {i + 1}", i, editavel=False, id=f"tokens-falante-{i + 1}"))
    add(ui.txt(cx, y + 138, ui.FALANTES[i], 13, 400, C["texto_sec"], id=f"tokens-falante-{i + 1}-hex"))
rotulo(900, y, "RAIOS", "tokens-raios-rotulo")
for i, (k, v) in enumerate(list(ui.RAIO.items())[:6]):
    cx = 900 + i * 76
    add(ui.retangulo(cx, y + 20, 60, 60, v, C["primaria_suave"], C["primaria_borda"], 1.5, id=f"tokens-raio-{k}"))
    add(ui.txt(cx + 30, y + 104, k, 13, 600, ancora="middle", id=f"tokens-raio-{k}-nome"))
    add(ui.txt(cx + 30, y + 122, f"{v} px", 12, 400, C["texto_sec"], ancora="middle", id=f"tokens-raio-{k}-valor"))
y += 192

# tipografia
rotulo(L, y, "TIPOGRAFIA (INTER)", "tokens-tipografia-rotulo")
add(ui.card(L, y + 20, 700, 440, 24, "p", id="tokens-tipografia-card"))
ty = y + 20 + 84
amostras = [("display", "Ouvira ouve", 90), ("h1", "Resumo da reunião", 64), ("h2", "Decisões e tarefas", 50),
            ("h3", "Transcrição por falante", 42), ("h4", "Reunião de produto", 40), ("corpo", "Decidimos lançar o beta na sexta-feira.", 36),
            ("pequeno", "Hoje, 14:30 · 42 min · 4 falantes", 32), ("micro", "00:12:40", 20)]
for nome, s, dy in amostras:
    tam, peso = ui.FONTE_TAM[nome]
    add(ui.txt(L + 28, ty, s, tam, peso, C["texto"], ls=-1.5 if tam >= 40 else (-0.4 if tam >= 22 else 0), id=f"tokens-tipo-{nome}"))
    add(ui.txt(L + 700 - 28, ty, f"{nome} · {tam}/{peso}", 13, 500, C["texto_mudo"], "end", id=f"tokens-tipo-{nome}-spec"))
    ty += dy - (0 if nome != "display" else 18)
# sombras
rotulo(840, y, "SOMBRAS", "tokens-sombras-rotulo")
for i, (k, (dy, op, f)) in enumerate(ui.SOMBRAS.items()):
    cx = 840 + i * 180
    add(ui.card(cx, y + 28, 150, 96, 20, k, id=f"tokens-sombra-{k}"))
    add(ui.txt(cx + 75, y + 82, {"p": "Pequena", "m": "Média", "g": "Grande"}[k], 14, 700, ancora="middle", id=f"tokens-sombra-{k}-nome"))
    add(ui.txt(cx + 75, y + 102, f"y {dy} · {int(op * 100)}%", 12, 400, C["texto_sec"], "middle", id=f"tokens-sombra-{k}-valor"))
rotulo(840, y + 190, "ESPAÇAMENTO (BASE 4)", "tokens-espaco-rotulo")
for i, (k, v) in enumerate(ui.ESPACO.items()):
    ry = y + 214 + i * 30
    add(ui.txt(840, ry + 15, f"espaço {k}", 13, 500, C["texto_sec"], id=f"tokens-espaco-{k}-nome"))
    add(ui.retangulo(940, ry, v, 20, 4, C["primaria"], op=0.85, id=f"tokens-espaco-{k}"))
    add(ui.txt(940 + v + 12, ry + 15, f"{v} px", 13, 600, id=f"tokens-espaco-{k}-valor"))
y += 20 + 440 + 60
secao_fim()

# ------------------------------------------------------------ 2. botões
y = secao_inicio("secao-botoes", "02", "Botões", "Pílulas azul vivo no primário (paleta D). Variantes por estado e três tamanhos.", y + 40)
cols = [("Normal", "normal"), ("Hover", "hover"), ("Foco", "foco"), ("Desabilitado", "desabilitado")]
for j, (nome, _) in enumerate(cols):
    add(ui.txt(L + 200 + j * 270, y, nome.upper(), 13, 700, C["texto_sec"], ls=1.2, id=f"botoes-coluna-{j + 1}"))
vars_ = [("Primário", "primario", "Gravar reunião"), ("Secundário", "secundario", "Compartilhar"), ("Fantasma", "fantasma", "Cancelar"), ("Perigo", "perigo", "Excluir reunião")]
for i, (nome, v, t) in enumerate(vars_):
    ry = y + 24 + i * 72
    add(ui.txt(L, ry + 26, nome, 15, 600, id=f"botoes-linha-{v}"))
    for j, (_, est) in enumerate(cols):
        add(ui.botao(L + 200 + j * 270, ry, t, v, "md", None, est, id=f"botao-{v}-{est}"))
y += 24 + 4 * 72 + 16
add(ui.txt(L, y + 26, "Tamanhos", 15, 600, id="botoes-linha-tamanhos"))
cx = L + 200
for tam, nome in (("sm", "Pequeno"), ("md", "Médio"), ("lg", "Grande")):
    t = f"Botão {nome.lower()}"
    add(ui.botao(cx, y + (48 - ui.ALTURA["botao_" + tam]) / 2, t, "primario", tam, None, id=f"botao-tamanho-{tam}"))
    cx += ui.botao_larg(t, tam) + 24
y += 72
add(ui.txt(L, y + 26, "Com ícone", 15, 600, id="botoes-linha-icones"))
cx = L + 200
for t, v, ic in (("Gravar reunião", "primario", "microfone"), ("Compartilhar", "secundario", "compartilhar"), ("Renomear", "fantasma", "lapis"), ("Excluir", "perigo", "lixeira"), ("Importar arquivo", "secundario", "upload")):
    add(ui.botao(cx, y, t, v, "md", ic, id=f"botao-icone-{ic}"))
    cx += ui.botao_larg(t, "md", ic) + 20
y += 56
add(ui.txt(L, y + 26, "Só ícone", 15, 600, id="botoes-linha-so-icone"))
cx = L + 200
for ic in ("mais", "lapis", "lixeira", "busca", "engrenagem", "menu"):
    add(ui.botao_icone(cx, y, ic, "secundario", id=f"botao-so-icone-{ic}"))
    cx += 52
add(ui.botao_icone(cx + 8, y, "mais", "primario", id="botao-so-icone-primario"))
y += 40
y += 64
secao_fim()

# ------------------------------------------------------------ 3. campos
y = secao_inicio("secao-campos", "03", "Campos", "Rótulo acima, caixa de 44 px com raio 12, foco com anel azul e erro com mensagem.", y)
cw = 400
c2, c3 = L + 440, L + 880
add(ui.campo(L, y, cw, "Nome da reunião", "Ex.: Planejamento do trimestre", id="campo-normal"))
add(ui.campo(c2, y, cw, "Nome da reunião", "Ex.: Planejamento do trimestre", "foco", valor="Reunião de plan", id="campo-foco"))
add(ui.campo(c3, y, cw, "E-mail", "voce@empresa.com", "erro", valor="davi@empresa", mensagem="Informe um e-mail válido.", id="campo-erro"))
y += 112
add(ui.campo(L, y, cw, "Participantes", "Quem estava na reunião?", valor="Davi, Marina e Rafael", mensagem="Separe os nomes por vírgula.", id="campo-preenchido"))
add(ui.campo(c2, y, cw, "Senha", "Digite sua senha", valor="••••••••", icone="cadeado", id="campo-icone"))
add(ui.campo(c3, y, cw, "Responsável", "Escolha alguém", "desabilitado", id="campo-desabilitado"))
y += 112
add(ui.txt(L, y + 14, "BUSCA", 13, 700, C["primaria_escura"], ls=1.2, id="campos-busca-rotulo"))
add(ui.busca(L, y + 28, cw, "Buscar reuniões", id="busca-normal"))
add(ui.busca(c2, y + 28, cw, valor="decisão sobre o preço", estado="foco", id="busca-foco"))
y += 108
secao_fim()

# ------------------------------------------------------------ 4. seleção
y = secao_inicio("secao-selecao", "04", "Seleção", "Checkbox, rádio, interruptor, dropdown e abas.", y + 20)
rotulo(L, y, "CHECKBOX", "selecao-checkbox-rotulo")
for i, (t, m, d) in enumerate((("Desmarcado", False, False), ("Marcado", True, False), ("Indeterminado", "indeterminado", False),
                                ("Desabilitado", False, True), ("Desabilitado marcado", True, True))):
    add(ui.checkbox(L, y + 24 + i * 38, t, m, d, id=f"checkbox-{i + 1}"))
rotulo(L + 280, y, "RÁDIO", "selecao-radio-rotulo")
for i, (t, m, d) in enumerate((("Só o resumo", True, False), ("Resumo e transcrição", False, False), ("Desabilitado", False, True))):
    add(ui.radio(L + 280, y + 24 + i * 38, t, m, d, id=f"radio-{i + 1}"))
rotulo(L + 560, y, "INTERRUPTOR", "selecao-toggle-rotulo")
for i, (t, m, d) in enumerate((("Link público ativo", True, False), ("Permitir ver a transcrição", False, False),
                                ("Aviso por e-mail", True, True), ("Desabilitado", False, True))):
    add(ui.toggle(L + 560, y + 24 + i * 38, m, t, d, id=f"toggle-{i + 1}"))
rotulo(L + 880, y, "DROPDOWN", "selecao-dropdown-rotulo")
add(ui.dropdown(L + 880, y + 14, 400, "Idioma da reunião", "Português (Brasil)", id="dropdown-fechado"))
add(ui.dropdown(L + 880, y + 106, 400, "Idioma da reunião", "Português (Brasil)", True,
                ("Português (Brasil)", "Inglês", "Espanhol"), 0, id="dropdown-aberto"))
y += 24 + 4 * 38 + 64
rotulo(L, y, "ABAS", "selecao-abas-rotulo")
add(ui.tabs(L, y + 20, ["Resumo", "Transcrição", ("Tarefas", 4), ("Decisões", 2)], 2, "sublinhado", 660, id="tabs-sublinhado"))
add(ui.tabs(L, y + 86, ["Todas", ("Prontas", 6), ("Processando", 1)], 0, "segmentado", id="tabs-segmentado"))
y += 190
secao_fim()

# ------------------------------------------------------------ 5. cards e listas
y = secao_inicio("secao-cards-listas", "05", "Cards e listas", "Menu lateral, barra de topo, linhas de reunião, tarefas, decisões, avatares e chips.", y + 20)
FH = 540
add(ui.retangulo(L, y, LARG, FH, 0, C["fundo"], C["borda"], 1.5, id="app-quadro"))
add(ui.menu_lateral(L, y, 272, FH, ativo=0, id="menu-lateral"))
add(ui.barra_topo(L + 273, y, LARG - 273, "Minhas reuniões", "Buscar nas reuniões", "Nova reunião", "DM", id="barra-topo"))
lx, lw = L + 273 + 32, LARG - 273 - 64
cx = lx
for i, (t, s) in enumerate((("Todas", True), ("Prontas", False), ("Processando", False), ("Com erro", False))):
    add(ui.chip(cx, y + 88, t, s, id=f"filtro-{i + 1}"))
    cx += ui.chip_larg(t) + 10
lista = [("Planejamento do trimestre", "Hoje, 14:30 · 42 min · 4 falantes", "pronta", (0, 1, 2, 3), False),
         ("Retrospectiva da sprint 12", "Hoje, 10:00 · 28 min · 3 falantes", "processando", (0, 1, 2), True),
         ("Alinhamento com o cliente", "Ontem, 16:15 · 55 min · 2 falantes", "fila", (0, 1), False),
         ("Reunião semanal do time", "Ontem, 09:00 · 31 min · 5 falantes", "erro", (0, 1, 2, 3, 4), False)]
for i, (t, m, s, f, h) in enumerate(lista):
    add(ui.item_reuniao(lx, y + 142 + i * 92, lw, t, m, s, f, h, id=f"item-reuniao-{i + 1}"))
y += FH + 56

rotulo(L, y, "ITENS DE TAREFA", "listas-tarefas-rotulo")
tarefas = [("Enviar proposta revisada ao cliente", "MR", "Sex, 29/11", False, 1), ("Atualizar o roteiro de onboarding", "RS", "Seg, 02/12", False, 2),
           ("Agendar a demo do beta", "DM", "Feito", True, 0)]
for i, (t, r, p_, f, ci) in enumerate(tarefas):
    add(ui.item_tarefa(L, y + 24 + i * 68, 620, t, r, p_, f, ci, id=f"item-tarefa-{i + 1}"))
rotulo(L + 660, y, "ITENS DE DECISÃO", "listas-decisoes-rotulo")
dec = ["Lançar o beta para 50 pessoas na sexta-feira, começando pela lista de espera.",
       "Manter o plano gratuito com limite de horas por mês até validar o custo."]
dy = y + 24
for i, t in enumerate(dec):
    add(ui.item_decisao(L + 660, dy, 620, t, ["12:40", "31:05"][i], id=f"item-decisao-{i + 1}"))
    dy += ui.decisao_h(620, t) + 12
y += 24 + 3 * 68 + 28

rotulo(L, y, "AVATARES", "listas-avatares-rotulo")
for i in range(7):
    add(ui.avatar(L + i * 52, y + 24, 40, ["DM", "MR", "RS", "AL", "JP", "CB", "TV"][i], i, f"avatar-{i + 1}"))
add(ui.avatar(L, y + 80, 24, "DM", 0, "avatar-24"))
add(ui.avatar(L + 40, y + 80, 32, "MR", 1, "avatar-32"))
add(ui.avatar(L + 88, y + 80, 56, "RS", 2, "avatar-56"))
add(ui.txt(L + 160, y + 114, "24 · 32 · 56 px", 13, 400, C["texto_sec"], id="avatares-nota"))
rotulo(L + 380, y, "CHIPS", "listas-chips-rotulo")
cx = L + 380
for i, (t, s, ic, r) in enumerate((("Selecionado", True, None, False), ("Padrão", False, None, False), ("Com ícone", False, "link", False), ("Removível", True, None, True))):
    add(ui.chip(cx, y + 24, t, s, ic, r, id=f"chip-{i + 1}"))
    cx += ui.chip_larg(t, ic, r) + 10
rotulo(L + 380, y + 76, "CARD", "listas-card-rotulo")
add(ui.card(L + 380, y + 100, 420, 120, 20, "p", id="card-exemplo"))
add(ui.txt(L + 408, y + 140, "Resumo da reunião", 18, 700, id="card-exemplo-titulo"))
add(ui.txt(L + 408, y + 166, "Card branco, borda #DCE4EE, raio 20 e sombra pequena.\nÉ a base de painéis, listas e blocos de conteúdo.", 14, 400, C["texto_sec"], lh=1.5, id="card-exemplo-texto"))
rotulo(L + 960, y, "ÍCONES", "listas-icones-rotulo")
for i, nome in enumerate(ui.ICONES):
    ix, iy = L + 960 + (i % 7) * 42, y + 24 + (i // 7) * 42
    add(ui.icone(nome, ix, iy, 24, C["texto"], 1.8, id=f"icone-galeria-{nome.replace('_', '-')}"))
y += 250
secao_fim()

# ------------------------------------------------------------ 6. transcrição
y = secao_inicio("secao-transcricao", "06", "Transcrição", "Turnos com falantes coloridos, falante renomeável e chat com citações.", y + 20)
turnos = [("Davi Matos", 0, "00:12", "Pessoal, vamos começar pelo plano do beta. A ideia é abrir para cinquenta pessoas na sexta-feira e acompanhar o uso de perto.", False),
          ("Marina Rocha", 1, "00:41", "Combinado. Eu só preciso que o fluxo de upload esteja estável, porque o primeiro contato vai ser enviando um áudio.", True),
          ("Rafael Souza", 2, "01:18", "Consigo fechar a correção do upload até quinta. Depois disso, faço o teste com reuniões longas.", False),
          ("Ana Lima", 3, "01:49", "Ótimo. Então a decisão é lançar na sexta, certo? Vou avisar a lista de espera na quinta à noite.", False)]
th = [ui.turno_h(744, t[3]) for t in turnos]
ch_ = 28 + sum(th) + 6 * len(turnos) + 20
add(ui.card(L, y, 800, ch_, 24, "p", id="transcricao-card"))
ty = y + 28
for i, (n, ci, tm, tx, d) in enumerate(turnos):
    add(ui.turno_transcricao(L + 28, ty, 744, n, ci, tm, tx, d, id=f"turno-{i + 1}"))
    ty += th[i] + 6
rx = L + 840
rotulo(rx, y, "FALANTE RENOMEÁVEL", "transcricao-renomear-rotulo")
add(ui.falante(rx, y + 20, "Falante 1", 0, "normal", id="falante-normal"))
add(ui.txt(rx + 150, y + 39, "padrão: lápis indica que dá para renomear", 13, 400, C["texto_sec"], id="falante-normal-nota"))
add(ui.falante(rx, y + 64, "Marina Rocha", 1, "hover", id="falante-hover"))
add(ui.txt(rx + 190, y + 83, "hover: contorno na cor do falante", 13, 400, C["texto_sec"], id="falante-hover-nota"))
add(ui.falante(rx, y + 108, "Rafael Sou", 2, "editando", id="falante-editando"))
add(ui.txt(rx + 190, y + 127, "editando: campo inline com cursor", 13, 400, C["texto_sec"], id="falante-editando-nota"))
rotulo(rx, y + 172, "PERGUNTAR (CHAT COM CITAÇÕES)", "transcricao-chat-rotulo")
q = "O que ficou decidido sobre o lançamento do beta?"
a = "Vocês decidiram lançar o beta na sexta-feira para 50 pessoas da lista de espera. A Ana avisa a lista na quinta à noite."
add(ui.bolha_chat(rx, y + 196, 440, q, "usuario", id="chat-usuario"))
add(ui.bolha_chat(rx, y + 196 + ui.bolha_chat_h(440, q) + 14, 440, a, "ouvira", ("Planejamento · 01:49", "Retro sprint 12 · 12:40"), id="chat-ouvira"))
y += 420 + 50
secao_fim()

# ------------------------------------------------------------ 7. status e progresso
y = secao_inicio("secao-status-progresso", "07", "Status e progresso", "Selos de status, barras de progresso e etapas do processamento.", y + 20)
rotulo(L, y, "STATUS", "status-rotulo")
cx = L
for i, t in enumerate(("fila", "processando", "pronta", "erro")):
    add(ui.status(cx, y + 24, t, id=f"status-{t}"))
    cx += ui.status_larg(t) + 16
rotulo(L, y + 88, "BARRAS DE PROGRESSO", "progresso-rotulo")
add(ui.barra_progresso(L, y + 112, 380, 0, "Na fila", id="progresso-0"))
add(ui.barra_progresso(L, y + 160, 380, 45, "Transcrevendo", id="progresso-45"))
add(ui.barra_progresso(L + 440, y + 112, 380, 100, "Concluído", id="progresso-100"))
add(ui.barra_progresso(L + 440, y + 160, 380, 0, "Identificando falantes", True, id="progresso-indeterminado"))
rotulo(L + 880, y, "ETAPAS DO PROCESSAMENTO", "etapas-rotulo")
add(ui.etapas(L + 880, y + 36, 376, ["Enviando", "Transcrevendo", "Falantes", "Resumindo"], 1, id="etapas"))
add(ui.etapas(L + 880, y + 130, 376, ["Enviando", "Transcrevendo", "Falantes", "Resumindo"], 4, id="etapas-concluidas"))
y += 240
secao_fim()

# ------------------------------------------------------------ 8. feedback
y = secao_inicio("secao-feedback", "08", "Feedback", "Toasts, modal de confirmação e tooltips.", y + 20)
rotulo(L, y, "TOASTS", "toast-rotulo")
add(ui.toast(L, y + 24, "sucesso", "Link copiado", id="toast-sucesso"))
add(ui.toast(L, y + 96, "erro", "Não foi possível enviar", "Verifique sua conexão e tente de novo.", "Tentar de novo", id="toast-erro"))
add(ui.toast(L, y + 184, "info", "Sua reunião está na fila", "Avisamos quando a transcrição ficar pronta.", id="toast-info"))
add(ui.toast(L, y + 272, "aviso", "Cota diária quase no limite", id="toast-aviso"))
rotulo(L, y + 372, "TOOLTIPS", "tooltip-rotulo")
add(ui.botao_icone(L, y + 430, "compartilhar", "secundario", id="tooltip-ancora-1"))
add(ui.tooltip(L - 38, y + 392, "Compartilhar reunião", "baixo", id="tooltip-baixo"))
add(ui.botao_icone(L + 240, y + 414, "lapis", "secundario", id="tooltip-ancora-2"))
add(ui.tooltip(L + 240 + 20 - 60, y + 414 + 40 + 14, "Renomear falante", "cima", id="tooltip-cima"))
mx = L + 560
add(ui.retangulo(mx, y, 720, 440, 24, C["texto"], op=0.45, id="modal-scrim"))
add(ui.modal(mx + 80, y + 90, 560, 250, "Excluir esta reunião?",
             "A transcrição, o resumo, as decisões e as tarefas serão apagados do seu perfil. Essa ação não pode ser desfeita.",
             ("Cancelar", "Excluir reunião"), True, "lixeira", id="modal-excluir"))
rotulo(L, y + 560, "TOAST DO APP (APPPROVIDER) · TOM SUCESSO, AVISO E ERRO", "toast-app-rotulo")
for i, (tom, t, sub, ac, nome) in enumerate((
        ("sucesso", "Sua reunião está pronta", "Daily · Time de Produto · 18 min", "Abrir", "Sucesso · check em verde (ok / ok-soft)"),
        ("aviso", "Não há o que reprocessar nesta reunião.", None, None, "Aviso · alerta em âmbar (warn / warn-soft), ex.: 409"),
        ("erro", "Não foi possível processar", "Retro da sprint 12", "Abrir", "Erro · x em vermelho (err / err-soft)"))):
    add(ui.toast_app(L + i * 420, y + 588, tom, t, sub, ac, id=f"toast-app-{tom}"))
    add(ui.txt(L + i * 420, y + 588 + 112, nome, 13, 600, C["texto_sec"], id=f"toast-app-{tom}-nome"))
y += 740
secao_fim()

# ------------------------------------------------------------ 9. estados vazios e upload
y = secao_inicio("secao-estados-vazios", "09", "Estados vazios e upload", "O símbolo da marca aparece nas telas vazias, no processamento e nos erros. Upload com quatro estados.", y + 20)
ew, eh = 400, 430
add(ui.estado_vazio(L, y, ew, eh, "Nenhuma reunião ainda", "Grave sua primeira reunião com a extensão do Chrome e a Ouvira transcreve, separa quem falou e resume.", "Gravar reunião", "vazio", id="estado-vazio-sem-reunioes"))
add(ui.estado_vazio(L + 440, y, ew, eh, "Ouvindo sua reunião…", "Isso leva alguns minutos. Pode fechar a página: avisamos quando estiver pronta.", None, "ouvindo", id="estado-vazio-ouvindo"))
add(ui.estado_vazio(L + 880, y, ew, eh, "Não conseguimos ler o áudio", "O arquivo parece estar corrompido ou em um formato que não conhecemos.", "Tentar outro arquivo", "erro", id="estado-vazio-erro"))
y += eh + 48
rotulo(L, y, "ÁREA DE UPLOAD", "upload-rotulo")
for i, est in enumerate(("normal", "hover", "arrastando", "enviando")):
    add(ui.upload_area(L + i * 326, y + 24, 300, 250, est, titulo="Arraste o áudio", sub="MP3, WAV, M4A ou MP4", id=f"upload-{est}"))
    add(ui.txt(L + i * 326, y + 304, est.capitalize(), 13, 600, C["texto_sec"], id=f"upload-{est}-nome"))
y += 340
secao_fim()

H = int(y + 40)
svg = "\n".join(out).replace('height="99999"', f'height="{H}"', 1)
cab = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}">\n'
       f'<defs>{ui.defs()}</defs>\n')
with open(os.path.join(AQUI, "componentes.svg"), "w", encoding="utf-8") as f:
    f.write(cab + svg + "\n</svg>\n")
print("componentes.svg", W, H)
