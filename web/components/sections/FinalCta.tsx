import { WaitlistForm } from "../ui/WaitlistForm";
import { Reveal } from "../ui/Reveal";

export function FinalCta() {
  return (
    <section aria-labelledby="cta-titulo" className="px-5 pb-16 pt-[110px] lg:pb-[60px]">
      <Reveal className="on-dark relative mx-auto max-w-[1240px] rounded-[36px] bg-[linear-gradient(135deg,#CC4A14,#8F300A)] px-6 pb-9 pt-6 text-center lg:flex lg:h-[420px] lg:items-center lg:rounded-[40px] lg:p-0 lg:pl-[520px] lg:text-left">
        <div aria-hidden className="pointer-events-none absolute left-1/2 top-4 size-[300px] -translate-x-1/2 rounded-full bg-[radial-gradient(circle,rgba(255,237,213,0.45),transparent_70%)] lg:hidden" />
        {/* eslint-disable-next-line @next/next/no-img-element */}
        <img
          src="/mascote-guara-recortado.webp"
          alt="Lobo-guará, mascote da Ouvira, com as orelhas em pé"
          width={835}
          height={903}
          loading="lazy"
          decoding="async"
          className="relative mx-auto h-[230px] w-auto lg:absolute lg:bottom-0 lg:left-[30px] lg:mx-0 lg:h-[510px] lg:w-[460px] lg:object-contain lg:object-bottom"
        />
        <div className="lg:w-full lg:max-w-[600px]">
          <h2 id="cta-titulo" className="mt-[26px] text-[34px] font-extrabold leading-[1.12] tracking-[-0.03em] text-white lg:mt-0 lg:text-[52px]">
            Sua próxima <br className="lg:hidden" />
            reunião <br className="hidden lg:block" />
            merece <br className="lg:hidden" />
            um resumo.
          </h2>
          <p className="mt-5 text-[16px] leading-[1.5] text-[#FFEDD5] lg:mt-6 lg:text-[18px]">
            Deixe seu e-mail e a gente avisa <br className="sm:hidden" />
            quando sua vaga abrir.
          </p>
          <div className="mx-auto mt-7 max-w-[570px] lg:mx-0 lg:mt-8">
            <WaitlistForm inputId="email-final" dark />
          </div>
        </div>
      </Reveal>
    </section>
  );
}
