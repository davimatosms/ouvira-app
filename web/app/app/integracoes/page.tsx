import { Suspense } from "react";
import { IntegracoesView } from "@/components/app/IntegracoesView";

export default function IntegracoesPage() {
  return (
    <Suspense>
      <IntegracoesView />
    </Suspense>
  );
}
