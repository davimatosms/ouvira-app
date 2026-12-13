#!/usr/bin/env bash
# Funções comuns dos scripts de produção. Uso: source "$(dirname "$0")/lib.sh"
set -euo pipefail

# Pasta com docker-compose.prod.yml, .env e .deploy.env (na VPS: /srv/apps/ouvira).
OUVIRA_DIR="${OUVIRA_DIR:-$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)}"
COMPOSE_FILE="${COMPOSE_FILE:-$OUVIRA_DIR/docker-compose.prod.yml}"
ENV_FILE="${ENV_FILE:-$OUVIRA_DIR/.env}"
DEPLOY_ENV_FILE="${DEPLOY_ENV_FILE:-$OUVIRA_DIR/.deploy.env}"

log() { printf '[%s] %s\n' "$(date '+%Y-%m-%d %H:%M:%S')" "$*" >&2; }
die() { log "ERRO: $*"; exit 1; }

# Lê KEY do .env sem executar o arquivo (valores como "Ouvira <x@y>" quebrariam um `source`).
# Ordem: variável de ambiente já definida > .deploy.env > .env > padrão ($2).
env_get() {
  local key="$1" default="${2:-}" val="" f
  if [[ -n "${!key:-}" ]]; then printf '%s' "${!key}"; return; fi
  for f in "$DEPLOY_ENV_FILE" "$ENV_FILE"; do
    [[ -f "$f" ]] || continue
    val="$(grep -E "^${key}=" "$f" | tail -n1 | cut -d= -f2- || true)"
    val="${val%$'\r'}"
    val="${val#\"}"; val="${val%\"}"
    val="${val#\'}"; val="${val%\'}"
    if [[ -n "$val" ]]; then printf '%s' "$val"; return; fi
  done
  printf '%s' "$default"
}

dc() {
  local args=(-f "$COMPOSE_FILE")
  [[ -f "$ENV_FILE" ]] && args+=(--env-file "$ENV_FILE")
  [[ -f "$DEPLOY_ENV_FILE" ]] && args+=(--env-file "$DEPLOY_ENV_FILE")
  docker compose "${args[@]}" "$@"
}

# Espera o healthcheck de um serviço ficar "healthy" (padrão: 300 s). Falha antes se o
# container ficar unhealthy, sair ou reiniciar (ex.: a API nova não sobe).
wait_healthy() {
  local service="$1" timeout="${2:-300}" waited=0 cid status restarts
  while (( waited < timeout )); do
    cid="$(dc ps -a -q "$service" 2>/dev/null || true)"
    if [[ -n "$cid" ]]; then
      read -r status restarts < <(docker inspect -f \
        '{{if .State.Health}}{{.State.Health.Status}}{{else}}{{.State.Status}}{{end}} {{.RestartCount}}' \
        "$cid" 2>/dev/null || echo "unknown 0")
      case "$status" in
        healthy) return 0 ;;
        unhealthy|exited|dead) log "$service ficou $status"; return 1 ;;
      esac
      if (( ${restarts:-0} >= 2 )); then log "$service reiniciou $restarts vezes"; return 1; fi
    fi
    sleep 5; waited=$((waited + 5))
  done
  log "$service não ficou healthy em ${timeout}s"
  return 1
}
