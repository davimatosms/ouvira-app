# Ícone da Ouvira: arquivos exportados

Origem: `../ouvira-icone-guara-gemini.png` (1024 px, com o squircle desenhado e cantos brancos).

| Arquivo | Uso |
|---|---|
| `ouvira-icone-1024.png` | Mestre com cantos transparentes (squircle recortado) |
| `ouvira-icone-quadrado-1024.png` | Mestre quadrado, sem cantos (fundo creme até a borda); o sistema aplica a máscara |
| `favicon.ico` | Favicon do site (16, 32 e 48 px dentro) |
| `icon-16.png`, `icon-32.png` | Favicon em PNG |
| `icon-48.png`, `icon-128.png` | Extensão do Chrome (`manifest.json` → `icons`) |
| `icon-192.png`, `icon-512.png` | PWA, `purpose: "any"` |
| `icon-maskable-192.png`, `icon-maskable-512.png` | PWA, `purpose: "maskable"` |
| `apple-touch-icon.png` (180 px) | Atalho na tela inicial do iPhone/iPad |

Quando o `web/` existir, copiar para `web/public/`.

**Atenção ao maskable:** o Android pode recortar o ícone em círculo, e a zona segura é o círculo central com 80% do tamanho. As pontas das orelhas ficam fora dessa zona e podem ser cortadas. Se incomodar, gerar uma versão com o guará um pouco menor e mais centralizado.
