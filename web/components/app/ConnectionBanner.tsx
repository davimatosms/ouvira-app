"use client";

import { useEffect, useSyncExternalStore } from "react";
import { EVENTO_RECONECTOU, EVENTO_TENTAR, TENTAR_DE_NOVO_MS, conexao } from "@/lib/conexao";
import { OfflineIcon } from "./icons";

/**
 * Faixa no topo do app quando a internet cai ou a API não responde (#254).
 * Enquanto aparece, os carregamentos que falharam tentam de novo a cada 15 s; quando a conexão volta,
 * a faixa some e as telas recarregam uma vez. A região viva fica sempre montada para o leitor de tela
 * anunciar a mudança.
 */
export function ConnectionBanner() {
  const semConexao = useSyncExternalStore(
    (avisar) => conexao.assinar(avisar),
    () => conexao.atual().semConexao,
    () => false,
  );

  useEffect(() => {
    const sair = conexao.assinar((_, recarregar) => {
      if (recarregar) window.dispatchEvent(new Event(EVENTO_RECONECTOU));
    });
    const offline = () => conexao.notificar("offline");
    const online = () => conexao.notificar("online");
    window.addEventListener("offline", offline);
    window.addEventListener("online", online);
    if (!navigator.onLine) offline();
    return () => {
      sair();
      window.removeEventListener("offline", offline);
      window.removeEventListener("online", online);
    };
  }, []);

  useEffect(() => {
    if (!semConexao) return;
    const t = window.setInterval(() => {
      if (navigator.onLine) window.dispatchEvent(new Event(EVENTO_TENTAR));
    }, TENTAR_DE_NOVO_MS);
    return () => window.clearInterval(t);
  }, [semConexao]);

  return (
    <div role="status" aria-live="polite" className="sticky top-[52px] z-10 empty:hidden">
      {semConexao && (
        <div className="flex items-center justify-center gap-2 border-b border-warn/30 bg-warn-soft px-4 py-2 text-[13px] font-medium text-ink">
          <OfflineIcon className="size-4 shrink-0 text-warn" />
          <span>Sem conexão. Tentando de novo…</span>
        </div>
      )}
    </div>
  );
}
