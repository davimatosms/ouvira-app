# Templates de e-mail

- `convite-beta.html` / `convite-beta.txt`: convite do beta fechado. O design está no quadro 09 da página "10 · Beta fechado" em `docs/design/Ouvira.figcraft`, gerado por `docs/design/beta/gerador.py`.

Os placeholders `{{...}}` são trocados por substituição simples de texto, sem dependência nova. Eles casam com `EmailSender.sendInvite(to, code, link, expiresAt)`:

| Placeholder | Valor |
|---|---|
| `{{codigo}}` | `code` |
| `{{link}}` | `link` (`APP_URL/entrar?convite=<código>`) |
| `{{validade}}` | `expiresAt` em America/Sao_Paulo, por extenso (ex.: "16 de dezembro") |
| `{{nome}}` | vazio, ou `", Ana"` se um dia houver nome |
| `{{assetsBase}}` | `APP_URL` (o logo é `/icon-192.png`) |
| `{{contato}}` | e-mail de contato, **[A DEFINIR PELO DONO]** |

Hoje o `SmtpEmailSender.sendInvite` envia só texto. Para usar o template, envie em multipart: HTML mais o texto puro. Escape os valores em HTML antes da troca.
