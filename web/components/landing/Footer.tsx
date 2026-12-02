import Link from "next/link";
import { Logo } from "../ui/Logo";

const LINKS = [
  { l: "Privacidade", h: "/privacidade/" },
  { l: "Termos", h: "/termos/" },
  // TODO: trocar pelo e-mail real de contato
  { l: "Contato", h: "mailto:contato@ouvira.app" },
];

export function Footer() {
  return (
    <footer className="px-4 pb-10 pt-16 lg:px-16 lg:pt-20">
      <div className="mx-auto max-w-[1312px] border-t border-ld-linha pt-6 lg:pt-7">
        <div className="flex flex-col gap-6 lg:flex-row lg:items-center lg:justify-between">
          <Link href="/" className="ld-btn w-fit rounded-lg lg:w-1/3" aria-label="Ouvira, página inicial">
            <Logo variant="completo" className="h-[30px] w-auto text-ld-navy" symbolClassName="text-ld-navy" listenClassName="text-ld-azul" />
          </Link>
          <p className="order-last text-[14px] font-semibold text-ld-ardosia lg:order-none lg:text-center">Feito no Brasil</p>
          <nav aria-label="Rodapé" className="lg:flex lg:w-1/3 lg:justify-end">
            <ul className="flex gap-8 text-[15px] font-medium text-ld-ardosia lg:text-[14px]">
              {LINKS.map(({ l, h }) => (
                <li key={l}>
                  <a href={h} className="ld-link rounded-md">
                    {l}
                  </a>
                </li>
              ))}
            </ul>
          </nav>
        </div>
        <p className="mt-4 text-[13px] text-ld-ardosia lg:mt-3">© 2026 Ouvira</p>
      </div>
    </footer>
  );
}
