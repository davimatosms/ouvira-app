import type { Metadata } from "next";
import { LegalLayout } from "@/components/sections/LegalLayout";
import { Pendente } from "@/components/sections/Pendente";

export const metadata: Metadata = {
  title: "Privacidade · Ouvira",
  description: "Como a Ouvira trata seu áudio e seus dados: áudio apagado depois do processamento, nada usado para treinar IA e direitos da LGPD.",
  alternates: { canonical: "/privacidade" },
};

export default function Privacidade() {
  return (
    <LegalLayout
      title="Política de privacidade"
      updated="2 de dezembro de 2026"
      intro="Reunião tem conversa sensível, então vamos direto ao ponto: o que a Ouvira faz com seu áudio e seus dados, e o que você pode pedir."
    >
      <h2>Quem cuida dos seus dados</h2>
      <p>O controlador dos dados é <Pendente>razão social e CNPJ</Pendente>. Encarregado de dados (DPO): <Pendente>DPO</Pendente>.</p>

      <h2>O que guardamos</h2>
      <ul>
        <li><strong>Conta:</strong> seu e-mail e o que você preencher no perfil.</li>
        <li><strong>Resultado das reuniões:</strong> transcrição, resumo, decisões, tarefas e as perguntas que você faz sobre o histórico.</li>
        <li><strong>Lista de espera e convite:</strong> o e-mail que você deixa no site, usado só para avisar quando sua vaga abrir e mandar o convite do beta.</li>
        <li><strong>Feedback:</strong> a nota e o texto que você envia, a página onde estava e, se você marcar, a reunião anexada.</li>
      </ul>

      <h2>O áudio é apagado</h2>
      <p>O áudio fica no nosso servidor só o tempo do processamento. Quando a transcrição termina, o arquivo é apagado. Não mantemos cópia do áudio.</p>

      <h2>Seus dados ficam no seu perfil</h2>
      <p>Transcrições e resumos pertencem à conta de quem gravou. Ninguém além de você os vê, a não ser que você use o link de compartilhamento de um resumo. Esse link só existe se você criar, e você pode desativá-lo quando quiser.</p>

      <h2>Nada é usado para treinar IA</h2>
      <p>Não usamos o conteúdo das suas reuniões para treinar modelos, nem os nossos nem os de terceiros.</p>

      <h2>Com quem o conteúdo passa</h2>
      <p>Para transcrever e resumir, o áudio e o texto são enviados à <strong>Groq</strong>, nossa fornecedora de IA. A Groq não treina modelos com os dados que recebe. A separação de quem falou (diarização) roda no nosso próprio servidor. Não vendemos nem repassamos seus dados para publicidade.</p>

      <h2>Seus direitos (LGPD)</h2>
      <p>Pela Lei Geral de Proteção de Dados, você pode pedir a qualquer momento:</p>
      <ul>
        <li><strong>Acesso:</strong> saber quais dados temos sobre você.</li>
        <li><strong>Exportação:</strong> receber seus dados em formato que dê para levar para outro lugar.</li>
        <li><strong>Correção:</strong> ajustar o que estiver errado.</li>
        <li><strong>Exclusão:</strong> apagar sua conta e todas as suas reuniões.</li>
      </ul>
      <p>Para pedir, escreva para <Pendente>e-mail de contato</Pendente>.</p>

      <h2>Quem participa da reunião</h2>
      <p>Quem grava é responsável por avisar os participantes de que a conversa está sendo gravada e transcrita. A extensão oferece uma mensagem pronta para colar no chat da reunião. Se alguém que aparece em uma transcrição quiser seus dados removidos, fale com a pessoa que gravou ou com a gente.</p>

      <h2>Beta</h2>
      <p>A Ouvira está em beta fechado e gratuito. Podemos ajustar esta política conforme o produto evolui, e avisaremos por e-mail quando a mudança for relevante.</p>
    </LegalLayout>
  );
}
