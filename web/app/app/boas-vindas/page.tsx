import type { Metadata } from "next";
import { Welcome } from "@/components/app/Welcome";

export const metadata: Metadata = { title: "Boas-vindas · Ouvira" };

export default function BoasVindasPage() {
  return <Welcome />;
}
