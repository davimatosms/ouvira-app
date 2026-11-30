import type { Metadata } from "next";
import { MotionProvider } from "@/components/ui/MotionProvider";

export const metadata: Metadata = { title: "Entrar · Ouvira", robots: { index: false, follow: false } };

export default function EntrarLayout({ children }: { children: React.ReactNode }) {
  return <MotionProvider>{children}</MotionProvider>;
}
