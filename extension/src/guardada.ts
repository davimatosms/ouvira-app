// #417: a gravação que ainda não subiu fica guardada no IndexedDB da extensão, só neste computador. Assim ela
// não some se o Chrome fechar (ou a extensão atualizar) antes do envio. Sai daqui quando sobe, quando a pessoa
// dispensa o erro ou descarta, e quando começa uma gravação nova.
import { capturaPerdida } from "./captura-perdida";
import type { MeetingType, RecState } from "./types";

export interface Guardada { blob: Blob; title: string; meetingType: MeetingType }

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

export const guardar = (g: Guardada) => naLoja<void>("readwrite", (s) => s.put(g, CHAVE));
export const lerGuardada = () => naLoja<Guardada | undefined>("readonly", (s) => s.get(CHAVE));
export const apagarGuardada = () => naLoja<void>("readwrite", (s) => s.delete(CHAVE)).catch(() => {});
/** Há uma gravação guardada? Conta sem ler o áudio. Um erro do banco conta como não. */
export const temGuardada = () => naLoja<number>("readonly", (s) => s.count(CHAVE)).then((n) => n > 0, () => false);

/** #436: a gravação sobrevive ao Chrome fechar (#418), então a tela de erro não fala em "enquanto o Chrome estiver aberto". */
export const MSG_GUARDADA = "O áudio fica guardado neste computador até ser enviado ou descartado.";

export const MSG_CHROME_FECHOU =
  "O Chrome fechou antes de terminar de salvar a gravação. Ela ficou guardada aqui, dá para tentar de novo.";

/**
 * Estado ao reabrir o Chrome, quando o offscreen não existe mais. Com a gravação guardada, o erro com
 * "Tentar de novo" continua (sem o endereço para baixar, que morreu com o offscreen) e um envio que ficou
 * pela metade vira esse erro. Sem gravação guardada, ou em qualquer outro estado, limpa como antes.
 */
export function aoReabrir(rec: RecState | undefined, guardada: boolean): RecState | undefined {
  if (!rec || !guardada) return undefined;
  const erro = { ...rec, status: "error" as const, retryable: true, downloadUrl: undefined, adiadoAte: undefined, semSom: false };
  if (rec.status === "error" && rec.retryable) return erro;
  if (rec.status === "uploading") return { ...erro, error: MSG_CHROME_FECHOU, progress: 0, uploadedBytes: 0, totalBytes: 0 };
  return undefined;
}

/**
 * #423: a extensão foi atualizada e o Chrome fechou o offscreen. O que estava gravando parou de verdade, e um
 * envio sem gravação guardada não tem o que reenviar: os dois viram a captura perdida. Pronta, ou um erro sem
 * "Tentar de novo", fica como está, para a pessoa ainda ver. O resto segue a regra de reabrir o Chrome.
 */
export function aoAtualizar(rec: RecState | undefined, guardada: boolean, agora = Date.now()): RecState | undefined {
  if (!rec) return undefined;
  if (rec.status === "done" || (rec.status === "error" && !rec.retryable)) return rec;
  if (rec.status === "recording" || rec.status === "paused") return capturaPerdida(rec, agora);
  return aoReabrir(rec, guardada) ?? capturaPerdida(rec, agora);
}

/**
 * #434: como oferecer "Baixar o arquivo" na tela de erro de envio. Com o endereço do offscreen, o link de sempre.
 * Sem ele (o Chrome reabriu ou a extensão atualizou), o popup lê a gravação guardada no IndexedDB.
 */
export function comoBaixar(rec: Pick<RecState, "downloadUrl">, guardada: boolean): "link" | "guardada" | "nada" {
  if (rec.downloadUrl) return "link";
  return guardada ? "guardada" : "nada";
}
