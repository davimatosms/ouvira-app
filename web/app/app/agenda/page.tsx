import type { Metadata } from "next";
import { Suspense } from "react";
import { AgendaView } from "@/components/app/AgendaView";

export const metadata: Metadata = { title: "Agenda · Ouvira" };

export default function AgendaPage() {
  return (
    <Suspense>
      <AgendaView />
    </Suspense>
  );
}
