import { EXTENSION_URL } from "@/lib/extension";
/** Textos e exemplos da landing (direção D). Mesmos dados do design: docs/design/landing-v2/landing_d.py. */

export const NAV_LINKS = [
  { href: "#como-funciona", label: "Como funciona" },
  { href: "#recursos", label: "Recursos" },
  { href: "#planos", label: "Planos" },
  { href: "#privacidade", label: "Privacidade" },
  { href: "#duvidas", label: "Dúvidas" },
];

export const MEETING = "Planejamento do Projeto X";
export const META = "Terça, 24 de novembro · 1 h 12 min · 3 falantes";
export const SPEAKER_NAMES = ["Bruna", "Caio", "Marcos"];

export const LINES = [
  { s: 0, t: "00:03:12", text: "Vamos revisar o prazo do Projeto X. Hoje a entrega está marcada para 12 de dezembro." },
  { s: 1, t: "00:03:20", text: "Acho difícil. A integração ainda depende da homologação do cliente." },
  { s: 2, t: "00:03:29", text: "Então a gente move para 26 de dezembro e congela o escopo no dia 5." },
];

/** Trechos da linha do tempo: [falante, peso]. */
export const PARTS: [number, number][] = [
  [0, 8], [1, 5], [0, 7], [2, 6], [1, 10], [0, 5], [2, 9], [1, 6], [0, 12], [2, 7], [1, 8], [0, 9], [2, 8],
];
export const SHARE = [46, 29, 25];

export const SUMMARY = [
  "Homologação do cliente prevista para a próxima semana.",
  "Escopo congelado a partir de 5 de dezembro.",
  "Marcos avisa o cliente ainda hoje.",
];
export const DECISIONS = ["Entrega movida de 12 para 26 de dezembro.", "Escopo congelado a partir de 5 de dezembro."];
export const TASKS = [
  { t: "Confirmar nova data com o cliente", owner: 2, due: "Hoje", done: true },
  { t: "Enviar ata para o time", owner: 0, due: "Amanhã", done: false },
  { t: "Congelar escopo no backlog", owner: 1, due: "5 dez", done: false },
  { t: "Revisar plano de testes", owner: 0, due: "8 dez", done: false },
];

/** Faixa de fatos: só o que já vale hoje. */
export const FACTS = [
  { icon: "lingua", t: "Português", d: "Transcrição, resumo e tarefas feitos para reuniões em português do Brasil." },
  { icon: "relogio", t: "Até 2 h", d: "Por reunião, num arquivo só. Quem falou o quê do começo ao fim." },
  { icon: "guardado", t: "Áudio guardado", d: "7 dias no Grátis e 1 ano nos planos pagos, na sua conta. Você apaga quando quiser." },
  { icon: "arquivo", t: "Qualquer gravação", d: EXTENSION_URL
    ? "Grave com a extensão no Meet, no Teams ou no Zoom. Já tem um áudio do celular? Importe o arquivo."
    : "O assistente grava no Meet e no Teams. Zoom ou áudio do celular? Importe o arquivo. A extensão do Chrome chega em breve." },
] as const;

/** Microcopy junto do CTA: só o que o beta cumpre (grátis, sem cartão, direto no navegador). */
export const CTA_NOTES = ["Grátis no beta", "Sem cartão de crédito", "Não precisa instalar: funciona no navegador"];

export const STEPS = [
  { t: "Conecte a agenda", d: "Ligue o Google Calendar ou o Outlook. O assistente da Ouvira entra sozinho nas reuniões do Meet e do Teams e avisa todos no chat.", soon: "" },
  { t: "Separamos quem fala", d: "Transcrevemos em português e separamos cada falante, com horário em cada fala.", soon: "" },
  { t: "Receba o resumo", d: "Resumo, decisões e tarefas prontos, com aviso por e-mail quando terminar.", soon: "" },
];

/** Recursos que já estão no ar. */
export const NEW_FEATURES = [
  { icon: "ask", t: "Perguntar com citações", d: "Pergunte em português sobre qualquer reunião e receba a resposta com o trecho original." },
  { icon: "mail", t: "Recapitulação por e-mail", d: "Logo depois da reunião, um e-mail com o resumo, as decisões e as tarefas de cada pessoa." },
  { icon: "semana", t: "Resumo da semana", d: "Todas as reuniões da semana num só texto: o que foi decidido e o que ficou pendente." },
  { icon: "fala", t: "Tempo de fala", d: "Quanto cada pessoa falou na reunião, para ver se todo mundo teve espaço." },
  { icon: "coach", t: "Coach de fala em PT-BR", d: "Dicas sobre ritmo, vícios de linguagem e interrupções, no seu jeito de falar português." },
  { icon: "enviar", t: "Notion, Trello e Slack", d: "Mande as tarefas e o resumo para as ferramentas que o seu time já usa." },
  { icon: "pasta", t: "Pastas de equipe", d: "Reúna as reuniões de um projeto ou time num lugar só, com quem você escolher." },
] as const;

export const PIPELINE = [
  { t: "Transcrevendo em português", state: "done" },
  { t: "Separando quem falou", state: "done" },
  { t: "Escrevendo resumo e tarefas", state: "doing" },
  { t: "Guardando o áudio na sua conta", state: "todo" },
] as const;

export const PRIVACY = [
  { t: "Áudio guardado na sua conta", d: "Fica 7 dias no plano Grátis e 1 ano nos planos pagos, que também deixam você ouvir de novo. Some sozinho no fim do prazo, e você pode apagar o áudio de uma reunião quando quiser; a transcrição continua." },
  { t: "Tudo na sua conta", d: "Transcrição e resumo ficam com quem gravou. Você apaga uma reunião, ou a conta inteira, quando quiser." },
  { t: "IA só com o seu aceite", d: "Nada é usado para treinar IA, a menos que você aceite. A opção é opcional, nasce desligada e você revoga quando quiser." },
  { t: "Não vendemos dados", d: "Seus dados não são vendidos nem repassados. E tudo conforme a LGPD." },
];

export const FAQ = [
  {
    q: "É de graça?",
    a: "Sim, durante o beta. A capacidade é limitada, então as vagas entram aos poucos: deixe seu e-mail na lista de espera e avisamos quando abrir.",
  },
  {
    q: "Como a Ouvira entra na reunião?",
    a: "Conecte o Google Calendar ou o Outlook: o assistente da Ouvira entra sozinho nas reuniões do Meet e do Teams, avisa todos no chat e qualquer participante pode tirá-lo. " +
      (EXTENSION_URL ? "Se preferir sem assistente, grave com a extensão do Chrome." : "Se preferir sem assistente, importe o arquivo de áudio ou vídeo. A extensão do Chrome chega em breve."),
  },
  { q: "Funciona com Zoom?", a: EXTENSION_URL
    ? "Sim, no Zoom web, com a extensão. O assistente no Zoom chega depois. Se você grava o Zoom no app, também dá para importar o arquivo de áudio ou vídeo."
    : "Sim, importando o arquivo: grave no próprio Zoom e envie o áudio ou o vídeo. A extensão do Chrome e o assistente no Zoom chegam em breve." },
  {
    q: "Quanto tempo leva?",
    a: "Alguns minutos. Se a cota diária de processamento já tiver acabado, sua reunião entra na fila e sai no dia seguinte. Pode fechar a aba: avisamos por e-mail quando o resumo estiver pronto.",
  },
  {
    q: "Meus dados estão seguros?",
    a: "O áudio fica guardado na sua conta por 7 dias no plano Grátis e por 1 ano nos planos pagos (ouvir de novo é do Pro), só você o ouve, e você pode apagá-lo quando quiser. A transcrição fica só no seu perfil. Nada é usado para treinar IA sem o seu aceite opcional, e você pode pedir exportação ou exclusão dos dados, como manda a LGPD.",
  },
  { q: "Preciso avisar os participantes?", a: "Sim. Quem grava precisa avisar quem está na reunião (e, em muitos casos, é uma obrigação)." },
];
