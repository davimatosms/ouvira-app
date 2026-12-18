# Extensão: publicar na Chrome Web Store

Tudo o que a ficha da loja pede, pronto para copiar, e o passo a passo do envio. O pacote sai com `npm run pack`; as imagens estão no FigCraft, página "21 · Extensão: Chrome Web Store".

O envio é do Davi: a conta de desenvolvedor da Chrome Web Store cobra uma taxa única e pede aceite dos termos. Os agentes só preparam o pacote, os textos e as imagens.

## 1. Gerar o pacote

O build de produção precisa das variáveis abaixo. Sem `VITE_OUVIRA_API_URL` a extensão sai em **modo demo** (sem rede) e não serve para a loja.

```bash
cd extension
npm ci
VITE_OUVIRA_API_URL=<URL da API de produção> \
VITE_OUVIRA_APP_URL=<URL do app web de produção> \
VITE_GOOGLE_CLIENT_ID=<client id OAuth do Google, tipo "Web application"> \
npm run pack
```

- Sai `extension/ouvira-extensao-<versão>.zip`, com o `manifest.json` na raiz do zip (é o que a loja exige). O zip fica fora do Git (`.gitignore`).
- O script confere que a versão do `package.json` e a do `public/manifest.json` são iguais. A cada envio novo à loja, suba as duas (ex.: 0.2.0 → 0.2.1).
- Sem `VITE_GOOGLE_CLIENT_ID`, a tela Entrar mostra só o login por código no e-mail, sem o botão "Entrar com Google" (#338).
- O `npm run pack` recusa `VITE_OUVIRA_API_URL` e `VITE_OUVIRA_APP_URL` sem `https://` ou apontando para `localhost`/`127.0.0.1`, para não sair um pacote de teste para a loja (#337).
- `VITE_OUVIRA_TURNSTILE=1` só quando a API tiver `TURNSTILE_SECRET` (ver `extension/README.md`).
- A API precisa liberar CORS para `chrome-extension://<id da extensão>`: acrescente essa origem na variável `CORS_ORIGINS` da API (separada por vírgula das outras). O id definitivo só aparece depois do primeiro envio (ver seção 6, passo 3).

Para conferir o que foi empacotado: `unzip -l extension/ouvira-extensao-*.zip`.

## 2. Ficha da loja (copiar e colar)

**Nome:** Ouvira

**Resumo (até 132 caracteres):**

> Grave reuniões do Meet, Teams e Zoom no navegador e receba transcrição em português, quem falou, resumo e tarefas.

(115 caracteres.)

**Categoria:** Produtividade (Workflow e planejamento).

**Idioma:** Português (Brasil).

**Descrição:**

> A Ouvira grava a reunião que está aberta na aba do Chrome e devolve, em português:
>
> • a transcrição separada por quem falou;
> • o resumo da conversa;
> • as decisões e as tarefas, com o responsável quando ele aparece na fala;
> • a busca e as perguntas sobre todas as suas reuniões.
>
> Funciona com Google Meet, Microsoft Teams e Zoom na versão web. Não entra nenhum robô na chamada: a gravação é da sua aba, com um clique no ícone da Ouvira. No fim, clique em parar e a reunião aparece na sua conta.
>
> Avise quem está na reunião antes de gravar. A extensão mostra uma pílula na página da reunião enquanto grava, com o tempo e os botões de pausar e de parar. Dá para arrastar a pílula ou recolher, deixando só o tempo à vista.
>
> Se alguém pedir para não gravar, descarte a gravação no ícone da Ouvira: ela é apagada e nada desta reunião fica na sua conta.
>
> Atalhos: Alt+Shift+O começa ou para a gravação, e Alt+Shift+P pausa ou retoma. Dá para trocar as teclas em chrome://extensions/shortcuts.
>
> Se o envio falhar ou o Chrome fechar no meio da gravação, o áudio fica guardado neste computador até você enviar ou descartar, e o ícone da Ouvira mostra o botão para tentar de novo ou baixar o arquivo.
>
> Para contar um problema ou dar uma ideia, use "Enviar feedback" no ícone da Ouvira.
>
> Depois de enviado, o áudio fica na sua conta por 7 dias no plano Grátis e por 1 ano nos planos pagos, e você apaga quando quiser. A Ouvira não usa as suas reuniões para treinar IA, a não ser que você ative essa opção (ela vem desligada).
>
> Precisa de uma conta na Ouvira (tem plano grátis).

**Site:** a home do app web. **Suporte:** o e-mail de contato do rodapé do site.

**Política de privacidade:** `<URL do app web>/privacidade/` (página `web/app/privacidade/`).

## 3. Imagens

Estão no FigCraft (`docs/design/Ouvira.figcraft`), página "21 · Extensão: Chrome Web Store". Os SVGs ficam em `docs/design/extensao-loja/` e saem de `gerador.py` na mesma pasta.

| Arquivo | Uso na loja | Tamanho |
|---|---|---|
| `01-captura-gravando.svg` | Captura de tela 1 | 1280x800 |
| `02-captura-reuniao-pronta.svg` | Captura de tela 2 | 1280x800 |
| `03-captura-enviado.svg` | Captura de tela 3 | 1280x800 |
| `04-promo-pequeno-440x280.svg` | Bloco promocional pequeno | 440x280 |
| `extension/public/icons/icon-128.png` | Ícone da loja | 128x128 |

A loja só aceita PNG ou JPEG. Este repositório não tem conversor de SVG para PNG instalado, então exporte cada quadro no FigCraft como PNG, no tamanho exato da tabela (escala 1x). As capturas são telas desenhadas, não fotos do Chrome; quando a extensão estiver ligada à API de produção, vale trocar por capturas reais com dados de teste (nunca com reuniões de clientes).

## 4. Permissões: justificativas para o formulário

A loja pede uma frase por permissão. Use estas:

| Permissão | Justificativa |
|---|---|
| `tabCapture` | Gravar o áudio da aba da reunião (Meet, Teams ou Zoom web) quando a pessoa clica em gravar. Só a aba ativa, só depois do clique. |
| `offscreen` | O Chrome só deixa o `MediaRecorder` rodar num documento offscreen na Manifest V3; é ali que o áudio da aba e do microfone é gravado. |
| `storage` | Guardar a sessão da pessoa (token de acesso) e o estado da gravação em andamento, para a pílula e o popup mostrarem o tempo certo. O áudio que ainda não foi enviado fica no IndexedDB da própria extensão, neste computador, e é apagado quando a pessoa envia ou descarta. |
| `activeTab` | Saber qual aba a pessoa quer gravar no momento do clique, sem pedir acesso a todas as abas. |
| `identity` | Entrar com a conta Google (`chrome.identity.launchWebAuthFlow`) e abrir a verificação anti-robô do cadastro, quando ligada. |
| Content script em `meet.google.com`, `teams.microsoft.com`, `teams.live.com`, `teams.cloud.microsoft`, `app.zoom.us` | Mostrar, só nessas páginas, a pílula com o tempo de gravação e o botão de parar. O script não lê o conteúdo da reunião. |

Os atalhos de teclado (`commands` no manifest) não são permissão e não pedem justificativa: usam o mesmo acesso de um clique no ícone (`activeTab`).

**Uso de código remoto:** não. Todo o código vai no pacote.

**Propósito único** (a loja pede): gravar a reunião aberta no navegador e enviá-la para a conta Ouvira da pessoa, que transcreve e resume.

## 5. Privacidade: respostas do formulário

Marque como coletados:

- **Informações de identificação pessoal:** e-mail e nome da conta, para entrar.
- **Informações de autenticação:** o token de acesso da Ouvira, guardado no `chrome.storage`.
- **Comunicações pessoais:** o áudio da reunião que a pessoa escolheu gravar, e o texto que ela escreve em "Enviar feedback" (vai junto a versão da extensão e se a aba é do Meet, do Teams ou do Zoom, sem o endereço da reunião).

Não coletados: dados de saúde, financeiros, localização, histórico de navegação, atividade do usuário (cliques, teclas) e conteúdo de sites fora da gravação.

E confirme as três declarações da loja (que só valem enquanto forem verdade; confira a política de privacidade antes):

- os dados não são vendidos a terceiros;
- os dados não são usados nem transferidos para fins que não sejam o propósito único;
- os dados não são usados para decidir crédito ou empréstimo.

## 6. Passo a passo do envio (Davi)

1. Criar a conta de desenvolvedor em <https://chrome.google.com/webstore/devconsole> (taxa única, aceite dos termos).
2. "Novo item" → enviar o `ouvira-extensao-<versão>.zip`.
3. O painel mostra o **id da extensão**. Com ele:
   - acrescentar `chrome-extension://<id>` em `CORS_ORIGINS` da API e reiniciar a API;
   - no Google Cloud, cadastrar o redirect `https://<id>.chromiumapp.org/` no client OAuth (é o valor de `chrome.identity.getRedirectURL()`).
   Se mudou algo de build, gere o zip de novo com a versão seguinte e envie.
4. Preencher a ficha (seção 2), as imagens (seção 3), as permissões (seção 4) e a privacidade (seção 5).
5. Visibilidade: começar como **Não listada** para testar com o link; depois mudar para Pública.
6. Enviar para revisão. A revisão do Google costuma levar alguns dias para uma extensão nova com `tabCapture`.
7. Aprovada, copiar o link da ficha e criar a variável `WEB_EXTENSION_URL` no repositório (Settings → Secrets and variables → Actions → Variables), junto com a linha em `.github/workflows/deploy-web.yml` descrita em `docs/estado-do-desenvolvimento.md`. Com isso o app web passa a mostrar "Instalar a extensão" no lugar do aviso de importar áudio.
