import type { Metadata } from "next";
import { ExtensionCaptchaView } from "@/components/app/ExtensionCaptchaView";

export const metadata: Metadata = {
  title: "Verificação da extensão · Ouvira",
  robots: { index: false, follow: false },
};

export default function ExtensaoCaptchaPage() {
  return <ExtensionCaptchaView />;
}
