import type { Metadata } from "next";
import { LegalLayout } from "@/components/sections/LegalLayout";
import { Pendente } from "@/components/sections/Pendente";

export const metadata: Metadata = {
  title: "Privacidade · Ouvira",
  description: "Como a Ouvira trata seu áudio e seus dados: áudio guardado na sua conta (7 dias no Grátis, 1 ano nos planos pagos; você apaga quando quiser), treino de IA só com o seu aceite e direitos da LGPD.",
  alternates: { canonical: "/privacidade/" },
};

export default function Privacidade() {
  return (
    <LegalLayout
      title="Política de privacidade"
      updated="4 de dezembro de 2026"
      intro="Reunião tem conversa sensível, então vamos direto ao ponto: o que a Ouvira faz com seu áudio e seus dados, e o que você pode pedir."
    >
      <h2>Quem cuida dos seus dados</h2>
      <p>O controlador dos dados é <Pendente>razão social e CNPJ</Pendente>. Encarregado de dados (DPO): <Pendente>DPO</Pendente>.</p>

      <h2>O que guardamos</h2>
      <ul>
        <li><strong>Conta:</strong> seu e-mail e o que você preencher no perfil, mais as preferências de e-mail.</li>
        <li><strong>Áudio das reuniões:</strong> o arquivo que você envia ou grava, guardado na sua conta (veja abaixo).</li>
        <li><strong>Resultado das reuniões:</strong> transcrição, resumo, decisões, tarefas, tópicos, estatísticas de fala e as perguntas que você faz sobre o histórico.</li>
        <li><strong>Lista de espera e convite:</strong> o e-mail que você deixa no site, usado só para avisar quando sua vaga abrir e mandar o convite do beta.</li>
        <li><strong>Feedback:</strong> a nota e o texto que você envia, a página onde estava e, se você marcar, a reunião anexada.</li>
        <li><strong>Equipes e integrações:</strong> as equipes de que você faz parte e, se você conectar Notion, Trello ou Slack, o token de acesso a esse serviço, guardado cifrado.</li>
      </ul>

      <h2>Por quanto tempo o áudio fica guardado</h2>
      <p>Depois do processamento, o áudio continua na sua conta. No plano <strong>Grátis</strong> ele é guardado por <strong>7 dias</strong>; nos <strong>planos pagos</strong>, por <strong>1 ano</strong>, e só os planos pagos deixam você ouvir a reunião de novo, no trecho exato de cada fala. O áudio é apagado automaticamente quando o prazo acaba; a transcrição e o resumo continuam. Se você voltar para o Grátis, os áudios guardados passam a valer pelo prazo de 7 dias a partir daquele dia, e avisamos você na página de planos. Você pode <strong>apagar o áudio de uma reunião a qualquer momento</strong>, e excluir a reunião ou a conta apaga o áudio junto. Só quem gravou ouve o áudio: nem os membros de uma equipe nem quem abre um link de compartilhamento têm acesso a ele.</p>

      <h2>Seus dados ficam no seu perfil</h2>
      <p>Transcrições e resumos pertencem à conta de quem gravou. Ninguém além de você os vê, a não ser que você compartilhe: com o link de um resumo (que você cria, pode desativar e pode limitar a 1, 7 ou 30 dias) ou com uma equipe, caso em que os membros leem a transcrição, o resumo e as tarefas daquela reunião. Ao sair da equipe, o que você compartilhou sai junto.</p>

      <h2>Treino de IA só com o seu aceite</h2>
      <p>Por padrão, <strong>nada do que você grava é usado para treinar modelos</strong>, nem os nossos nem os de terceiros. Em Conta e uso você pode, se quiser, autorizar que trechos das suas reuniões, sem nome e e-mail, ajudem a melhorar a transcrição em português. Essa escolha é opcional, vem desligada, fica registrada com a data e a versão do texto que você aceitou, e você pode desligar quando quiser: ao desligar, suas reuniões saem do treino.</p>

      <h2>Com quem o conteúdo passa</h2>
      <p>Para transcrever e resumir, o áudio e o texto são enviados à <strong>Groq</strong>, nossa fornecedora de IA. A Groq não treina modelos com os dados que recebe. A separação de quem falou (diarização) roda no nosso próprio servidor. Se você conectar o Notion, o Trello ou o Slack, enviamos a eles somente o que você mandar, tarefas ou resumo, e só quando você pedir; o áudio nunca é enviado. Não vendemos nem repassamos seus dados para publicidade.</p>

      <h2>Seus direitos (LGPD)</h2>
      <p>Pela Lei Geral de Proteção de Dados, você pode pedir a qualquer momento:</p>
      <ul>
        <li><strong>Acesso:</strong> saber quais dados temos sobre você.</li>
        <li><strong>Exportação:</strong> receber seus dados em formato que dê para levar para outro lugar.</li>
        <li><strong>Correção:</strong> ajustar o que estiver errado.</li>
        <li><strong>Exclusão:</strong> apagar sua conta e todas as suas reuniões, com os áudios guardados.</li>
      </ul>
      <p>Para pedir, escreva para <Pendente>e-mail de contato</Pendente>.</p>

      <h2>Quem participa da reunião</h2>
      <p>Quem grava é responsável por avisar os participantes de que a conversa está sendo gravada e transcrita. A extensão oferece uma mensagem pronta para colar no chat da reunião. Se alguém que aparece em uma transcrição quiser seus dados removidos, fale com a pessoa que gravou ou com a gente.</p>

      <h2>Beta</h2>
      <p>A Ouvira está em beta fechado e gratuito. Podemos ajustar esta política conforme o produto evolui, e avisaremos por e-mail quando a mudança for relevante.</p>
    </LegalLayout>
  );
}
