import type { Metadata } from "next";
import { LegalLayout } from "@/components/sections/LegalLayout";

export const metadata: Metadata = {
  title: "Privacidade · Ouvira",
  description: "Como a Ouvira trata seu áudio e seus dados: áudio guardado na sua conta (7 dias no Grátis, 1 ano nos planos pagos; você apaga quando quiser), treino de IA só com o seu aceite, dados da agenda com Uso Limitado e direitos da LGPD.",
  alternates: { canonical: "/privacidade/" },
};

export default function Privacidade() {
  return (
    <LegalLayout
      title="Política de privacidade"
      updated="22 de dezembro de 2026"
      intro="Reunião tem conversa sensível, então vamos direto ao ponto: o que a Ouvira faz com seu áudio e seus dados, e o que você pode pedir."
    >
      <h2>Quem cuida dos seus dados</h2>
      <p>A Ouvira é operada por <strong>Davi Matos Marques Silva</strong>, pessoa física, em São José dos Campos/SP, que é o controlador dos dados tratados aqui. O encarregado pelo tratamento de dados (DPO) é o próprio Davi, pelo e-mail <a href="mailto:ajuda@ouvira.app">ajuda@ouvira.app</a>. Para assuntos gerais, escreva para <a href="mailto:contato@ouvira.app">contato@ouvira.app</a>.</p>

      <h2>O que guardamos</h2>
      <ul>
        <li><strong>Conta:</strong> seu nome e e-mail (do login com Google ou do código que enviamos por e-mail), o que você preencher no perfil e as preferências de e-mail.</li>
        <li><strong>Áudio das reuniões:</strong> o arquivo que você envia, grava pela extensão ou que o assistente da Ouvira grava na chamada, guardado na sua conta (veja abaixo).</li>
        <li><strong>Resultado das reuniões:</strong> transcrição, resumo, decisões, tarefas, tópicos, estatísticas de fala e as perguntas que você faz sobre o histórico.</li>
        <li><strong>Agenda:</strong> se você conectar o Google Agenda ou o Outlook, os dados das reuniões para as quais você foi convidado (veja “Dados da sua agenda”).</li>
        <li><strong>Participantes das reuniões agendadas:</strong> o nome com que cada pessoa apareceu na chamada e o e-mail dela, vindo do convite da agenda (veja “Quem participa da reunião”).</li>
        <li><strong>Lista de espera e convite:</strong> o e-mail que você deixa no site, usado só para avisar quando sua vaga abrir e mandar o convite do beta.</li>
        <li><strong>Feedback:</strong> a nota e o texto que você envia, a página onde estava e, se você marcar, a reunião anexada.</li>
        <li><strong>Equipes e integrações:</strong> as equipes de que você faz parte e, se você conectar Notion, Trello, Slack, webhooks ou o servidor MCP, o token de acesso a esse serviço, guardado cifrado.</li>
        <li><strong>Registros técnicos:</strong> endereço IP e dados do navegador, por um tempo curto, para segurança e para limitar abusos. As métricas de uso do site são contadas sem cookies e sem identificar você.</li>
      </ul>

      <h2>Por quanto tempo o áudio fica guardado</h2>
      <p>Depois do processamento, o áudio continua na sua conta. No plano <strong>Grátis</strong> ele é guardado por <strong>7 dias</strong>; nos <strong>planos pagos</strong>, por <strong>1 ano</strong>, e só os planos pagos deixam você ouvir a reunião de novo, no trecho exato de cada fala. O áudio é apagado automaticamente quando o prazo acaba; a transcrição e o resumo continuam. Se você voltar para o Grátis, os áudios guardados passam a valer pelo prazo de 7 dias a partir daquele dia, e avisamos você na página de planos. Você pode <strong>apagar o áudio de uma reunião a qualquer momento</strong>, e excluir a reunião ou a conta apaga o áudio junto. Só quem gravou ouve o áudio: nem os membros de uma equipe, nem quem abre um link de compartilhamento, nem os participantes que recebem a transcrição têm acesso a ele.</p>

      <h2>Seus dados ficam no seu perfil</h2>
      <p>Transcrições e resumos pertencem à conta de quem gravou. Ninguém além de você os vê, a não ser que você compartilhe: com o link de um resumo (que você cria, pode desativar e pode limitar a 1, 7 ou 30 dias) ou com uma equipe, caso em que os membros leem a transcrição, o resumo e as tarefas daquela reunião. Ao sair da equipe, o que você compartilhou sai junto. A exceção são as reuniões agendadas em que o assistente da Ouvira entrou: quem participou recebe a transcrição, como explicado abaixo.</p>

      <h2>Dados da sua agenda</h2>
      <p>Se você conectar o <strong>Google Agenda</strong> ou o <strong>Outlook</strong>, a Ouvira lê os eventos para os quais você foi convidado: título, início e fim, link da chamada (Meet, Teams ou Zoom), organizador e lista de convidados. Usamos esses dados para mostrar suas próximas reuniões, para o assistente entrar nas reuniões que você escolher e para enviar a transcrição só a quem participou. Nas reuniões da sua agenda, e só quando você liga essa opção na reunião, a Ouvira adiciona o e-mail do assistente como convidado, para ele entrar sem esperar na sala de espera. Numa reunião organizada por outra pessoa, isso só acontece se o organizador deixar os convidados chamarem outras pessoas, e os outros convidados passam a ver o assistente na lista. É a única alteração que fazemos: a Ouvira nunca apaga eventos nem muda título, horário, descrição ou outros convidados, e não lê outras agendas, contatos ou e-mails.</p>
      <p>O uso e a transferência, para qualquer outro aplicativo, de informações recebidas das APIs do Google seguem a <a href="https://developers.google.com/terms/api-services-user-data-policy" rel="noopener noreferrer" target="_blank">Política de Dados do Usuário dos Serviços de API do Google</a>, incluindo os requisitos de Uso Limitado. Na prática:</p>
      <ul>
        <li>usamos os dados do Google só para oferecer e melhorar os recursos da agenda que você vê na Ouvira;</li>
        <li>não vendemos esses dados, não os usamos para publicidade e não os repassamos a terceiros, a não ser quando necessário para prestar o serviço, para cumprir a lei ou com a sua permissão;</li>
        <li>não usamos esses dados para treinar modelos de IA, nossos ou de terceiros;</li>
        <li>ninguém da Ouvira lê esses dados, a não ser com a sua permissão, para investigar um problema de segurança, para cumprir a lei ou de forma agregada e anônima para operar o serviço.</li>
      </ul>
      <p>Ao desconectar a agenda, apagamos os eventos que tínhamos lido dela e o token de acesso. Você também pode tirar o acesso da Ouvira a qualquer momento nas configurações da sua conta Google ou Microsoft.</p>

      <h2>Treino de IA só com o seu aceite</h2>
      <p>Por padrão, <strong>nada do que você grava é usado para treinar modelos</strong>, nem os nossos nem os de terceiros. Em Conta e uso você pode, se quiser, autorizar que trechos das suas reuniões, sem nome e e-mail, ajudem a melhorar a transcrição em português. Essa escolha é opcional, vem desligada, fica registrada com a data e a versão do texto que você aceitou, e você pode desligar quando quiser: ao desligar, suas reuniões saem do treino. Os dados da agenda nunca entram nesse treino.</p>

      <h2>Com quem os dados passam</h2>
      <p>Não vendemos nem repassamos seus dados para publicidade. Usamos alguns fornecedores, só para prestar o serviço:</p>
      <ul>
        <li><strong>Groq:</strong> transcreve o áudio e gera o resumo. Não treina modelos com os dados que recebe. A separação de quem falou (diarização) e a busca nas perguntas rodam no nosso próprio servidor.</li>
        <li><strong>Hostinger:</strong> hospeda o servidor onde ficam o banco de dados e os áudios.</li>
        <li><strong>Brevo:</strong> envia os e-mails da Ouvira (código de acesso, avisos e transcrições).</li>
        <li><strong>Cloudflare:</strong> verificação contra robôs (Turnstile) em alguns formulários.</li>
        <li><strong>Google e Microsoft:</strong> login com Google e leitura da agenda, quando você conecta.</li>
        <li><strong>Notion, Trello, Slack, webhooks e MCP:</strong> só o que você mandar, tarefas ou resumo, e só quando você pedir ou configurar. O áudio nunca é enviado.</li>
      </ul>
      <p>Alguns desses fornecedores ficam fora do Brasil. Nesses casos, a transferência é feita para prestar o serviço que você pediu, com fornecedores que se comprometem a proteger os dados.</p>

      <h2>Quem participa da reunião</h2>
      <p>Quem grava é responsável por avisar os participantes de que a conversa está sendo gravada e transcrita. A extensão oferece uma mensagem pronta para colar no chat. Quando o assistente da Ouvira entra numa chamada, ele se apresenta no chat e sai se alguém digitar <strong>/sair-ouvira</strong> ou o remover; nesse caso, o que foi gravado é apagado.</p>
      <p>Nas reuniões agendadas em que o assistente entrou, cada pessoa que <strong>de fato participou</strong> da chamada recebe, depois do processamento, um e-mail com o link de uma página que mostra só a transcrição daquela reunião, sem o áudio. Quem foi convidado mas não entrou não recebe. Para isso, cruzamos o nome que aparece na chamada com a lista de convidados do evento. A base legal é o legítimo interesse de dar a quem participou o registro da própria conversa. Todo e-mail traz um link para <strong>descadastrar</strong>: depois disso, aquele endereço não recebe mais nenhuma transcrição da Ouvira. Guardamos só um código do endereço descadastrado (não o e-mail em si), para respeitar esse pedido.</p>
      <p>Em gravações sem o assistente (áudio enviado, gravação no navegador ou pela extensão), a transcrição só é enviada se quem gravou informar os e-mails dos participantes e pedir o envio. Quem gravou é responsável por informar apenas quem participou da conversa. O e-mail traz o link da transcrição, sem o áudio, e o mesmo link para descadastrar.</p>
      <p>Se você aparece numa transcrição e quer seus dados removidos, fale com a pessoa que gravou ou escreva para <a href="mailto:ajuda@ouvira.app">ajuda@ouvira.app</a>.</p>

      <h2>Seus direitos (LGPD)</h2>
      <p>Pela Lei Geral de Proteção de Dados, você pode pedir a qualquer momento:</p>
      <ul>
        <li><strong>Acesso:</strong> saber quais dados temos sobre você.</li>
        <li><strong>Exportação:</strong> receber seus dados em formato que dê para levar para outro lugar.</li>
        <li><strong>Correção:</strong> ajustar o que estiver errado.</li>
        <li><strong>Exclusão:</strong> apagar sua conta e todas as suas reuniões, com os áudios guardados.</li>
        <li><strong>Oposição e revogação:</strong> deixar de receber e-mails e retirar um consentimento que tenha dado.</li>
      </ul>
      <p>Para pedir, escreva para <a href="mailto:ajuda@ouvira.app">ajuda@ouvira.app</a>. Respondemos em até 15 dias. Você também pode reclamar à Autoridade Nacional de Proteção de Dados (ANPD).</p>

      <h2>Segurança</h2>
      <p>O tráfego é sempre cifrado (HTTPS), os tokens de integrações e agendas ficam guardados cifrados e o acesso ao servidor é restrito. Se acontecer um incidente que possa trazer risco a você, avisamos você e a ANPD.</p>

      <h2>Beta e mudanças</h2>
      <p>A Ouvira está em beta fechado e gratuito. Podemos ajustar esta política conforme o produto evolui, e avisaremos por e-mail quando a mudança for relevante.</p>
    </LegalLayout>
  );
}
