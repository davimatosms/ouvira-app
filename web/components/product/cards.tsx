import { SPEAKERS } from "@/lib/tokens";
import { Avatar, CardShell, Chip, OkDot, cx } from "../ui/primitives";
import { CheckIcon, TaskIcon, WaveIcon } from "../ui/icons";

/** Transcrição com falantes coloridos. */
export function TranscriptCard({ className }: { className?: string }) {
  const rows = [
    { n: "Ana", t: "00:12:04", s: 0, x: "Fechamos o lançamento pra dia 15?" },
    { n: "Marcos", t: "00:12:11", s: 1, x: "Dá, só preciso revisar o contrato antes." },
    { n: "Júlia", t: "00:12:19", s: 2, x: "Fechado. Eu aviso o suporte hoje." },
    { n: "Ana", t: "00:12:27", s: 0, x: "Perfeito, então seguimos assim." },
  ];
  return (
    <CardShell className={cx("w-full max-w-[420px]", className)}>
      <div className="flex items-center justify-between border-b border-line px-5 py-4">
        <div className="flex items-center gap-2.5">
          <span aria-hidden className="size-2.5 rounded-full bg-red-500" />
          <span className="text-[14px] font-bold">Reunião de planejamento</span>
        </div>
        <Chip className="h-7 border-sand bg-sand px-3 text-[12px] font-semibold text-ink-2">00:42:10</Chip>
      </div>
      <ul className="px-5 pb-4 pt-3">
        {rows.map((r, i) => (
          <li key={i} className="flex gap-3 py-[7px] sm:py-2">
            <Avatar letter={r.n[0]} speaker={r.s} size={28} className="mt-0.5" />
            <div className="min-w-0">
              <p className="text-[13px] leading-5">
                <b style={{ color: SPEAKERS[r.s] }}>{r.n}</b> <span className="ml-1.5 text-[12px] font-medium text-mute">{r.t}</span>
              </p>
              <p className="text-[14.5px] leading-[1.35]">{r.x}</p>
            </div>
          </li>
        ))}
      </ul>
    </CardShell>
  );
}

export function DecisionsCard({ className }: { className?: string }) {
  return (
    <CardShell className={cx("w-full max-w-[410px] p-[22px]", className)}>
      <div className="flex items-center gap-3">
        <span aria-hidden className="grid size-[30px] place-items-center rounded-[9px] bg-ok-soft text-ok">
          <CheckIcon className="size-[18px]" />
        </span>
        <p className="text-[17px] font-extrabold">Decisões</p>
      </div>
      <ul className="mt-5 space-y-3.5">
        {["Lançamento fica para o dia 15", "Contrato passa por revisão antes"].map((s) => (
          <li key={s} className="flex items-center gap-3 text-[15px] font-medium">
            <OkDot size={20} />
            {s}
          </li>
        ))}
      </ul>
    </CardShell>
  );
}

export function TasksCard({ className }: { className?: string }) {
  const rows = [
    { n: "Marcos", l: "revisar contrato", t: "sex", s: 1 },
    { n: "Júlia", l: "avisar o suporte", t: "hoje", s: 2 },
  ];
  return (
    <CardShell className={cx("w-full max-w-[390px] p-[22px]", className)}>
      <div className="flex items-center gap-3">
        <span aria-hidden className="grid size-[30px] place-items-center rounded-[9px] bg-terra-soft text-terra">
          <TaskIcon className="size-[18px]" />
        </span>
        <p className="text-[17px] font-extrabold">Tarefas</p>
      </div>
      <ul className="mt-5 space-y-3">
        {rows.map((r) => (
          <li key={r.n} className="flex items-center gap-2.5 text-[15px]">
            <Avatar letter={r.n[0]} speaker={r.s} size={26} />
            <span className="min-w-0 flex-1 truncate">
              <b style={{ color: SPEAKERS[r.s] }}>{r.n}</b> <span className="text-ink-2">· {r.l}</span>
            </span>
            <Chip className="h-7 border-terra-line bg-terra-soft px-3.5 text-[13px] text-terra-dark">{r.t}</Chip>
          </li>
        ))}
      </ul>
    </CardShell>
  );
}

export function UploadCard({ className }: { className?: string }) {
  return (
    <CardShell className={cx("flex w-full max-w-[300px] items-start gap-3.5 rounded-[18px] p-[18px]", className)}>
      <span aria-hidden className="grid h-11 w-9 shrink-0 place-items-center rounded-lg bg-terra-soft text-terra">
        <WaveIcon className="size-6" />
      </span>
      <div className="min-w-0 flex-1">
        <p className="truncate text-[13.5px] font-bold">reuniao-planejamento.m4a</p>
        <p className="mt-0.5 text-[12.5px] font-medium text-ink-2">processando…  68%</p>
        <div className="mt-2.5 h-2 overflow-hidden rounded-full bg-[#F0E9DF]" role="progressbar" aria-valuenow={68} aria-valuemin={0} aria-valuemax={100} aria-label="Processando o áudio">
          <div className="progress-bar h-full w-[68%] rounded-full bg-terra" />
        </div>
      </div>
    </CardShell>
  );
}

export function ReadyCard({ className }: { className?: string }) {
  return (
    <CardShell className={cx("flex w-full max-w-[300px] items-center gap-3.5 rounded-[18px] p-[18px]", className)}>
      <span aria-hidden className="grid size-10 shrink-0 place-items-center rounded-full bg-ok-soft text-ok">
        <CheckIcon className="size-[22px]" strokeWidth={2.8} />
      </span>
      <div>
        <p className="text-[16px] font-extrabold leading-tight">Resumo pronto</p>
        <p className="mt-1 text-[13px] font-medium text-ink-2">2 min de leitura · 3 tarefas</p>
      </div>
    </CardShell>
  );
}
