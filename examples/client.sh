#!/bin/sh
set -eu
url=http://127.0.0.1:8080/cache/curl
curl -fsS -X PUT -H "X-API-Key: ${API_KEY:-}" -H 'Content-Type: application/json' \
  -d '{"value":"Arthur","ttlSeconds":300}' "$url"
curl -fsS -H "X-API-Key: ${API_KEY:-}" "$url"
echo
