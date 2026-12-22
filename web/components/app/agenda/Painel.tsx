"use client";

import Link from "next/link";
import { useState, type ReactNode } from "react";
import { agruparPorSerie } from "@/lib/agendaSeries";
import { chaveDia, type Item } from "@/lib/agendaCalendario";
import type { AutoJoinRule, CalendarEvent } from "@/lib/types";
import { cx } from "@/components/ui/primitives";
import { ChevronIcon, LinkIcon, RepeatIcon } from "../icons";
import { Button, Spinner, Switch } from "../ui";
import { BotChip, LINK, REGRAS, TOQUE, TOQUE_CHAVE } from "./sinais";
import { contagem, diaDaSemanaCurto, horario, meta, tituloDia } from "./textos";

/** O que a pessoa pode fazer com uma reunião; `ocupado` guarda a ação em andamento. */
export type Acoes = {
  ocupado: string | null; regra: AutoJoinRule;
  evento: (ev: CalendarEvent, v: boolean | null) => void;
  serie: (ev: CalendarEvent, v: boolean | null) => void;
  convite: (ev: CalendarEvent, v: boolean) => void;
  tirar: (sessaoId: string) => void;
  enviar: () => void;
  /** Falta a permissão de mudar convidados nesta agenda (#472). */
  darPermissao: ((ev: CalendarEvent) => (() => void) | null);
};

const semSuporte = (it: Item) => it.evento && !it.evento.supported && `O robô ainda não entra no ${it.plataforma}. Use a extensão do Chrome para gravar esta reunião.`;

function BotoesDoRobo({ it, acoes, className }: { it: Item; acoes: Acoes; className?: string }) {
  return (
    <>
      {it.sessaoAberta && <Button variant="secondary" size="sm" disabled={acoes.ocupado === `s-${it.sessaoAberta}`} onClick={() => acoes.tirar(it.sessaoAberta!)} aria-label={`Tirar o robô de ${it.titulo}`} className={cx("relative z-10", TOQUE, className)}>Tirar o robô</Button>}
      {it.meetingId && <Link href={`/app/reuniao/?id=${encodeURIComponent(it.meetingId)}`} className={cx("relative z-10 inline-flex items-center rounded text-[13px] font-semibold text-azul-2 hover:underline max-md:h-11 max-md:rounded-md max-md:border max-md:border-track max-md:px-3.5 max-md:font-medium max-md:text-ink", className)}>Abrir reunião</Link>}
    </>
  );
}

/** Reuniões do dia escolhido. O cartão inteiro abre a reunião. */
export function PainelDia({ dia, hoje, itens, vazio, acoes, onAbrir }: { dia: Date; hoje: Date; itens: Item[]; vazio: ReactNode; acoes: Acoes; onAbrir: (it: Item) => void }) {
  return (
    <div className="flex min-h-full flex-col md:p-[9px]">
      <div className={cx("px-1 pb-3 md:pt-1", itens.length ? "md:px-[7px]" : "md:-mx-[9px] md:border-b md:border-line md:px-4")}>
        <h2 id="ag-dia" tabIndex={-1} className="text-[16px] font-semibold outline-none md:text-[15px]">{tituloDia(dia, hoje)}</h2>
        {itens.length > 0 && <p className="mt-0.5 text-[12px] text-mute">{contagem(itens.length, chaveDia(dia) < chaveDia(hoje))}</p>}
      </div>
      {itens.length === 0 ? vazio : (
        <ul className="grid gap-2.5">
          {itens.map((it) => {
            const ev = it.evento;
            const aviso = semSuporte(it);
            return (
              <li key={it.chave} className="relative rounded-lg border border-line bg-white px-3.5 py-3 hover:border-track">
                <div className="flex min-h-[22px] items-center justify-between gap-2">
                  <p className="text-[12px] font-semibold text-ink-2">{horario(it)}</p>
                  {it.status && <BotChip status={it.status} />}
                </div>
                <button type="button" id={`ag-item-${it.chave}`} onClick={() => onAbrir(it)} className="mt-0.5 flex w-full items-center justify-between gap-2 rounded text-left text-[14px] font-semibold leading-5 after:absolute after:inset-0 after:content-['']">
                  <span className="min-w-0 [overflow-wrap:anywhere]">{it.titulo}</span>
                  <ChevronIcon className="size-4 shrink-0 text-mute" />
                </button>
                <p className="text-[12px] leading-[18px] text-mute">{meta(it)}</p>
                {it.detalhe && <p className="mt-0.5 text-[12px] leading-[18px] text-ink-2">{it.detalhe}</p>}
                {aviso && <p className="mt-0.5 text-[12px] leading-[18px] text-ink-2">{aviso}</p>}
                {(it.sessaoAberta || it.meetingId || ev?.supported) && (
                  <div className="mt-2 flex flex-wrap items-center gap-3">
                    <BotoesDoRobo it={it} acoes={acoes} />
                    {ev?.supported && (
                      <div className={cx("relative z-10 ml-auto", TOQUE_CHAVE)}>
                        <span aria-hidden className="text-[12px] font-medium text-ink-2">Ouvira entra</span>
                        <Switch checked={ev.willJoin} label={`Ouvira entra em ${it.titulo}`} onChange={(v) => { if (acoes.ocupado !== `ev-${ev.id}`) acoes.evento(ev, v); }} />
                      </div>
                    )}
                  </div>
                )}
              </li>
            );
          })}
        </ul>
      )}
      {itens.length > 0 && <p className="mt-auto px-1 pt-4 text-[12px] leading-[18px] text-mute md:px-[7px] md:pb-2">Reuniões gravadas pelo robô também aparecem em Reuniões, com a origem “Robô”.</p>}
    </div>
  );
}

/** Painel sem reunião: título, explicação e, quando ajuda, o botão de enviar o robô. */
export function PainelVazio({ titulo, children, onEnviar }: { titulo: string; children: ReactNode; onEnviar?: () => void }) {
  return (
    <div className="px-1 py-1 md:px-[7px] md:py-4">
      <p className="text-[14px] font-semibold">{titulo}</p>
      <p className="mt-1 text-[13px] leading-[1.5] text-ink-2">{children}</p>
      {onEnviar && <Button variant="secondary" onClick={onEnviar} className={cx("mt-3.5", TOQUE)}><LinkIcon className="size-4" /> Enviar robô</Button>}
    </div>
  );
}

function BlocoChave({ titulo, valor, rotulo, ocupado, onChange, children }: { titulo: string; valor: boolean; rotulo: string; ocupado: boolean; onChange: (v: boolean) => void; children?: ReactNode }) {
  return (
    <section className="border-t border-line py-3 text-[12px] leading-[18px] text-mute">
      <div className="flex min-h-5 items-center justify-between gap-3 max-md:min-h-11">
        <h3 className="text-[13px] font-semibold text-ink">{titulo}</h3>
        <div className={TOQUE_CHAVE}>
          {ocupado && <Spinner className="text-azul" />}
          <span aria-hidden className="font-medium text-ink-2">{valor ? "Sim" : "Não"}</span>
          <Switch checked={valor} label={rotulo} onChange={(v) => { if (!ocupado) onChange(v); }} />
        </div>
      </div>
      <div className="mt-1">{children}</div>
    </section>
  );
}

/** Reunião aberta: controles do robô nesta data, na série toda e no convite. */
export function Detalhe({ it, hoje, datas, acoes }: { it: Item; hoje: Date; datas: CalendarEvent[]; acoes: Acoes }) {
  const [todas, setTodas] = useState(false);
  const ev = it.evento;
  const aviso = semSuporte(it);
  const serie = ev?.seriesId ? datas : [];
  const grupo = serie.length ? agruparPorSerie(serie)[0] : null;
  const escolhaSerie = serie.find((d) => d.seriesAutoJoin !== null)?.seriesAutoJoin ?? null;
  // A chave da série mostra o que vale para as datas sem escolha própria.
  const daSerie = (serie.find((d) => d.autoJoin === null) ?? serie[0] ?? ev)?.willJoin ?? false;
  const regra = REGRAS.find((r) => r.id === acoes.regra)!.curta;
  const permissao = ev?.supported ? acoes.darPermissao(ev) : null;
  return (
    <div>
      <div className="pb-3">
        <h2 className="flex flex-wrap items-center gap-x-3 gap-y-1 text-[17px] font-semibold leading-6">
          <span className="min-w-0 [overflow-wrap:anywhere]">{it.titulo}</span>
          {grupo?.tipo === "serie" && <span className="inline-flex h-5 items-center gap-1.5 rounded bg-neutral-soft px-2 text-[11px] font-medium text-ink-2"><RepeatIcon className="size-3" /> {grupo.frequencia}</span>}
        </h2>
        <p className="mt-1 text-[12px] font-medium leading-[18px] text-ink-2">{tituloDia(it.inicio, hoje)} · {horario(it)}</p>
        <p className="text-[12px] leading-[18px] text-mute">{meta(it)}</p>
        {(it.status || it.meetingId) && (
          <div className="mt-2 flex flex-wrap items-center gap-3">
            {it.status && <BotChip status={it.status} />}
            <BotoesDoRobo it={it} acoes={acoes} className="ml-auto" />
          </div>
        )}
        {it.detalhe && <p className="mt-2 text-[12px] leading-[18px] text-ink-2">{it.detalhe}</p>}
        {aviso && <p className="mt-2 text-[12px] leading-[18px] text-ink-2">{aviso}</p>}
      </div>
      {ev?.supported && (
        <>
          <BlocoChave titulo={ev.seriesId ? "Ouvira entra nesta data" : "Ouvira entra"} valor={ev.willJoin} rotulo={ev.seriesId ? `Ouvira entra em ${it.titulo} nesta data` : `Ouvira entra em ${it.titulo}`} ocupado={acoes.ocupado === `ev-${ev.id}`} onChange={(v) => acoes.evento(ev, v)}>
            {ev.autoJoin === null ? <p>{ev.seriesId && escolhaSerie !== null ? "Vale a escolha da série." : `Vale a regra geral: ${regra}.`}</p> : (
              <>
                <p>{ev.seriesId ? `Escolha feita só nesta data.${escolhaSerie !== null ? " Ela vence a da série." : ""}` : "Escolha feita só nesta reunião."}</p>
                <button type="button" disabled={acoes.ocupado === `ev-${ev.id}`} onClick={() => acoes.evento(ev, null)} className={LINK}>{ev.seriesId && escolhaSerie !== null ? "Voltar à escolha da série" : "Voltar à regra geral"}</button>
              </>
            )}
          </BlocoChave>
          {ev.seriesId && (
            <BlocoChave titulo="Ouvira entra na série toda" valor={daSerie} rotulo={`Ouvira entra em todas as datas de ${it.titulo}`} ocupado={acoes.ocupado === `serie-${ev.seriesId}`} onChange={(v) => acoes.serie(ev, v)}>
              {escolhaSerie === null ? <p>Vale a regra geral: {regra}. Se você mudar, vale também para as datas que ainda vão chegar.</p> : (
                <>
                  <p>Escolha feita para a série toda, inclusive as datas que ainda vão chegar.</p>
                  <button type="button" disabled={acoes.ocupado === `serie-${ev.seriesId}`} onClick={() => acoes.serie(ev, null)} className={LINK}>Voltar à regra geral</button>
                </>
              )}
            </BlocoChave>
          )}
          {ev.botInvited !== null && ev.botInvited !== undefined && (
            <BlocoChave titulo="Robô no convite" valor={ev.botInvited} rotulo={`Robô no convite de ${it.titulo}`} ocupado={acoes.ocupado === `convite-${ev.id}`} onChange={(v) => acoes.convite(ev, v)}>
              <p>{ev.botInvited ? "O robô está no convite e entra direto, sem sala de espera." : "Pôr o robô no convite: ele entra direto, sem ninguém precisar admitir. Os convidados não recebem aviso."}</p>
            </BlocoChave>
          )}
          {permissao && (
            <section className="border-t border-line py-3 text-[12px] leading-[18px] text-mute">
              <h3 className="text-[13px] font-semibold text-ink">Robô no convite</h3>
              <p className="mt-1">Para pôr o robô no convite das suas reuniões, conecte de novo e aceite a permissão de mudar convidados.</p>
              <button type="button" onClick={permissao} className={LINK}>Dar permissão</button>
            </section>
          )}
          {serie.length > 0 && (
            <section className="border-t border-line py-3">
              <h3 className="text-[13px] font-semibold">Próximas datas</h3>
              <ul className="mt-1">
                {(todas ? serie : serie.slice(0, 5)).map((d) => {
                  const dia = diaDaSemanaCurto(new Date(d.startsAt));
                  return (
                    <li key={d.id} className="flex min-h-[30px] items-center justify-between gap-2 text-[12px] max-md:min-h-12">
                      <span className="font-medium">{dia}{d.autoJoin !== null && <span className="ml-2.5 font-normal text-mute">só nesta data</span>}</span>
                      <span className={TOQUE_CHAVE}>
                        <span aria-hidden className="font-medium text-ink-2">{d.willJoin ? "Entra" : "Não entra"}</span>
                        <Switch checked={d.willJoin} label={`Ouvira entra em ${it.titulo}, ${dia}`} onChange={(v) => { if (acoes.ocupado !== `ev-${d.id}`) acoes.evento(d, v); }} />
                      </span>
                    </li>
                  );
                })}
              </ul>
              {serie.length > 5 && <button type="button" aria-expanded={todas} onClick={() => setTodas(!todas)} className={cx(LINK, "mt-1")}>{todas ? "Esconder as datas" : `Ver as ${serie.length} datas`}</button>}
            </section>
          )}
          {!ev.seriesId && <p className="border-t border-line py-3 text-[12px] leading-[18px] text-mute">O robô entra cerca de 1 minuto antes, avisa no chat que está gravando e {ev.botInvited ? "não precisa esperar o anfitrião" : "espera o anfitrião admitir"}.</p>}
        </>
      )}
    </div>
  );
}
