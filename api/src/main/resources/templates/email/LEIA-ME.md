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
| `{{contato}}` | `ouvira.mail.contact` (`MAIL_CONTACT`, padrão `contato@matosstudio.tech`) |

O `EmailComposer` monta cada e-mail (`EmailMessage`: assunto, texto e HTML opcional) e o `EmailTemplate` faz a troca: no HTML os valores são escapados e os comentários `<!-- -->` são removidos; um placeholder sem valor é erro. Com HTML, o `SmtpEmailSender` envia `multipart/alternative` (texto primeiro, HTML por último); sem HTML, texto puro como antes. O `LoggingEmailSender` (dev, sem SMTP) só registra o tamanho do HTML.

- `lista-espera.html` / `.txt`: confirmação da lista de espera (`{{link}}` para `APP_URL/lista-de-espera/confirmar/?token=...`, `{{contato}}`, `{{assetsBase}}`), no mesmo layout do convite.
- `codigo-login.html` / `.txt`: código de login (`{{codigo}}`, `{{contato}}`, `{{assetsBase}}`); o código fica num texto só para copiar inteiro.

Para dar HTML a outro e-mail (reunião pronta): crie `<nome>.html` e `<nome>.txt` aqui e use `EmailTemplate` no método correspondente do `EmailComposer`. Imagens só por URL absoluta (`{{assetsBase}}`), sem anexo inline.

- `recapitulacao.html` / `.txt` (pós-reunião) e `resumo-semana.html` / `.txt` (sextas): listas e resumo chegam como HTML pronto em `{{{nome}}}` (três chaves, sem escape; o `EmailComposer` escapa cada item). Placeholders do HTML: `titulo`, `etiqueta`, `preview`, `intro`, `link`, `botao`, `assetsBase` mais os blocos de cada e-mail.
