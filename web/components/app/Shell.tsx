"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { useState, type ReactNode } from "react";
import { cx } from "@/components/ui/primitives";
import { Avatar } from "@/components/ui/primitives";
import { hoursText, initials } from "@/lib/format";
import { useApp } from "./AppProvider";
import { Logo } from "@/components/ui/Logo";
import { FeedbackModal } from "./FeedbackModal";
import { AskIcon, BellIcon, FeedbackIcon, LogoutIcon, MeetingsIcon, TasksIcon, UserIcon } from "./icons";
import { FEATURES } from "@/lib/features";
import { ProgressBar, SoonBadge, buttonClass } from "./ui";
import { UploadModal } from "./UploadModal";

function PlusIcon({ className }: { className?: string }) {
  return (
    <svg viewBox="0 0 24 24" className={className} fill="none" stroke="currentColor" strokeWidth={2.4} strokeLinecap="round" aria-hidden>
      <path d="M5 12h14M12 5v14" />
    </svg>
  );
}

const NAV = [
  { href: "/app/", label: "Reuniões", Icon: MeetingsIcon, match: (p: string) => p === "/app/" || p.startsWith("/app/reuniao") },
  { href: "/app/tarefas/", label: "Tarefas", Icon: TasksIcon, match: (p: string) => p.startsWith("/app/tarefas") },
  { href: "/app/perguntar/", label: "Perguntar", Icon: AskIcon, match: (p: string) => p.startsWith("/app/perguntar"), soon: !FEATURES.ask },
  { href: "/app/conta/", label: "Conta", Icon: UserIcon, match: (p: string) => p.startsWith("/app/conta") },
];

function AppLogo() {
  return (
    <span className="flex items-center gap-2.5">
      <Link href="/app/" className="flex items-center gap-2.5 rounded-full" aria-label="Ouvira, início">
        <Logo variant="completo" className="h-8 w-auto text-ink" />
      </Link>
      <span className="rounded-full border border-azul-line bg-azul-soft px-2 py-[3px] text-[11px] font-bold leading-none text-azul-2">Beta</span>
    </span>
  );
}

export function Shell({ children }: { children: ReactNode }) {
  const path = usePathname() ?? "/app/";
  const { me, openUpload, logout, unread, clearUnread } = useApp();
  const name = me?.name ?? me?.email ?? "";
  const used = me?.usage.minutesUsed ?? 0;
  const limit = me?.usage.minutesLimit ?? 600;
  const [feedback, setFeedback] = useState(false);

  return (
    <div className="min-h-dvh bg-bg lg:pl-[264px]">
      <aside className="fixed inset-y-0 left-0 z-30 hidden w-[264px] flex-col border-r border-line bg-white px-4 pb-4 pt-6 lg:flex">
        <div className="px-2">
          <AppLogo />
        </div>
        <button type="button" onClick={openUpload} className={buttonClass("primary", "md", "mt-6 w-full")}>
          <PlusIcon className="size-[18px]" /> Enviar áudio
        </button>
        <nav aria-label="Principal" className="mt-6 flex flex-col gap-1">
          {NAV.map(({ href, label, Icon, match, soon }) => {
            const on = match(path);
            return (
              <Link key={href} href={href} aria-current={on ? "page" : undefined} className={cx("flex h-11 items-center gap-3 rounded-2xl px-3.5 text-[15px] font-semibold transition-colors", on ? "bg-azul-soft text-azul-2" : "text-ink-2 hover:bg-sand")}>
                <Icon className="size-5" /> {label}
                {soon && <SoonBadge className="ml-auto" />}
              </Link>
            );
          })}
        </nav>
        <div className="mt-auto">
          {FEATURES.feedback && (
            <button type="button" onClick={() => setFeedback(true)} className={buttonClass("secondary", "md", "mb-3 w-full")}>
              <FeedbackIcon className="size-[18px]" /> Enviar feedback
            </button>
          )}
          <div className="rounded-2xl border border-line bg-bg p-4">
            <p className="text-[12px] font-bold uppercase tracking-[0.08em] text-mute">Uso do mês</p>
            <p className="mt-1 text-[16px] font-bold">
              {hoursText(used)} <span className="font-medium text-mute">de {hoursText(limit)}</span>
            </p>
            <ProgressBar value={limit ? used / limit : 0} className="mt-2.5" />
          </div>
          <div className="mt-4 flex items-center gap-3 border-t border-line px-1 pt-4">
            <Avatar letter={initials(name)} speaker={0} size={40} />
            <div className="min-w-0 flex-1">
              <p className="truncate text-[14px] font-semibold">{me?.name ?? "Sem nome"}</p>
              <p className="truncate text-[12px] text-mute">{me?.email}</p>
            </div>
            <button type="button" onClick={() => void logout()} aria-label="Sair" title="Sair" className="grid size-9 place-items-center rounded-full text-mute hover:bg-sand">
              <LogoutIcon className="size-5" />
            </button>
          </div>
        </div>
      </aside>

      <header className="sticky top-0 z-30 flex h-14 items-center justify-between border-b border-line bg-bg/90 px-4 backdrop-blur-md lg:hidden">
        <AppLogo />
        <span className="flex items-center gap-1">
        {FEATURES.feedback && (
          <button type="button" onClick={() => setFeedback(true)} aria-label="Enviar feedback" title="Enviar feedback" className="grid size-10 place-items-center rounded-full text-ink-2">
            <FeedbackIcon className="size-5" />
          </button>
        )}
        <Link href="/app/" onClick={clearUnread} aria-label={unread ? `${unread} reunião pronta` : "Notificações"} className="relative grid size-10 place-items-center rounded-full text-ink-2">
          <BellIcon className="size-5" />
          {unread > 0 && <span className="absolute right-2 top-2 size-2.5 rounded-full bg-azul ring-2 ring-bg" />}
        </Link>
        </span>
      </header>

      <main className="mx-auto w-full max-w-[1180px] px-4 pb-32 pt-6 sm:px-8 lg:pb-16 lg:pt-10">{children}</main>

      <nav aria-label="Principal" className="fixed inset-x-0 bottom-0 z-40 grid grid-cols-4 border-t border-line bg-white/95 pb-[env(safe-area-inset-bottom)] backdrop-blur-md lg:hidden">
        {NAV.map(({ href, label, Icon, match, soon }) => {
          const on = match(path);
          return (
            <Link key={href} href={href} aria-current={on ? "page" : undefined} className={cx("relative flex h-16 flex-col items-center justify-center gap-1 text-[11px] font-semibold", on ? "text-azul" : "text-mute")}>
              {soon && <SoonBadge className="absolute top-1.5 left-[calc(50%+2px)] !px-1 !py-[3px] !text-[9px]" />}
              <Icon className="size-[22px]" /> {label}
            </Link>
          );
        })}
      </nav>
      <button type="button" onClick={openUpload} aria-label="Enviar áudio" className="fixed bottom-24 right-4 z-40 grid size-14 place-items-center rounded-full bg-azul hover:bg-azul-2 text-white shadow-glow transition-transform active:scale-95 lg:hidden">
        <PlusIcon className="size-6" />
      </button>

      <UploadModal />
      {FEATURES.feedback && <FeedbackModal open={feedback} onClose={() => setFeedback(false)} />}
    </div>
  );
}

/** Mostra o menu em todas as telas do app, menos nas boas-vindas. */
export function ShellGate({ children }: { children: ReactNode }) {
  const path = usePathname() ?? "";
  if (path.startsWith("/app/boas-vindas")) return <>{children}</>;
  return <Shell>{children}</Shell>;
}
