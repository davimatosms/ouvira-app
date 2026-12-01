#!/usr/bin/env bash
# Backup do Postgres: pg_dump (formato custom, comprimido) + rotação local + envio opcional
# para o Oracle Object Storage (Always Free) por uma URL de pré-autenticação (PAR).
#
#   ./scripts/backup.sh                 # backup diário (cron: ver docs/deploy.md)
#   ./scripts/backup.sh pre-deploy      # prefixo diferente; o deploy.sh usa antes de migrar
#
# Variáveis (do ambiente ou do .env): BACKUP_DIR (/var/backups/ouvira), BACKUP_KEEP_DAYS (7),
# BACKUP_PAR_URL (vazio = só local), POSTGRES_DB, POSTGRES_USER.
# shellcheck source=lib.sh
source "$(dirname "$0")/lib.sh"

label="${1:-diario}"
backup_dir="$(env_get BACKUP_DIR /var/backups/ouvira)"
keep_days="$(env_get BACKUP_KEEP_DAYS 7)"
par_url="$(env_get BACKUP_PAR_URL)"
db="$(env_get POSTGRES_DB ouvira)"
user="$(env_get POSTGRES_USER ouvira)"

[[ "$keep_days" =~ ^[0-9]+$ ]] || die "BACKUP_KEEP_DAYS inválido: $keep_days"
mkdir -p "$backup_dir"
chmod 700 "$backup_dir"

file="$backup_dir/ouvira-${label}-$(date -u '+%Y%m%dT%H%M%SZ').dump"
tmp="$file.parcial"
trap 'rm -f "$tmp"' EXIT

log "pg_dump de $db -> $file"
dc exec -T db pg_dump -U "$user" -d "$db" --format=custom --compress=6 --no-owner > "$tmp"
# Confere se o arquivo é um dump válido antes de aceitar (lista o índice).
dc exec -T db pg_restore --list < "$tmp" > /dev/null || die "dump inválido"
mv "$tmp" "$file"
chmod 600 "$file"
log "ok: $(du -h "$file" | cut -f1)"

if [[ -n "$par_url" ]]; then
  [[ "$par_url" == */ ]] || par_url="$par_url/"
  log "enviando para o Object Storage"
  curl -fsS --retry 3 --upload-file "$file" "${par_url}$(basename "$file")" > /dev/null \
    || die "falha no envio para o Object Storage (o backup local ficou em $file)"
  log "enviado"
fi

# Rotação local: apaga dumps com mais de N dias (a rotação no bucket é uma regra de lifecycle).
find "$backup_dir" -maxdepth 1 -name 'ouvira-*.dump' -type f -mtime +"$keep_days" -print -delete \
  | sed 's/^/removido: /' >&2
