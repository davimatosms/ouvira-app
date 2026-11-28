import type { ReactNode } from "react";
import { MotionProvider } from "../ui/MotionProvider";
import { Footer } from "./Footer";
import { Navbar } from "./Navbar";

export function LegalLayout({ title, updated, intro, children }: { title: string; updated: string; intro: string; children: ReactNode }) {
  return (
    <MotionProvider>
      <Navbar base="/" />
      <main id="topo" className="px-5 pb-20 pt-[120px] lg:pt-[156px]">
        <article className="mx-auto max-w-[720px]">
          <p role="note" className="inline-block rounded-full border border-terra-line bg-terra-soft px-4 py-2 text-[14px] font-bold text-terra-dark">
            Rascunho — revisar com um advogado antes de publicar
          </p>
          <h1 className="mt-6 text-[36px] font-extrabold leading-[1.1] tracking-[-0.03em] lg:text-[48px]">{title}</h1>
          <p className="mt-3 text-[14px] text-mute">Última atualização: {updated}</p>
          <p className="mt-6 text-[18px] leading-[1.65] text-ink-2">{intro}</p>
          <div className="legal mt-4 text-[17px] leading-[1.7] text-ink-2 [&_a]:font-semibold [&_a]:text-terra-dark [&_a]:underline [&_h2]:mb-3 [&_h2]:mt-10 [&_h2]:text-[24px] [&_h2]:font-bold [&_h2]:tracking-[-0.02em] [&_h2]:text-ink [&_li]:mt-2 [&_p]:mt-3 [&_strong]:text-ink [&_ul]:mt-3 [&_ul]:list-disc [&_ul]:pl-6">
            {children}
          </div>
        </article>
      </main>
      <Footer />
    </MotionProvider>
  );
}
