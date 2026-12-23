import type { Team } from "./types";

/** Aviso do diálogo de exclusão (#518): excluir o dono apaga a equipe também para os membros. Vazio se não afeta ninguém. */
export function avisoEquipes(teams: Pick<Team, "name" | "role" | "memberCount">[]): string {
  const afetadas = teams.filter((t) => t.role === "dono" && t.memberCount > 1);
  if (!afetadas.length) return "";
  const lista = afetadas.map((t) => `${t.name} (mais ${t.memberCount - 1} ${t.memberCount === 2 ? "pessoa" : "pessoas"})`).join(", ");
  return afetadas.length === 1
    ? `Você é dono da equipe ${lista}. Excluir sua conta apaga a equipe também para os membros.`
    : `Você é dono das equipes ${lista}. Excluir sua conta apaga essas equipes também para os membros.`;
}
