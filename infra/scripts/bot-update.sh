#!/usr/bin/env bash
# Troca a imagem do robô sem cortar uma gravação: espera não haver sessão do robô ativa (nem uma prestes a
# começar) e só então recria o contêiner. O deploy.sh chama em segundo plano quando a imagem do robô mudou.
#
#   ./scripts/bot-update.sh <imagem> <tag>     # ex.: ghcr.io/dono/ouvira-bot sha-1a2b3c4
#
# Também serve para aplicar uma mudança no .env do robô sem cortar reunião: rode com a imagem e a tag que já
# estão no ar (docker inspect -f '{{.Config.Image}}' ouvira-bot-1).
# Só uma espera por vez (flock). Um deploy novo durante a espera só troca o alvo em .bot-pending.
# Log em bot-update.log. BOT_UPDATE_MAX_WAIT (s, padrão 12 h): depois disso desiste; o próximo deploy tenta de novo.
# shellcheck source=lib.sh
source "$(dirname "$0")/lib.sh"

[[ $# -eq 2 ]] || die "uso: $0 <imagem> <tag>"
[[ "$2" =~ ^[A-Za-z0-9_.-]+$ ]] || die "tag inválida: $2"

pending="$OUVIRA_DIR/.bot-pending"
printf '%s %s\n' "$1" "$2" > "$pending.tmp"
mv "$pending.tmp" "$pending"

exec 9> "$OUVIRA_DIR/.bot-update.lock"
if ! flock -n 9; then
  log "já há uma troca do robô esperando; ela vai usar $1:$2"
  exit 0
fi

# Sessões que estão com o robô agora ou que ele pega nos próximos minutos. Vazio se o banco não respondeu.
busy_sessions() {
  dc exec -T db psql -U "$(env_get POSTGRES_USER ouvira)" -d "$(env_get POSTGRES_DB ouvira)" -tAc \
    "select count(*) from bot_session where status in ('ENTRANDO','SALA_DE_ESPERA','GRAVANDO')
       or (status = 'AGENDADO' and run_at < now() + interval '5 minutes')" 2>/dev/null | tr -d '[:space:]' || true
}

max_wait="$(env_get BOT_UPDATE_MAX_WAIT 43200)"
[[ "$max_wait" =~ ^[0-9]+$ ]] || max_wait=43200
waited=0
said=""
while :; do
  read -r image tag < "$pending"
  busy="$(busy_sessions)"
  if [[ "$busy" == "0" ]]; then
    log "nenhuma sessão do robô ativa: subindo $image:$tag"
    if BOT_IMAGE="$image" BOT_TAG="$tag" dc up -d --no-deps bot; then
      log "robô atualizado para $tag"
    else
      log "o robô não subiu; veja: docker compose logs bot"
    fi
    # Outro deploy pode ter trocado o alvo enquanto o robô subia.
    read -r image2 tag2 < "$pending"
    if [[ "$image2 $tag2" == "$image $tag" ]]; then
      rm -f "$pending"
      exit 0
    fi
    continue
  fi
  if (( waited >= max_wait )); then
    log "desisti de trocar o robô para $tag depois de ${max_wait}s sempre com sessão ativa; o próximo deploy tenta de novo"
    rm -f "$pending"
    exit 1
  fi
  msg="${busy:-banco sem resposta}"
  if [[ "$msg" != "$said" ]]; then
    log "robô ocupado ($msg sessão(ões) ativas ou prestes a começar); a troca para $tag espera"
    said="$msg"
  fi
  sleep 30
  waited=$((waited + 30))
done
