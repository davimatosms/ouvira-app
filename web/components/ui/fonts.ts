import { Bricolage_Grotesque } from "next/font/google";

/**
 * Títulos (paleta D): Bricolage Grotesque 800 na landing e nos títulos de tela do app (classe font-display).
 * Variável com o eixo opsz, para o título grande usar o desenho de tamanho óptico alto (wght 800 · opsz 96).
 * A variável fica no <html> (app/layout.tsx); o corpo do texto continua em Inter.
 */
export const bricolage = Bricolage_Grotesque({
  subsets: ["latin"],
  axes: ["opsz"],
  display: "swap",
  variable: "--font-bricolage",
});
