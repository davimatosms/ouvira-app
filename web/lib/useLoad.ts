"use client";

import { useCallback, useEffect, useRef, useState } from "react";

/** Carrega dados assíncronos; `key` muda → recarrega. Mantém o dado antigo enquanto recarrega. */
export function useLoad<T>(fn: () => Promise<T>, key: string) {
  const fnRef = useRef(fn);
  useEffect(() => {
    fnRef.current = fn;
  });
  const [n, setN] = useState(0);
  const [res, setRes] = useState<{ id: string; data?: T; error?: boolean } | null>(null);
  const id = `${key}|${n}`;

  useEffect(() => {
    let alive = true;
    fnRef.current().then(
      (data) => alive && setRes({ id, data }),
      () => alive && setRes((r) => ({ id, data: r?.data, error: true })),
    );
    return () => {
      alive = false;
    };
  }, [id]);

  const reload = useCallback(() => setN((x) => x + 1), []);
  const setData = useCallback((updater: (d: T | undefined) => T | undefined) => setRes((r) => ({ id: r?.id ?? "", data: updater(r?.data), error: r?.error })), []);
  return { data: res?.data, loading: res?.id !== id, error: !!res?.error && res.id === id, reload, setData };
}
