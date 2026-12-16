"use client";

import { Fragment, useSyncExternalStore } from "react";
import { listaDeAtalhos } from "@/lib/atalhos";
import { Kbd, Modal } from "./ui";

const semAssinatura = () => () => {};

/** Janela "Atalhos do teclado" (issue #271): abre com "?" ou pelo link "Atalhos" do menu da conta. */
export function AtalhosModal({ open, onClose }: { open: boolean; onClose: () => void }) {
  const plataforma = useSyncExternalStore(semAssinatura, () => navigator.platform, () => "MacIntel");
  const grupos = listaDeAtalhos(plataforma);
  return (
    <Modal open={open} onClose={onClose} title="Atalhos do teclado" width={480}>
      <div className="flex flex-col gap-5">
        {grupos.map((g) => (
          <section key={g.titulo} aria-labelledby={`atalhos-${g.titulo}`}>
            <h3 id={`atalhos-${g.titulo}`} className="text-[12px] font-semibold tracking-[0.06em] text-mute uppercase">
              {g.titulo}
            </h3>
            {g.nota && <p className="mt-0.5 text-[12px] text-mute">{g.nota}</p>}
            <dl className="mt-2 divide-y divide-line rounded-md border border-line">
              {g.itens.map((a) => (
                <div key={a.descricao} className="flex items-center justify-between gap-4 px-3 py-2.5">
                  <dt className="text-[13px] text-ink">{a.descricao}</dt>
                  <dd className="flex shrink-0 items-center gap-1 text-[11px] text-mute">
                    {a.teclas.map((combo, i) => (
                      <Fragment key={combo.join("+")}>
                        {i > 0 && <span aria-hidden="true">ou</span>}
                        <span className="flex items-center gap-0.5" aria-label={combo.join(" + ")}>
                          {combo.map((k) => (
                            <Kbd key={k}>{k}</Kbd>
                          ))}
                        </span>
                      </Fragment>
                    ))}
                  </dd>
                </div>
              ))}
            </dl>
          </section>
        ))}
      </div>
    </Modal>
  );
}
