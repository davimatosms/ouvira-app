import type { Metadata } from "next";
import { Suspense } from "react";
import { IntegracoesView } from "@/components/app/IntegracoesView";

export const metadata: Metadata = { title: "Integrações · Ouvira" };

export default function IntegracoesPage() {
  return (
    <Suspense>
      <IntegracoesView />
    </Suspense>
  );
}
