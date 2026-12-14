import type { Metadata } from "next";
import { WaitlistConfirmView } from "@/components/waitlist/WaitlistConfirmView";

/** Destino do link do e-mail da lista de espera: `/lista-de-espera/confirmar/?token=...`. */
export const metadata: Metadata = {
  title: "Confirmar lista de espera · Ouvira",
  robots: { index: false, follow: false },
  referrer: "no-referrer",
};

export default function WaitlistConfirmPage() {
  return <WaitlistConfirmView />;
}
