#!/usr/bin/env bash
# Run against the local image without taking over a fixed port.
set -euo pipefail
image=${1:?Specify a local Docker image}
cd "$(dirname "$0")/.."
cid=$(docker run --pull=never -d -p 127.0.0.1::8080 "$image")
cleanup() {
  docker rm -f "$cid" >/dev/null 2>&1 || true
}
trap cleanup EXIT
endpoint=$(docker port "$cid" 8080/tcp | head -n 1)
export BASE_URL="http://$endpoint"
for ((i=0;i<60;i++)); do
  if curl -fsS --max-time 2 "$BASE_URL/health" >/dev/null 2>&1; then
    bash tests/e2e.sh
    echo "Container OK: $image"
    exit 0
  fi
  sleep 1
done
docker logs --tail 30 "$cid" >&2
exit 1
