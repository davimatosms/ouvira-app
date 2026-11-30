# Ouvira web

Next 16 com export estático (`npm run build` gera `out/`).

```bash
npm install
npm run dev      # http://localhost:3000
npm run build && npm run lint
```

## Variáveis (`.env.local`, veja `.env.example`)
- `NEXT_PUBLIC_API_URL`: base da API. Vazia = **modo demo** (dados simulados, código de login `123456`).
- `NEXT_PUBLIC_GOOGLE_CLIENT_ID`: login com Google (Google Identity Services). Sem ele, em modo real, o botão fica desabilitado.
- `NEXT_PUBLIC_TURNSTILE_SITE_KEY`: Cloudflare Turnstile no login por e-mail. Sem ela, o token vai vazio.

Em modo real: upload com progresso via XHR, andamento por SSE (`/api/meetings/{id}/events`, lido com `fetch` porque `EventSource` não manda `Authorization`), 401 apaga o token e volta para `/entrar`. Contrato em `docs/api-contrato.md`.
