import { defineConfig } from "vite";
import { resolve } from "node:path";

// Entradas: popup e offscreen (HTML), service worker e content script (JS).
// O content script não importa nada compartilhado (precisa ser um arquivo único).
export default defineConfig({
  base: "./",
  publicDir: "public", // manifest.json, ícones e mascote
  build: {
    outDir: "dist",
    emptyOutDir: true,
    target: "es2022",
    rollupOptions: {
      input: {
        popup: resolve(__dirname, "popup.html"),
        offscreen: resolve(__dirname, "offscreen.html"),
        background: resolve(__dirname, "src/background.ts"),
        content: resolve(__dirname, "src/content.ts"),
      },
      output: {
        entryFileNames: "[name].js",
        chunkFileNames: "chunks/[name]-[hash].js",
        assetFileNames: "assets/[name]-[hash][extname]",
      },
    },
  },
});
