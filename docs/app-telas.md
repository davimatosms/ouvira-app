# App web da Ouvira: mapa de telas

Status (28/11/2026): v1 desenhada na página "04 · App web" (9 telas). Este documento lista **todas** as telas e estados do sistema, para fechar o que falta antes de programar.
Design no FigCraft: `design/Ouvira.figcraft`, páginas "04 · App web" (v1) e "08 · App web: fluxos e estados" (v2).

## Fluxos principais
1. **Primeiro acesso:** convite do beta (e-mail) → Entrar com Google → boas-vindas (onboarding) → enviar o primeiro áudio ou instalar a extensão → estado vazio.
2. **Enviar reunião:** Enviar áudio → upload → na fila/processando → e-mail + aviso "reunião pronta" → tela da reunião.
3. **Revisar reunião:** resumo, decisões e tarefas → renomear falantes → editar o resumo → compartilhar o link.
4. **Acompanhar tarefas:** Tarefas → marcar como feita → abrir a reunião de origem no trecho exato.
5. **Perguntar ao histórico:** Perguntar → resposta com citações → clicar na citação → reunião no horário certo.
6. **Conta e LGPD:** uso do mês → preferências → exportar dados → excluir conta.

## Inventário

| # | Tela / estado | Fluxo | v1 | v2 |
|---|---|---|---|---|
| 01 | Entrar: Google ou e-mail (pede o e-mail → código de 6 dígitos, com reenviar e trocar e-mail). Sem senha (decisão de 29/11/2026) | 1 | ✅ | |
| 02 | Boas-vindas / onboarding (3 passos: o que a Ouvira faz, aviso de consentimento, enviar áudio ou instalar extensão) | 1 | | ✅ |
| 03 | Minhas reuniões (lista, filtros, busca) | 2 | ✅ | |
| 04 | Minhas reuniões: vazio | 1 | ✅ | |
| 05 | Minhas reuniões: resultado de busca / sem resultado | 2 | | ✅ |
| 06 | Enviar áudio (modal, upload, tipo, fila) | 2 | ✅ | |
| 07 | Enviar áudio: erros (formato inválido, arquivo grande demais, limite do mês atingido) | 2 | | ✅ |
| 08 | Reunião: aba Resumo (transcrição + resumo lado a lado) | 3 | ✅ | |
| 09 | Reunião: aba Transcrição em tela cheia, com busca no texto e filtro por falante | 3 | | ✅ |
| 10 | Reunião: aba Tarefas da reunião | 3 | | ✅ |
| 11 | Reunião: processando (etapas) | 2 | ✅ | |
| 12 | Reunião: falha no processamento, com "Reprocessar" | 2 | | ✅ |
| 13 | Reunião: editando o resumo (modo edição com salvar e cancelar) | 3 | | ✅ |
| 14 | Compartilhar (modal: criar link, incluir transcrição, validade, copiar, revogar) | 3 | | ✅ |
| 15 | Toast "Sua reunião está pronta" + notificação no menu | 2 | | ✅ |
| 16 | Tarefas (todas, agrupadas) | 4 | ✅ | |
| 17 | Tarefas: vazio ("Nenhuma tarefa por aqui") | 4 | | ✅ |
| 18 | Perguntar (chat com citações) | 5 | ✅ | |
| 19 | Perguntar: vazio com sugestões, e "pensando…" | 5 | | ✅ |
| 20 | Conta (perfil, uso, preferências, zona de perigo) | 6 | ✅ | |
| 21 | Excluir conta (modal de confirmação digitando "excluir") | 6 | | ✅ |
| 22 | 404 / reunião não encontrada | — | | ✅ |
| 23 | Mobile: minhas reuniões (390 px) | 2 | | ✅ |
| 24 | Mobile: reunião, aba Resumo (390 px) | 3 | | ✅ |
| 25 | Mobile: enviar áudio (390 px) | 2 | | ✅ |

**Fica para depois (fora do MVP):** painel interno de admin (cota da Groq, fila, usuários do beta), modo escuro e modelos de reunião personalizados.

## Regras de UX para todas as telas
- Um botão primário por contexto: "Enviar áudio" na lista, "Compartilhar" na reunião.
- A cota da Groq sempre aparece de forma clara: posição na fila e previsão ("amanhã cedo").
- O áudio fica guardado na conta por 1 ano: o player toca o áudio (só para a dona), mostra até quando ele fica guardado e tem "Apagar áudio". O aceite de treino de IA é opcional, desligado por padrão, em Conta e uso.
- Sem mascote (descartado em 01/12/2026): estados vazios, de processamento e de erro usam o símbolo "Fala e escuta" em terracota, discreto, com texto curto.
- Mobile: menu inferior com 4 abas (Reuniões, Tarefas, Perguntar, Conta) e "Enviar áudio" como botão flutuante.
