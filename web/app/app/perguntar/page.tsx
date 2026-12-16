import type { Metadata } from "next";
import { AskView } from "@/components/app/AskView";

export const metadata: Metadata = { title: "Perguntar · Ouvira" };

export default function PerguntarPage() {
  return <AskView />;
}
