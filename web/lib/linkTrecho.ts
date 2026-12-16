/**
 * Link de um trecho da transcrição (#273): abre a reunião já no ponto da fala, como os links do Perguntar
 * e das tarefas. Segundos arredondados para baixo, nunca negativos.
 */
export function linkTrecho(origem: string, meetingId: string, inicioSeg: number): string {
  const t = Number.isFinite(inicioSeg) ? Math.max(0, Math.floor(inicioSeg)) : 0;
  return `${origem.replace(/\/+$/, "")}/app/reuniao/?id=${encodeURIComponent(meetingId)}&t=${t}`;
}
