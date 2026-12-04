import { Reveal } from "../ui/Reveal";
import { Cloud } from "./Cloud";
import { NEW_FEATURES } from "./data";
import { FeatIcon, SoonBadge } from "./badges";
import { H2, Tag } from "./ui";

/* ---------------------------------------------------------------- frase de benefício */
export function Benefit() {
  return (
    <section aria-labelledby="beneficio-titulo" className="px-2 pt-20 lg:px-6 lg:pt-28">
      <div className="ld-sky-2 relative mx-auto max-w-[1392px] overflow-hidden rounded-[30px] px-5 py-14 text-center lg:rounded-[44px] lg:px-20 lg:py-24">
        <Cloud x="-4%" y="10%" s={0.7} dur={75} />
        <Cloud x="84%" y="62%" s={0.8} dur={85} dx={-40} />
        <Reveal className="relative">
          <H2 id="beneficio-titulo" className="mx-auto max-w-[900px] lg:text-[72px]">
            Envie 1 hora de reunião. <span className="text-azul lg:block">Leia em poucos minutos.</span>
          </H2>
          <p className="mx-auto mt-5 max-w-[520px] text-[15px] leading-[1.5] text-ardosia lg:mt-7 lg:text-[19px]">
            Você não precisa mais anotar nem rever a gravação inteira. O tempo que sobra volta para o seu dia.
          </p>
        </Reveal>
      </div>
    </section>
  );
}

/* ---------------------------------------------------------------- recursos novos */
export function NewFeatures() {
  return (
    <section id="em-breve" aria-labelledby="novos-titulo" className="scroll-mt-24 px-4 pt-20 lg:px-16 lg:pt-32">
      <div className="mx-auto max-w-[1312px]">
        <Reveal className="grid gap-5 lg:grid-cols-[1fr_430px] lg:items-end">
          <div>
            <Tag>O que vem por aí</Tag>
            <H2 id="novos-titulo" className="mt-5 lg:mt-8">
              A reunião não termina <span className="lg:block">no resumo.</span>
            </H2>
          </div>
          <p className="text-[16px] leading-[1.5] text-ardosia lg:pb-3 lg:text-[18px]">
            Estamos construindo estes recursos agora. Quem entra na lista vê cada um chegar primeiro.
          </p>
        </Reveal>
        <ul className="mt-8 grid gap-4 sm:grid-cols-2 lg:mt-14 lg:grid-cols-3 lg:gap-6">
          {NEW_FEATURES.map((f, i) => (
            <Reveal as="li" key={f.t} delay={(i % 3) * 90} className="rounded-[26px] bg-nevoa p-6 lg:rounded-[30px] lg:p-8">
              <div className="flex items-start justify-between gap-3">
                <FeatIcon name={f.icon} />
                {f.soon && <SoonBadge />}
              </div>
              <h3 className="mt-8 font-display text-[24px] font-extrabold leading-[1.08] tracking-[-0.03em] lg:mt-10 lg:text-[28px]">{f.t}</h3>
              <p className="mt-3 text-[14.5px] leading-[1.5] text-ardosia lg:text-[15.5px]">{f.d}</p>
            </Reveal>
          ))}
        </ul>
      </div>
    </section>
  );
}

/* ---------------------------------------------------------------- vídeo de demonstração (espaço reservado) */
export function Demo() {
  return (
    <section aria-labelledby="demo-titulo" className="px-4 pt-20 lg:px-16 lg:pt-32">
      <div className="mx-auto max-w-[1312px]">
        <Reveal className="text-center">
          <Tag>Veja funcionando</Tag>
          <H2 id="demo-titulo" className="mt-5 lg:mt-8">
            Do arquivo ao resumo <span className="lg:block">em um minuto.</span>
          </H2>
        </Reveal>
        <Reveal delay={90} className="mx-auto mt-8 max-w-[960px] lg:mt-14">
          <div
            role="img"
            aria-label="Espaço reservado para o vídeo de demonstração da Ouvira, que ainda não foi gravado."
            className="ld-sky relative grid aspect-video place-items-center overflow-hidden rounded-[26px] lg:rounded-[36px]"
          >
            <Cloud x="4%" y="14%" s={0.8} dur={70} />
            <Cloud x="76%" y="58%" s={0.9} dur={80} dx={-44} />
            <div className="relative flex flex-col items-center px-5 text-center">
              <span aria-hidden className="ld-shadow grid size-[72px] place-items-center rounded-full bg-azul text-white lg:size-24">
                <svg viewBox="0 0 24 24" fill="currentColor" className="ml-1 size-7 lg:size-9">
                  <path d="M7 4.5v15l13-7.5z" />
                </svg>
              </span>
              <p className="mt-5 font-display text-[22px] font-extrabold tracking-[-0.03em] text-navy lg:mt-7 lg:text-[32px]">Demonstração em breve</p>
              <p className="mt-1.5 max-w-[360px] text-[14px] leading-[1.45] text-ardosia lg:text-[16px]">Um vídeo curto mostrando uma reunião real virando resumo, decisões e tarefas.</p>
            </div>
          </div>
        </Reveal>
      </div>
    </section>
  );
}
