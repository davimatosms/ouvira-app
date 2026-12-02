import type { ReactNode } from "react";
import { MotionProvider } from "../ui/MotionProvider";
import { SmoothScroll } from "../ui/SmoothScroll";
import { bricolage } from "./fonts";
import "./landing.css";

/** Casca das páginas da landing (direção D): fonte de títulos, tokens .landing, Motion e rolagem suave. */
export function Landing({ children }: { children: ReactNode }) {
  return (
    <MotionProvider>
      <SmoothScroll />
      <div className={`landing ${bricolage.variable} font-sans`}>{children}</div>
    </MotionProvider>
  );
}
