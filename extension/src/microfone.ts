// Escolha do microfone (#251): a lista do popup, a escolha guardada e o que vai pro getUserMedia do offscreen.
// "" quer dizer o padrão do sistema. Nada aqui pede permissão nova: só usa a do microfone, que já existe.

/** Chave em chrome.storage.local com o deviceId escolhido ("" = padrão do sistema). */
export const CHAVE_MICROFONE = "microfone";
export const MSG_MICROFONE_SUMIU = "O microfone escolhido não está mais conectado. Voltamos para o padrão do sistema.";

export interface OpcaoMicrofone { id: string; nome: string }
/** O pedaço de MediaDeviceInfo que a lista usa (facilita o teste). */
export interface Dispositivo { kind: string; deviceId: string; label: string }

// O Chrome lista o padrão e o de comunicação como aparelhos à parte; eles repetem um microfone real.
const IDS_DO_SISTEMA = new Set(["", "default", "communications"]);

/** "Padrão do sistema" primeiro, depois cada microfone uma vez, na ordem do Chrome. */
export function opcoesMicrofone(dispositivos: Dispositivo[]): OpcaoMicrofone[] {
  const vistos = new Set<string>();
  const lista: OpcaoMicrofone[] = [{ id: "", nome: "Padrão do sistema" }];
  for (const d of dispositivos) {
    if (d.kind !== "audioinput" || IDS_DO_SISTEMA.has(d.deviceId) || vistos.has(d.deviceId)) continue;
    vistos.add(d.deviceId);
    lista.push({ id: d.deviceId, nome: d.label.trim() || `Microfone ${lista.length}` });
  }
  return lista;
}

/** Sem a permissão do microfone, o Chrome lista os aparelhos sem nome e sem id: a lista não serve pra conferir. */
export const listaConfiavel = (dispositivos: Dispositivo[]) =>
  dispositivos.some((d) => d.kind === "audioinput" && d.label.trim() !== "");

/**
 * Confere a escolha guardada contra a lista atual. Se o microfone sumiu, volta pro padrão e avisa.
 * Com uma lista não confiável (sem permissão), mantém a escolha: não dá pra saber se ele sumiu.
 */
export function conferirEscolha(guardado: unknown, opcoes: OpcaoMicrofone[], confiavel = true): { id: string; sumiu: boolean } {
  const id = typeof guardado === "string" ? guardado : "";
  if (!id || !confiavel) return { id, sumiu: false };
  return opcoes.some((o) => o.id === id) ? { id, sumiu: false } : { id: "", sumiu: true };
}

/** Restrições de áudio do microfone. Com um id, pede exatamente aquele aparelho. */
export function restricoesMicrofone(id: string | undefined): MediaTrackConstraints {
  const base: MediaTrackConstraints = { echoCancellation: true, noiseSuppression: true };
  return id ? { ...base, deviceId: { exact: id } } : base;
}

/**
 * Abre o microfone escolhido; se ele não existir mais (ou recusar), tenta o padrão do sistema, sem erro.
 * `abrir` é o getUserMedia (injetado para o teste). Devolve o stream e se precisou cair no padrão.
 */
export async function abrirMicrofone<S>(
  id: string | undefined,
  abrir: (c: MediaStreamConstraints) => Promise<S>,
): Promise<{ stream: S; caiuNoPadrao: boolean }> {
  if (id) {
    try { return { stream: await abrir({ audio: restricoesMicrofone(id) }), caiuNoPadrao: false }; }
    catch (e) {
      // Sem permissão não adianta tentar de novo; aparelho sumido ou ocupado cai pro padrão.
      if ((e as { name?: string })?.name === "NotAllowedError") throw e;
    }
  }
  return { stream: await abrir({ audio: restricoesMicrofone(undefined) }), caiuNoPadrao: !!id };
}
