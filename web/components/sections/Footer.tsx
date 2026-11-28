export function Footer() {
  return (
    <footer className="px-5 pb-10">
      <div className="mx-auto max-w-[1240px] border-t border-line pt-[22px]">
        <div className="flex flex-col gap-5 lg:flex-row lg:items-center lg:justify-between">
          <a href="/" className="flex items-center gap-2.5 lg:w-1/3" aria-label="Ouvira, voltar ao topo">
            {/* eslint-disable-next-line @next/next/no-img-element */}
            <img src="/icon-96.webp" alt="" width={36} height={36} loading="lazy" className="size-9" />
            <span className="text-[20px] font-extrabold tracking-[-0.03em]">Ouvira</span>
          </a>
          <p className="order-last text-[14px] font-semibold text-ink-2 lg:order-none lg:text-center">Feito no Brasil</p>
          <nav aria-label="Rodapé" className="lg:flex lg:w-1/3 lg:justify-end">
            <ul className="flex gap-[34px] text-[15px] font-medium text-ink-2 lg:gap-[34px] lg:text-[14px]">
              {[
                { l: "Privacidade", h: "/privacidade" },
                { l: "Termos", h: "/termos" },
                // TODO: trocar pelo e-mail real de contato
                { l: "Contato", h: "mailto:contato@ouvira.app" },
              ].map(({ l, h }) => (
                <li key={l}>
                  <a href={h} className="transition-colors duration-300 hover:text-terra">
                    {l}
                  </a>
                </li>
              ))}
            </ul>
          </nav>
        </div>
        <p className="mt-5 text-[13px] text-mute lg:mt-3">© 2026 Ouvira</p>
      </div>
    </footer>
  );
}
