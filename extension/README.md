# Extensão Ouvira (Chrome, Manifest V3)

Grava o áudio da aba da reunião (Meet, Teams, Zoom web) com `chrome.tabCapture` + documento offscreen (MediaRecorder, webm/opus), mistura o microfone se você permitir e envia para a API. A aba continua tocando o som. Uma pílula no Meet/Teams mostra o tempo e o botão de parar.

## Buildar e carregar
```bash
cd extension
npm install
npm run build        # gera extension/dist/
```
Em `chrome://extensions`: ative o **Modo do desenvolvedor**, clique em **Carregar sem compactação** e escolha `extension/dist/`. Use `npm run dev` para rebuild automático (recarregue a extensão depois).

## Testar em modo demo
Sem `VITE_OUVIRA_API_URL` o build roda em modo demo, sem rede:
1. Clique no ícone, em "Entrar com Google" (entra como usuário demo) ou informe um e-mail e use o código **123456**.
2. Abra uma aba qualquer (ou um Meet) e clique em "Começar a gravar", marque "Já avisei" e grave.
3. "Parar e enviar" simula o upload com progresso; o link "Abrir na Ouvira" aponta para `VITE_OUVIRA_APP_URL`.

## Configuração (variáveis de build, sem segredos)
- `VITE_OUVIRA_API_URL`: URL da API (contrato em `docs/api-contrato.md`). A API precisa liberar CORS para `chrome-extension://<id>`.
- `VITE_OUVIRA_APP_URL`: URL do app web (padrão `http://localhost:3000`).
- `VITE_GOOGLE_CLIENT_ID`: client id OAuth (tipo "Web application") com o redirect `chrome.identity.getRedirectURL()`.

## Pendências
- Login com Google real: `launchWebAuthFlow` está pronto em `src/api.ts`; falta criar o client id (TODO em `src/config.ts`).
- Login por e-mail real: o contrato exige `turnstileToken`; a extensão ainda envia vazio.
- Rota do app em "Abrir na Ouvira" (`/reunioes/{id}`) é suposição.
- Permissão do microfone: o Chrome pode fechar o popup ao pedir; marque de novo depois de permitir.
