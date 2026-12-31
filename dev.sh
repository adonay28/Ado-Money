#!/usr/bin/env bash
# Arranca el backend (Spring Boot) y el frontend (Vite) de Ado-Money.
# Uso: ./dev.sh   ·   Detener: Ctrl+C

set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

export JAVA_HOME="${JAVA_HOME:-$HOME/Documents/oracleJdk-27.jdk/Contents/Home}"
export PATH="$JAVA_HOME/bin:$HOME/tools/maven/bin:$HOME/tools/node/bin:$PATH"

if ! command -v java >/dev/null 2>&1; then
  echo "No se encontró java. Ajusta JAVA_HOME o instala el JDK." >&2
  exit 1
fi

BACKEND_PORT="${ADO_MONEY_PORT:-8080}"
export ADO_MONEY_BACKEND_PORT="$BACKEND_PORT"

if lsof -nP -iTCP:"$BACKEND_PORT" -sTCP:LISTEN >/dev/null 2>&1; then
  echo "El puerto $BACKEND_PORT ya está en uso. Detén el proceso que lo ocupa y vuelve a intentarlo." >&2
  exit 1
fi

mkdir -p "$ROOT/backend/data"

JAR="$ROOT/backend/target/ado-money-0.1.0.jar"

echo "→ Compilando backend…"
(cd "$ROOT/backend" && mvn -q -B -DskipTests package)

echo "→ Backend en http://localhost:$BACKEND_PORT"
ADO_MONEY_PORT="$BACKEND_PORT" ADO_MONEY_DB="$ROOT/backend/data/ado-money.db" java -jar "$JAR" >"$ROOT/backend/dev.log" 2>&1 &
BACKEND_PID=$!

FRONTEND_PORT=5173
while lsof -nP -iTCP:"$FRONTEND_PORT" -sTCP:LISTEN >/dev/null 2>&1; do
  FRONTEND_PORT=$((FRONTEND_PORT + 1))
done

CLEANED_UP=0
cleanup() {
  if [ "$CLEANED_UP" -eq 1 ]; then
    return
  fi
  CLEANED_UP=1

  echo
  echo "→ Deteniendo…"
  if [ -n "${FRONTEND_PID:-}" ]; then
    kill "$FRONTEND_PID" 2>/dev/null || true
  fi
  if [ -n "${FRONTEND_PORT:-}" ]; then
    lsof -ti tcp:"$FRONTEND_PORT" -sTCP:LISTEN 2>/dev/null | xargs kill 2>/dev/null || true
  fi
  kill "$BACKEND_PID" 2>/dev/null || true
  wait 2>/dev/null || true
}
trap cleanup EXIT INT TERM

# Espera breve para detectar fallos de arranque del backend.
for _ in $(seq 1 40); do
  if curl -fsS http://localhost:$BACKEND_PORT/api/health >/dev/null 2>&1; then
    break
  fi
  if ! kill -0 "$BACKEND_PID" 2>/dev/null; then
    echo "→ El backend no pudo iniciar. Últimas líneas de backend/dev.log:" >&2
    tail -n 25 "$ROOT/backend/dev.log" >&2
    exit 1
  fi
  sleep 0.5
done

if ! curl -fsS http://localhost:$BACKEND_PORT/api/health >/dev/null 2>&1; then
  echo "→ El backend no respondió en 20 segundos. Últimas líneas de backend/dev.log:" >&2
  tail -n 25 "$ROOT/backend/dev.log" >&2
  exit 1
fi

NPM_LOCK="$ROOT/frontend/node_modules/.package-lock.json"
if [ ! -d "$ROOT/frontend/node_modules" ] \
  || [ ! -f "$NPM_LOCK" ] \
  || [ "$ROOT/frontend/package.json" -nt "$NPM_LOCK" ] \
  || [ "$ROOT/frontend/package-lock.json" -nt "$NPM_LOCK" ]; then
  echo "→ Instalando dependencias del frontend…"
  (cd "$ROOT/frontend" && npm install)
fi

echo "→ Frontend en http://localhost:$FRONTEND_PORT"
(cd "$ROOT/frontend" && npm run dev -- --port "$FRONTEND_PORT" --strictPort) &
FRONTEND_PID=$!

# bash 3.2 (el de macOS) no tiene `wait -n`: esperamos a ambos procesos.
wait || true
