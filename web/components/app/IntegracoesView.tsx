"use client";

import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { useEffect, useRef, useState } from "react";
import { api } from "@/lib/api";
import type { IntegrationId } from "@/lib/types";
import { IntegrationsCard } from "./AccountExtras";
import { McpCard, WebhooksCard } from "./DeveloperCards";
import { ContinueOnboardingNotice } from "./OnboardingConnections";
import { INTEGRATION_NAMES } from "./ExportModal";
import { Notice, PageHeader, Spinner, buttonClass } from "./ui";

const TIPOS: IntegrationId[] = ["notion", "trello", "slack"];

/**
 * Página de retorno das integrações: `/app/integracoes?tipo=&status=ok|negado|erro`.
 * No Trello não há `status`: o token vem no fragmento (`#token=...`) e é enviado a POST /api/integrations/trello/token.
 */
export function IntegracoesView() {
  const params = useSearchParams();
  const router = useRouter();
  const raw = params.get("tipo");
  const tipo = TIPOS.find((t) => t === raw) ?? null;
  const [status, setStatus] = useState<"ok" | "negado" | "erro" | "enviando">(() => (params.get("status") === "ok" ? "ok" : params.get("status") === "negado" ? "negado" : params.get("status") ? "erro" : "enviando"));
  const [version, setVersion] = useState(0);
  const sent = useRef(false);

  useEffect(() => {
    if (tipo !== "trello" || params.get("status") || sent.current) return;
    sent.current = true;
    const token = new URLSearchParams(window.location.hash.replace(/^#/, "")).get("token");
    // Tira o token do endereço assim que lê (não fica no histórico nem em capturas de tela).
    window.history.replaceState(null, "", window.location.pathname + window.location.search);
    if (!token) {
      queueMicrotask(() => setStatus("negado"));
      return;
    }
    api.sendTrelloToken(token).then(
      () => { setStatus("ok"); setVersion((v) => v + 1); },
      () => setStatus("erro"),
    );
  }, [tipo, params]);

  // Sem `tipo` válido ou com status que não sabemos ler, só mostra a lista.
  const nome = tipo ? INTEGRATION_NAMES[tipo] : null;
  return (
    <div>
      <PageHeader title="Integrações" />
      <div className="mb-4 flex max-w-[900px] flex-col gap-3">
        <ContinueOnboardingNotice />
        {nome && status === "enviando" && <Notice tone="info"><span className="inline-flex items-center gap-2"><Spinner /> Concluindo a conexão com o {nome}…</span></Notice>}
        {nome && status === "ok" && <Notice tone="ok">{nome} conectado. Agora você pode usar “Enviar para…” nas suas reuniões prontas.</Notice>}
        {nome && status === "negado" && <Notice tone="warn">A conexão com o {nome} foi cancelada. Nada foi conectado; você pode tentar de novo abaixo.</Notice>}
        {nome && status === "erro" && <Notice tone="error">Não foi possível conectar o {nome} agora. Tente de novo abaixo; se continuar, fale com o suporte.</Notice>}
      </div>
      <div className="flex max-w-[900px] flex-col gap-4">
        <IntegrationsCard reloadKey={version} />
        <McpCard />
        <WebhooksCard />
        <div className="mt-4 flex gap-2">
          <Link href="/app/" className={buttonClass("primary", "md")}>Ir para as reuniões</Link>
          <button type="button" onClick={() => router.push("/app/conta/")} className={buttonClass("secondary", "md")}>Conta e uso</button>
        </div>
      </div>
    </div>
  );
}
