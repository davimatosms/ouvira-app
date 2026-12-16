import type { Metadata } from "next";
import { Suspense } from "react";
import { PlansView } from "@/components/app/PlansView";

export const metadata: Metadata = { title: "Planos · Ouvira" };

export default function PlanosPage() {
  return (
    <Suspense>
      <PlansView />
    </Suspense>
  );
}
