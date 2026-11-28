import type { SVGProps } from "react";

type P = SVGProps<SVGSVGElement>;
const base = { fill: "none", stroke: "currentColor", strokeWidth: 2.4, strokeLinecap: "round", strokeLinejoin: "round", "aria-hidden": true } as const;

export const CheckIcon = (p: P) => (
  <svg viewBox="0 0 24 24" {...base} {...p}>
    <path d="M5 12.5l4.5 4.5L19 7.5" />
  </svg>
);
export const ArrowIcon = (p: P) => (
  <svg viewBox="0 0 24 24" {...base} {...p}>
    <path d="M5 12h14M13 6l6 6-6 6" />
  </svg>
);
export const MailIcon = (p: P) => (
  <svg viewBox="0 0 24 24" {...base} strokeWidth={1.8} {...p}>
    <rect x="3" y="5" width="18" height="14" rx="2" />
    <path d="M3 7l9 6.5L21 7" />
  </svg>
);
export const LockIcon = (p: P) => (
  <svg viewBox="0 0 24 24" fill="currentColor" aria-hidden {...p}>
    <path d="M7 10V8a5 5 0 0 1 10 0v2h.5A2.5 2.5 0 0 1 20 12.5v6a2.5 2.5 0 0 1-2.5 2.5h-11A2.5 2.5 0 0 1 4 18.5v-6A2.5 2.5 0 0 1 6.5 10H7zm2.5 0h5V8a2.5 2.5 0 0 0-5 0v2zm2.5 4.5a1.5 1.5 0 0 0-.75 2.8V19h1.5v-1.7A1.5 1.5 0 0 0 12 14.5z" />
  </svg>
);
export const PlusIcon = (p: P) => (
  <svg viewBox="0 0 24 24" {...base} strokeWidth={2.2} {...p}>
    <path d="M5 12h14M12 5v14" />
  </svg>
);
export const MenuIcon = (p: P) => (
  <svg viewBox="0 0 24 24" {...base} strokeWidth={2.6} {...p}>
    <path d="M4 7h16M4 12h16M4 17h16" />
  </svg>
);
export const CloseIcon = (p: P) => (
  <svg viewBox="0 0 24 24" {...base} strokeWidth={2.6} {...p}>
    <path d="M6 6l12 12M18 6L6 18" />
  </svg>
);
export const LinkIcon = (p: P) => (
  <svg viewBox="0 0 24 24" {...base} strokeWidth={2.2} {...p}>
    <path d="M10 14a4 4 0 0 0 5.7 0l3-3a4 4 0 0 0-5.7-5.7l-1 1M14 10a4 4 0 0 0-5.7 0l-3 3A4 4 0 0 0 11 18.7l1-1" />
  </svg>
);
export const WaveIcon = (p: P) => (
  <svg viewBox="0 0 24 24" {...base} strokeWidth={3} {...p}>
    <path d="M6 10v4M12 7v10M18 11v2" />
  </svg>
);
export const UploadIcon = (p: P) => (
  <svg viewBox="0 0 24 24" {...base} strokeWidth={3} {...p}>
    <path d="M12 18V7M7 11l5-5 5 5" />
  </svg>
);
export const TaskIcon = (p: P) => (
  <svg viewBox="0 0 24 24" {...base} strokeWidth={2} {...p}>
    <rect x="6" y="6" width="12" height="12" rx="3" />
  </svg>
);
export const LinesIcon = (p: P) => (
  <svg viewBox="0 0 24 24" {...base} strokeWidth={1.8} {...p}>
    <path d="M6 8h12M6 13h12M6 18h7" />
  </svg>
);
