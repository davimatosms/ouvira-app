# Robô: primeiro teste numa chamada real (modo de ensaio)

O robô (`bot/`) nunca entrou numa chamada de verdade. Este ensaio roda o robô no seu Mac, com Docker, contra uma reunião sua, sem API, sem agenda e sem servidor. Nada é enviado para lugar nenhum: o áudio e os screenshots ficam numa pasta do seu computador.

Leva uns 10 minutos (o primeiro `docker build` é o mais demorado).

## O que você precisa

- Docker Desktop aberto no Mac.
- Uma reunião de teste criada por você no **Google Meet** ou no **Microsoft Teams**, aberta no seu navegador, como anfitrião.
  - Zoom ainda não funciona no robô (o Zoom exige um app aprovado no Marketplace). Com link do Zoom o ensaio para na hora e diz isso.
  - No Teams, a reunião precisa aceitar convidados anônimos.
- Só pessoas que sabem do teste na chamada. O robô avisa no chat que está gravando.

## Passo a passo

No Terminal, na pasta do repositório:

```bash
docker build -t ouvira-bot-ensaio bot/
mkdir -p ensaio-robo
docker run --rm --shm-size=1g \
  -e BOT_TRIAL_URL="https://meet.google.com/xxx-xxxx-xxx" \
  -e BOT_TRIAL_SECONDS=60 \
  -v "$PWD/ensaio-robo:/data/bot" \
  ouvira-bot-ensaio 2>&1 | tee ensaio-robo/log.txt
```

Troque o link pelo da sua reunião.

1. Em alguns segundos, o "**Ouvira Notetaker (teste)**" pede para entrar. Admita na sua reunião.
2. Confira que ele postou no chat o aviso de que está gravando.
3. Fale por uns 30 segundos.
4. Depois de 60 segundos gravando, o robô sai sozinho e o comando termina.

Se ninguém admitir em 5 minutos, ele desiste (`NAO_ADMITIDO` no log).

### Variáveis do ensaio

| Variável | Padrão | O que faz |
|---|---|---|
| `BOT_TRIAL_URL` | (obrigatória) | Link da reunião (Meet ou Teams). Liga o modo de ensaio. |
| `BOT_TRIAL_SECONDS` | `60` | Quanto tempo grava depois de admitido (de 10 a 1800). |
| `BOT_TRIAL_ADMIT_MINUTES` | `5` | Quanto tempo espera alguém admitir (de 1 a 30). |

### Screenshots de diagnóstico

O robô salva screenshots `sessao-*.png` em `BOT_DEBUG_DIR` (padrão `/data/bot/debug`) para ajudar a entender uma falha. No servidor, ele apaga os que têm mais de `BOT_DEBUG_KEEP_DAYS` dias (padrão `7`, de 1 a 30) ao subir e depois uma vez por dia. O áudio guardado depois de uma falha de envio (`pendente-*`) e qualquer outro arquivo nunca são apagados por essa limpeza. No ensaio não há limpeza, para os screenshots ficarem à mão.

Sem `BOT_TRIAL_URL`, o robô funciona como no servidor: exige `OUVIRA_API_URL` e `BOT_API_TOKEN` e pergunta à API em que reunião entrar.

## O que conferir

Na pasta `ensaio-robo/`:

- `work/sessao-<número>.ogg`: o áudio. Abra no QuickTime ou no navegador e confira que dá para ouvir as vozes.
- `debug/`: um screenshot por fase, na ordem:
  `sessao-<número>-entrando-…png`, `…-sala-de-espera-…png`, `…-gravando-…png`, `…-saindo-…png`.
- `log.txt`: cada fase aparece como `Ensaio: fase …`. O fim normal é `Ensaio: fase SAIU`.

Deu certo se: ele entrou, você admitiu, o aviso apareceu no chat, o áudio tem as vozes e ele saiu sozinho.

## Conferir também: participantes, chat e silêncio

Depois do primeiro ensaio bom, faça um segundo, mais longo, para conferir o que só uma reunião real mostra. Use `-e BOT_TRIAL_SECONDS=150`: o robô lê o painel de pessoas ao começar a gravar, de novo a cada minuto e uma última vez antes de sair, então 150 segundos dão três leituras.

Antes de começar:

- Tenha pelo menos duas pessoas na chamada além do robô.
- **No Teams**, use uma reunião **agendada** com alguém convidado que **não** vai entrar. Essa pessoa aparece no painel em "Others invited" e não pode ir para a lista.

Durante o ensaio:

1. **Lista de participantes.** Peça para uma das pessoas sair antes do fim. No `log.txt`, perto do fim, deve aparecer:
   `Ensaio: 2 participante(s) vistos: [Ana Souza, Bruno Lima]`
   - Quem saiu antes do fim continua na lista.
   - O próprio robô e os sufixos como "(You)" ou "(Presenting)" não aparecem.
   - Os nomes estão completos, não iniciais do avatar nem textos como "Meeting host".
   - No Teams, quem só foi convidado não aparece, nem cabeçalhos como "In this meeting".
   - Se em vez disso aparecer `não consegui ler o painel de pessoas`, o robô não achou o painel. É falha segura (ninguém recebe o e-mail), mas o seletor precisa de ajuste: veja "Se der errado".
2. **Chat depois da leitura.** O robô abre o painel de pessoas e volta para o chat. O screenshot `…-saindo-…png` é tirado logo depois da última leitura: nele, o painel do chat deve estar aberto, não o de pessoas.
3. **Comando de saída.** Num terceiro ensaio, depois de pelo menos um minuto gravando, alguém digita `/sair-ouvira` no chat. O robô responde no chat ("Tudo certo: o Ouvira saiu e apagou esta gravação."), sai, e o log mostra `Ensaio: alguém digitou o comando de saída`. Se ele não responder, o chat ficou fechado depois da leitura do painel.
4. **Gravação em silêncio.** Num ensaio curto (`BOT_TRIAL_SECONDS=30`), todos ficam com o microfone desligado. No fim, o log mostra `Ensaio: fase ERRO (O robô gravou, mas não chegou som da reunião. Use a extensão nesta reunião.)`. Com alguém falando, essa linha não pode aparecer.

## Se der errado

Mande para o time, numa issue, o `log.txt` e os PNGs de `debug/` (não precisa mandar o áudio). Os screenshots mostram em que tela o robô travou; é com eles que o time ajusta os botões e textos que o robô procura (`GoogleMeetBot.Sel` e `TeamsBot.Sel`).

Problemas comuns:

- **`permission denied` ao gravar em `/data/bot`**: rode `chmod 777 ensaio-robo` e tente de novo.
- **O Meet diz que você não pode entrar nesta reunião**: a conta do Google Workspace pode estar bloqueando convidados de fora. Teste com uma reunião criada numa conta pessoal do Google.
- **O robô fica em `entrando` e nunca pede para entrar**: mande o screenshot `…-entrando-…png`; é provável que a tela do Meet ou do Teams tenha mudado.
- **O áudio veio mudo**: mande o `log.txt`; pode ser o PulseAudio dentro do container.
- **A lista de participantes veio vazia, incompleta ou com textos que não são nomes**: com a reunião aberta no seu Chrome, abra o painel de pessoas, clique com o botão direito num nome e escolha "Inspecionar". Mande um print do trecho do HTML em volta do nome (o item da lista e os atributos `role`, `aria-label` e `data-tid` dos elementos acima dele). É com isso que o time ajusta `GoogleMeetBot.Sel.PEOPLE_ITEMS` e `TeamsBot.Sel.PEOPLE_ITEMS`.

Depois de um ensaio bom no Meet e no Teams, o próximo passo (do Davi, na issue "Para o Davi: publicar a extensão e ligar o robô") é publicar a imagem do robô e ligá-lo no servidor.
