import type { Metadata } from "next";
import { Suspense } from "react";
import { MeetingsView } from "@/components/app/MeetingsView";

export const metadata: Metadata = { title: "Reuniões · Ouvira" };

export default function AppHome() {
  return (
    <Suspense>
      <MeetingsView />
    </Suspense>
  );
}
