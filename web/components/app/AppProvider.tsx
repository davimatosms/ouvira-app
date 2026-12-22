"use client";

import { AnimatePresence, m } from "motion/react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from "react";
import type { ReactNode } from "react";
import { MotionProvider } from "@/components/ui/MotionProvider";
import { IS_DEMO, api, getToken, renovarSessao } from "@/lib/api";
import { INTERVALO_CONFERIR_MS } from "@/lib/sessao";
import { watchMeeting } from "@/lib/events";
import { EASE_SOFT } from "@/lib/tokens";
import type { Live, Me, MeetingSummary, QueueInfo } from "@/lib/types";
import { LogoLoading } from "@/components/ui/Logo";
import { AlertIcon, CheckIcon, CloseIcon } from "./icons";

/** sucesso (ok), aviso (warn) ou erro (err): ícone e cor vêm dos tokens. */
export type ToastTone = "ok" | "warn" | "err";
type Toast = { id: number; text: string; sub?: string; href?: string; tone: ToastTone };

const TOAST_TONE: Record<ToastTone, { cls: string; Icon: typeof CheckIcon; label: string }> = {
  ok: { cls: "bg-ok-soft text-ok", Icon: CheckIcon, label: "Sucesso" },
  warn: { cls: "bg-warn-soft text-warn", Icon: AlertIcon, label: "Aviso" },
  err: { cls: "bg-err-soft text-err", Icon: CloseIcon, label: "Erro" },
};

type Ctx = {
  me: Me | null;
  refreshMe: () => Promise<void>;
  setName: (n: string) => void;
  logout: () => Promise<void>;
  uploadOpen: boolean;
  openUpload: () => void;
  closeUpload: () => void;
  recordOpen: boolean;
  openRecord: () => void;
  closeRecord: () => void;
  feedbackOpen: boolean;
  openFeedback: () => void;
  closeFeedback: () => void;
  /** A pergunta de feedback já abriu sozinha: não tenta de novo nesta visita (o servidor também lembra). */
  feedbackPrompted: () => void;
  toast: (t: Omit<Toast, "id">) => void;
  /** Muda a cada vez que uma reunião termina (listas recarregam). */
  tick: number;
  unread: number;
  clearUnread: () => void;
  bump: () => void;
  /** Andamento ao vivo (SSE) das reuniões em fila ou processamento, por id. */
  live: Record<string, Live>;
  /** Passa a acompanhar uma reunião recém-enviada ou reprocessada. */
  track: (id: string, title: string, queue?: QueueInfo) => void;
};

/** Marca, só nesta aba, que as boas-vindas foram encerradas mesmo sem a API confirmar (não reabrem em loop). */
export const ONBOARDING_SKIP_KEY = "ouvira:onboarding-skip";

const AppCtx = createContext<Ctx | null>(null);
export function useApp() {
  const c = useContext(AppCtx);
  if (!c) throw new Error("useApp fora do AppProvider");
  return c;
}

export function AppProvider({ children }: { children: ReactNode }) {
  const router = useRouter();
  const [me, setMe] = useState<Me | null>(null);
  const [ready, setReady] = useState(false);
  const [uploadOpen, setUploadOpen] = useState(false);
  const [recordOpen, setRecordOpen] = useState(false);
  const [feedbackOpen, setFeedbackOpen] = useState(false);
  const [toasts, setToasts] = useState<Toast[]>([]);
  const [tick, setTick] = useState(0);
  const [unread, setUnread] = useState(0);
  const pending = useRef<Map<string, string>>(new Map());
  const watching = useRef<Map<string, () => void>>(new Map());
  const [live, setLive] = useState<Record<string, Live>>({});
  const nextId = useRef(1);

  const refreshMe = useCallback(async () => {
    try {
      setMe(await api.me());
    } catch {
      /* mantém o último valor */
    }
  }, []);

  const openFeedback = useCallback(() => setFeedbackOpen(true), []);
  const feedbackPrompted = useCallback(() => setMe((m) => (m ? { ...m, feedbackPrompt: false } : m)), []);

  useEffect(() => {
    let alive = true;
    (async () => {
      if (!getToken()) {
        router.replace("/entrar/");
        return;
      }
      try {
        const u = await api.me();
        if (!alive) return;
        setMe(u);
        setReady(true);
      } catch {
        if (alive) router.replace("/entrar/");
      }
    })();
    return () => {
      alive = false;
    };
  }, [router]);

  // Sessão de 7 dias: ao abrir o app, a cada 3 horas e ao voltar para a aba, troca o token se faltam menos de 3 dias.
  useEffect(() => {
    if (!ready || IS_DEMO) return;
    void renovarSessao();
    const timer = setInterval(() => void renovarSessao(), INTERVALO_CONFERIR_MS);
    const onVisible = () => {
      if (document.visibilityState === "visible") void renovarSessao();
    };
    document.addEventListener("visibilitychange", onVisible);
    return () => {
      clearInterval(timer);
      document.removeEventListener("visibilitychange", onVisible);
    };
  }, [ready]);

  const toast = useCallback((t: Omit<Toast, "id">) => {
    const id = nextId.current++;
    setToasts((l) => [...l, { ...t, id }]);
    setTimeout(() => setToasts((l) => l.filter((x) => x.id !== id)), 9000);
  }, []);

  // Real: um stream SSE por reunião em andamento. Demo: consulta a lista.
  const track = useCallback(
    (id: string, title: string, queue?: QueueInfo) => {
      if (IS_DEMO || watching.current.has(id)) return;
      setLive((l) => ({ ...l, [id]: { status: "QUEUED", step: 1, progress: 0, queuePosition: queue?.queuePosition, etaText: queue?.etaText } }));
      const stop = watchMeeting(id, (e) => {
        setLive((l) => ({ ...l, [id]: { ...l[id], ...e } }));
        if (e.status === "DONE" || e.status === "FAILED") {
          watching.current.delete(id);
          setTick((t) => t + 1);
          if (e.status === "DONE") {
            setUnread((n) => n + 1);
            toast({ text: "Sua reunião está pronta", sub: title, href: `/app/reuniao/?id=${encodeURIComponent(id)}`, tone: "ok" });
            void refreshMe();
          } else {
            toast({ text: "Não foi possível processar", sub: title, href: `/app/reuniao/?id=${encodeURIComponent(id)}`, tone: "err" });
          }
        }
      });
      watching.current.set(id, stop);
    },
    [toast, refreshMe],
  );

  useEffect(() => {
    if (!ready) return;
    if (!IS_DEMO) {
      let alive = true;
      api.listMeetings().then(
        (list) => {
          if (!alive) return;
          for (const mt of list) if (mt.status === "QUEUED" || mt.status === "PROCESSING") track(mt.id, mt.title);
        },
        () => {},
      );
      const w = watching.current;
      return () => {
        alive = false;
        w.forEach((stop) => stop());
        w.clear();
      };
    }
    let stop = false;
    const check = async () => {
      let list: MeetingSummary[] = [];
      try {
        list = await api.listMeetings();
      } catch {
        return;
      }
      if (stop) return;
      const map = pending.current;
      let finished = false;
      for (const mt of list) {
        const active = mt.status === "PROCESSING" || mt.status === "QUEUED";
        if (active) map.set(mt.id, mt.title);
        else if (map.has(mt.id)) {
          map.delete(mt.id);
          if (mt.status === "DONE") {
            finished = true;
            setUnread((n) => n + 1);
            toast({ text: "Sua reunião está pronta", sub: `${mt.title} · ${Math.round(mt.durationSec / 60)} min`, href: `/app/reuniao/?id=${encodeURIComponent(mt.id)}`, tone: "ok" });
          }
        }
      }
      if (finished) {
        setTick((t) => t + 1);
        void refreshMe();
      }
    };
    void check();
    const iv = setInterval(check, 4000);
    return () => {
      stop = true;
      clearInterval(iv);
    };
  }, [ready, toast, refreshMe, track]);

  const logout = useCallback(async () => {
    await api.logout();
    router.replace("/entrar/");
  }, [router]);

  const value = useMemo<Ctx>(
    () => ({
      me,
      refreshMe,
      setName: (name) => setMe((u) => (u ? { ...u, name } : u)),
      logout,
      uploadOpen,
      openUpload: () => setUploadOpen(true),
      closeUpload: () => setUploadOpen(false),
      recordOpen,
      openRecord: () => setRecordOpen(true),
      closeRecord: () => setRecordOpen(false),
      feedbackOpen,
      openFeedback,
      closeFeedback: () => setFeedbackOpen(false),
      feedbackPrompted,
      toast,
      tick,
      unread,
      clearUnread: () => setUnread(0),
      bump: () => setTick((t) => t + 1),
      live,
      track,
    }),
    [me, refreshMe, logout, uploadOpen, recordOpen, feedbackOpen, openFeedback, feedbackPrompted, toast, tick, unread, live, track],
  );

  if (!ready) {
    return (
      <div className="grid min-h-dvh place-items-center bg-bg text-azul" role="status" aria-label="Carregando">
        <LogoLoading className="size-10 text-ink" />
      </div>
    );
  }

  return (
    <MotionProvider>
      <AppCtx.Provider value={value}>
        {children}
        <div className="pointer-events-none fixed inset-x-0 top-4 z-[90] flex flex-col items-center gap-3 px-4 sm:items-end sm:pr-6" aria-live="polite">
          <AnimatePresence>
            {toasts.map((t) => (
              <m.div key={t.id} layout initial={{ opacity: 0, y: -16, scale: 0.97 }} animate={{ opacity: 1, y: 0, scale: 1 }} exit={{ opacity: 0, x: 24 }} transition={{ duration: 0.4, ease: EASE_SOFT }} className="pointer-events-auto flex w-full max-w-[380px] items-center gap-3 rounded-lg border border-line bg-white p-4 shadow-card">
                {(() => {
                  const { cls, Icon, label } = TOAST_TONE[t.tone];
                  return (
                    <span role="img" aria-label={label} className={`grid size-10 shrink-0 place-items-center rounded-full ${cls}`}>
                      <Icon className="size-5" />
                    </span>
                  );
                })()}
                <div className="min-w-0 flex-1">
                  <p className="text-[15px] font-bold">{t.text}</p>
                  {t.sub && <p className="truncate text-[13px] text-mute">{t.sub}</p>}
                </div>
                {t.href && (
                  <Link href={t.href} onClick={() => setToasts((l) => l.filter((x) => x.id !== t.id))} className="shrink-0 rounded-md bg-azul px-3 py-1.5 text-[13px] font-medium text-white">
                    Abrir
                  </Link>
                )}
                <button type="button" aria-label="Dispensar" onClick={() => setToasts((l) => l.filter((x) => x.id !== t.id))} className="grid size-7 shrink-0 place-items-center rounded-full text-mute hover:bg-sand">
                  <CloseIcon className="size-4" />
                </button>
              </m.div>
            ))}
          </AnimatePresence>
        </div>
      </AppCtx.Provider>
    </MotionProvider>
  );
}
