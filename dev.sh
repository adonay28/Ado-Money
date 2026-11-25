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

mkdir -p "$ROOT/backend/data"

JAR="$ROOT/backend/target/ado-money-0.1.0.jar"

echo "→ Compilando backend…"
(cd "$ROOT/backend" && mvn -q -B -DskipTests package)

echo "→ Backend en http://localhost:8080"
java -jar "$JAR" >"$ROOT/backend/dev.log" 2>&1 &
BACKEND_PID=$!

cleanup() {
  echo
  echo "→ Deteniendo…"
  kill "$BACKEND_PID" 2>/dev/null || true
  if [ -n "${FRONTEND_PID:-}" ]; then
    kill "$FRONTEND_PID" 2>/dev/null || true
  fi
  wait 2>/dev/null || true
}
trap cleanup EXIT INT TERM

if [ ! -d "$ROOT/frontend/node_modules" ]; then
  echo "→ Instalando dependencias del frontend…"
  (cd "$ROOT/frontend" && npm install)
fi

echo "→ Frontend en http://localhost:5173"
(cd "$ROOT/frontend" && npm run dev -- --port 5173) &
FRONTEND_PID=$!

# bash 3.2 (el de macOS) no tiene `wait -n`: esperamos a ambos procesos.
wait || true
