"use client";

import { AnimatePresence, m } from "motion/react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from "react";
import type { ReactNode } from "react";
import { MotionProvider } from "@/components/ui/MotionProvider";
import { api, getToken } from "@/lib/api";
import { EASE_SOFT } from "@/lib/tokens";
import type { Me, MeetingSummary } from "@/lib/types";
import { BellIcon, CloseIcon } from "./icons";
import { Spinner } from "./ui";

type Toast = { id: number; text: string; sub?: string; href?: string; tone?: "ok" | "info" };

type Ctx = {
  me: Me | null;
  refreshMe: () => Promise<void>;
  setName: (n: string) => void;
  logout: () => Promise<void>;
  uploadOpen: boolean;
  openUpload: () => void;
  closeUpload: () => void;
  toast: (t: Omit<Toast, "id">) => void;
  /** Muda a cada vez que uma reunião termina (listas recarregam). */
  tick: number;
  unread: number;
  clearUnread: () => void;
  bump: () => void;
};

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
  const [toasts, setToasts] = useState<Toast[]>([]);
  const [tick, setTick] = useState(0);
  const [unread, setUnread] = useState(0);
  const pending = useRef<Map<string, string>>(new Map());
  const nextId = useRef(1);

  const refreshMe = useCallback(async () => {
    try {
      setMe(await api.me());
    } catch {
      /* mantém o último valor */
    }
  }, []);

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

  const toast = useCallback((t: Omit<Toast, "id">) => {
    const id = nextId.current++;
    setToasts((l) => [...l, { ...t, id }]);
    setTimeout(() => setToasts((l) => l.filter((x) => x.id !== id)), 9000);
  }, []);

  // Acompanha reuniões em andamento e avisa quando ficam prontas.
  useEffect(() => {
    if (!ready) return;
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
  }, [ready, toast, refreshMe]);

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
      toast,
      tick,
      unread,
      clearUnread: () => setUnread(0),
      bump: () => setTick((t) => t + 1),
    }),
    [me, refreshMe, logout, uploadOpen, toast, tick, unread],
  );

  if (!ready) {
    return (
      <div className="grid min-h-dvh place-items-center bg-bg text-terra" role="status" aria-label="Carregando">
        <Spinner className="size-7" />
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
              <m.div key={t.id} layout initial={{ opacity: 0, y: -16, scale: 0.97 }} animate={{ opacity: 1, y: 0, scale: 1 }} exit={{ opacity: 0, x: 24 }} transition={{ duration: 0.4, ease: EASE_SOFT }} className="pointer-events-auto flex w-full max-w-[380px] items-center gap-3 rounded-2xl border border-line bg-white p-4 shadow-card">
                <span className="grid size-10 shrink-0 place-items-center rounded-full bg-ok-soft text-ok">
                  <BellIcon className="size-5" />
                </span>
                <div className="min-w-0 flex-1">
                  <p className="text-[15px] font-bold">{t.text}</p>
                  {t.sub && <p className="truncate text-[13px] text-mute">{t.sub}</p>}
                </div>
                {t.href && (
                  <Link href={t.href} onClick={() => setToasts((l) => l.filter((x) => x.id !== t.id))} className="shrink-0 rounded-full bg-terra px-4 py-2 text-[13px] font-bold text-white">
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
