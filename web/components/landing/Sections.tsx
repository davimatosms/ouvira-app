import { EXTENSION_URL } from "@/lib/extension";
import { Logo } from "../ui/Logo";
import { Reveal } from "../ui/Reveal";
import { Cloud } from "./Cloud";
import { FACTS, PIPELINE, PRIVACY, STEPS } from "./data";
import { Avatar, Check, Line, SPK, SummaryCard, TasksCard, Timeline } from "./product";
import { SoonBadge } from "./badges";
import { FactIcon, H2, Tag } from "./ui";

/* ---------------------------------------------------------------- fatos */
export function Facts() {
  return (
    <section aria-labelledby="fatos-titulo" className="px-4 pt-20 lg:px-16 lg:pt-28">
      <div className="mx-auto max-w-[1312px]">
        <Reveal className="flex flex-col gap-2 lg:flex-row lg:items-end lg:justify-between">
          <h2 id="fatos-titulo" className="font-display text-[28px] font-extrabold tracking-[-0.035em] lg:text-[44px]">
            Fatos, não promessas.
          </h2>
          <p className="text-[15px] text-ardosia lg:text-[16px]">Tudo aqui já vale para a primeira versão.</p>
        </Reveal>
        <ul className="mt-6 grid grid-cols-2 gap-2 lg:mt-8 lg:grid-cols-4 lg:gap-6">
          {FACTS.map((f, i) => (
            <Reveal as="li" key={f.t} delay={i * 90} className="rounded-[24px] bg-nevoa p-[18px] lg:rounded-[28px] lg:p-7">
              <FactIcon name={f.icon} className="size-10 lg:size-12" />
              <h3 className="mt-7 font-display text-[21px] font-extrabold leading-[1.05] tracking-[-0.03em] lg:mt-12 lg:text-[30px]">{f.t}</h3>
              <p className="mt-2.5 text-[13px] leading-[1.4] text-ardosia lg:mt-3 lg:text-[14.5px] lg:leading-[1.45]">{f.d}</p>
            </Reveal>
          ))}
        </ul>
      </div>
    </section>
  );
}

/* ---------------------------------------------------------------- como funciona */
function StepArt({ k }: { k: number }) {
  if (k === 0)
    return (
      <div className="ld-shadow-3 flex w-[260px] items-center gap-3.5 rounded-2xl bg-white p-2.5 pr-5">
        <FactIcon name="relogio" className="size-10" />
        <span className="text-left">
          <b className="block text-[14px]">Daily do produto · 10:00</b>
          <span className="text-[12px] font-medium text-ardosia">Google Meet · Ouvira entra</span>
        </span>
      </div>
    );
  if (k === 1) {
    const alt = [10, 20, 34, 46, 26, 14, 30, 40, 18, 12, 28, 44, 32, 16, 22, 38, 24, 12, 30, 42, 20, 14];
    return (
      <div className="flex items-center gap-8">
        <div className="flex h-12 items-center gap-[3.6px]">
          {alt.map((h, i) => (
            <i key={i} className="w-1 rounded-full opacity-90" style={{ height: h, background: SPK[Math.floor(i / 8) % 3] }} />
          ))}
        </div>
        <div className="space-y-1.5">
          {[0, 1, 2].map((c) => (
            <div key={c} className="flex h-[22px] w-[74px] items-center rounded-full pl-2" style={{ background: `color-mix(in srgb, ${SPK[c]} 16%, transparent)` }}>
              <i className="size-3 rounded-full" style={{ background: SPK[c] }} />
            </div>
          ))}
        </div>
      </div>
    );
  }
  return (
    <div className="ld-shadow-3 w-[280px] rounded-2xl bg-white p-4 text-left">
      <p className="flex items-center gap-2.5 text-[14px] font-bold">
        <Logo className="size-[22px] text-navy" listenClassName="text-azul" /> Seu resumo está pronto
      </p>
      <p className="mt-1.5 text-[12.5px] font-medium text-ardosia">Planejamento do Projeto X</p>
      <p className="mt-1.5 flex items-center gap-2 text-[12px] font-semibold">
        <Check size={14} /> 2 decisões · 4 tarefas
      </p>
    </div>
  );
}

export function HowItWorks() {
  return (
    <section id="como-funciona" aria-labelledby="como-titulo" className="scroll-mt-24 px-4 pt-20 lg:px-16 lg:pt-32">
      <div className="mx-auto max-w-[1312px]">
        <Reveal className="grid gap-5 lg:grid-cols-[1fr_430px] lg:items-end">
          <div>
            <Tag>Como funciona</Tag>
            <H2 id="como-titulo" className="mt-5 lg:mt-8">
              Três passos. <span className="lg:block">Conecte a agenda e pronto.</span>
            </H2>
          </div>
          <p className="text-[16px] leading-[1.5] text-ardosia lg:pb-3 lg:text-[18px]">
            O assistente da Ouvira entra nas reuniões marcadas, grava e entrega o resumo. {EXTENSION_URL ? "Prefere sem assistente? Grave com a extensão." : "Prefere sem assistente? Importe o arquivo."}
          </p>
        </Reveal>
        <ol className="mt-8 grid gap-4 md:grid-cols-3 lg:mt-14 lg:gap-6">
          {STEPS.map((s, i) => (
            <Reveal as="li" key={s.t} delay={i * 90} className="rounded-[28px] bg-nevoa p-5">
              <div aria-hidden className="grid h-40 place-items-center overflow-hidden rounded-[20px] bg-ceu-2">
                <StepArt k={i} />
              </div>
              <div className="mt-7 flex items-center gap-3.5 px-2">
                <span aria-hidden className="grid size-12 shrink-0 place-items-center rounded-full bg-navy font-display text-[24px] font-extrabold text-white">
                  {i + 1}
                </span>
                <h3 className="font-display text-[26px] font-extrabold tracking-[-0.03em] lg:text-[28px]">{s.t}</h3>
              </div>
              <p className="mt-4 px-2 pb-2 text-[15.5px] leading-[1.5] text-ardosia">
                {s.d}
                {s.soon && (
                  <span className="mt-3 flex items-start gap-2.5 text-[14px] leading-[1.4] text-navy">
                    <SoonBadge className="mt-px" />
                    <span>{s.soon}</span>
                  </span>
                )}
              </p>
            </Reveal>
          ))}
        </ol>
      </div>
    </section>
  );
}

/* ---------------------------------------------------------------- recursos (bento) */
export function Features() {
  return (
    <section id="recursos" aria-labelledby="recursos-titulo" className="scroll-mt-24 px-4 pt-20 lg:px-16 lg:pt-32">
      <div className="mx-auto max-w-[1312px]">
        <Reveal className="grid gap-5 lg:grid-cols-[1fr_430px] lg:items-end">
          <div>
            <Tag>Recursos</Tag>
            <H2 id="recursos-titulo" className="mt-5 lg:mt-8">
              Feito para quem passa <span className="lg:block">o dia em reunião.</span>
            </H2>
          </div>
          <p className="text-[16px] leading-[1.5] text-ardosia lg:pb-3 lg:text-[18px]">
            Conecte a agenda ou {EXTENSION_URL ? "grave com a extensão" : "importe o arquivo"} e receba a conversa separada por falante, com resumo, decisões e tarefas.
          </p>
        </Reveal>

        <div className="mt-8 grid gap-4 lg:mt-14 lg:grid-cols-[760fr_528fr] lg:gap-6">
          <Reveal className="ld-sky-2 overflow-hidden rounded-[26px] p-5 lg:rounded-[32px] lg:p-10">
            <h3 className="font-display text-[24px] font-extrabold tracking-[-0.03em] lg:text-[32px]">Quem falou o quê</h3>
            <p className="mt-1.5 text-[14px] text-ardosia lg:text-[15.5px]">Cada fala tem nome, cor e horário. Dá para renomear os falantes.</p>
            <div aria-hidden className="ld-shadow-3 mt-5 space-y-5 rounded-[18px] bg-white p-4 lg:mt-7 lg:rounded-[22px] lg:p-6">
              <Timeline />
              <Line i={0} size={14} />
              <div className="hidden sm:block">
                <Line i={1} size={14} />
              </div>
            </div>
          </Reveal>

          <Reveal delay={90} className="relative flex min-h-[360px] flex-col overflow-hidden rounded-[26px] bg-azul p-5 text-white lg:min-h-[400px] lg:rounded-[32px] lg:p-10">
            <h3 className="font-display text-[28px] font-extrabold leading-[1.05] tracking-[-0.03em] lg:text-[36px]">
              Tarefas com <span className="block">dono e prazo.</span>
            </h3>
            <div aria-hidden className="mx-auto mt-8 flex w-full max-w-[440px] flex-1 items-center px-2 lg:mt-10 lg:px-4" style={{ rotate: "-3deg" }}>
              <TasksCard className="ld-shadow" n={3} />
            </div>
          </Reveal>

          <Reveal className="on-navy relative overflow-hidden rounded-[26px] bg-navy p-5 text-white lg:grid lg:min-h-[460px] lg:grid-cols-[200px_1fr] lg:gap-6 lg:rounded-[32px] lg:p-10">
            <div>
              <Logo className="size-[30px] text-white lg:size-[34px]" listenClassName="text-azul-claro" />
              <h3 className="mt-12 font-display text-[28px] font-extrabold leading-[1.05] tracking-[-0.03em] lg:mt-[76px] lg:text-[36px]">
                Resumo e <span className="block">decisões.</span>
              </h3>
              <p className="mt-4 text-[14px] leading-[1.5] text-sobre-navy lg:text-[15.5px]">Escritos a partir da transcrição. Tudo editável antes de mandar para o time.</p>
            </div>
            <div aria-hidden className="mt-6 lg:-mr-2 lg:mt-0" style={{ rotate: "3deg" }}>
              <SummaryCard className="ld-shadow" />
            </div>
          </Reveal>

          <Reveal delay={90} className="rounded-[26px] bg-nevoa p-5 lg:rounded-[32px] lg:p-10">
            <h3 className="font-display text-[24px] font-extrabold tracking-[-0.03em] lg:text-[32px]">Da gravação ao resumo</h3>
            <p className="mt-1.5 text-[14px] text-ardosia lg:text-[15.5px]">Pare a gravação e feche a aba. A Ouvira processa uma reunião por vez.</p>
            <div className="ld-shadow-3 mt-5 rounded-[18px] bg-white p-4 lg:mt-7 lg:rounded-[22px] lg:p-6">
              <div className="flex items-center gap-3.5 border-b border-linha pb-4">
                <FactIcon name="arquivo" className="size-11" />
                <div className="min-w-0 flex-1">
                  <p className="truncate text-[15px] font-semibold">Planejamento do projeto X</p>
                  <p className="text-[13px] font-medium text-ardosia">1 h 12 min · gravada agora</p>
                </div>
                <span className="hidden h-[26px] items-center rounded-full bg-azul-soft px-2.5 text-[12px] font-semibold text-azul sm:inline-flex">Processando</span>
              </div>
              <ul className="mt-4 space-y-3.5">
                {PIPELINE.map((p) => (
                  <li key={p.t} className={`flex items-center gap-3 text-[15px] ${p.state === "todo" ? "font-medium text-ardosia" : p.state === "doing" ? "font-semibold" : "font-medium"}`}>
                    {p.state === "done" && <Check size={20} />}
                    {p.state === "doing" && <span aria-hidden className="ld-spin size-5 rounded-full border-[2.4px] border-linha border-t-azul" />}
                    {p.state === "todo" && <span aria-hidden className="size-5 rounded-full border-2 border-linha" />}
                    {p.t}
                    <span className="sr-only">{p.state === "done" ? "(feito)" : p.state === "doing" ? "(em andamento)" : "(a seguir)"}</span>
                  </li>
                ))}
              </ul>
            </div>
          </Reveal>
        </div>
      </div>
    </section>
  );
}

/* ---------------------------------------------------------------- português */
const DAILY = [
  { s: 0, t: "00:03:12", body: ["Bora fechar a sprint hoje, gente. O ", "OKR", " de vendas tá no vermelho."] },
  { s: 1, t: "00:03:20", body: ["Tô com o deploy travado, mas ", "daqui a pouco", " eu destravo, fica tranquilo."] },
  { s: 0, t: "00:03:29", body: ["Beleza! Qualquer coisa ", "me dá um toque", " no Slack que a gente resolve."] },
];
const NAMES = ["Bruna", "Caio"];

export function Portuguese() {
  return (
    <section aria-labelledby="pt-titulo" className="px-2 pt-20 lg:px-6 lg:pt-32">
      <div className="ld-sky-2 relative mx-auto max-w-[1392px] overflow-hidden rounded-[30px] px-5 py-10 lg:rounded-[44px] lg:px-20 lg:py-[110px]">
        <Cloud x="86%" y="4%" s={0.6} dur={70} dx={-30} />
        <Cloud x="2%" y="84%" s={0.7} dur={80} />
        <div className="relative grid items-center gap-12 lg:grid-cols-[1fr_600px] lg:gap-10">
          <Reveal>
            <Tag>Feita para o português</Tag>
            <H2 id="pt-titulo" className="mt-5 lg:mt-8 lg:text-[60px]">
              Entende o jeito <span className="lg:block">que a gente fala.</span>
            </H2>
            <p className="mt-5 max-w-[470px] text-[15px] leading-[1.5] text-ardosia lg:mt-7 lg:text-[18px]">
              Sotaques de cada canto do Brasil, gírias, termos de trabalho e palavras em inglês no meio da frase. A transcrição sai como foi dita.
            </p>
            <ul className="mt-6 flex flex-wrap gap-2 lg:mt-8 lg:gap-2.5">
              {["Sotaques", "Gírias", "Termos de trabalho"].map((s) => (
                <li key={s} className="flex h-[34px] items-center rounded-full bg-white px-4 text-[13px] font-semibold lg:h-10 lg:px-5 lg:text-[14.5px]">
                  {s}
                </li>
              ))}
            </ul>
          </Reveal>
          <Reveal delay={140} className="relative">
            <div className="lg:rotate-[-2deg]">
              <p className="absolute -top-4 right-4 z-10 flex h-[30px] items-center rounded-full bg-azul px-4 text-[12px] font-bold text-white lg:right-8 lg:h-[34px] lg:text-[13.5px]">
                Transcrito em PT-BR
              </p>
              <div className="ld-shadow rounded-[24px] bg-white">
                <p className="flex items-center gap-2.5 border-b border-linha px-6 py-[22px] text-[15px] font-bold">
                  <span aria-hidden className="size-2.5 rounded-full bg-[#DC2626]" />
                  Daily do time de produto
                </p>
                <ul className="space-y-6 px-6 py-7">
                  {DAILY.map((r, i) => (
                    <li key={i} className="flex gap-3.5">
                      <Avatar s={r.s} size={32} />
                      <div>
                        <p className="text-[14px] leading-5">
                          <b style={{ color: SPK[r.s] }}>{NAMES[r.s]}</b> <span className="ml-2 text-[12px] font-medium text-ardosia">{r.t}</span>
                        </p>
                        <p className="mt-1 text-[14.5px] leading-[1.5] lg:text-[15.5px]">
                          {r.body[0]}
                          <mark className="bg-transparent font-bold text-azul underline decoration-azul/60 decoration-2 underline-offset-[3px]">{r.body[1]}</mark>
                          {r.body[2]}
                        </p>
                      </div>
                    </li>
                  ))}
                </ul>
              </div>
            </div>
          </Reveal>
        </div>
      </div>
    </section>
  );
}

/* ---------------------------------------------------------------- privacidade */
export function Privacy() {
  return (
    <section id="privacidade" aria-labelledby="priv-titulo" className="scroll-mt-24 px-4 pt-20 lg:px-16 lg:pt-[100px]">
      <Reveal className="on-navy mx-auto grid max-w-[1312px] items-center gap-8 rounded-[30px] bg-navy px-6 py-10 text-white lg:grid-cols-[1fr_636px] lg:rounded-[36px] lg:px-[52px] lg:py-[52px]">
        <div>
          <span aria-hidden className="grid size-[60px] place-items-center rounded-[17px] bg-azul lg:size-[72px] lg:rounded-[20px]">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth={2.2} strokeLinecap="round" strokeLinejoin="round" className="size-7 lg:size-8">
              <rect x="5" y="11" width="14" height="10" rx="2.5" />
              <path d="M8 11V8a4 4 0 0 1 8 0v3" />
            </svg>
          </span>
          <h2 id="priv-titulo" className="mt-8 font-display text-[38px] font-extrabold leading-[1.04] tracking-[-0.04em] lg:mt-10 lg:text-[56px]">
            Sua reunião <span className="block">é sua.</span>
          </h2>
          <p className="mt-4 max-w-[380px] text-[15px] leading-[1.5] text-sobre-navy lg:text-[18px]">
            Tratamos o áudio como o que ele é: conversa privada. Tudo de acordo com a LGPD.
          </p>
        </div>
        <ul className="grid gap-3 sm:grid-cols-2 lg:gap-6">
          {PRIVACY.map((it, i) => (
            <Reveal as="li" key={it.t} delay={i * 90} className="rounded-[20px] border border-[#24384F] bg-[#16263D] p-6 transition-colors duration-300 hover:border-[#3A5272]">
              <div className="flex items-center gap-3">
                <span aria-hidden className="grid size-7 shrink-0 place-items-center rounded-full bg-[#1E3A6E] text-azul-claro">
                  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth={3} strokeLinecap="round" strokeLinejoin="round" className="size-4">
                    <path d="M5 12.5l4.5 4.5L19 7.5" />
                  </svg>
                </span>
                <h3 className="text-[16px] font-bold lg:text-[16.5px]">{it.t}</h3>
              </div>
              <p className="mt-4 text-[14.5px] leading-[1.5] text-sobre-navy">{it.d}</p>
            </Reveal>
          ))}
        </ul>
      </Reveal>
    </section>
  );
}
