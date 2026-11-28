import { SPEAKERS } from "@/lib/tokens";
import { Avatar, CardShell, Chip, Eyebrow, SectionTitle } from "../ui/primitives";
import { Reveal } from "../ui/Reveal";

const hl = "font-bold text-terra underline decoration-terra/60 decoration-2 underline-offset-[3px]";

export function Portuguese() {
  const rows = [
    { n: "Bruna", c: 1, t: "00:03:12", body: <>Bora fechar a sprint hoje, gente. O <span className={hl}>OKR</span> de vendas tá no vermelho.</> },
    { n: "Caio", c: 3, t: "00:03:20", body: <>Tô com o deploy travado, mas <span className={hl}>daqui a pouco</span> eu destravo, fica tranquilo.</> },
    { n: "Bruna", c: 1, t: "00:03:29", body: <>Beleza! Qualquer coisa <span className={hl}>me dá um toque</span> no Slack que a gente resolve.</> },
  ];
  return (
    <section aria-labelledby="pt-titulo" className="bg-bg-warm px-5 py-16 lg:py-[90px]">
      <div className="mx-auto grid max-w-[1240px] items-center gap-14 lg:grid-cols-[1fr_640px] lg:gap-10">
        <Reveal className="max-w-[500px] lg:pl-0">
          <Eyebrow>Feita para o português</Eyebrow>
          <SectionTitle className="mt-[22px] !text-left">
            <span id="pt-titulo">
              Entende o jeito <br />
              que a gente fala.
            </span>
          </SectionTitle>
          <p className="mt-6 text-[16px] leading-[1.55] text-ink-2 lg:text-[18px]">
            Sotaques de cada canto do Brasil, gírias, termos de trabalho e palavras em inglês no meio da frase. A transcrição sai como foi dita.
          </p>
          <ul className="mt-7 flex flex-wrap gap-2.5">
            {["Sotaques", "Gírias", "Termos de trabalho"].map((s) => (
              <li key={s}>
                <Chip className="h-[38px] px-5 text-[14px]">{s}</Chip>
              </li>
            ))}
          </ul>
        </Reveal>

        <Reveal delay={150} className="relative">
          <Chip className="absolute -top-[18px] right-5 z-10 h-[34px] border-terra bg-terra px-5 text-[13.5px] font-bold text-white">Transcrito em PT-BR</Chip>
          <CardShell className="shadow-card">
            <div className="flex items-center gap-2.5 border-b border-line px-6 py-[22px]">
              <span aria-hidden className="size-2.5 rounded-full bg-red-500" />
              <span className="text-[15px] font-bold">Daily do time de produto</span>
            </div>
            <ul className="space-y-6 px-6 py-7">
              {rows.map((r, i) => (
                <li key={i} className="flex gap-3.5">
                  <Avatar letter={r.n[0]} speaker={r.c} size={32} className="mt-0.5" />
                  <div>
                    <p className="text-[14px] leading-5">
                      <b style={{ color: SPEAKERS[r.c] }}>{r.n}</b> <span className="ml-2 text-[12px] font-medium text-mute">{r.t}</span>
                    </p>
                    <p className="mt-1 text-[15.5px] leading-[1.5]">{r.body}</p>
                  </div>
                </li>
              ))}
            </ul>
          </CardShell>
        </Reveal>
      </div>
    </section>
  );
}
