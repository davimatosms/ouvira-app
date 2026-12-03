import type { Metadata } from "next";
import { PublicShareView } from "@/components/share/PublicShareView";

/** Página pública do link de compartilhar. O token vem no fragmento (`/c/#token`): nunca chega ao servidor nem aos logs. */
export const metadata: Metadata = {
  title: "Resumo compartilhado · Ouvira",
  description: "Resumo de reunião compartilhado pelo Ouvira.",
  robots: { index: false, follow: false },
  referrer: "no-referrer",
};

export default function SharePage() {
  return <PublicShareView />;
}
