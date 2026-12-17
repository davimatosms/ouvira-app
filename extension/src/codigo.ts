// #382: as seis caixas do código por e-mail. Um preenchimento automático (navegador, gerenciador de senhas)
// pode pôr o código inteiro numa caixa só, sem passar pela colagem.

export const DIGITOS_CODIGO = 6;

/**
 * Espalha `digitos` pelas caixas a partir de `inicio`. Um código inteiro (6 dígitos ou mais) sempre começa
 * na primeira caixa. Devolve os novos valores e a caixa que deve ficar com o foco.
 */
export function distribuirDigitos(atuais: string[], inicio: number, digitos: string): { valores: string[]; foco: number } {
  const limpos = digitos.replace(/\D/g, "");
  const de = limpos.length >= DIGITOS_CODIGO ? 0 : Math.max(0, Math.min(inicio, DIGITOS_CODIGO - 1));
  const valores = Array.from({ length: DIGITOS_CODIGO }, (_, i) => atuais[i] ?? "");
  const usados = limpos.slice(0, DIGITOS_CODIGO - de).split("");
  usados.forEach((d, k) => (valores[de + k] = d));
  return { valores, foco: Math.min(de + usados.length, DIGITOS_CODIGO - 1) };
}

/**
 * #399: uma verificação do código por vez. O sexto dígito já envia sozinho, e um clique em Entrar logo depois
 * mandaria o mesmo código de novo (a API apaga o código no primeiro acerto). Enquanto a chamada anterior não
 * termina, as próximas recebem a mesma promessa e não chamam a API.
 */
export class UmaPorVez<A extends unknown[], T> {
  private atual: Promise<T> | null = null;
  private readonly fn: (...a: A) => Promise<T>;
  constructor(fn: (...a: A) => Promise<T>) { this.fn = fn; }
  get ocupado(): boolean { return this.atual !== null; }
  rodar(...a: A): Promise<T> {
    if (!this.atual) this.atual = this.fn(...a).finally(() => { this.atual = null; });
    return this.atual;
  }
}
