// Aviso do navegador ao fechar ou recarregar a aba gravada (#270). Só o content.ts importa este
// arquivo (o content script precisa sair como um arquivo único).

/** Avisa enquanto esta aba grava, pausada inclusive. Parou, ou a gravação é de outra aba: sem aviso. */
export const deveAvisarAoSair = (status: string | undefined, tabDaGravacao: number | undefined, estaAba: number | null) =>
  (status === "recording" || status === "paused") && tabDaGravacao != null && tabDaGravacao === estaAba;

export interface AlvoDeEventos {
  addEventListener(tipo: "beforeunload", fn: (e: BeforeUnloadEvent) => void): void;
  removeEventListener(tipo: "beforeunload", fn: (e: BeforeUnloadEvent) => void): void;
}

/** Liga e desliga o `beforeunload` da janela sem registrar o mesmo ouvinte duas vezes. */
export class AvisoAoSair {
  private ligado = false;
  private readonly ouvinte = (e: BeforeUnloadEvent) => {
    e.preventDefault();
    e.returnValue = ""; // navegadores mais antigos só mostram o aviso com returnValue
  };
  constructor(private readonly alvo: AlvoDeEventos) {}

  get ativo() { return this.ligado; }

  sincronizar(avisar: boolean) {
    if (avisar === this.ligado) return;
    if (avisar) this.alvo.addEventListener("beforeunload", this.ouvinte);
    else this.alvo.removeEventListener("beforeunload", this.ouvinte);
    this.ligado = avisar;
  }
}
