import { PLAN_CATALOG } from "@/lib/plans";
import { SITE_URL } from "@/lib/site";
import { FAQ } from "./data";

const DESCRIPTION =
  "Transcrição de reuniões em português com quem falou o quê, resumo, decisões e tarefas. O assistente entra no Google Meet e no Microsoft Teams; Zoom e outras gravações entram por arquivo.";

/** Dados estruturados (JSON-LD) da landing: site, aplicativo com os planos e perguntas frequentes. */
export function StructuredData() {
  const data = {
    "@context": "https://schema.org",
    "@graph": [
      {
        "@type": "WebSite",
        "@id": `${SITE_URL}/#site`,
        url: `${SITE_URL}/`,
        name: "Ouvira",
        inLanguage: "pt-BR",
      },
      {
        "@type": "SoftwareApplication",
        "@id": `${SITE_URL}/#app`,
        name: "Ouvira",
        url: `${SITE_URL}/`,
        description: DESCRIPTION,
        applicationCategory: "BusinessApplication",
        operatingSystem: "Web",
        inLanguage: "pt-BR",
        image: `${SITE_URL}/og.png`,
        offers: PLAN_CATALOG.map((p) => ({
          "@type": "Offer",
          name: p.name,
          price: (p.priceMonthlyCents / 100).toFixed(2),
          priceCurrency: "BRL",
          url: `${SITE_URL}/#planos`,
        })),
      },
      {
        "@type": "FAQPage",
        "@id": `${SITE_URL}/#duvidas`,
        mainEntity: FAQ.map((f) => ({
          "@type": "Question",
          name: f.q,
          acceptedAnswer: { "@type": "Answer", text: f.a },
        })),
      },
    ],
  };
  // "<" vira < para o JSON nunca fechar a tag <script> antes da hora.
  const json = JSON.stringify(data).replace(/</g, "\\u003c");
  return <script type="application/ld+json" dangerouslySetInnerHTML={{ __html: json }} />;
}
