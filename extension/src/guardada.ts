// #417: a gravação que ainda não subiu fica guardada no IndexedDB da extensão, só neste computador. Assim ela
// não some se o Chrome fechar (ou a extensão atualizar) antes do envio. Sai daqui quando sobe, quando a pessoa
// dispensa o erro ou descarta, e quando começa uma gravação nova.
import { capturaPerdida } from "./captura-perdida";
import { elapsedMs, type MeetingType, type RecState } from "./types";
import type { Turno } from "./turnos";

/** falantes (#471): quem o Meet mostrou falando, para o "Tentar de novo" mandar igual. */
export interface Guardada { blob: Blob; title: string; meetingType: MeetingType; falantes?: Turno[] }

const BANCO = "ouvira";
const LOJA = "gravacao";
const CHAVE = "pendente";

function abrir(): Promise<IDBDatabase> {
  return new Promise((ok, no) => {
    const req = indexedDB.open(BANCO, 1);
    req.onupgradeneeded = () => req.result.createObjectStore(LOJA);
    req.onsuccess = () => ok(req.result);
    req.onerror = () => no(req.error);
  });
}

async function naLoja<T>(modo: IDBTransactionMode, pedir: (s: IDBObjectStore) => IDBRequest): Promise<T> {
  const db = await abrir();
  try {
    return await new Promise<T>((ok, no) => {
      const tx = db.transaction(LOJA, modo);
      const req = pedir(tx.objectStore(LOJA));
      tx.oncomplete = () => ok(req.result as T);
      tx.onerror = () => no(tx.error);
      tx.onabort = () => no(tx.error);
    });
  } finally {
    db.close();
  }
}

// #439: enquanto grava, os trechos novos vão para a mesma loja a cada 30 s, em chaves "gravando-000001"...
// e o título, o tipo e o tempo gravado em "gravando". Se o Chrome fechar no meio, o que foi gravado volta.
const META = "gravando";
const trechos = () => IDBKeyRange.bound("gravando-", "gravando-\uffff"); // só no navegador
export const chaveTrecho = (n: number) => `gravando-${String(n).padStart(6, "0")}`;
export interface MetaGravando { title: string; meetingType: MeetingType; gravadoMs: number }
const limparTrechos = (s: IDBObjectStore) => { s.delete(META); return s.delete(trechos()); };

/** A gravação parou: guarda a inteira e solta os trechos, que ela já contém. */
export const guardar = (g: Guardada) => naLoja<void>("readwrite", (s) => { limparTrechos(s); return s.put(g, CHAVE); });
/** #439: mais um trecho da gravação em andamento, com o tempo gravado até aqui. */
export const guardarTrecho = (n: number, blob: Blob, meta: MetaGravando) =>
  naLoja<void>("readwrite", (s) => { s.put(blob, chaveTrecho(n)); return s.put(meta, META); });
/** A gravação guardada: a inteira, ou os trechos juntos (o primeiro traz o cabeçalho do webm). */
export async function lerGuardada(): Promise<Guardada | undefined> {
  const inteira = await naLoja<Guardada | undefined>("readonly", (s) => s.get(CHAVE));
  if (inteira) return inteira;
  const meta = await lerMeta();
  const partes = await naLoja<Blob[]>("readonly", (s) => s.getAll(trechos())); // em ordem de chave
  if (!meta || !partes.length) return undefined;
  return { blob: new Blob(partes, { type: "audio/webm" }), title: meta.title, meetingType: meta.meetingType };
}
/** #439: título, tipo e tempo da gravação que estava em andamento. Um erro do banco conta como nada. */
export const lerMeta = () => naLoja<MetaGravando | undefined>("readonly", (s) => s.get(META)).catch(() => undefined);
export const apagarGuardada = () => naLoja<void>("readwrite", (s) => { limparTrechos(s); return s.delete(CHAVE); }).catch(() => {});
/** Há uma gravação guardada (inteira ou em trechos)? Conta sem ler o áudio. Um erro do banco conta como não. */
export const temGuardada = async () => {
  const n = (r: IDBKeyRange | string) => naLoja<number>("readonly", (s) => s.count(r));
  return Promise.all([n(CHAVE), n(trechos())]).then(([a, b]) => a + b > 0, () => false);
};

/** #436: a gravação sobrevive ao Chrome fechar (#418), então a tela de erro não fala em "enquanto o Chrome estiver aberto". */
export const MSG_GUARDADA = "O áudio fica guardado neste computador até ser enviado ou descartado.";

export const MSG_FECHOU_GRAVANDO =
  "O Chrome fechou durante a gravação. O que foi gravado até ali ficou guardado e dá para enviar.";

/** #439: guarda trechos só sem o ao vivo, ou depois que ele caiu. Com o ao vivo de pé, o servidor já tem o áudio. */
export const guardaTrechos = (live: { lost: unknown } | null) => !live || !!live.lost;
export const GUARDAR_TRECHOS_MS = 30_000;

export const MSG_CHROME_FECHOU =
  "O Chrome fechou antes de terminar de salvar a gravação. Ela ficou guardada aqui, dá para tentar de novo.";

/**
 * Estado ao reabrir o Chrome, quando o offscreen não existe mais. Com a gravação guardada, o erro com
 * "Tentar de novo" continua (sem o endereço para baixar, que morreu com o offscreen) e um envio que ficou
 * pela metade vira esse erro. Sem gravação guardada, ou em qualquer outro estado, limpa como antes.
 */
export function aoReabrir(rec: RecState | undefined, guardada: boolean, gravadoMs?: number): RecState | undefined {
  if (!rec || !guardada) return undefined;
  const erro = { ...rec, status: "error" as const, retryable: true, downloadUrl: undefined, adiadoAte: undefined, semSom: false };
  if (rec.status === "error" && rec.retryable) return erro;
  if (rec.status === "uploading") return { ...erro, error: MSG_CHROME_FECHOU, progress: 0, uploadedBytes: 0, totalBytes: 0 };
  // #439: fechou no meio da gravação, com trechos guardados. O tempo é o do último trecho salvo.
  if (rec.status === "recording" || rec.status === "paused") {
    return { ...erro, error: MSG_FECHOU_GRAVANDO, accumulatedMs: gravadoMs ?? rec.accumulatedMs,
      progress: 0, uploadedBytes: 0, totalBytes: 0, live: false, liveError: undefined };
  }
  return undefined;
}

/**
 * #423: a extensão foi atualizada e o Chrome fechou o offscreen. O que estava gravando parou de verdade, e um
 * envio sem gravação guardada não tem o que reenviar: os dois viram a captura perdida. Pronta, ou um erro sem
 * "Tentar de novo", fica como está, para a pessoa ainda ver. O resto segue a regra de reabrir o Chrome.
 */
export function aoAtualizar(rec: RecState | undefined, guardada: boolean, agora = Date.now(), gravadoMs?: number): RecState | undefined {
  if (!rec) return undefined;
  if (rec.status === "done" || (rec.status === "error" && !rec.retryable)) return rec;
  if ((rec.status === "recording" || rec.status === "paused") && !guardada) return capturaPerdida(rec, agora);
  return aoReabrir(rec, guardada, gravadoMs) ?? capturaPerdida(rec, agora);
}

export const MSG_CAPTURA_PAROU_GUARDADA =
  "O Chrome fechou a captura do áudio no meio da gravação. O que foi gravado até ali ficou guardado e dá para enviar.";

/**
 * #446: a captura parou com o Chrome aberto (pausar, retomar ou parar sem o documento offscreen). Com trechos
 * guardados (#439), vira o erro com "Tentar de novo" em vez da captura perdida.
 */
export function capturaPerdidaOuGuardada(rec: RecState, guardada: boolean, gravadoMs?: number, agora = Date.now()): RecState {
  const ativa = rec.status === "recording" || rec.status === "paused" || rec.status === "uploading";
  if (!guardada || !ativa) return capturaPerdida(rec, agora);
  return { ...aoReabrir({ ...rec, status: "recording" }, true, gravadoMs ?? elapsedMs(rec, agora))!, error: MSG_CAPTURA_PAROU_GUARDADA };
}

/**
 * #434: como oferecer "Baixar o arquivo" na tela de erro de envio. Com o endereço do offscreen, o link de sempre.
 * Sem ele (o Chrome reabriu ou a extensão atualizou), o popup lê a gravação guardada no IndexedDB.
 */
export function comoBaixar(rec: Pick<RecState, "downloadUrl">, guardada: boolean): "link" | "guardada" | "nada" {
  if (rec.downloadUrl) return "link";
  return guardada ? "guardada" : "nada";
}
