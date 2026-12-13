#!/usr/bin/env bash
# Fase de teste sem SMTP: mostra o último código de login enviado a um e-mail (a API escreve o
# e-mail simulado no log). O código continua valendo 10 min e passando pela verificação normal.
#
#   ssh root@<vps> /srv/apps/ouvira/scripts/codigo-login.sh voce@exemplo.com
# shellcheck source=lib.sh
source "$(dirname "$0")/lib.sh"

email="${1:-}"
[[ "$email" =~ ^[^[:space:]@]+@[^[:space:]@]+$ ]] || die "uso: $0 <e-mail>"

code="$(dc logs --no-log-prefix --since 15m api 2>/dev/null \
  | grep -F "login para ${email}: " | tail -n1 \
  | sed -nE 's/.*login para [^ ]+: ([0-9]{6}).*/\1/p' || true)"
[[ -n "$code" ]] || die "nenhum código para $email nos últimos 15 min (peça o código na tela de entrar primeiro)"
echo "$code"
