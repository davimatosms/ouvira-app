import type { Metadata } from "next";
import { Suspense } from "react";
import { MeetingView } from "@/components/app/MeetingView";

export const metadata: Metadata = { title: "Reunião · Ouvira" };

export default function ReuniaoPage() {
  return (
    <Suspense>
      <MeetingView />
    </Suspense>
  );
}
