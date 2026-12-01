#!/usr/bin/env bash
# Restaura um dump do backup.sh no Postgres de produção. APAGA o banco atual.
#
#   ./scripts/restore.sh /var/backups/ouvira/ouvira-diario-20261201T030000Z.dump
#   ./scripts/restore.sh https://objectstorage.../o/ouvira-diario-....dump    # baixa antes
#   ./scripts/restore.sh --yes <arquivo>                                    # sem perguntar
#
# Para a API, recria o banco, restaura e sobe a API de novo (o Flyway confere o schema).
# shellcheck source=lib.sh
source "$(dirname "$0")/lib.sh"

assume_yes=false
if [[ "${1:-}" == "--yes" ]]; then assume_yes=true; shift; fi
src="${1:-}"
[[ -n "$src" ]] || die "uso: $0 [--yes] <arquivo.dump | URL>"

db="$(env_get POSTGRES_DB ouvira)"
user="$(env_get POSTGRES_USER ouvira)"

if [[ "$src" =~ ^https?:// ]]; then
  tmpdl="$(mktemp)"
  trap 'rm -f "$tmpdl"' EXIT
  log "baixando $src"
  curl -fsS --retry 3 -o "$tmpdl" "$src" || die "falha ao baixar"
  src="$tmpdl"
fi
[[ -f "$src" ]] || die "arquivo não encontrado: $src"

dc exec -T db pg_restore --list < "$src" > /dev/null || die "não é um dump válido do pg_dump: $src"

if ! $assume_yes; then
  read -r -p "Isso APAGA o banco '$db' e restaura $src. Digite 'restaurar' para continuar: " ok
  [[ "$ok" == "restaurar" ]] || die "cancelado"
fi

log "parando a API"
dc stop api || true

log "recriando o banco $db"
dc exec -T db psql -U "$user" -d postgres -v ON_ERROR_STOP=1 \
  -c "SELECT pg_terminate_backend(pid) FROM pg_stat_activity WHERE datname = '$db' AND pid <> pg_backend_pid();" \
  -c "DROP DATABASE IF EXISTS \"$db\";" \
  -c "CREATE DATABASE \"$db\" OWNER \"$user\";" > /dev/null

log "restaurando"
dc exec -T db pg_restore -U "$user" -d "$db" --no-owner --exit-on-error < "$src"

if [[ "${RESTORE_START_API:-true}" == "true" ]]; then
  log "subindo a API"
  dc up -d api
  wait_healthy api 300 || die "a API não ficou saudável depois do restore (veja: docker compose logs api)"
fi
log "restore concluído"
