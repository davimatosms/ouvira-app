import { CheckIcon, LockIcon } from "../ui/icons";
import { Reveal } from "../ui/Reveal";

const ITEMS = [
  { t: "O áudio é apagado", d: "Depois do processamento, o arquivo some dos nossos servidores." },
  { t: "Só no seu perfil", d: "Transcrição e resumo ficam com quem gravou, ninguém mais." },
  { t: "Sem treinar IA", d: "Nada do que você grava é usado para treinar modelos." },
  { t: "Conforme a LGPD", d: "Você pode exportar ou apagar seus dados quando quiser." },
];

export function Privacy() {
  return (
    <section id="privacidade" aria-labelledby="priv-titulo" className="px-5 py-10 lg:py-[60px]">
      <Reveal className="on-dark mx-auto max-w-[1240px] rounded-[32px] bg-ink px-6 py-10 lg:rounded-[36px] lg:px-[52px] lg:py-[56px]">
        <div className="grid items-center gap-10 lg:grid-cols-[1fr_636px] lg:gap-8">
          <div>
            <span aria-hidden className="grid size-16 place-items-center rounded-[18px] bg-terra text-white lg:size-[72px] lg:rounded-[20px]">
              <LockIcon className="size-8 lg:size-9" />
            </span>
            <h2 id="priv-titulo" className="mt-8 text-[36px] font-extrabold leading-[1.15] tracking-[-0.03em] text-white lg:mt-9 lg:text-[46px]">
              Sua reunião <br className="lg:hidden" />
              é sua.
            </h2>
            <p className="mt-4 max-w-[380px] text-[16px] leading-[1.55] text-[#D6D3D1] lg:text-[18px]">
              Tratamos o áudio como o que ele é: conversa privada. Tudo de acordo com a LGPD.
            </p>
          </div>
          <ul className="grid gap-3.5 sm:grid-cols-2 lg:gap-6">
            {ITEMS.map((it) => (
              <li key={it.t} className="rounded-[20px] border border-[#3A3532] bg-[#292524] p-6 transition-colors duration-500 hover:border-[#57534E]">
                <div className="flex items-center gap-3">
                  <span aria-hidden className="grid size-7 shrink-0 place-items-center rounded-full bg-[#14532D] text-[#4ADE80]">
                    <CheckIcon className="size-4" strokeWidth={3} />
                  </span>
                  <h3 className="text-[16.5px] font-extrabold tracking-[-0.01em] text-white">{it.t}</h3>
                </div>
                <p className="mt-4 text-[14.5px] leading-[1.5] text-[#D6D3D1]">{it.d}</p>
              </li>
            ))}
          </ul>
        </div>
      </Reveal>
    </section>
  );
}
