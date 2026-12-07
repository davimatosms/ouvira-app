import { Suspense } from "react";
import { AgendaView } from "@/components/app/AgendaView";

export default function AgendaPage() {
  return (
    <Suspense>
      <AgendaView />
    </Suspense>
  );
}
