import { Suspense } from "react";
import { MeetingsView } from "@/components/app/MeetingsView";

export default function AppHome() {
  return (
    <Suspense>
      <MeetingsView />
    </Suspense>
  );
}
