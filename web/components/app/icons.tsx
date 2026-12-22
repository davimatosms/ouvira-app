import type { SVGProps } from "react";

type P = SVGProps<SVGSVGElement>;
const b = { viewBox: "0 0 24 24", fill: "none", stroke: "currentColor", strokeWidth: 1.5, strokeLinecap: "round", strokeLinejoin: "round", "aria-hidden": true } as const;
const mk = (d: string) => {
  const Icon = (p: P) => (
    <svg {...b} {...p}>
      <path d={d} />
    </svg>
  );
  return Icon;
};

export const MeetingsIcon = mk("M4 6h16M4 12h16M4 18h10");
export const CalendarIcon = mk("M5 6h14a1 1 0 0 1 1 1v12a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V7a1 1 0 0 1 1-1zM4 10h16M8 4v4M16 4v4");
export const TasksIcon = mk("M5 12.5l4.5 4.5L19 7.5");
export const AskIcon = mk("M21 12a8 8 0 0 1-11.6 7.1L4 20.5l1.4-4.9A8 8 0 1 1 21 12z");
export const UserIcon = mk("M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM4.5 20a7.5 7.5 0 0 1 15 0");
export const SearchIcon = mk("M11 18a7 7 0 1 0 0-14 7 7 0 0 0 0 14zM20 20l-4-4");
export const ChevronIcon = mk("M9 6l6 6-6 6");
export const ChevronLeftIcon = mk("M15 6l-6 6 6 6");
export const RefreshIcon = mk("M19 12a7 7 0 1 1-2-5M19 4v4h-4");
export const RepeatIcon = mk("M5 11V9a2 2 0 0 1 2-2h11M15 4l3 3-3 3M19 13v2a2 2 0 0 1-2 2H6M9 20l-3-3 3-3");
export const GearIcon = mk("M12 15.2a3.2 3.2 0 1 0 0-6.4 3.2 3.2 0 0 0 0 6.4zM10.4 3.5h3.2l.5 2.4 1.7.7 2-1.4 2.3 2.3-1.4 2 .7 1.7 2.4.5v3.2l-2.4.5-.7 1.7 1.4 2-2.3 2.3-2-1.4-1.7.7-.5 2.4h-3.2l-.5-2.4-1.7-.7-2 1.4-2.3-2.3 1.4-2-.7-1.7-2.4-.5v-3.2l2.4-.5.7-1.7-1.4-2 2.3-2.3 2 1.4 1.7-.7z");
export const ClockIcon = mk("M12 7v5l3 2M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18z");
export const ShareIcon = mk("M12 4v11M7 9l5-5 5 5M5 14v4a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2v-4");
export const EditIcon = mk("M4 20h4L19 9l-4-4L4 16v4zM13.5 6.5l4 4");
export const TrashIcon = mk("M5 7h14M10 7V5h4v2M7 7l1 12h8l1-12M10 11v5M14 11v5");
export const InfoIcon = mk("M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM12 11v5M12 8v.01");
export const AlertIcon = mk("M12 4l9 16H3L12 4zM12 10v4M12 17.5v.01");
export const CopyIcon = mk("M9 9h10v11H9zM5 15V4h10");
export const LogoutIcon = mk("M15 4h3a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2h-3M10 8l-4 4 4 4M6 12h11");
export const FileIcon = mk("M7 3h7l5 5v13H7zM14 3v5h5");
export const DownloadIcon = mk("M12 4v11M7 11l5 5 5-5M5 20h14");
export const SendIcon = mk("M5 12h14M13 6l6 6-6 6");
export const SparkIcon = mk("M12 3l2 6 6 2-6 2-2 6-2-6-6-2 6-2z");
export const ExtensionIcon = mk("M10 4h4v3h3v4h-3v1a2 2 0 1 0 4 0v-1h0M4 10h3V7h3M4 10v10h10v-3");
export const BellIcon = mk("M6 17V11a6 6 0 1 1 12 0v6l1.5 2h-15zM10 21h4");
export const CloseIcon = mk("M6 6l12 12M18 6L6 18");
export const FlagIcon = mk("M6 21V4M6 4h11l-2.5 4.5L17 13H6");
export const MicIcon = mk("M12 3a3 3 0 0 0-3 3v6a3 3 0 0 0 6 0V6a3 3 0 0 0-3-3zM6 11a6 6 0 0 0 12 0M12 17v4");
export const FeedbackIcon = mk("M4 5h16v11H9l-5 4zM8 9h8M8 12.5h5");
export const CheckIcon = mk("M5 12.5l4.5 4.5L19 7.5");
export const LockIcon = mk("M7 11V8a5 5 0 0 1 10 0v3M6 11h12v9H6zM12 15v2");
export const CardIcon = mk("M3 7a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2zM3 10h18M7 15h3");
export const ChartIcon = mk("M4 20h16M7 16v-5M12 16V7M17 16v-8");
export const PlayIcon = mk("M8 5l11 7-11 7z");

export function GoogleG({ size = 20 }: { size?: number }) {
  return (
    <svg viewBox="0 0 24 24" width={size} height={size} aria-hidden>
      <path d="M22.56 12.25c0-.78-.07-1.53-.2-2.25H12v4.26h5.92c-.26 1.37-1.04 2.53-2.21 3.31v2.77h3.57c2.08-1.92 3.28-4.74 3.28-8.09z" fill="#4285F4" />
      <path d="M12 23c2.97 0 5.46-.98 7.28-2.66l-3.57-2.77c-.98.66-2.23 1.06-3.71 1.06-2.86 0-5.29-1.93-6.16-4.53H2.18v2.84C3.99 20.53 7.7 23 12 23z" fill="#34A853" />
      <path d="M5.84 14.09c-.22-.66-.35-1.36-.35-2.09s.13-1.43.35-2.09V7.07H2.18C1.43 8.55 1 10.22 1 12s.43 3.45 1.18 4.93l3.66-2.84z" fill="#FBBC05" />
      <path d="M12 5.38c1.62 0 3.06.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.18 7.07l3.66 2.84c.87-2.6 3.3-4.53 6.16-4.53z" fill="#EA4335" />
    </svg>
  );
}
export const UploadIcon = mk("M12 18V7M7 11l5-5 5 5M5 20h14");
export const LinkIcon = mk("M10 14a4 4 0 0 0 5.7 0l3-3a4 4 0 0 0-5.7-5.7l-1 1M14 10a4 4 0 0 0-5.7 0l-3 3A4 4 0 0 0 11 18.7l1-1");
export const PlusIcon = mk("M5 12h14M12 5v14");
export const MenuIcon = mk("M4 7h16M4 12h16M4 17h16");
export const ChevronDownIcon = mk("M6 9l6 6 6-6");
export const MoreIcon = mk("M5 12h.01M12 12h.01M19 12h.01");
export const PauseIcon = mk("M9 5v14M15 5v14");
/** Wi-fi cortado (#254: sem conexão). */
export const OfflineIcon = mk("M3 3l18 18M8.5 16.4a5 5 0 0 1 7 0M5 12.9a10 10 0 0 1 4.3-2.4M14.7 10.5A10 10 0 0 1 19 12.9M2 9.3a14.9 14.9 0 0 1 4.5-2.7M11 5.1a15 15 0 0 1 11 4.2M12 20h.01");
