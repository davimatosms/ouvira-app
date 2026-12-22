"use client";

import { useState } from "react";
import { api } from "@/lib/api";
import { NOTAS, nomeDaTela } from "@/lib/feedback";
import { useLoad } from "@/lib/useLoad";
import type { AdminFeedback, AdminMetrics } from "@/lib/types";
import { Button, Card, Notice } from "./ui";

const POR_VEZ = 10;
const nf = new Intl.NumberFormat("pt-BR", { maximumFractionDigits: 1 });
const brasilia = new Intl.DateTimeFormat("pt-BR", { timeZone: "America/Sao_Paulo", day: "2-digit", month: "2-digit", hour: "2-digit", minute: "2-digit" });

/** Nota média por tela na janela escolhida e os comentários mais novos. Só admin vê (a API responde 404 aos outros). */
export function AdminFeedbackView({ porTela }: { porTela: NonNullable<AdminMetrics["feedback"]["byContext"]> }) {
  const { data, loading, error, reload } = useLoad<AdminFeedback[]>(() => api.adminFeedback(100), "admin-feedback");
  const [ver, setVer] = useState(POR_VEZ);
  const lista = data ?? [];
  return (
    <section className="mt-8">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h2 className="text-[17px] font-semibold">Feedback</h2>
          <p className="mt-1 text-[14px] text-ink-2">Notas por tela no período escolhido e os comentários mais novos de sempre.</p>
        </div>
        <Button size="sm" variant="secondary" disabled={loading} onClick={reload}>Atualizar</Button>
      </div>

      <Card className="mt-3 px-4 py-3.5">
        <h3 className="text-[14px] font-semibold">Por tela, no período</h3>
        {porTela.length === 0 ? (
          <p className="mt-2 text-[13px] text-ink-2">Nenhum feedback no período.</p>
        ) : (
          <table className="mt-2 w-full text-left text-[13px]">
            <thead>
              <tr className="text-[12px] text-mute">
                <th className="py-1 font-semibold">Tela</th>
                <th className="py-1 text-right font-semibold">Respostas</th>
                <th className="py-1 text-right font-semibold">Nota média</th>
              </tr>
            </thead>
            <tbody>
              {porTela.map((t) => (
                <tr key={t.context ?? ""} className="border-t border-line">
                  <td className="break-words py-1.5">{nomeDaTela(t.context)}</td>
                  <td className="py-1.5 text-right tabular-nums">{t.count}</td>
                  <td className="py-1.5 text-right font-semibold tabular-nums">{t.avgRating == null ? "—" : nf.format(t.avgRating)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </Card>

      {error && <Notice tone="error" className="mt-3">Não deu para carregar os comentários. Tente atualizar.</Notice>}
      <Card className={`mt-3 ${loading ? "opacity-60" : ""}`}>
        {lista.length === 0 ? (
          <p className="px-4 py-4 text-[13px] text-ink-2">{loading ? "Carregando..." : "Nenhum comentário ainda."}</p>
        ) : (
          <ul>
            {lista.slice(0, ver).map((f) => (
              <li key={f.id} className="border-b border-line px-4 py-3 last:border-0">
                <p className="flex flex-wrap gap-x-2 text-[12px] text-mute">
                  <span className="font-semibold text-ink-2">{nomeDaTela(f.context)}</span>
                  <span>{f.rating ? `Nota ${f.rating} (${NOTAS[f.rating - 1]})` : "Sem nota"}</span>
                  <span>{brasilia.format(new Date(f.createdAt))}</span>
                  <span className="break-all">{f.userEmail}</span>
                </p>
                <p className={`mt-1 whitespace-pre-wrap break-words text-[14px] ${f.text ? "" : "text-mute"}`}>{f.text ?? "Só nota"}</p>
              </li>
            ))}
          </ul>
        )}
      </Card>
      {lista.length > ver && <Button size="sm" variant="secondary" className="mt-3" onClick={() => setVer(ver + POR_VEZ)}>Ver mais</Button>}
    </section>
  );
}
