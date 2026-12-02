import type { CSSProperties } from "react";

/** Nuvem: quatro elipses com degradê radial (sem filtro de blur, mais leve). Desliza devagar (landing.css). */
export function Cloud({ x, y, s = 1, dur = 60, dx = 48, del = 0, o = 0.8 }: { x: string; y: string; s?: number; dur?: number; dx?: number; del?: number; o?: number }) {
  return (
    <div
      aria-hidden
      className="ld-cloud"
      style={{ left: x, top: y, "--s": s, "--dur": `${dur}s`, "--dx": `${dx}px`, "--del": `${-del}s`, "--o": o } as CSSProperties}
    >
      <i style={{ left: "15%", top: "10%", width: "62%", height: "80%" }} />
      <i style={{ left: "0%", top: "32%", width: "50%", height: "62%" }} />
      <i style={{ left: "45%", top: "28%", width: "55%", height: "66%" }} />
      <i style={{ left: "28%", top: "0%", width: "44%", height: "70%" }} />
    </div>
  );
}
