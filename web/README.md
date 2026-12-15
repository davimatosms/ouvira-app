# Ouvira web

Next 16 com export estático (`npm run build` gera `out/`).

```bash
npm install
npm run dev      # http://localhost:3000
npm run build && npm run lint
npm test         # testes do scripts/csp.mjs
```

## Variáveis (`.env.local`, veja `.env.example`)
- `NEXT_PUBLIC_API_URL`: base da API. Vazia = **modo demo** (dados simulados, código de login `123456`).
- `NEXT_PUBLIC_GOOGLE_CLIENT_ID`: login com Google (Google Identity Services). Sem ele, em modo real, o botão fica desabilitado.
- `NEXT_PUBLIC_TURNSTILE_SITE_KEY`: Cloudflare Turnstile no login por e-mail. Sem ela, o token vai vazio.

Em modo real: upload com progresso via XHR, andamento por SSE (`/api/meetings/{id}/events`, lido com `fetch` porque `EventSource` não manda `Authorization`), 401 apaga o token e volta para `/entrar`. Contrato em `docs/api-contrato.md`.

## Segurança: Content-Security-Policy
O `npm run build` termina com `node scripts/csp.mjs`, que põe uma `<meta http-equiv="Content-Security-Policy">` em cada
página de `out/`. Como o site é estático, o `headers()` do `next.config` não vale: a política vai na própria página.
- `script-src` sem `unsafe-inline` e sem `unsafe-eval`: cada script inline do Next entra pelo hash SHA-256 da página.
- Origens liberadas: Google login (`accounts.google.com/gsi/`), Turnstile (`challenges.cloudflare.com`), a API
  (origem de `NEXT_PUBLIC_API_URL`) e o Umami (origem de `NEXT_PUBLIC_UMAMI_SRC`, só quando configurado).
- O build falha se sobrar script inline sem hash, `onclick=` no HTML ou script antes da meta.
- Script, iframe ou `fetch` para um domínio novo? Libere a origem em `policy()` do `scripts/csp.mjs`.
- A meta não aceita `frame-ancestors`: o bloqueio de iframe vem do `X-Frame-Options: DENY` do Nginx
  (`infra/nginx/ouvira-web.conf`), junto com `Referrer-Policy` e `X-Content-Type-Options`.
