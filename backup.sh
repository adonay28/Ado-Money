#!/usr/bin/env bash
# Respaldos y restauración de la base de datos SQLite de Ado-Money.
#
# Uso:
#   ./backup.sh backup                Crea un respaldo fechado y verifica su integridad.
#   ./backup.sh list                 Lista los respaldos disponibles, del más reciente al más antiguo.
#   ./backup.sh verify [archivo]      Verifica un respaldo (por defecto, el más reciente).
#   ./backup.sh restore [archivo]     Restaura un respaldo (por defecto, el más reciente).
#                                    Antes de sobrescribir la BD actual guarda un respaldo de emergencia.
#   ./backup.sh restore --force ...   Restaura aunque la app tenga la BD abierta (reinicia la app después).
#
# Variables de entorno:
#   ADO_MONEY_DB           Ruta de la BD (la misma que usa la app; por defecto backend/data/ado-money.db).
#   ADO_MONEY_BACKUP_DIR   Directorio de respaldos (por defecto ./backups).
#   ADO_MONEY_BACKUP_KEEP  Respaldos a conservar; 0 los conserva todos (por defecto 30).

set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

DB="${ADO_MONEY_DB:-$ROOT/backend/data/ado-money.db}"
if [[ "$DB" != /* ]]; then
  DB="$ROOT/backend/$DB"
fi
BACKUP_DIR="${ADO_MONEY_BACKUP_DIR:-$ROOT/backups}"
KEEP="${ADO_MONEY_BACKUP_KEEP:-30}"
STAMP="$(date +%Y%m%d-%H%M%S)"

if [[ "$(uname -s)" == "Darwin" ]]; then
  STAT_ARGS=(-f '%m %N')
else
  STAT_ARGS=(-c '%Y %n')
fi

usage() {
  sed -n '2,15p' "${BASH_SOURCE[0]}"
}

info() { printf '→ %s\n' "$*"; }
ok()   { printf '✓ %s\n' "$*"; }
die()  { printf '✗ %s\n' "$*" >&2; exit 1; }

require_sqlite() {
  command -v sqlite3 >/dev/null 2>&1 || die "No se encontró sqlite3. Instálalo para usar este script."
}

# Comilla simple para una ruta usada dentro del comando .backup de sqlite3.
sql_path() {
  printf "'%s'" "${1//\'/\'\'}"
}

# Respaldos ordenados por fecha de modificación (más reciente primero), uno por línea.
backups_newest_first() {
  [[ -d "$BACKUP_DIR" ]] || return 0
  find "$BACKUP_DIR" -maxdepth 1 -type f -name 'ado-money-*.db' \
    -exec stat "${STAT_ARGS[@]}" {} + 2>/dev/null \
    | sort -rn \
    | sed 's/^[^ ]* //'
}

latest_backup() {
  local latest=""
  local file
  while IFS= read -r file; do
    [[ -n "$file" ]] && latest="$file"
  done < <(backups_newest_first)
  [[ -n "$latest" ]] || return 1
  printf '%s\n' "$latest"
}

check_integrity() {
  local file="$1"
  local result
  result="$(sqlite3 "$file" 'PRAGMA integrity_check;' 2>&1)" || return 1
  [[ "$result" == "ok" ]]
}

# Crea un respaldo consistente en 'dest' usando el mecanismo de copia en caliente de SQLite.
create_backup() {
  local dest="$1"
  local tmp="$dest.tmp.$$"
  require_sqlite
  [[ -f "$DB" ]] || die "No existe la base de datos: $DB"
  mkdir -p "$(dirname "$dest")"

  sqlite3 "$DB" ".backup $(sql_path "$tmp")" || {
    rm -f "$tmp"
    die "No se pudo crear el respaldo de $DB"
  }
  if ! check_integrity "$tmp"; then
    rm -f "$tmp"
    die "El respaldo creado no pasó PRAGMA integrity_check; no se guardó."
  fi
  mv -f "$tmp" "$dest"
}

rotate() {
  [[ "$KEEP" =~ ^[0-9]+$ ]] || die "ADO_MONEY_BACKUP_KEEP debe ser un entero (0 = conservar todos)."
  (( KEEP > 0 )) || return 0
  local file
  local index=0
  while IFS= read -r file; do
    [[ -n "$file" ]] || continue
    index=$((index + 1))
    if (( index > KEEP )); then
      rm -f "$file"
      info "Eliminado respaldo antiguo: $(basename "$file")"
    fi
  done < <(backups_newest_first)
}

do_backup() {
  local dest="$BACKUP_DIR/ado-money-$STAMP.db"
  create_backup "$dest"
  rotate
  ok "Respaldo creado: $dest"
  info "Verifica el contenido con: ./backup.sh verify $(basename "$dest")"
}

do_list() {
  local list
  list="$(backups_newest_first)"
  if [[ -z "$list" ]]; then
    info "No hay respaldos en $BACKUP_DIR"
    return 0
  fi
  printf 'Respaldos en %s (más reciente primero):\n' "$BACKUP_DIR"
  local file
  while IFS= read -r file; do
    [[ -n "$file" ]] || continue
    printf '  %-34s %s\n' "$(basename "$file")" "$(du -h "$file" | cut -f1 | tr -d '[:space:]')"
  done <<< "$list"
}

resolve_backup() {
  local candidate="$1"
  if [[ -f "$candidate" ]]; then
    printf '%s\n' "$candidate"
    return 0
  fi
  if [[ "$candidate" != /* && -f "$BACKUP_DIR/$candidate" ]]; then
    printf '%s\n' "$BACKUP_DIR/$candidate"
    return 0
  fi
  return 1
}

target_backup() {
  local candidate="${1:-}"
  if [[ -z "$candidate" || "$candidate" == "latest" ]]; then
    latest_backup || die "No hay respaldos en $BACKUP_DIR"
  else
    resolve_backup "$candidate" || die "No existe el respaldo: $candidate"
  fi
}

do_verify() {
  require_sqlite
  local target
  target="$(target_backup "${1:-}")"
  if check_integrity "$target"; then
    ok "Respaldo íntegro: $target"
  else
    die "El respaldo no pasó PRAGMA integrity_check: $target"
  fi
}

do_restore() {
  local force=0
  while [[ $# -gt 0 && "$1" == "--force" ]]; do
    force=1
    shift
  done
  (($# <= 1)) || { usage >&2; exit 1; }

  require_sqlite
  local target
  target="$(target_backup "${1:-}")"
  [[ "$target" != "$DB" ]] || die "El archivo elegido es la base de datos actual, no un respaldo."

  check_integrity "$target" || die "El respaldo no pasó PRAGMA integrity_check; no se restauró: $target"

  if [[ -f "$DB" ]] && command -v lsof >/dev/null 2>&1 && lsof -nP -- "$DB" >/dev/null 2>&1; then
    if (( force == 0 )); then
      die "La app tiene la base de datos abierta. Detén ./dev.sh (Ctrl+C) y vuelve a intentarlo, o usa --force."
    fi
    printf '⚠ Restaurando con la BD abierta: reinicia la app inmediatamente después.\n' >&2
  fi

  # Si existe la BD actual, guardamos primero una copia de emergencia (incluye posibles datos en WAL).
  if [[ -f "$DB" ]]; then
    create_backup "$BACKUP_DIR/ado-money-pre-restore-$STAMP.db"
    info "Copia de emergencia de la BD actual guardada en $BACKUP_DIR"
  fi

  mkdir -p "$(dirname "$DB")"
  local tmp="$DB.restore.$$.tmp"
  local mode=""
  if [[ -f "$DB" ]]; then
    mode="$(stat "${STAT_ARGS[@]}" "$DB" >/dev/null 2>&1 && stat -f '%Lp' "$DB" 2>/dev/null || stat -c '%a' "$DB" 2>/dev/null || true)"
  fi

  cp "$target" "$tmp" || { rm -f "$tmp"; die "No se pudo copiar el respaldo a $tmp"; }
  if [[ -n "$mode" ]]; then
    chmod "$mode" "$tmp" || true
  fi
  # Evita que un WAL o journal antiguo se aplique sobre la BD recién restaurada.
  rm -f "$DB-wal" "$DB-shm" "$DB-journal"
  mv -f "$tmp" "$DB" || { rm -f "$tmp"; die "No se pudo reemplazar $DB"; }

  check_integrity "$DB" || die "La restauración terminó pero la BD no pasó integrity_check."
  ok "Base de datos restaurada desde: $target"
  info "Arranca la app con ./dev.sh y comprueba los datos."
}

case "${1:-}" in
  backup)  do_backup ;;
  list)    do_list ;;
  verify)  shift; do_verify "${1:-}" ;;
  restore) shift; do_restore "$@" ;;
  *)       usage; exit 1 ;;
esac
