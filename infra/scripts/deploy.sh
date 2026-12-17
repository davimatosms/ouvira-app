#!/usr/bin/env bash
# Deploy na VM: backup -> pull da imagem -> sobe a API (Flyway migra na subida) -> healthcheck.
# Se a API nova não ficar saudável, volta para a imagem anterior.
#
#   ./scripts/deploy.sh <tag>          # ex.: sha-1a2b3c4 (o GitHub Actions chama assim)
#   ./scripts/deploy.sh rollback       # volta para a tag anterior registrada
#
# API_IMAGE (ex.: ghcr.io/dono/ouvira-api) vem do ambiente, do .deploy.env ou do .env.
# A tag atual e a anterior ficam em .deploy.env (API_TAG / API_TAG_PREVIOUS).
# shellcheck source=lib.sh
source "$(dirname "$0")/lib.sh"

[[ -f "$ENV_FILE" ]] || die "falta $ENV_FILE (copie de .env.prod.example; ver docs/deploy.md)"

arg="${1:-}"
[[ -n "$arg" ]] || die "uso: $0 <tag> | rollback"

image="$(env_get API_IMAGE)"
[[ -n "$image" ]] || die "defina API_IMAGE (ex.: ghcr.io/dono/ouvira-api)"
current="$(API_TAG='' env_get API_TAG)"
previous="$(env_get API_TAG_PREVIOUS)"

if [[ "$arg" == "rollback" ]]; then
  [[ -n "$previous" ]] || die "não há tag anterior registrada em $DEPLOY_ENV_FILE"
  target="$previous"
else
  target="$arg"
fi
[[ "$target" =~ ^[A-Za-z0-9_.-]+$ ]] || die "tag inválida: $target"

# Robô (Ouvira Notetaker), só com COMPOSE_PROFILES=bot no .env. Usa a imagem da mesma tag da API e,
# se ela não existir (tag de antes do robô ser publicado), a latest. Falha aqui não derruba o deploy da API.
deploy_bot() { # $1 = tag da API
  [[ ",$(env_get COMPOSE_PROFILES)," == *",bot,"* ]] || return 0
  local bot_image bot_tag="$1"
  bot_image="${BOT_IMAGE:-$(env_get BOT_IMAGE)}"
  bot_image="${bot_image:-${image%/*}/ouvira-bot}"
  if [[ -z "$(env_get BOT_API_TOKEN)" ]]; then
    log "robô não iniciado: falta BOT_API_TOKEN no .env (o mesmo valor serve para a API e o robô)"
    return 0
  fi
  if [[ "${DEPLOY_SKIP_PULL:-}" != "1" ]] && ! docker pull "$bot_image:$bot_tag" > /dev/null 2>&1; then
    bot_tag=latest
    docker pull "$bot_image:$bot_tag" > /dev/null 2>&1 || { log "robô não iniciado: não achei $bot_image"; return 0; }
  fi
  # Recriar o robô corta a reunião que ele estiver gravando. Então:
  # - imagem igual à que está no ar (mesmas camadas; só a etiqueta da versão muda): não mexe no robô;
  # - imagem nova: a troca fica com o bot-update.sh, em segundo plano, que espera o robô ficar livre.
  local cid running
  cid="$(dc ps -q bot 2>/dev/null || true)"
  if [[ -z "$cid" ]]; then
    log "subindo o robô $bot_image:$bot_tag"
    BOT_IMAGE="$bot_image" BOT_TAG="$bot_tag" API_TAG="$1" dc up -d --no-deps bot \
      || log "o robô não subiu; veja: docker compose logs bot"
    return 0
  fi
  running="$(docker inspect -f '{{.Image}}' "$cid" 2>/dev/null || true)"
  if [[ -n "$running" ]] && same_layers "$running" "$bot_image:$bot_tag"; then
    log "robô sem mudança: o contêiner continua como está"
    return 0
  fi
  log "robô com imagem nova ($bot_tag): troco quando ele não estiver em reunião (log em bot-update.log)"
  setsid nohup "$(dirname "$0")/bot-update.sh" "$bot_image" "$bot_tag" \
    >> "$OUVIRA_DIR/bot-update.log" 2>&1 < /dev/null &
}

# As duas imagens têm as mesmas camadas (o código do robô não mudou entre as versões).
same_layers() {
  local a b
  a="$(docker image inspect -f '{{json .RootFS.Layers}}' "$1" 2>/dev/null)" || return 1
  b="$(docker image inspect -f '{{json .RootFS.Layers}}' "$2" 2>/dev/null)" || return 1
  [[ -n "$a" && "$a" == "$b" ]]
}

write_state() { # $1 = tag ativa, $2 = tag anterior
  umask 077
  printf 'API_IMAGE=%s\nAPI_TAG=%s\nAPI_TAG_PREVIOUS=%s\n' "$image" "$1" "$2" > "$DEPLOY_ENV_FILE.tmp"
  mv "$DEPLOY_ENV_FILE.tmp" "$DEPLOY_ENV_FILE"
}

log "deploy de $image:$target (atual: ${current:-nenhuma})"
# DEPLOY_SKIP_PULL=1 usa uma imagem local (teste no GitHub Actions).
[[ "${DEPLOY_SKIP_PULL:-}" == "1" ]] || docker pull "$image:$target"

log "subindo o banco"
export API_IMAGE="$image"
API_TAG="${current:-$target}" dc up -d db
wait_healthy db 120 || die "o Postgres não ficou saudável"

if [[ -n "$current" ]]; then
  # Backup antes das migrações: o rollback da imagem não desfaz uma migração do Flyway.
  "$(dirname "$0")/backup.sh" pre-deploy
fi

write_state "$target" "$current"
log "subindo a API $target (o Flyway aplica as migrações)"
API_TAG="$target" dc up -d --no-deps api

if wait_healthy api 300; then
  # Caddy só no perfil caddy; na VPS com Nginx o HTTPS fica com o Nginx.
  if [[ ",$(env_get COMPOSE_PROFILES)," == *",caddy,"* ]]; then
    API_TAG="$target" dc up -d --no-deps caddy
  fi
  log "deploy ok: $target"
  deploy_bot "$target"
  # Guarda só a imagem ativa e a anterior (para rollback); apaga as outras tags.
  # Com imagens locais (DEPLOY_SKIP_PULL=1, teste no CI) não apaga nada.
  if [[ "${DEPLOY_SKIP_PULL:-}" != "1" ]]; then
    docker images "$image" --format '{{.Tag}}' | grep -vxF -e "$target" -e "${current:-$target}" \
      | xargs -r -I{} docker rmi "$image:{}" > /dev/null 2>&1 || true
  fi
  docker image prune -f > /dev/null || true
  exit 0
fi

log "a API $target não ficou saudável; últimas linhas do log:"
dc logs --tail 80 api >&2 || true
if [[ -n "$current" && "$current" != "$target" ]]; then
  log "rollback para $current"
  write_state "$current" "$previous"
  API_TAG="$current" dc up -d --no-deps api
  if wait_healthy api 300; then
    log "rollback ok. Se a versão nova aplicou migração incompatível, restaure o backup pre-deploy (scripts/restore.sh)."
  else
    log "o rollback também falhou: restaure o último backup pre-deploy com scripts/restore.sh"
  fi
fi
exit 1
