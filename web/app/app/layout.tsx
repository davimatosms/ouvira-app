import type { Metadata } from "next";
import { AppProvider } from "@/components/app/AppProvider";
import { ShellGate } from "@/components/app/Shell";

export const metadata: Metadata = {
  title: "Ouvira · Minhas reuniões",
  robots: { index: false, follow: false },
};

export default function AppLayout({ children }: { children: React.ReactNode }) {
  return (
    <AppProvider>
      <ShellGate>{children}</ShellGate>
    </AppProvider>
  );
}
