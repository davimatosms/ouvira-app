import type { ReactNode } from "react";
import { Footer } from "../landing/Footer";
import { Landing } from "../landing/Landing";
import { Nav } from "../landing/Nav";

export function LegalLayout({ title, updated, intro, children }: { title: string; updated: string; intro: string; children: ReactNode }) {
  return (
    <Landing>
      <Nav base="/" />
      <main id="topo" className="px-5 pb-10 pt-[120px] lg:pt-[156px]">
        <article className="mx-auto max-w-[720px]">
          <p role="note" className="inline-block rounded-full border border-ld-ceu bg-ld-azul-soft px-4 py-2 text-[14px] font-bold text-ld-azul-3">
            Rascunho — revisar com um advogado antes de publicar
          </p>
          <h1 className="mt-6 font-display text-[36px] font-extrabold leading-[1.05] tracking-[-0.04em] lg:text-[52px]">{title}</h1>
          <p className="mt-3 text-[14px] text-ld-ardosia">Última atualização: {updated}</p>
          <p className="mt-6 text-[18px] leading-[1.65] text-ld-ardosia">{intro}</p>
          <div className="legal mt-4 text-[17px] leading-[1.7] text-ld-ardosia [&_a]:font-semibold [&_a]:text-ld-azul-3 [&_a]:underline [&_h2]:mb-3 [&_h2]:mt-10 [&_h2]:font-display [&_h2]:text-[26px] [&_h2]:font-extrabold [&_h2]:tracking-[-0.03em] [&_h2]:text-ld-navy [&_li]:mt-2 [&_p]:mt-3 [&_strong]:text-ld-navy [&_ul]:mt-3 [&_ul]:list-disc [&_ul]:pl-6">
            {children}
          </div>
        </article>
      </main>
      <Footer />
    </Landing>
  );
}
