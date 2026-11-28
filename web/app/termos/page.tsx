import type { Metadata } from "next";
import { LegalLayout } from "@/components/sections/LegalLayout";

export const metadata: Metadata = {
  title: "Termos de uso · Ouvira",
  description: "Termos de uso do beta gratuito da Ouvira: o que oferecemos, o que esperamos de quem grava e os limites do serviço.",
  alternates: { canonical: "/termos" },
};

export default function Termos() {
  return (
    <LegalLayout
      title="Termos de uso"
      updated="28 de novembro de 2026"
      intro="Ao usar a Ouvira, você concorda com o que está aqui. Escrevemos em português normal, sem juridiquês."
    >
      <h2>O que é a Ouvira</h2>
      <p>Um serviço que transcreve reuniões em português, separa quem falou, e gera resumo, decisões e tarefas. Você envia um arquivo de áudio ou grava com a extensão do Chrome (Meet e Teams). Não há bot entrando na sua call.</p>

      <h2>Beta gratuito, sem garantia</h2>
      <ul>
        <li>O serviço é gratuito durante o beta e as vagas são limitadas.</li>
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
      <p>O conteúdo das suas reuniões é seu. Usamos só para prestar o serviço, como explicado na <a href="/privacidade">política de privacidade</a>: o áudio é apagado depois do processamento, os dados ficam no seu perfil e nada é usado para treinar IA.</p>

      <h2>Sua conta</h2>
      <p>Cuide do seu acesso. Você pode pedir a exclusão da conta e dos dados a qualquer momento. Podemos suspender contas que abusem do serviço, por exemplo para consumir a cota de outras pessoas.</p>

      <h2>Limite de responsabilidade</h2>
      <p>Como o serviço é um beta gratuito, ele é oferecido como está. Dentro do que a lei permitir, não nos responsabilizamos por perdas decorrentes de indisponibilidade, erros de transcrição ou do uso que você fizer dos resultados.</p>

      <h2>Mudanças e contato</h2>
      <p>Podemos atualizar estes termos e avisaremos por e-mail quando for relevante. Dúvidas: <a href="mailto:contato@ouvira.app">contato@ouvira.app</a>. {/* TODO: trocar pelo e-mail real de contato e definir foro e dados da empresa. */}</p>
    </LegalLayout>
  );
}
