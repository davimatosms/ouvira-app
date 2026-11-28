"use client";

import { LazyMotion, MotionConfig, domAnimation, useReducedMotion } from "motion/react";
import type { ReactNode } from "react";

/** Carrega só o necessário do Motion e zera as transições quando há preferência por menos movimento. */
export function MotionProvider({ children }: { children: ReactNode }) {
  const reduced = useReducedMotion();
  return (
    <LazyMotion features={domAnimation} strict>
      <MotionConfig reducedMotion="user" transition={reduced ? { duration: 0 } : undefined}>
        {children}
      </MotionConfig>
    </LazyMotion>
  );
}
