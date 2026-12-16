"use client";

import { useCallback, useEffect, useRef, useState } from "react";
import { EVENTO_RECONECTOU, EVENTO_TENTAR } from "./conexao";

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
  const error = !!res?.error && res.id === id;
  const errorRef = useRef(error);
  useEffect(() => {
    errorRef.current = error;
  });

  // #254: a conexão voltou, recarrega uma vez; enquanto não volta, só quem falhou tenta de novo.
  useEffect(() => {
    const tentar = () => { if (errorRef.current) reload(); };
    window.addEventListener(EVENTO_RECONECTOU, reload);
    window.addEventListener(EVENTO_TENTAR, tentar);
    return () => {
      window.removeEventListener(EVENTO_RECONECTOU, reload);
      window.removeEventListener(EVENTO_TENTAR, tentar);
    };
  }, [reload]);
  const setData = useCallback((updater: (d: T | undefined) => T | undefined) => setRes((r) => ({ id: r?.id ?? "", data: updater(r?.data), error: r?.error })), []);
  return { data: res?.data, loading: res?.id !== id, error, reload, setData };
}
