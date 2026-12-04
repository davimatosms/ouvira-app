import { Logo } from "../ui/Logo";
import { Reveal } from "../ui/Reveal";
import { WaitlistForm } from "../ui/WaitlistForm";
import { Cloud } from "./Cloud";
import { CTA_NOTES } from "./data";

export function FinalCta() {
  return (
    <section aria-labelledby="cta-titulo" className="px-4 pt-20 lg:px-16 lg:pt-[110px]">
      <Reveal className="on-blue relative mx-auto max-w-[1312px] overflow-hidden rounded-[30px] bg-azul px-5 pb-10 pt-11 text-center text-white lg:flex lg:min-h-[440px] lg:items-center lg:rounded-[40px] lg:p-0 lg:pl-[496px] lg:text-left">
        <Cloud x="80%" y="2%" s={0.9} dur={70} dx={-36} o={0.16} />
        <Cloud x="10%" y="82%" s={1} dur={80} o={0.16} />
        <Logo className="relative mx-auto size-[120px] text-white lg:absolute lg:left-[86px] lg:top-1/2 lg:mx-0 lg:size-[280px] lg:-translate-y-1/2" listenClassName="text-azul-claro" />
        <div className="relative mt-8 lg:mt-0 lg:w-full lg:max-w-[600px]">
          <h2 id="cta-titulo" className="text-balance font-display text-[34px] font-extrabold leading-[1.04] tracking-[-0.04em] lg:text-[56px]">
            Sua próxima reunião <span className="lg:block">merece um resumo.</span>
          </h2>
          <p className="mx-auto mt-4 max-w-[300px] text-[15px] leading-[1.45] text-azul-soft sm:max-w-none lg:mt-5 lg:text-[18px]">
            Deixe seu e-mail e a gente avisa quando sua vaga abrir.
          </p>
          <div className="mx-auto mt-7 max-w-[560px] lg:mx-0 lg:mt-8">
            <WaitlistForm inputId="email-final" onBlue />
          </div>
          <p className="mt-4 text-[13px] leading-[1.45] text-azul-soft lg:text-[13.5px]">{CTA_NOTES.join(" · ")}</p>
        </div>
      </Reveal>
    </section>
  );
}
