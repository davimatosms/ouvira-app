import { Bricolage_Grotesque, Inter } from "next/font/google";

/** Corpo do texto: Inter (variável --font-inter no <html>). Usada no app/layout.tsx e no app/global-error.tsx. */
export const inter = Inter({ subsets: ["latin"], variable: "--font-inter", display: "swap" });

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
