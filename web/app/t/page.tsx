import type { Metadata } from "next";
import { PublicTranscriptView } from "@/components/share/PublicTranscriptView";

/** Transcrição que vai por e-mail a quem participou da reunião (#317). O token vem no fragmento (`/t/#token`). */
export const metadata: Metadata = {
  title: "Transcrição da reunião · Ouvira",
  description: "Transcrição de reunião feita pela Ouvira.",
  robots: { index: false, follow: false },
  referrer: "no-referrer",
};

export default function TranscriptPage() {
  return <PublicTranscriptView />;
}
