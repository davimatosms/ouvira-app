"use client";

import { useEffect, useMemo, useRef, type KeyboardEvent } from "react";
import { blocosDoDia, chaveDia, horasDaSemana, mudaMes, semanaDe, semanasDoMes, somaDias, type Item } from "@/lib/agendaCalendario";
import { cx } from "@/components/ui/primitives";
import { BOT_CHIP, Legenda, Sinal, TIPOS } from "./sinais";
import { contagem, diaCurto, horarioNoDia, mesCurto, tituloDia } from "./textos";

export type Modo = "mes" | "semana";
type Props = {
  modo: Modo; sel: Date; agora: Date; mapa: Map<string, Item[]>; limite: Date | null; carregando: boolean; legenda: boolean;
  /** Reunião aberta no painel e a série dela, destacadas na grade. */
  aberta: string | null; serie: string | null;
  onDia: (d: Date) => void; onAbrir: (it: Item, dia: Date) => void;
};

const SEMANA = ["dom", "seg", "ter", "qua", "qui", "sex", "sáb"];
const SEMANA_LONGA = ["domingo", "segunda", "terça", "quarta", "quinta", "sexta", "sábado"];
const PX_HORA = 52;
const nomeEstado = (it: Item) => (it.status ? BOT_CHIP[it.status].label : TIPOS[it.tipo].rotulo);

/**
 * Calendário quadrado, em mês ou semana. O teclado anda pelos dias (setas, Home, End, Page Up e Page Down) e as reuniões
 * do dia ficam no painel; por isso os blocos da grade não entram na ordem do Tab.
 */
export function Calendario(p: Props) {
  const { modo, sel, agora, onDia, legenda, limite } = p;
  const raiz = useRef<HTMLDivElement>(null);
  const focar = useRef(false);
  const chaveSel = chaveDia(sel);
  useEffect(() => {
    if (!focar.current) return;
    focar.current = false;
    raiz.current?.querySelector<HTMLElement>(`[data-dia="${chaveSel}"]`)?.focus();
  }, [chaveSel]);

  function onKeyDown(e: KeyboardEvent) {
    if (e.altKey || e.ctrlKey || e.metaKey || !(e.target as HTMLElement).dataset.dia) return;
    const mes = modo === "mes";
    const alvo =
      e.key === "ArrowLeft" ? somaDias(sel, -1)
      : e.key === "ArrowRight" ? somaDias(sel, 1)
      : e.key === "ArrowUp" && mes ? somaDias(sel, -7)
      : e.key === "ArrowDown" && mes ? somaDias(sel, 7)
      : e.key === "Home" ? semanaDe(sel)[0]
      : e.key === "End" ? semanaDe(sel)[6]
      : e.key === "PageUp" ? (mes ? mudaMes(sel, -1, agora) : somaDias(sel, -7))
      : e.key === "PageDown" ? (mes ? mudaMes(sel, 1, agora) : somaDias(sel, 7))
      : null;
    if (!alvo) return;
    e.preventDefault();
    focar.current = chaveDia(alvo) !== chaveSel;
    onDia(alvo);
  }

  return (
    <div ref={raiz} onKeyDown={onKeyDown} className="overflow-hidden rounded-lg border border-line bg-white" aria-busy={p.carregando}>
      {p.carregando && <span role="status" className="sr-only">Carregando reuniões da agenda…</span>}
      {modo === "mes" ? <Mes {...p} /> : <Semana {...p} />}
      {legenda && (
        <div className="hidden min-h-[35px] flex-wrap items-center justify-between gap-x-4 gap-y-1 px-3.5 py-2 md:flex">
          <Legenda />
          {limite && <p className="text-[12px] text-mute">Agenda lida até {diaCurto(limite)}</p>}
        </div>
      )}
    </div>
  );
}

/** Botão que cobre o dia inteiro; o nome diz a data, quantas reuniões há e o estado de cada uma. */
function BotaoDia({ dia, sel, agora, itens, cinza, onDia, className, children }: { dia: Date; sel: Date; agora: Date; itens: Item[]; cinza: boolean; onDia: (d: Date) => void; className: string; children?: React.ReactNode }) {
  const k = chaveDia(dia);
  const hoje = k === chaveDia(agora);
  const nome = [
    tituloDia(dia, agora), hoje && "hoje",
    itens.length ? contagem(itens.length, k < chaveDia(agora)) : cinza ? "agenda ainda não lida" : "nenhuma reunião",
    ...itens.map((it) => `${horarioNoDia(it, dia)} ${it.titulo}, ${nomeEstado(it)}`),
  ].filter(Boolean).join("; ");
  const ativo = k === chaveDia(sel);
  return (
    <button type="button" data-dia={k} tabIndex={ativo ? 0 : -1} aria-label={nome} aria-pressed={ativo} aria-current={hoje ? "date" : undefined} onClick={() => onDia(dia)} className={cx("focus-visible:!-outline-offset-2", className)}>
      {children}
    </button>
  );
}

function Mes({ sel, agora, mapa, limite, carregando, aberta, serie, onDia, onAbrir }: Props) {
  const hoje = chaveDia(agora);
  const chaveSel = chaveDia(sel);
  const chaveLimite = limite ? chaveDia(limite) : null;
  return (
    <div role="grid" aria-label="Dias do mês">
      <div role="row" className="grid grid-cols-7">
        {SEMANA.map((s, i) => <div key={s} role="columnheader" aria-label={SEMANA_LONGA[i]} className="py-1.5 text-center text-[12px] font-semibold leading-[18px] text-mute md:py-[6.5px]">{s}</div>)}
      </div>
      {semanasDoMes(sel).map((semana) => (
        <div key={chaveDia(semana[0])} role="row" className="grid grid-cols-7 border-t border-line md:last:border-b">
          {semana.map((dia, i) => {
            const k = chaveDia(dia);
            const itens = mapa.get(k) ?? [];
            const noMes = dia.getMonth() === sel.getMonth();
            const naoLido = chaveLimite !== null && k > chaveLimite;
            const cinza = !noMes || naoLido;
            const ativo = k === chaveSel;
            const mais = itens.length - 2;
            return (
              <div key={k} role="gridcell" aria-selected={ativo} className={cx("relative h-[50px] min-w-0 md:h-[118px]", i > 0 && "border-l border-line", cinza && "md:bg-bg")}>
                <BotaoDia dia={dia} sel={sel} agora={agora} itens={itens} cinza={naoLido} onDia={onDia} className={cx("absolute inset-0 rounded", ativo ? "border border-azul bg-ceu-2" : "hover:bg-sand/60")} />
                <div className="pointer-events-none relative flex justify-center pt-[5px] md:justify-start md:pl-[5px]">
                  <span className={cx("grid h-[26px] min-w-[26px] place-items-center rounded-full text-[14px] md:h-[22px] md:min-w-[22px] md:text-[12px]", k === hoje ? "bg-azul font-bold text-white" : cinza ? "text-mute" : "font-semibold text-ink", k !== hoje && "md:justify-items-start md:whitespace-nowrap md:pl-1")}>
                    <span>{dia.getDate()}{!noMes && <span className="hidden md:inline"> {mesCurto(dia)}</span>}</span>
                  </span>
                  {k === hoje && <span aria-hidden className="ml-1.5 hidden self-center text-[11px] font-semibold text-azul-2 md:inline">Hoje</span>}
                </div>
                {carregando ? (
                  <div aria-hidden className="pointer-events-none absolute inset-x-[5px] bottom-1.5 h-2 animate-pulse rounded bg-neutral-soft motion-reduce:animate-none md:bottom-auto md:top-7 md:h-[33px]" />
                ) : (
                  <>
                    {/* celular: só os ícones */}
                    <div aria-hidden className="pointer-events-none relative mt-[3px] flex h-[11px] items-center justify-center gap-[3px] md:hidden">
                      {itens.slice(0, itens.length > 3 ? 2 : 3).map((it) => <Sinal key={it.chave} tipo={it.tipo} solto className="size-2" />)}
                      {itens.length > 3 && <span className="text-[11px] font-semibold leading-none text-ink-2">+{mais}</span>}
                    </div>
                    {/* computador: até duas reuniões */}
                    <div className="pointer-events-none absolute inset-x-[5px] top-7 hidden gap-[3px] md:grid">
                      {itens.slice(0, 2).map((it) => (
                        <button key={it.chave} type="button" tabIndex={-1} onClick={() => onAbrir(it, dia)} aria-label={`${horarioNoDia(it, dia)} ${it.titulo}, ${nomeEstado(it)}`} title={`${it.titulo} · ${nomeEstado(it)}`}
                          className={cx("pointer-events-auto block h-[33px] min-w-0 rounded border px-[5px] text-left text-[11px] leading-[13px] hover:brightness-95", TIPOS[it.tipo].cls, (it.chave === aberta || (serie !== null && it.evento?.seriesId === serie)) && "!border-azul ring-1 ring-azul")}>
                          <span className="flex items-center gap-1 pt-0.5 font-semibold"><Sinal tipo={it.tipo} /> {horarioNoDia(it, dia)}</span>
                          <span className="block truncate">{it.titulo}</span>
                        </button>
                      ))}
                      {mais > 0 && <span className="truncate pl-[5px] text-[11px] font-semibold leading-[14px] text-azul-2">+{mais} {mais === 1 ? "reunião" : "reuniões"}</span>}
                    </div>
                  </>
                )}
              </div>
            );
          })}
        </div>
      ))}
    </div>
  );
}

function Semana({ sel, agora, mapa, limite, carregando, aberta, serie, onDia, onAbrir }: Props) {
  const chaveSel = chaveDia(sel);
  const hoje = chaveDia(agora);
  const dias = useMemo(() => semanaDe(sel).map((dia) => ({ dia, k: chaveDia(dia), blocos: blocosDoDia(dia, mapa.get(chaveDia(dia)) ?? []) })), [sel, mapa]);
  const [de, ate] = horasDaSemana(dias.flatMap((d) => d.blocos));
  const horas = Array.from({ length: ate - de }, (_, i) => de + i);
  const chaveLimite = limite ? chaveDia(limite) : null;
  const colunas = "grid grid-cols-[48px_repeat(7,minmax(0,1fr))]";
  const h = agora.getHours() + agora.getMinutes() / 60;
  return (
    <div role="group" aria-label="Dias da semana">
      <div className={cx(colunas, "border-b border-line")}>
        <span />
        {dias.map(({ dia, k }) => {
          const ativo = k === chaveSel;
          return (
            <BotaoDia key={k} dia={dia} sel={sel} agora={agora} itens={mapa.get(k) ?? []} cinza={chaveLimite !== null && k > chaveLimite} onDia={onDia} className={cx("relative flex h-[49px] items-center justify-center gap-1.5 border-l border-line text-[12px] font-semibold", ativo ? "bg-ceu-2" : "hover:bg-sand/60", k === hoje ? "text-azul-2" : "text-mute")}>
              {SEMANA[dia.getDay()]}
              <span className={cx("grid size-6 place-items-center rounded-full text-[14px]", k === hoje ? "bg-azul font-bold text-white" : "text-ink")}>{dia.getDate()}</span>
              {ativo && <span aria-hidden className="absolute inset-x-0 -bottom-px h-0.5 bg-azul" />}
            </BotaoDia>
          );
        })}
      </div>
      <div className={cx(colunas, "relative border-b border-line")} style={{ height: horas.length * PX_HORA }}>
        <div aria-hidden className="relative">
          {horas.map((x, i) => <span key={x} className="absolute right-2 text-[11px] leading-none text-mute" style={{ top: i * PX_HORA + 6 }}>{String(x).padStart(2, "0")}:00</span>)}
        </div>
        {dias.map(({ dia, k, blocos }) => (
          <div key={k} className={cx("relative border-l border-line", k === chaveSel ? "bg-ceu-2" : chaveLimite !== null && k > chaveLimite && "bg-bg")}>
            {k === hoje && h >= de && h <= ate && (
              <div aria-hidden className="absolute inset-x-0 z-[5] h-0.5 bg-ink" style={{ top: (h - de) * PX_HORA - 1 }}><span className="absolute -left-1 -top-[3px] size-2 rounded-full bg-ink" /></div>
            )}
            {carregando ? <div aria-hidden className="absolute inset-x-1 h-12 animate-pulse rounded bg-neutral-soft motion-reduce:animate-none" style={{ top: PX_HORA * 2 }} /> : blocos.map(({ item, topo, altura, coluna, colunas: n }) => (
              <button key={item.chave} type="button" tabIndex={-1} onClick={() => onAbrir(item, dia)} aria-label={`${horarioNoDia(item, dia)} ${item.titulo}, ${nomeEstado(item)}`} title={`${item.titulo} · ${nomeEstado(item)}`}
                className={cx("absolute z-10 flex flex-col overflow-hidden rounded border px-[5px] pt-0.5 text-left text-[11px] leading-[14px] hover:brightness-95", TIPOS[item.tipo].cls, (item.chave === aberta || (serie !== null && item.evento?.seriesId === serie)) && "!border-azul ring-1 ring-azul")}
                style={{ top: (topo - de) * PX_HORA + 1, height: altura * PX_HORA - 2, left: `calc(${(coluna / n) * 100}% + 3px)`, width: `calc(${100 / n}% - 6px)` }}>
                <span className="flex w-full shrink-0 items-center gap-1 font-semibold"><Sinal tipo={item.tipo} /> {n <= 3 && <span className="truncate">{horarioNoDia(item, dia)}</span>}</span>
                <span className={cx("w-full font-medium", n > 3 && "invisible", altura >= 0.9 ? "line-clamp-2" : "truncate")}>{item.titulo}</span>
              </button>
            ))}
          </div>
        ))}
        {/* linhas das horas, por baixo dos blocos */}
        <div aria-hidden className="pointer-events-none absolute inset-0">
          {horas.slice(1).map((x, i) => <span key={x} className="absolute inset-x-0 border-t border-line" style={{ top: (i + 1) * PX_HORA }} />)}
        </div>
      </div>
    </div>
  );
}
