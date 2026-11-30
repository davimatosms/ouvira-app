import Link from "next/link";
import { buttonClass } from "@/components/app/buttonClass";
import { Mascot } from "@/components/app/ui";

export default function NotFound() {
  return (
    <main className="grid min-h-dvh place-items-center bg-bg px-5 py-16">
      <div className="mx-auto flex max-w-[460px] flex-col items-center text-center">
        <Mascot kind="sentado" size={200} />
        <h1 className="mt-6 text-[28px] font-extrabold tracking-[-0.02em]">Não encontramos esta página</h1>
        <p className="mt-2 text-[15px] leading-[1.55] text-ink-2">Ela pode ter sido movida ou o link está errado. Se alguém compartilhou com você, peça um link novo.</p>
        <div className="mt-6 flex flex-wrap justify-center gap-3">
          <Link href="/app/" className={buttonClass("primary", "md")}>Voltar para minhas reuniões</Link>
          <Link href="/app/tarefas/" className={buttonClass("secondary", "md")}>Ver tarefas</Link>
        </div>
      </div>
    </main>
  );
}
