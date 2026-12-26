#!/usr/bin/env bash
set -euo pipefail
tmp=$(mktemp -d)
pid=""
cleanup() {
  if [ -n "$pid" ]; then
    kill "$pid" 2>/dev/null || true
    wait "$pid" 2>/dev/null || true
  fi
  rm -rf "$tmp"
}
trap cleanup EXIT
if [ -z "${BASE_URL:-}" ]; then
  PORT=0 BIND_HOST=127.0.0.1 java -jar "${1:-target/campaign-planner.jar}" >"$tmp/server" 2>&1 &
  pid=$!
  for ((i=0; i<100; i++)); do
    port=$(sed -n 's/^PORT=\([0-9][0-9]*\)$/\1/p' "$tmp/server")
    if [ -n "$port" ]; then break; fi
    if ! kill -0 "$pid" 2>/dev/null; then break; fi
    sleep 0.1
  done
  if [ -z "$port" ]; then cat "$tmp/server"; exit 1; fi
  BASE_URL="http://127.0.0.1:$port"
fi
check() {
  local code
  code=$(curl -sS --max-time 8 -o "$tmp/reply" -w '%{http_code}' "$BASE_URL$2")
  if [ "$code" != "$3" ] || [ "$(cat "$tmp/reply")" != "$4" ]; then
    echo "FAIL $1 HTTP $code"
    cat "$tmp/reply"
    exit 1
  fi
  echo "PASS $1 HTTP $code"
}
check 'health' /health 200 '{"status":"ok"}'
check 'campaign' '/api/forecast?budget=50000&cpc=50&conversion=5' 200 '{"clicks":1000,"leads":50,"spend":50000.00,"costPerLead":1000.00}'
check 'no leads' '/api/forecast?budget=19&cpc=10&conversion=0' 200 '{"clicks":1,"leads":0,"spend":10.00,"costPerLead":null}'
check 'rounding' '/api/forecast?budget=5&cpc=1&conversion=60' 200 '{"clicks":5,"leads":3,"spend":5.00,"costPerLead":1.67}'
check 'bad price' '/api/forecast?budget=100&cpc=0&conversion=10' 400 '{"error":"Invalid forecast parameters"}'
check 'missing field' '/api/forecast?cpc=20&conversion=5' 400 '{"error":"Invalid forecast parameters"}'
check 'duplicate field' '/api/forecast?budget=10&budget=20&cpc=1&conversion=5' 400 '{"error":"Invalid forecast parameters"}'
