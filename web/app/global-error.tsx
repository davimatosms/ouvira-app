"use client";

import { useEffect } from "react";
import { ErrorScreen } from "@/components/app/ErrorScreen";
import { bricolage, inter } from "@/components/ui/fonts";
import "./globals.css";

/** Erro no próprio layout raiz: substitui o <html> inteiro, por isso traz fontes e estilos. */
export default function GlobalError({ error, reset }: { error: Error & { digest?: string }; reset: () => void }) {
  useEffect(() => {
    console.error(error);
  }, [error]);
  return (
    <html lang="pt-BR" className={`${inter.variable} ${bricolage.variable}`}>
      <body>
        <title>Algo deu errado · Ouvira</title>
        <ErrorScreen reset={reset} />
      </body>
    </html>
  );
}
