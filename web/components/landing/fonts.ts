import { Bricolage_Grotesque } from "next/font/google";

/**
 * Títulos da landing (direção D): Bricolage Grotesque 800. Variável com o eixo opsz, para o título grande usar
 * o desenho de tamanho óptico alto (o design usa a instância wght 800 · opsz 96). Só as páginas da landing carregam.
 */
export const bricolage = Bricolage_Grotesque({
  subsets: ["latin"],
  axes: ["opsz"],
  display: "swap",
  variable: "--font-bricolage",
});
