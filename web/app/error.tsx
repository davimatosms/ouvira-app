"use client";

import { useEffect } from "react";
import { ErrorScreen } from "@/components/app/ErrorScreen";

/** Erro inesperado numa página (o layout raiz continua de pé). O detalhe vai só para o console. */
export default function ErrorPage({ error, reset }: { error: Error & { digest?: string }; reset: () => void }) {
  useEffect(() => {
    console.error(error);
  }, [error]);
  return <ErrorScreen reset={reset} />;
}
