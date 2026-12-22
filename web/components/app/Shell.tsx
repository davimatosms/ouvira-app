"use client";

import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { useEffect, useRef, useState, useSyncExternalStore, type ReactNode } from "react";
import { Avatar, cx } from "@/components/ui/primitives";
import { Logo } from "@/components/ui/Logo";
import { SkipLink } from "@/components/ui/SkipLink";
import { atalhoDeAjuda, atalhoDeBusca, rotuloAtalho } from "@/lib/atalhos";
import { emCampoDeTexto } from "@/lib/campoDeTexto";
import { telaDoFeedback } from "@/lib/feedback";
import { FEATURES } from "@/lib/features";
import { hoursText, initials } from "@/lib/format";
import { ONBOARDING_SKIP_KEY, useApp } from "./AppProvider";
import { AtalhosModal } from "./AtalhosModal";
import { ConnectionBanner } from "./ConnectionBanner";
import { FeedbackModal } from "./FeedbackModal";
import { AskIcon, BellIcon, CalendarIcon, CardIcon, ChartIcon, CloseIcon, FeedbackIcon, LogoutIcon, MeetingsIcon, MenuIcon, MicIcon, SearchIcon, TasksIcon, UserIcon } from "./icons";
import { Kbd, ProgressBar, SoonBadge, buttonClass } from "./ui";
import { RecordModal } from "./RecordModal";
import { UploadModal } from "./UploadModal";

const NAV = [
  { href: "/app/", label: "Reuniões", Icon: MeetingsIcon, match: (p: string) => p === "/app/" || p === "/app" || p.startsWith("/app/reuniao") },
  { href: "/app/agenda/", label: "Agenda", Icon: CalendarIcon, match: (p: string) => p.startsWith("/app/agenda") },
  { href: "/app/tarefas/", label: "Tarefas", Icon: TasksIcon, match: (p: string) => p.startsWith("/app/tarefas") },
  { href: "/app/perguntar/", label: "Perguntar", Icon: AskIcon, match: (p: string) => p.startsWith("/app/perguntar"), soon: !FEATURES.ask },
  { href: "/app/planos/", label: "Planos", Icon: CardIcon, match: (p: string) => p.startsWith("/app/planos") },
  { href: "/app/conta/", label: "Conta e uso", Icon: UserIcon, match: (p: string) => p.startsWith("/app/conta") },
];
/** Só para quem a API marca como admin (ADMIN_EMAILS): métricas do beta, lista de espera e convites. */
const ADMIN_NAV = [
  { href: "/app/admin/", label: "Admin", Icon: ChartIcon, match: (p: string) => p.startsWith("/app/admin"), soon: false },
];

function AppLogo() {
  return (
    <Link href="/app/" className="flex items-center gap-2 rounded-md" aria-label="Ouvira, início">
      <Logo className="size-5 text-ink" listenClassName="text-azul" />
      <span className="font-display text-[18px] font-extrabold tracking-[-0.015em]">Ouvira</span>
      <span className="rounded border border-azul-line bg-azul-soft px-1.5 py-0.5 text-[10px] font-semibold leading-none text-azul-2">Beta</span>
    </Link>
  );
}

/** Conteúdo da barra lateral (fixa no desktop, gaveta no mobile). */
function SidebarBody({ path, onNavigate, onFeedback, onAtalhos }: { path: string; onNavigate?: () => void; onFeedback: () => void; onAtalhos: () => void }) {
  const { me, logout } = useApp();
  const name = me?.name ?? me?.email ?? "";
  const used = me?.usage.minutesUsed ?? 0;
  const limit = me?.usage.minutesLimit ?? 600;
  const month = new Date().toLocaleDateString("pt-BR", { month: "long" });
  return (
    <>
      <div className="flex h-[52px] shrink-0 items-center px-5">
        <AppLogo />
      </div>
      <p className="mt-3 px-5 text-[11px] font-semibold tracking-[0.08em] text-mute">MENU</p>
      <nav aria-label="Principal" className="mt-2 flex flex-col gap-0.5 px-3">
        {(me?.admin ? [...NAV, ...ADMIN_NAV] : NAV).map(({ href, label, Icon, match, soon }) => {
          const on = match(path);
          return (
            <Link key={href} href={href} onClick={onNavigate} aria-current={on ? "page" : undefined} className={cx("flex h-[30px] items-center gap-2.5 rounded-md px-2.5 text-[13px] transition-colors", on ? "bg-azul-soft font-semibold text-azul" : "font-medium text-ink hover:bg-sand")}>
              <Icon className={cx("size-4", on ? "text-azul" : "text-ink-2")} /> {label}
              {soon && <SoonBadge className="ml-auto" />}
            </Link>
          );
        })}
      </nav>
      <div className="mt-auto">
        {FEATURES.feedback && (
          <button type="button" onClick={onFeedback} className="mx-3 mb-3 flex h-[30px] items-center gap-2.5 rounded-md px-2.5 text-[13px] font-medium text-ink-2 hover:bg-sand">
            <FeedbackIcon className="size-4" /> Enviar feedback
          </button>
        )}
        <div className="border-t border-line px-5 py-3.5">
          <div className="flex items-center justify-between text-[12px] font-medium">
            <span className="text-ink-2">Uso em {month}</span>
            <span>{hoursText(used)} / {hoursText(limit)}</span>
          </div>
          <ProgressBar value={limit ? used / limit : 0} label="Minutos usados no mês" className="mt-2" />
        </div>
        <button type="button" onClick={onAtalhos} className="mx-3 mb-3 flex h-[30px] w-[calc(100%-24px)] items-center justify-between rounded-md px-2.5 text-[12px] font-medium text-mute hover:bg-sand hover:text-ink-2">
          Atalhos <Kbd>?</Kbd>
        </button>
        <div className="flex items-center gap-2.5 border-t border-line px-5 py-3.5">
          <Avatar letter={initials(name)} speaker={0} size={28} className="!bg-ceu !text-ink" />
          <div className="min-w-0 flex-1">
            <p className="truncate text-[13px] font-semibold">{me?.name ?? "Sem nome"}</p>
            <p className="truncate text-[12px] text-mute">{me?.email}</p>
          </div>
          <button type="button" onClick={() => void logout()} aria-label="Sair" title="Sair" className="grid size-8 place-items-center rounded-md text-mute hover:bg-sand">
            <LogoutIcon className="size-4" />
          </button>
        </div>
      </div>
    </>
  );
}

export function Shell({ children }: { children: ReactNode }) {
  const path = usePathname() ?? "/app/";
  const router = useRouter();
  const { openRecord, unread, clearUnread, feedbackOpen, openFeedback, closeFeedback } = useApp();
  const [atalhos, setAtalhos] = useState(false);
  const [drawer, setDrawer] = useState(false);
  const search = useRef<HTMLInputElement>(null);
  const menuBtn = useRef<HTMLButtonElement>(null);
  const drawerRef = useRef<HTMLElement>(null);
  const wasOpen = useRef(false);

  const atalho = useSyncExternalStore(semAssinatura, () => rotuloAtalho(navigator.platform), () => "⌘K");

  // "/" (fora de campos de texto), ⌘K e Ctrl+K focam a busca; "?" abre a lista de atalhos; Esc fecha a gaveta.
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (!e.defaultPrevented && atalhoDeBusca(e, emCampoDeTexto(e.target), !!document.querySelector('[aria-modal="true"]'))) {
        // No celular o campo do topo some; aí vale o campo da própria lista de reuniões, se estiver na tela.
        const alvo = [search.current, document.querySelector<HTMLInputElement>("[data-atalho-busca]")].find((el) => el && el.getClientRects().length > 0);
        if (alvo) {
          e.preventDefault();
          alvo.focus();
          alvo.select();
        }
      }
      if (!e.defaultPrevented && atalhoDeAjuda(e, emCampoDeTexto(e.target), !!document.querySelector('[aria-modal="true"]'))) {
        e.preventDefault();
        setDrawer(false);
        setAtalhos(true);
      }
      if (e.key === "Escape") setDrawer(false);
    };
    document.addEventListener("keydown", onKey);
    return () => document.removeEventListener("keydown", onKey);
  }, []);
  useEffect(() => {
    document.body.style.overflow = drawer ? "hidden" : "";
    return () => {
      document.body.style.overflow = "";
    };
  }, [drawer]);
  // Gaveta aberta: foco vai para dentro e o Tab fica preso nela. Ao fechar, volta ao botão do menu.
  useEffect(() => {
    if (!drawer) {
      if (wasOpen.current) menuBtn.current?.focus();
      wasOpen.current = false;
      return;
    }
    wasOpen.current = true;
    const node = drawerRef.current;
    node?.querySelector<HTMLElement>("button")?.focus();
    const onTab = (e: KeyboardEvent) => {
      if (e.key !== "Tab" || !node) return;
      const f = [...node.querySelectorAll<HTMLElement>('a[href],button:not([disabled]),input:not([disabled]),[tabindex="0"]')];
      if (!f.length) return;
      const first = f[0];
      const last = f[f.length - 1];
      if (e.shiftKey && document.activeElement === first) {
        e.preventDefault();
        last.focus();
      } else if (!e.shiftKey && document.activeElement === last) {
        e.preventDefault();
        first.focus();
      }
    };
    document.addEventListener("keydown", onTab);
    return () => document.removeEventListener("keydown", onTab);
  }, [drawer]);

  function onSearch(e: React.FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const q = search.current?.value.trim() ?? "";
    router.push(q ? `/app/?q=${encodeURIComponent(q)}` : "/app/");
  }

  return (
    <div className="min-h-dvh bg-bg lg:pl-[232px]">
      <SkipLink />
      <aside className="fixed inset-y-0 left-0 z-30 hidden w-[232px] flex-col border-r border-line bg-white lg:flex">
        <SidebarBody path={path} onFeedback={openFeedback} onAtalhos={() => setAtalhos(true)} />
      </aside>

      {drawer && (
        <div className="fixed inset-0 z-50 lg:hidden">
          <button type="button" aria-label="Fechar menu" onClick={() => setDrawer(false)} className="absolute inset-0 bg-ink/40" />
          <aside ref={drawerRef} role="dialog" aria-modal="true" aria-label="Menu" className="absolute inset-y-0 left-0 flex w-[260px] max-w-[85vw] flex-col border-r border-line bg-white">
            <button type="button" onClick={() => setDrawer(false)} aria-label="Fechar menu" className="absolute right-2 top-2 grid size-8 place-items-center rounded-md text-mute hover:bg-sand">
              <CloseIcon className="size-[18px]" />
            </button>
            <SidebarBody path={path} onNavigate={() => setDrawer(false)} onFeedback={() => { setDrawer(false); openFeedback(); }} onAtalhos={() => { setDrawer(false); setAtalhos(true); }} />
          </aside>
        </div>
      )}

      <header className="sticky top-0 z-20 flex h-[52px] items-center gap-3 border-b border-line bg-white px-4 sm:px-6">
        <button ref={menuBtn} type="button" onClick={() => setDrawer(true)} aria-label="Abrir menu" aria-expanded={drawer} className="grid size-8 place-items-center rounded-md text-ink-2 hover:bg-sand lg:hidden">
          <MenuIcon className="size-5" />
        </button>
        <form onSubmit={onSearch} role="search" className="relative hidden w-full max-w-[380px] sm:block">
          <SearchIcon className="pointer-events-none absolute left-3 top-1/2 size-4 -translate-y-1/2 text-mute" />
          <input ref={search} type="search" placeholder="Buscar reuniões, falas e tarefas" aria-label="Buscar reuniões, falas e tarefas" aria-keyshortcuts="/ Control+K Meta+K" onKeyDown={(e) => { if (e.key === "Escape") { e.preventDefault(); e.currentTarget.value = ""; e.currentTarget.blur(); } }} className="peer h-8 w-full rounded-md border border-line bg-bg pl-9 pr-24 text-[13px] placeholder:text-mute focus:border-azul focus:outline-none focus:ring-2 focus:ring-azul-soft [&::-webkit-search-cancel-button]:hidden" />
          <span aria-hidden className="pointer-events-none absolute right-2 top-1/2 flex -translate-y-1/2 items-center gap-1 peer-focus:hidden"><Kbd>/</Kbd><Kbd>{atalho}</Kbd></span>
          <span aria-hidden className="pointer-events-none absolute right-2 top-1/2 hidden -translate-y-1/2 peer-focus:block"><Kbd>Esc</Kbd></span>
        </form>
        <div className="ml-auto flex items-center gap-2">
          {FEATURES.feedback && !path.startsWith("/app/admin") && (
            // Fica no canto do cabeçalho, que é fixo: assim nunca cobre conteúdo. Some com modal ou gaveta aberta;
            // só fica transparente (e não oculto) para o foco poder voltar a ele quando o modal fecha.
            <button type="button" aria-haspopup="dialog" onClick={(e) => { e.currentTarget.focus(); openFeedback(); }} className="group flex h-11 min-w-11 items-center justify-center rounded-md [body:has([aria-modal=true])_&]:pointer-events-none [body:has([aria-modal=true])_&]:opacity-0">
              <span className="flex h-8 items-center gap-1.5 rounded-md border border-azul-line bg-azul-soft px-2.5 text-[13px] font-medium text-azul-2 group-hover:border-azul">
                <FeedbackIcon className="size-4" /> <span className="max-[359px]:sr-only">O que achou?</span>
              </span>
            </button>
          )}
          <Link href="/app/" onClick={clearUnread} aria-label={unread ? `${unread} reunião pronta` : "Notificações"} className="relative grid size-8 place-items-center rounded-md text-ink-2 hover:bg-sand">
            <BellIcon className="size-4" />
            {unread > 0 && <span className="absolute right-1.5 top-1.5 size-2 rounded-full bg-azul ring-2 ring-white" />}
          </Link>
          <button type="button" onClick={openRecord} className={buttonClass("primary", "md")}>
            <MicIcon className="size-4" /> <span className="hidden sm:inline">Gravar reunião</span><span className="sm:hidden">Gravar</span>
          </button>
        </div>
      </header>

      <ConnectionBanner />

      <main id="conteudo" tabIndex={-1} className="mx-auto w-full max-w-[1320px] px-4 pb-16 pt-5 focus:outline-none sm:px-7">{children}</main>

      <RecordModal />
      <UploadModal />
      {FEATURES.feedback && <FeedbackModal key={telaDoFeedback(path).context} open={feedbackOpen} onClose={closeFeedback} />}
      <AtalhosModal open={atalhos} onClose={() => setAtalhos(false)} />
    </div>
  );
}

/** Mostra o menu em todas as telas do app, menos nas boas-vindas. */
export function ShellGate({ children }: { children: ReactNode }) {
  const path = usePathname() ?? "";
  const router = useRouter();
  const { me } = useApp();
  const welcome = path.startsWith("/app/boas-vindas");
  // Quem já tinha sessão aberta antes das boas-vindas existirem também passa por elas uma vez.
  useEffect(() => {
    if (!welcome && me?.onboarded === false && !sessionStorage.getItem(ONBOARDING_SKIP_KEY)) router.replace("/app/boas-vindas/");
  }, [welcome, me?.onboarded, router]);
  if (welcome) return <>{children}</>;
  return <Shell>{children}</Shell>;
}

const semAssinatura = () => () => {};
