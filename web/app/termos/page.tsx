import type { Metadata } from "next";
import { LegalLayout } from "@/components/sections/LegalLayout";
import { Pendente } from "@/components/sections/Pendente";

export const metadata: Metadata = {
  title: "Termos de uso · Ouvira",
  description: "Termos de uso do beta gratuito da Ouvira: o que oferecemos, o que esperamos de quem grava e os limites do serviço.",
  alternates: { canonical: "/termos/" },
};

export default function Termos() {
  return (
    <LegalLayout
      title="Termos de uso"
      updated="4 de dezembro de 2026"
      intro="Ao usar a Ouvira, você concorda com o que está aqui. Escrevemos em português normal, sem juridiquês."
    >
      <h2>Quem oferece o serviço</h2>
      <p>A Ouvira é oferecida por <Pendente>razão social e CNPJ</Pendente>, com endereço em <Pendente>endereço</Pendente>.</p>

      <h2>O que é a Ouvira</h2>
      <p>Um serviço que transcreve reuniões em português, separa quem falou, e gera resumo, decisões e tarefas. Também deixa você ouvir a reunião de novo, perguntar sobre o histórico, compartilhar com uma equipe ou por link, ver o coach de fala e enviar tarefas e resumos para Notion, Trello e Slack. Você grava com a extensão do Chrome (Meet, Teams e Zoom web) ou importa um arquivo de áudio. Não há bot entrando na sua call.</p>

      <h2>Beta gratuito, sem garantia</h2>
      <ul>
        <li>O serviço é gratuito durante o beta, as vagas são limitadas e o acesso é só por convite. Cada convite cria uma conta e não pode ser repassado.</li>
        <li>Não garantimos disponibilidade. Ele pode ficar fora do ar, mudar ou ser encerrado.</li>
        <li>A capacidade diária é limitada. Quando a cota acaba, seu áudio entra na fila e o processamento pode ficar para o dia seguinte.</li>
        <li>Transcrições e resumos feitos por IA podem ter erros. Confira antes de tomar decisões importantes com base neles.</li>
      </ul>

      <h2>Sua responsabilidade ao gravar</h2>
      <ul>
        <li>Avise os participantes de que a reunião está sendo gravada e transcrita. A extensão oferece uma mensagem pronta para isso.</li>
        <li>Grave só o que você tem direito de gravar. Em alguns casos é preciso consentimento expresso.</li>
        <li>Não envie conteúdo ilegal nem use a Ouvira para prejudicar outras pessoas.</li>
      </ul>

      <h2>Seu conteúdo</h2>
      <p>O conteúdo das suas reuniões é seu. Usamos só para prestar o serviço, como explicado na <a href="/privacidade">política de privacidade</a>: o áudio fica guardado na sua conta por 7 dias no plano Grátis e por 1 ano nos planos pagos, que também permitem ouvir de novo (e você pode apagá-lo quando quiser, em qualquer plano), os dados ficam no seu perfil e nada é usado para treinar IA, a não ser que você aceite, de forma opcional e revogável, em Conta e uso.</p>
      <p>Quando você compartilha uma reunião com uma equipe ou por link, você decide quem lê e responde por isso. O áudio nunca é compartilhado: só quem gravou o ouve.</p>

      <h2>Sua conta</h2>
      <p>Cuide do seu acesso. Você pode pedir a exclusão da conta e dos dados a qualquer momento. Podemos suspender contas que abusem do serviço, por exemplo para consumir a cota de outras pessoas. Ao excluir a conta, apagamos as reuniões e os áudios guardados.</p>

      <h2>Limite de responsabilidade</h2>
      <p>Como o serviço é um beta gratuito, ele é oferecido como está. Dentro do que a lei permitir, não nos responsabilizamos por perdas decorrentes de indisponibilidade, erros de transcrição ou do uso que você fizer dos resultados.</p>

      <h2>Feedback</h2>
      <p>No beta você pode mandar comentários pelo botão “Enviar feedback”. Se escolher anexar a reunião aberta, a equipe vê de qual reunião se trata, só para investigar o problema.</p>

      <h2>Mudanças e contato</h2>
      <p>Podemos atualizar estes termos e avisaremos por e-mail quando for relevante. Dúvidas: <Pendente>e-mail de contato</Pendente>.</p>

      <h2>Foro</h2>
      <p>Estes termos seguem as leis brasileiras. Fica eleito o foro de <Pendente>foro</Pendente>, sem prejuízo do direito do consumidor de buscar o foro do seu domicílio.</p>
    </LegalLayout>
  );
}
