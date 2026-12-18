# Extensão Ouvira (Chrome, Manifest V3)

Grava o áudio da aba da reunião (Meet, Teams, Zoom web) com `chrome.tabCapture` + documento offscreen (MediaRecorder, webm/opus), mistura o microfone se você permitir e salva na sua conta pela API assim que você para (sem enviar nada à mão; a Ouvira transcreve e resume sozinha). A aba continua tocando o som. Uma pílula no Meet/Teams mostra o tempo e o botão de parar.

## Ao vivo (planos pagos)
Quem tem plano pago grava "ao vivo": ao começar, a extensão abre a reunião com `POST /api/meetings/live` e manda o áudio em trechos de ~5 s (`POST /api/meetings/{id}/live/chunks`, com `seq` e `startMs`) enquanto grava, e o app web mostra a transcrição chegando. Os trechos vão em ordem, um por vez; rede caindo, 429 ou 5xx tentam o mesmo trecho de novo, e um 409 de seq fora de ordem é resolvido lendo o próximo esperado em `GET /api/meetings/{id}/live`. "Parar" espera a fila esvaziar e chama `POST /live/stop`. Lógica em `src/live.ts`.

- Plano Grátis (402 no início), modo demo ou API fora no começo: grava como antes e envia tudo no fim.
- A gravação inteira também fica no documento offscreen: se o envio ao vivo falhar de vez (ex.: limite de tamanho), ela vai inteira no fim, como no Grátis. Depois que ela sobe, a extensão apaga a reunião ao vivo parcial (`DELETE /api/meetings/{id}/live`) para não ficarem duas (#180). Se a inteira não subir, a parcial fica guardada junto da gravação pendente, o ping continua, e o "Tentar de novo" apaga a parcial quando a inteira subir; descartar a gravação para o ping, e o servidor fecha a parcial em 15 min (o áudio não se perde). Se não der para apagar (login expirado, sem rede), o servidor fecha a parcial depois de 15 min sem sinal e ela aparece como uma segunda reunião.
- Login expirado com a gravação pendente (#202): o ping que recebe 401 para de insistir com o token velho. Ao entrar de novo e clicar em "Tentar de novo", a parcial passa a usar o token novo nos pings e no descarte (`LiveUploader.trocarToken`). Se isso acontecer depois de 15 min, o servidor já fechou a parcial e ela fica como uma segunda reunião.
- Pausa: a cada 30 s a extensão confere se algo chegou ao servidor no último minuto; se não, manda `POST /api/meetings/{id}/live/ping`. Assim uma pausa longa não fecha a reunião como abandonada (#180).
- Reunião parada pelo app web (ou fechada pelo servidor depois de 15 min sem sinal, ex.: aba fechada): a extensão encerra a gravação, porque o áudio já está na conta.

## Gravação sem som (#195)
Se a mistura gravada (aba e microfone) passar 60 s seguidos em silêncio, a pílula e o popup mostram "Não estamos ouvindo nada. Confira se o som da reunião está ligado.". O aviso some sozinho quando o som volta, e a gravação não para. O offscreen mede o nível com um `AnalyserNode` a cada 1 s e não guarda nada; ruído de fundo baixo (abaixo de `LIMIAR_SOM`) conta como silêncio, e o tempo pausado não conta. O estado vai em `rec.semSom`. Regras em `src/silencio.ts`.

## Últimas reuniões (#196)
Logado, a tela de gravar lista as 3 reuniões mais novas da conta (`GET /api/meetings?limit=3`): título, data ("Hoje, 09:30") e status (Na fila, Ao vivo, Processando, Pronta, Erro). Clicar abre a reunião no app web (`VITE_OUVIRA_APP_URL/app/reuniao/?id=<id>`). A lista carrega depois da tela e só troca o bloco `#ultimas-reunioes` se a tela ainda for a de gravar: não recria a tela, então "Já avisei" continua marcado e o botão Gravar continua habilitado. Se a conta mudar ou a sessão expirar enquanto a chamada está no ar, a resposta é descartada. Se falhar, a lista só não aparece. Sem a paginação (#186) na API, a extensão recebe a lista toda e corta as 3 primeiras. No modo demo aparecem 3 exemplos. Regras em `src/recentes.ts`.

## Tempo no ícone (#269)
Gravando, o selo do ícone mostra os minutos gravados ("1m", "12m"); de 100 minutos em diante mostra as horas inteiras ("1h", "2h"). Pausado mostra "II", e o selo some ao parar. O service worker troca o texto a cada mudança do estado, e o documento offscreen manda uma mensagem `selo` a cada 15 s enquanto grava, porque o service worker pode dormir. Sem permissão nova (sem `alarms`). Regras em `src/selo.ts`.

## Atalho de teclado (#194)
**Alt+Shift+O** começa a gravar a aba atual ou para a gravação em andamento, sem abrir o popup. Dá para trocar a tecla em `chrome://extensions/shortcuts`; o popup mostra o atalho atual na tela de gravar.

- O aviso aos participantes continua obrigatório: o atalho só grava direto se você já marcou "Já avisei" e gravou pelo popup nesta mesma aba e nesta mesma reunião (mesmo endereço). Nesse caso usa o tipo de reunião e a escolha do microfone de antes. Senão, abre o popup na tela "Avise os participantes".
- Aba que não dá para gravar (ex.: `chrome://`): o ícone mostra "!" por 3 s e nada é gravado. Sem login, enviando ou com envio pendente: abre o popup.
- O Chrome só deixa a extensão abrir o popup sozinha a partir da versão 127. Em versões antigas, o ícone mostra "!" e o próximo clique nele cai direto na tela de aviso.
- `commands` é uma chave do manifest, não uma permissão: o atalho usa o mesmo acesso de um clique no ícone (`activeTab`). Regras em `src/atalho.ts`.

## Aviso de cota na pílula (#215)

Ao começar a gravar, o service worker lê o uso do mês (`GET /api/me`) e guarda em `rec.cotaMs` quanto faltava. A pílula subtrai o tempo gravado: com 10 min ou menos mostra "Faltam X min do seu plano" e, quando acaba, "Os minutos do seu plano acabaram. A gravação continua." Só avisa, nunca para a gravação. Plano sem limite (limite 0) ou API fora: sem aviso. Lógica em `src/cota.ts` e `cotaRestanteMs` em `src/types.ts`, com testes em `test/cota.test.ts`.

## Testes
```bash
npm test             # node --test, sem dependência nova (src/live.ts contra uma API falsa)
```

## Buildar e carregar
```bash
cd extension
npm install
npm run build        # gera extension/dist/
```
Em `chrome://extensions`: ative o **Modo do desenvolvedor**, clique em **Carregar sem compactação** e escolha `extension/dist/`. Use `npm run dev` para rebuild automático (recarregue a extensão depois).

## Testar em modo demo
Sem `VITE_OUVIRA_API_URL` o build roda em modo demo, sem rede:
1. Clique no ícone, em "Entrar com Google" (entra como usuário demo) ou informe um e-mail e use o código **123456**.
2. Abra uma aba qualquer (ou um Meet) e clique em "Começar a gravar", marque "Já avisei" e grave.
3. "Parar" simula o salvamento com progresso ("Salvando na sua conta…") e mostra "Pronto! A Ouvira já está transcrevendo"; o link "Abrir na Ouvira" aponta para `VITE_OUVIRA_APP_URL`.

## Configuração (variáveis de build, sem segredos)
- `VITE_OUVIRA_API_URL`: URL da API (contrato em `docs/api-contrato.md`). A API precisa liberar CORS para `chrome-extension://<id>`.
- `VITE_OUVIRA_APP_URL`: URL do app web (padrão `http://localhost:3000`).
- `VITE_GOOGLE_CLIENT_ID`: client id OAuth (tipo "Web application") com o redirect `chrome.identity.getRedirectURL()`.
- `VITE_OUVIRA_TURNSTILE=1`: use quando a API tiver `TURNSTILE_SECRET`. Antes de pedir o código por e-mail, o service worker abre `{VITE_OUVIRA_APP_URL}/extensao/captcha/` com `launchWebAuthFlow`; a página mostra o Turnstile e devolve o token no fragmento do endereço de volta (`https://<id>.chromiumapp.org/#turnstile=...`). A página só aceita endereço de volta de extensão. Sem a variável, a extensão manda o token vazio (serve só enquanto a API não exige o captcha).

## Pacote para a Chrome Web Store (#337)
```bash
VITE_OUVIRA_API_URL=https://api.ouvira.app VITE_OUVIRA_APP_URL=https://ouvira.app npm run pack
```
O `npm run pack` faz o build e gera `ouvira-extensao-<versão>.zip`. Antes, confere que `VITE_OUVIRA_API_URL` e `VITE_OUVIRA_APP_URL` estão definidas (no ambiente ou num `.env` da pasta, como o Vite lê) e começam com `https://`, fora de `localhost`. Sem isso, para sem gerar o zip, porque o pacote sairia em modo demo. Para empacotar o demo de propósito: `OUVIRA_PACK_DEMO=1 npm run pack`. Regra em `scripts/conferir-pacote.mjs`.

## Permissões (manifest.json)
A extensão pede só o que usa. O `npm run build` roda `scripts/check-manifest.mjs`, que falha se aparecer permissão fora desta lista, permissão sem uso no código, `host_permissions` ou content script fora dos sites de reunião. Permissão nova: abrir antes uma issue `precisa-do-davi`.

| Permissão | Por que precisa |
|---|---|
| `tabCapture` | Capturar o áudio da aba da reunião (`chrome.tabCapture.getMediaStreamId` no popup). |
| `offscreen` | O `MediaRecorder` roda num documento offscreen, que continua gravando quando o popup fecha. |
| `storage` | Guardar o login e o estado da gravação (`chrome.storage.local`). |
| `activeTab` | Ler o endereço e o título só da aba em que a pessoa clicou no ícone, para saber se é Meet, Teams ou Zoom. Não mostra aviso na instalação. |
| `identity` | `launchWebAuthFlow` para entrar com Google e para a verificação anti-robô do login por e-mail. |

Sem `host_permissions` e sem `<all_urls>`: a extensão não lê páginas. A API responde por CORS (`chrome-extension://<id>` em `CORS_ORIGINS`). O content script (a pílula "Ouvira gravando") só roda em `meet.google.com`, `teams.microsoft.com`, `teams.live.com`, `teams.cloud.microsoft` (endereço novo do Teams, #397) e `app.zoom.us`.

## Quem fala com o service worker (#308)
O `background.ts` confere o remetente antes de tratar uma mensagem (`src/remetente.ts`): precisa ser a própria extensão (`sender.id`). As mensagens do envio, do ao vivo e do som (`upload-*`, `live-*`, `sem-som`, `selo`, `nivel`, `microfone-padrao`) só valem vindas do `offscreen.html`. A pílula (content script) só pode mandar `whoami`, e `stop`, `pause` e `resume` só da aba que está gravando. O popup manda o que mandava antes. Mensagem recusada responde `{ ok: false, error: "Remetente não permitido." }` e não mexe no estado.

## Login expirado e API fora (#169)
- **401 com login:** a extensão sai da conta, marca `sessaoExpirada` e o popup volta para a tela de entrar com "Sua sessão expirou. Entre de novo.". Sair pelo avatar não mostra esse aviso.
- **API fora** (sem resposta ou 5xx): "Não conseguimos falar com a Ouvira agora. Tente de novo em instantes.". Na tela de gravar, o aviso aparece e dá para gravar mesmo assim.
- **Gravação em andamento não se perde:** a tela de gravando aparece mesmo se a sessão expirar no meio. Se o envio no fim falhar, o áudio fica no documento offscreen e o popup mostra "Tentar de novo" e "Descartar gravação" (descartar pede um segundo toque). O botão "Baixar o arquivo" salva a gravação em `.webm`.

## Limite de envios (#185)
- A API responde 429 com `Retry-After` quando a pessoa envia muitos áudios em pouco tempo (PR #176). A extensão guarda a gravação, mostra "Envio adiado: tento de novo em X" e reenvia depois da espera, no máximo 3 vezes (`src/adiado.ts`).
- Depois da terceira, para de tentar e mostra a tela de envio não concluído, com "Baixar o arquivo" e "Tentar de novo".
- Sem `Retry-After` legível (ex.: API antiga sem o cabeçalho exposto no CORS), espera 1 minuto. Nunca espera mais de 1 hora.

## Sair da conta pelo avatar (#268)
Clicar no avatar do popup não sai da conta: abre uma confirmação ("Sair da conta voce@empresa.com?") com "Cancelar" e "Sair", e o foco começa em "Cancelar". Esc ou "Cancelar" fecham sem sair. Gravando, pausado ou enviando, o avatar fica desabilitado com o título "Dá para sair da conta depois de parar a gravação". Regras em `src/sair.ts`.

## Testes
```bash
npm test             # empacota test/*.test.ts com o esbuild do Vite e roda node --test
```

## Título da reunião (#213)
Antes de gravar, o popup mostra o título num campo editável (até 120 caracteres). A sugestão vem do título da aba sem o nome da plataforma ("Planejamento Q1 - Google Meet" vira "Planejamento Q1"). Quando a aba não tem nome de reunião (código do Meet, "Microsoft Teams", "Zoom"), fica o padrão "Tipo · data". Campo vazio também volta ao padrão. A limpeza fica em `src/titulo.ts`.

## Aviso ao fechar ou recarregar a aba (#270)
Enquanto a aba da reunião grava (pausada inclusive), o content script registra `beforeunload`, e o Chrome pergunta antes de fechar ou recarregar a aba. Ao parar, o ouvinte sai. Se a pessoa confirma o fechamento, o `tabs.onRemoved` do service worker para a gravação e envia o que já foi capturado, como antes. Regras em `src/aviso-saida.ts`, que só o `content.ts` importa.

## Pílula arrastável (#211)
A pílula da página da reunião pode ser arrastada para não cobrir botões do Meet, Teams ou Zoom. A posição fica no `chrome.storage.local` (`pilulaPos`), uma por plataforma, e volta na próxima gravação. Duplo clique na pílula volta ao canto padrão. O botão de parar não inicia arraste. A lógica de posição fica em `src/pilula-posicao.ts`, que só o `content.ts` importa (o content script precisa sair como um arquivo único).

## Pausar pela pílula (#212)
A pílula tem um botão de pausar/retomar antes do de parar. Ele manda a mesma mensagem que o popup (`pause`/`resume`); o background atualiza o estado e popup e pílula se redesenham. Pausada, a pílula mostra ponto cinza, "Pausado" e o tempo parado. `title` e `aria-label` trocam entre "Pausar" e "Retomar".

## Recolher a pílula (#310)
A seta no fim da pílula ("Recolher") deixa só o ponto de gravação e o tempo à vista. Recolhida, um clique na pílula (sem arrastar) ou Enter/Espaço com o foco nela expande de novo. O arraste continua igual nos dois estados. O estado fica no `chrome.storage.local` (`pilulaRecolhida`), uma chave por plataforma, e volta na próxima gravação. Os avisos de sem som e de cota ficam fora da pílula e continuam aparecendo recolhida. Regras em `src/pilula-recolhida.ts`, que só o `content.ts` importa.

## Atalho de pausar (#309)
**Alt+Shift+P** pausa a gravação em andamento e, pausada, retoma. Sem gravação, só pisca o selo. Dá para trocar a tecla em `chrome://extensions/shortcuts`; a tela "Gravando" do popup mostra a tecla atual. Usa as mesmas mensagens `pause`/`resume` do popup e da pílula. Regra em `decidirPausa` (`src/atalho.ts`).

## Descartar a gravação (#357)
Gravando ou pausada, "Descartar gravação" abre uma confirmação ("Apagar esta gravação? Nada desta reunião vai ser guardado.") com o foco em "Cancelar"; Esc fecha. "Apagar" para o `MediaRecorder` sem enviar, solta o áudio da memória e, se a reunião estava ao vivo, apaga a parcial no servidor (`DELETE /api/meetings/{id}/live`). O popup volta para "Pronto para gravar" com o resultado, e o aviso fica lá até a próxima gravação, mesmo que um estado antigo da gravação chegue depois (`avisoContinua`). Se o descarte não rodar, nada é apagado: a tela Gravando mostra "Não conseguimos descartar a gravação. Tente de novo." enquanto a gravação segue. Se o servidor não confirmou o apagamento do ao vivo, o aviso diz isso e leva à reunião no app, para apagar por lá. É o mesmo caminho que o robô tem com o `/sair-ouvira` (#349). Só o popup pede o descarte: a pílula não tem o botão, e o `remetente.ts` recusa a mensagem vinda da aba. Regras em `src/descartar.ts`.

## Termos e privacidade (#359)
Na tela Entrar (e na de sessão expirada), "Termos de uso" e "Política de privacidade" abrem `{VITE_OUVIRA_APP_URL}/termos/` e `/privacidade/` numa aba nova. Regras em `src/legal.ts`.

## Foco do teclado no popup (#366)
O popup recria a tela a cada mudança de estado. Antes do render ele guarda o `id` do controle com foco e, depois, devolve o foco a ele se o controle ainda existe e o foco caiu no corpo da página. Assim "Pausar" vira "Retomar" sem tirar o foco do botão, e avisos que chegam do storage não jogam o teclado para o topo. As confirmações de sair e de descartar continuam com a regra delas. Regra em `src/foco.ts`.

## Pílula e leitor de tela (#367)
Aberta, a pílula é um grupo com o nome "Gravação da Ouvira", sem região viva: o tempo muda a cada segundo e não pode ser anunciado. A troca de estado ("Ouvira gravando" / "Pausado") vai para uma região viva escondida, uma vez por troca. Recolhida, a pílula é o botão de expandir (#310). Os avisos de sem som e de cota continuam como estão. Regras em `atributosDaPilula` (`src/pilula-recolhida.ts`) e `anuncioDoEstado` (`src/pilula-estado.ts`).

## Captura que não responde (#373)

O service worker fala com o documento offscreen por mensagem. Se a mensagem de começar falhar, vale como "não foi possível capturar o áudio": o estado é limpo e o offscreen fecha. Se não houver offscreen ao parar, ou ele não responder, a gravação vai para erro sem "Tentar de novo" (não há áudio guardado), com a mensagem de que se perdeu, em vez de ficar "Salvando na sua conta" para sempre. O popup deixa fechar e uma nova gravação pode começar. A decisão está em `src/captura-perdida.ts`, com teste.

## Pílula depois de atualizar a extensão (#368)
Ao atualizar ou recarregar a extensão, o content script antigo fica na aba sem ligação com ela (`chrome.runtime.id` some) e a gravação já parou. A pílula confere a ligação a cada segundo: perdida, ela sai da tela e o aviso ao fechar a aba (#270) é desligado. Os botões Parar e Pausar também conferem antes de mandar a mensagem, sem erro no console da página. Regra em `src/pilula-orfa.ts`.

## Testes do medidor da pílula (#375)

`test/pilula-medidor.test.ts` cobre `barrasAcesas`: silêncio e valores que não são número apagam tudo, o limiar acende uma barra, voz alta acende as quatro sem passar de `BARRAS`, e o número de barras sobe uma de cada vez ao longo da faixa de -46 a -16 dBFS.

## Barra de envio com nome (#374)

Na tela "Salvando na sua conta", a barra de envio agora tem nome ("Envio da gravação") e valor em texto ("40%"), então o leitor de tela diz do que é a barra. A porcentagem fica sempre entre 0 e 100. O HTML sai de `src/barra-envio.ts`, com teste. Nada muda no visual.

## Contador do reenvio do código (#379)

Na tela "Digite o código", o contador começa em "Reenviar em 1:00" (antes mostrava "0:60") e conta em minutos e segundos (`src/reenvio.ts`, com teste). Quando o tempo acaba, "Reenviar código" é um botão com a aparência do link de antes, então o leitor de tela anuncia "botão" e Espaço ou Enter reenviam.

## Fim do contador sem apagar o código (#381)

Quando o contador do reenvio acaba, o popup troca só o trecho "Reenviar em ..." pelo botão "Reenviar código" (`atualizarReenvio` no `popup.ts`, conteúdo em `htmlDoReenvio`, com teste). A tela não é redesenhada, então os dígitos que a pessoa já digitou e o foco ficam onde estavam.

## Código colado ou preenchido pelo celular (#382)

Quando o código chega inteiro numa caixa só (colado, ou preenchido pelo teclado do celular ou pelo gerenciador de senhas), o popup espalha os 6 dígitos pelas caixas a partir da primeira e envia (`distribuirDigitos` em `codigo.ts`, com teste). Antes ficava só o último dígito.

## Teams no endereço novo (#396)

`teams.cloud.microsoft`, para onde a Microsoft está mandando o Teams no navegador, conta como Microsoft Teams no nome da gravação e na posição da pílula. A pílula nesse endereço depende de um site novo no `content_scripts` (#397).

## Código enviado uma vez só (#399)

O sexto dígito já envia o código. Enquanto a verificação não volta, o botão Entrar fica desativado e um novo envio (clique, colar) espera a mesma resposta (`UmaPorVez` em `codigo.ts`, com teste). Antes, clicar em Entrar logo depois mandava o código de novo, e a segunda resposta ("código inválido", porque a API apaga o código no primeiro acerto) aparecia na tela seguinte.

## Uso do mês só com o uso da API (#401)

Sem o uso da API (carregando ou API fora), o bloco "Uso do mês" da tela de gravar não aparece, como no desenho 02b. Antes ele mostrava "0h 00min de 10h 00min", um limite inventado. Limite 0 ou negativo mostra só os minutos usados, sem barra (`htmlDoUso` em `uso.ts`, com teste).

## Gravação guardada vai sozinha ao entrar (#403)

Se a sessão expira no meio do envio, a tela de entrar diz que a gravação "vai depois que você entrar". Agora vai mesmo: ao entrar, o popup manda o mesmo `retry-upload` do botão "Tentar de novo", e a tela passa para "Salvando na sua conta". Só para o erro de sessão expirada; os outros erros continuam esperando o botão (`reenviarAoEntrar` em `ao-entrar.ts`, com teste).

## "Tentar de novo" que não começa (#415)

Se o pedido de reenvio não chega ao documento offscreen, a gravação volta ao erro de antes, com "Tentar de novo" e "Baixar o arquivo", em vez de ficar em "Salvando" para sempre. Se o offscreen responde que não tem mais o áudio, vira o erro da captura perdida, e o popup deixa fechar e gravar de novo.

## Gravação guardada quando o Chrome fecha (#417)

Antes de enviar, a gravação fica guardada no IndexedDB da extensão, só neste computador. Ela sai de lá quando sobe, quando a pessoa dispensa o erro ou descarta, e quando começa outra gravação. Se o Chrome fechar (ou a extensão atualizar) antes do envio, ao reabrir a tela de erro continua com "Tentar de novo", que abre o offscreen e envia a gravação guardada. Se havia uma parcial ao vivo, o servidor já a fechou, e a reunião pode aparecer duas vezes.

## Atualização no meio de uma gravação (#423)

Quando a extensão atualiza, o Chrome fecha o documento offscreen. No `onInstalled` da atualização, o que estava gravando, pausado ou enviando sem gravação guardada vira o erro da captura perdida, em vez de ficar preso. Com a gravação guardada (#417), o erro continua com "Tentar de novo", sem o "Baixar o arquivo" que morreu. Pronta, ou um erro sem "Tentar de novo", fica como está (`aoAtualizar` em `guardada.ts`, com teste).

## Pausar sem a captura aberta (#426)

Se a pausa ou a retomada não tiver o ok do documento offscreen e ele não existir mais, a gravação vai na hora para o erro da captura perdida, em vez de seguir com o cronômetro contando sem gravar até a pessoa parar. Com o offscreen ainda aberto, nada muda (`aposPausaRecusada` em `captura-perdida.ts`, com teste).

## Popup reaberto depois do captcha (#428)

A janela do captcha fecha o popup, e o pedido do código segue no service worker. O popup que abre depois lê `loginPendente`: com o pedido andando (até 2 min), o "Enviar código" fica desligado; quando o código chega, ele passa sozinho para a tela do código; se o pedido falhou, mostra o erro que o service worker guardou e limpa (`faseDoLogin` em `login-pendente.ts`, com teste).

## Internet fora por muito tempo no ao vivo (#430)

O servidor fecha a reunião ao vivo depois de 15 min sem sinal e não diz se foi abandono ou se a pessoa parou no app. Se o último contato com o servidor foi há 10 min ou mais, o `LiveUploader` trata o fechamento como `abandonada`: a gravação continua aqui e vai inteira no fim, em vez de parar e jogar fora o que veio depois da queda. A parcial fechada pelo servidor vira uma reunião e a inteira outra (`SEM_CONTATO_ABANDONO_MS` em `live.ts`, com teste).

## Gravação de outra conta (#432)

A gravação guarda o e-mail da conta logada quando começou. Se o envio falhou e agora outra conta está logada, o popup não oferece "Tentar de novo": avisa de quem é a gravação e pede para entrar nessa conta. Baixar o arquivo e Descartar continuam. O background também recusa o reenvio, então o envio automático ao entrar não manda o áudio para a conta errada. Gravações feitas antes desta versão, sem conta guardada, seguem como antes. Tela: `docs/design/extensao/07c-erro-envio-outra-conta.svg`.

## Baixar depois de reabrir o Chrome (#434)

O link "Baixar o arquivo" usa o endereço do documento offscreen, que some quando o Chrome fecha ou a extensão atualiza. Sem ele, a tela de erro de envio confere se há gravação guardada no IndexedDB (#418) e mostra o botão mesmo assim. No clique, o popup lê o áudio guardado e baixa com o mesmo nome. A tela não muda: o botão é o mesmo de `docs/design/extensao/07b-erro-envio.svg`.

## Texto da gravação guardada (#436)

A tela de erro de envio dizia que o áudio ficava guardado só "enquanto o Chrome estiver aberto". Desde o #418 ele sobrevive ao Chrome fechar, então o texto agora é "O áudio fica guardado neste computador até ser enviado ou descartado." Telas: `docs/design/extensao/07b-erro-envio.svg` e `07c-erro-envio-outra-conta.svg`.

## Gravação guardada aos poucos (#439)

Sem o ao vivo (plano Grátis), ou depois que ele caiu, o offscreen guarda no IndexedDB, a cada 30 s, só os trechos novos da gravação (chaves `gravando-000001`...) e, em `gravando`, o título, o tipo e o tempo gravado. Se o Chrome fechar, travar ou a extensão atualizar no meio, ao reabrir a gravação vira o erro de envio com "Tentar de novo", "Baixar o arquivo" e "Descartar", com o tempo do último trecho salvo. Perde-se no máximo os últimos 30 s. Os trechos saem quando a gravação para (a inteira toma o lugar deles), quando sobe, quando a pessoa descarta e quando começa outra. Com o ao vivo de pé nada muda: o servidor já tem o áudio. A tela é a mesma de `docs/design/extensao/07b-erro-envio.svg`, só com outra mensagem.

## Captura que cai com o Chrome aberto (#446)

Se o documento offscreen fecha no meio da gravação e a pessoa pausa, retoma ou para, a extensão olha os trechos guardados (#439). Com eles, a gravação vira o erro de envio com "Tentar de novo", "Baixar o arquivo" e "Descartar", com a mensagem "O Chrome fechou a captura do áudio no meio da gravação. O que foi gravado até ali ficou guardado e dá para enviar." Sem trechos (ao vivo de pé, ou menos de 30 s gravados), continua a captura perdida de antes. A tela é a mesma de `docs/design/extensao/07b-erro-envio.svg`.

## Enviar feedback (#473)

No fim da tela "Pronto para gravar" há o botão **Enviar feedback**. Ele abre uma tela com um campo de texto (até 2000 caracteres) e manda para `POST /api/feedback` o texto e um contexto curto: a versão da extensão e a plataforma da aba atual (`meet`, `teams`, `zoom` ou "fora de reunião"). Se o envio falhar, o texto continua no campo para tentar de novo. Depois de enviar, a tela de início mostra "Obrigado, recebemos seu feedback." uma vez. Design: `docs/design/extensao/02h-feedback.svg`.

## Minutos que restam hoje (#474)

Abaixo do uso do mês, o popup mostra "Restam 42 minutos hoje.", lido de `minutesToday` e `dailyLimit` em `GET /api/me` (rota da #455). Com menos de 15 minutos (o mesmo limite do app web), a linha fica em tom de aviso e diz que uma gravação mais longa vai ser recusada no envio; zerado, diz que o limite do dia recomeça amanhã. Sem esses campos (API antiga), a linha não aparece. O aviso de fim de cota na pílula passa a usar o menor entre o que resta do mês e o que resta hoje.

## Pendências
- Login com Google real: `launchWebAuthFlow` está pronto em `src/api.ts`; falta criar o client id (TODO em `src/config.ts`). Até lá, fora do demo, a tela Entrar mostra só o e-mail (#338, `mostrarGoogle` em `src/config.ts`).
- Login por e-mail com o captcha ligado: falta testar de ponta a ponta com a site key real (o domínio do app precisa estar na lista de hostnames do Turnstile).
- "Abrir na Ouvira" usa a rota real do app web, `/app/reuniao/?id={id}` (export estático do Next).
- Permissão do microfone: o Chrome pode fechar o popup ao pedir; marque de novo depois de permitir.
