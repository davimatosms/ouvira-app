import { Suspense } from "react";
import { PlansView } from "@/components/app/PlansView";

export default function PlanosPage() {
  return (
    <Suspense>
      <PlansView />
    </Suspense>
  );
}
