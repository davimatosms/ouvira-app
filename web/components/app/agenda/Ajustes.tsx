"use client";

import { EXTENSION_URL } from "@/lib/extension";
import type { AutoJoinRule, BotSettings, CalendarConnection, CalendarId } from "@/lib/types";
import { cx } from "@/components/ui/primitives";
import { GoogleUnverifiedNote } from "../GoogleUnverifiedNote";
import { CalendarIcon, RefreshIcon } from "../icons";
import { Button, Modal, Notice, SkeletonRows, Spinner } from "../ui";
import { REGRAS, TOQUE } from "./sinais";

export type Conexoes = {
  dados: CalendarConnection[] | undefined; carregando: boolean; erro: boolean; ocupado: string | null; atualizando: boolean;
  conectar: (t: CalendarId) => void; desconectar: (t: CalendarId) => void; atualizar: () => void;
};

const estadoDa = (c: CalendarConnection) =>
  !c.available ? "Ainda não disponível neste servidor" : c.needsReconnect ? "O acesso expirou. Conecte de novo." : c.connected ? `Conectada${c.accountEmail ? ` · ${c.accountEmail}` : ""}` : "Não conectada";

function ListaAgendas({ c, simples }: { c: Conexoes; simples?: boolean }) {
  if (c.carregando && !c.dados) return <SkeletonRows rows={2} label="Carregando agendas" />;
  if (c.erro && !c.dados) return <Notice tone="error" className="my-3">Não foi possível carregar as agendas.</Notice>;
  return (
    <ul className="mt-2.5 divide-y divide-line border-y border-line">
      {(c.dados ?? []).map((a) => {
        const ocupado = c.ocupado === a.tipo;
        const permissao = a.connected && !a.needsReconnect && a.needsEditScope;
        return (
          <li key={a.tipo} className="flex flex-wrap items-center justify-between gap-x-4 gap-y-2 py-2.5">
            <div className={cx("min-w-0", permissao ? "w-full" : "flex-1")}>
              <p className="text-[13px] font-semibold">{a.label}</p>
              {!(simples && a.available && !a.connected) && <p className="text-[12px] leading-[18px] text-mute [overflow-wrap:anywhere]">{estadoDa(a)}</p>}
              {permissao && <p className="text-[12px] leading-[18px] text-ink-2">Para pôr o robô no convite das suas reuniões, conecte de novo e aceite a permissão de mudar convidados.</p>}
            </div>
            {!a.available ? null : a.connected && !a.needsReconnect ? (
              <div className="flex gap-2">
                {permissao && <Button size="sm" disabled={ocupado} onClick={() => c.conectar(a.tipo)} className={TOQUE}>Dar permissão</Button>}
                <Button size="sm" variant="secondary" disabled={ocupado} onClick={() => c.desconectar(a.tipo)} aria-label={`Desconectar ${a.label}`} className={TOQUE}>Desconectar</Button>
              </div>
            ) : (
              <Button size="sm" disabled={ocupado} onClick={() => c.conectar(a.tipo)} aria-label={`${a.needsReconnect ? "Reconectar" : "Conectar"} ${a.label}`} className={TOQUE}>{ocupado && <Spinner />} {a.needsReconnect ? "Reconectar" : "Conectar"}</Button>
            )}
          </li>
        );
      })}
    </ul>
  );
}

const avisoGoogle = (c: Conexoes) => (c.dados ?? []).some((a) => a.tipo === "google" && a.available && !a.connected);

/** Convite para conectar a primeira agenda: por cima da grade no computador, embaixo dela no celular. */
export function ConecteAgenda({ c, className }: { c: Conexoes; className?: string }) {
  return (
    <section aria-labelledby="ag-conecte" className={cx("rounded-xl border border-track bg-white p-6", className)}>
      <h2 id="ag-conecte" className="flex items-center gap-2.5 text-[17px] font-semibold"><CalendarIcon className="size-6 text-azul" /> Conecte sua agenda</h2>
      <p className="mt-2 text-[13px] leading-[1.5] text-ink-2">A Ouvira passa a ver suas reuniões com link e o robô entra sozinho, de acordo com a regra.</p>
      <ListaAgendas c={c} simples />
      {avisoGoogle(c) && <GoogleUnverifiedNote className="mt-2.5" />}
    </section>
  );
}

/** Gaveta "Ajustes da agenda": conexões, regra de entrada e e-mail do robô. */
export function Ajustes({ aberta, onFechar, c, regra, onRegra, config, onCopiar }: { aberta: boolean; onFechar: () => void; c: Conexoes; regra: AutoJoinRule; onRegra: (r: AutoJoinRule) => void; config: BotSettings | undefined; onCopiar: (email: string) => void }) {
  return (
    <Modal open={aberta} onClose={onFechar} title="Ajustes da agenda" forma="gaveta" width={460}>
      <section aria-labelledby="ag-conn">
        <div className="flex items-center justify-between gap-3">
          <h3 id="ag-conn" className="text-[14px] font-semibold">Agendas conectadas</h3>
          {(c.dados ?? []).some((a) => a.connected) && <Button size="sm" variant="secondary" disabled={c.atualizando} onClick={c.atualizar} className={TOQUE}>{c.atualizando ? <Spinner /> : <RefreshIcon className="size-4" />} Atualizar agora</Button>}
        </div>
        <p className="mt-2 text-[12px] leading-[18px] text-mute">A Ouvira lê os eventos e só muda um convite quando você pede: põe o robô como convidado na reunião que você escolher. O acesso fica cifrado e você pode desconectar quando quiser.</p>
        {avisoGoogle(c) && <GoogleUnverifiedNote className="mt-2" />}
        <ListaAgendas c={c} />
      </section>
      <section aria-labelledby="ag-regra" className="mt-5">
        <h3 id="ag-regra" className="text-[14px] font-semibold">Quando o robô entra sozinho</h3>
        <div role="radiogroup" aria-labelledby="ag-regra" className="-mx-2 mt-2 grid gap-1">
          {REGRAS.map((r) => (
            <label key={r.id} className={cx("flex cursor-pointer items-start gap-3 rounded-md px-2 py-2 transition-colors", regra === r.id ? "bg-azul-soft" : "hover:bg-bg")}>
              <input type="radio" name="regra" value={r.id} checked={regra === r.id} onChange={() => onRegra(r.id)} className="mt-0.5 size-4 shrink-0 accent-azul" />
              <span>
                <span className="block text-[13px] font-medium leading-[18px]">{r.label}</span>
                <span className="block text-[12px] leading-[17px] text-mute">{r.hint}</span>
              </span>
            </label>
          ))}
        </div>
        <p className="mt-3 text-[12px] leading-[18px] text-mute">
          O robô entra cerca de 1 minuto antes, como convidado, e espera o anfitrião admitir. Ele avisa no chat que está gravando e qualquer pessoa pode mandá-lo embora digitando <span className="font-medium text-ink-2">/sair-ouvira</span>: ele sai e apaga tudo.
          {config ? ` Até ${config.maxConcurrent} robôs entram ao mesmo tempo; se todos estiverem ocupados, você recebe um aviso e pode ${EXTENSION_URL ? "usar a extensão" : "gravar por fora e importar o arquivo"}.` : ""}
        </p>
      </section>
      {config?.inviteEmail && (
        <section aria-labelledby="ag-email" className="mt-4 border-t border-line pt-3">
          <h3 id="ag-email" className="text-[14px] font-semibold">Para o robô entrar sem esperar</h3>
          <p className="mt-1 text-[12px] leading-[18px] text-mute">Nas reuniões que você organiza, adicione este e-mail como convidado. Assim o robô entra direto, sem ninguém precisar admitir. Sem ele no convite, o robô pede para entrar, como sempre.</p>
          <div className="mt-2.5 flex flex-wrap items-center gap-2">
            <code className="inline-flex min-h-7 select-all items-center rounded-md border border-line bg-bg px-3 font-sans text-[13px] text-ink-2 [overflow-wrap:anywhere] max-md:min-h-11">{config.inviteEmail}</code>
            <Button variant="secondary" size="sm" onClick={() => onCopiar(config.inviteEmail!)} aria-label="Copiar o e-mail do robô" className={TOQUE}>Copiar</Button>
          </div>
        </section>
      )}
    </Modal>
  );
}
