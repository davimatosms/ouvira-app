#!/usr/bin/env bash
# Vigia da API (cron a cada 5 min). Se a API não responder UP por 3 checagens seguidas (~15 min),
# reinicia o container da API e registra no log. 15 min é mais que um deploy (que tem rollback próprio).
#
#   */5 * * * * /srv/apps/ouvira/scripts/watchdog.sh >> /var/backups/ouvira/watchdog.log 2>&1
# shellcheck source=lib.sh
source "$(dirname "$0")/lib.sh"

state="$OUVIRA_DIR/.watchdog-falhas"
port="$(env_get API_HOST_PORT)"; port="${port:-8080}"

if curl -fsS --max-time 10 "http://127.0.0.1:${port}/actuator/health" | grep -q '"UP"'; then
  [[ -s "$state" ]] && log "API voltou (UP)"
  : > "$state"
  exit 0
fi

falhas=$(( $(cat "$state" 2>/dev/null || echo 0) + 1 ))
echo "$falhas" > "$state"
log "API sem resposta UP ($falhas/3)"
if (( falhas >= 3 )); then
  log "reiniciando a API"
  dc restart api || log "falha ao reiniciar a API"
  : > "$state"
fi
