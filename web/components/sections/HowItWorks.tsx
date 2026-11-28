import { SPEAKERS, seeded } from "@/lib/tokens";
import { CheckIcon, UploadIcon } from "../ui/icons";
import { CardShell, Eyebrow, SectionTitle } from "../ui/primitives";
import { Reveal } from "../ui/Reveal";

const rnd = seeded(3);
const WAVE = Array.from({ length: 30 }, () => [10, 20, 34, 50, 26, 14][Math.floor(rnd() * 6)]);

function ThumbUpload() {
  return (
    <div className="flex items-center justify-center gap-5">
      <div className="h-[90px] w-[150px] rounded-[10px] border border-line bg-white p-3.5">
        <div className="flex gap-1.5">
          <i className="size-2 rounded-full bg-red-500" />
          <i className="size-2 rounded-full bg-amber-500" />
          <i className="size-2 rounded-full bg-green-600" />
        </div>
        <div className="mt-3.5 h-[42px] rounded-md bg-[#F3EBDF]" />
      </div>
      <div className="grid h-[66px] w-24 place-items-center rounded-xl border-[1.5px] border-[#F3C9A8] bg-white text-terra">
        <UploadIcon className="-mb-1 size-7" />
        <i className="-mt-1 h-1.5 w-10 rounded-full bg-terra-line" />
      </div>
    </div>
  );
}

function ThumbListen() {
  return (
    <div className="flex items-center justify-center gap-5">
      <div className="flex h-[60px] items-center gap-[3.2px]">
        {WAVE.slice(0, 24).map((h, i) => (
          <i key={i} className="w-1 rounded-full opacity-90" style={{ height: h, background: SPEAKERS[Math.floor(i / 8) % 3] }} />
        ))}
      </div>
      <div className="space-y-2.5">
        {[0, 1, 2].map((c) => (
          <div key={c} className="flex h-[22px] w-[70px] items-center pl-2.5" style={{ background: `color-mix(in srgb, ${SPEAKERS[c]} 16%, transparent)`, borderRadius: 11 }}>
            <i className="size-3 rounded-full" style={{ background: SPEAKERS[c] }} />
          </div>
        ))}
      </div>
    </div>
  );
}

function ThumbSummary() {
  return (
    <div className="mx-auto w-[262px] rounded-xl border border-line bg-white p-[18px]">
      <p className="text-[13px] font-extrabold">Resumo da reunião</p>
      <i className="mt-2.5 block h-1.5 w-[210px] rounded-full bg-[#EFE8DC]" />
      <i className="mt-2 block h-1.5 w-[170px] rounded-full bg-[#EFE8DC]" />
      <div className="mt-3 flex items-center gap-2">
        <span className="grid size-3.5 place-items-center rounded-full bg-ok-soft text-ok">
          <CheckIcon className="size-2.5" strokeWidth={3.5} />
        </span>
        <i className="h-1.5 w-[100px] rounded-full bg-[#EFE8DC]" />
      </div>
    </div>
  );
}

const STEPS = [
  { t: "Grave ou envie", d: "Use a extensão do Chrome no Meet ou no Teams, ou envie o arquivo de áudio da reunião.", thumb: <ThumbUpload /> },
  { t: "A Ouvira escuta", d: "Transcreve em português e separa quem falou, com horário em cada fala.", thumb: <ThumbListen /> },
  { t: "Receba o resumo", d: "Decisões e tarefas prontas, com aviso por e-mail quando terminar.", thumb: <ThumbSummary /> },
];

export function HowItWorks() {
  return (
    <section id="como-funciona" aria-labelledby="como-titulo" className="px-5 py-[72px] lg:py-[84px]">
      <Reveal className="text-center">
        <Eyebrow>Como funciona</Eyebrow>
        <SectionTitle className="mt-[22px]">
          <span id="como-titulo">
            Três passos. <br className="sm:hidden" />
            Nenhum bot na call.
          </span>
        </SectionTitle>
      </Reveal>
      <ol className="mx-auto mt-14 grid max-w-[1240px] gap-5 md:grid-cols-3 lg:mt-16 lg:gap-8">
        {STEPS.map((s, i) => (
          <Reveal as="li" key={s.t} delay={i * 110} className="list-none">
            <CardShell className="h-full rounded-[24px] p-6 shadow-soft transition-[transform,box-shadow] duration-500 [transition-timing-function:var(--ease-soft)] hover:-translate-y-1.5 hover:shadow-card">
              <div aria-hidden className="grid h-[130px] place-items-center overflow-hidden rounded-2xl bg-[#FBF3EA]">
                {s.thumb}
              </div>
              <div className="mt-6 flex items-center gap-3.5">
                <span className="grid size-11 shrink-0 place-items-center rounded-full bg-terra text-[22px] font-extrabold text-white">{i + 1}</span>
                <h3 className="text-[22px] font-extrabold tracking-[-0.02em] lg:text-[24px]">{s.t}</h3>
              </div>
              <p className="mt-4 text-[16px] leading-[1.5] text-ink-2">{s.d}</p>
            </CardShell>
          </Reveal>
        ))}
      </ol>
    </section>
  );
}
