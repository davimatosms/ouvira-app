# Time de agentes do Ouvira

Quatro agentes do Claude Code tocam o desenvolvimento em ciclo, cada um numa rotina agendada
que começa do zero a cada execução. O GitHub é a memória do time: issues, etiquetas e PRs.
O Davi decide prioridades quando quiser e aprova o que tiver a etiqueta `precisa-do-davi`.

| Agente | Arquivo | Rotina (horário de São Paulo) |
|---|---|---|
| PO | `.claude/agents/po.md` | todo dia, 8h20 |
| DEV (Bob) | `.claude/agents/dev.md` | a cada 3 h, das 8h40 às 23h |
| DEV 2 | `.claude/agents/dev.md` (mesmas regras) | junto com o DEV, em sessão separada |
| DEV 3 | `.claude/agents/dev.md` (mesmas regras) | junto com o DEV, em sessão separada |
| QA | `.claude/agents/qa.md` | a cada 3 h, 1h30 depois do DEV |
| QA 2 | `.claude/agents/qa.md` (mesmas regras) | revisa os PRs do DEV 2 e do DEV 3, em sessão separada |
| Marketing | `.claude/agents/marketing.md` | sexta, 17h10 |
| Resumo do dia | (prompt da rotina) | todo dia, 22h40 |

Ferramentas: o plugin **pstack** (porta para o Claude Code em `michael-denyer/pstack-claude`,
original da Lauren Tan), ativado em `.claude/settings.json`, e a skill do projeto
`.claude/skills/verificar-ouvira`.

## Fluxo

```
PO  -> issue com critérios de aceite  -> etiqueta pronto-pra-dev (+ p1/p2/p3)
DEV -> pega a issue (em-dev) -> branch agente/<n>-<slug> -> PR -> etiqueta pra-qa
QA  -> revisa com outra sessão -> CI verde + critérios ok -> qa-aprovado -> merge (squash)
       ou devolve com comentário -> qa-devolveu -> DEV corrige na próxima rodada
main -> workflows Deploy / Deploy web -> VPS (rollback automático se o health check falhar)
```

## Etiquetas

| Etiqueta | Quem põe | Significado |
|---|---|---|
| `pronto-pra-dev` | PO | Issue pronta, com critérios de aceite e como verificar |
| `p1`, `p2`, `p3` | PO | Prioridade (p1 primeiro; empate: issue mais antiga) |
| `em-dev` | DEV | Alguém está nela; ninguém mais pega |
| `pra-qa` | DEV | PR pronto para revisão |
| `qa-devolveu` | QA | PR voltou para o DEV com o que falta |
| `qa-aprovado` | QA | Revisado; o check "Gate QA" passa a ficar verde |
| `precisa-do-davi` | qualquer um | Parou: depende de decisão ou ação do Davi |
| `agentes-pausados` | Davi | Numa issue aberta: todos os agentes param |
| `marketing` | Marketing | Material de divulgação |
| `dev-2` | PO | Issue do DEV 2 (site, `web/`). Só o DEV 2 pega |
| `dev-3` | PO | Issue do DEV 3 (extensão, `extension/`). Só o DEV 3 pega |

## Regras para todos os agentes

1. **Pausa:** antes de tudo, procure issue aberta com a etiqueta `agentes-pausados`
   (`gh api 'repos/davimatosms/ouvira-app/issues?labels=agentes-pausados&state=open'`).
   Se houver, não faça nada e termine.
2. Leia `CLAUDE.md` e respeite todas as regras dele (free tier, Groq, Java 21 + MVC, áudio por plano, sem Gemini).
3. **Nunca** faça push direto na `main`. Tudo entra por PR.
4. **Não mexa** (abra issue `precisa-do-davi` em vez disso) em:
   - `.github/workflows/`, `infra/`, `.claude/`, `CLAUDE.md`, secrets, Caddy, Nginx;
   - migrations que apagam ou alteram dado existente;
   - preços, planos, Stripe, regras de áudio, LGPD e textos legais;
   - qualquer critério que só dá para provar com serviço real (Groq, SMTP, Stripe, Meet/Teams).
5. PR pequeno: até cerca de 400 linhas mudadas (sem contar lockfile). Maior que isso, quebre em partes.
6. Não publique nada fora do repositório: nada de post, e-mail, mensagem a usuário ou cadastro em serviço.
7. Use `gh api` (REST) para falar com o GitHub. Escreva issues, PRs e comentários em português.
8. Termine cada execução com um comentário curto na issue ou no PR em que mexeu: o que fez e o próximo passo.
9. **Toda tela vai para o FigCraft, no mesmo PR** (pedido do Davi em 14/12/2026). Vale para tela nova ou mudada na web,
   na extensão e nos e-mails:
   - gere os SVGs com um `gerador.py` (Python sem dependências) em `docs/design/<pasta>/`, seguindo a seção
     "Design (FigCraft)" do `CLAUDE.md`: Paleta D, falantes nunca em azul, ids de gradiente, filtro e clipPath
     começando com `g`, `f` ou `c` e sem repetir o id de uma camada. Reaproveite os helpers de
     `docs/design/app-web-pro/gerador.py` e `docs/design/componentes/ui.py`, como faz `docs/design/app-web-novos/`;
   - rode `python3 -I docs/design/combinar.py docs/design/<pasta> "<NN · Título da página>"` para gerar o `quadro.svg`;
   - no PR, seção "FigCraft": a pasta, o `quadro.svg` e a página do `docs/design/Ouvira.figcraft` onde ele entra
     (uma página por design, ex.: "13 · App web: novos recursos");
   - não edite `docs/design/Ouvira.figcraft` à mão: é o arquivo do app FigCraft (um zip). Os SVGs e o quadro são a
     entrega do agente; importar o quadro no arquivo é feito no app FigCraft.
   - O QA reprova (`qa-devolveu`) PR que muda tela sem o SVG e o quadro.

## Três DEVs (pedido do Davi em 15/12/2026)

O time tem três DEVs em sessões separadas, cada um numa área, para não mexerem no mesmo código:

- DEV 1: `api/` (e o que não tiver etiqueta de DEV); DEV 2: `web/`, etiqueta `dev-2`; DEV 3: `extension/`,
  etiqueta `dev-3`. O PO põe a etiqueta ao escrever a issue;
- o DEV 1 pega `pronto-pra-dev` **sem** `dev-2` e sem `dev-3`; o DEV 2 e o DEV 3 pegam só as da sua etiqueta;
- `em-dev` continua valendo: issue com `em-dev` ninguém mais pega;
- QA revisa os PRs do DEV 1; QA 2 revisa os PRs das issues `dev-2` e `dev-3`. Nenhuma sessão aprova o próprio PR;
- antes de abrir PR, cada DEV olha os PRs abertos do outro e cita no PR qualquer arquivo que os dois mexem.

## Autonomia do PO (pedido do Davi em 15/12/2026)

O beta saiu. O PO não espera pedido do Davi para escrever trabalho novo: ele cria as issues e prioriza, e o DEV toca
uma por rodada. Entram:

- funcionalidades do plano (`docs/ouvira.md` e `docs/plano-paridade-readai.md`) que ainda não foram feitas;
- ideias novas que melhorem o produto para quem usa;
- melhorias de segurança (autenticação, limites de uso, validação de entrada, cabeçalhos, dependências etc.).

As regras de cima continuam valendo: um PR por vez com `pra-qa`, o DEV não faz push na `main` nem merge, commits só
com o Davi como autor e sem atribuição do Claude, telas novas também no FigCraft, e nada pode quebrar a lista de
espera nem o login em produção. Antes de fazer, abra issue `precisa-do-davi` para:

- mudança de infraestrutura (VPS, docker-compose, workflows, domínio, DNS);
- qualquer custo ou serviço novo, mesmo gratuito;
- dados de usuários (migração, exportação, apagar ou mudar dado existente);
- contas externas (lojas, OAuth, provedores, redes sociais).

## Configuração no GitHub (feita depois do merge deste PR)

1. Criar as etiquetas acima.
2. Proteger a `main`: exigir PR, exigir os checks `api (Java 21 + Postgres/pgvector)`,
   `bot (Java 21, máquina de estados e cliente da API)`, `web (Next.js)` e `Gate QA`,
   sem push direto. "Do not allow bypassing" desligado, para o Davi poder mesclar à mão.
3. Ligar as 5 rotinas.

PRs abertos pelo próprio Davi também passam pelo "Gate QA": ponha `qa-aprovado` à mão ou mescle como admin.

## Desligar

- Na hora: abra uma issue com a etiqueta `agentes-pausados`.
- De vez: desligue as rotinas pelo Claude.
