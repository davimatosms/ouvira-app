/** Dado que só o dono do projeto pode preencher. Fica bem visível no site até ser trocado pelo texto real. */
export function Pendente({ children }: { children: string }) {
  return (
    <mark className="inline rounded-md border-2 border-[#F59E0B] bg-[#FEF3C7] px-1.5 py-0.5 font-extrabold not-italic text-[#92400E] [box-decoration-break:clone]">
      [A DEFINIR PELO DONO: {children}]
    </mark>
  );
}
