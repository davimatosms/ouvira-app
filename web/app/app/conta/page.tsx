import type { Metadata } from "next";
import { AccountView } from "@/components/app/AccountView";

export const metadata: Metadata = { title: "Conta · Ouvira" };

export default function ContaPage() {
  return <AccountView />;
}
