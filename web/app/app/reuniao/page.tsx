import { Suspense } from "react";
import { MeetingView } from "@/components/app/MeetingView";

export default function ReuniaoPage() {
  return (
    <Suspense>
      <MeetingView />
    </Suspense>
  );
}
