# VelnaCache Server

[![CI](https://github.com/arthurdanielp/velnacache-server/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/arthurdanielp/velnacache-server/actions/workflows/ci.yml)
[![Java 17+](https://img.shields.io/badge/Java-17%2B-165A85)](https://openjdk.org/projects/jdk/17/)
[![MIT](https://img.shields.io/badge/License-MIT-32735B)](LICENSE)

**English** · [Português brasileiro](README.pt-BR.md)

Share temporary JSON values between clients over HTTP. Run a single, disposable cache for local development, prototypes and simple applications. Every restart loses all data.

[Server](https://github.com/arthurdanielp/velnacache-server) · [VelnaCache](https://github.com/arthurdanielp/velnacache) · [Docker Hub](https://hub.docker.com/r/arthurdanielp/velnacache-server) · [OpenAPI](src/main/resources/openapi.json)

## Run locally

Choose one of the following options. Both bind only to loopback. Use unauthenticated mode exclusively in a trusted local environment.

### Docker Hub

```sh
docker pull arthurdanielp/velnacache-server:0.1.0
docker run --rm -p 127.0.0.1:8080:8080 arthurdanielp/velnacache-server:0.1.0
```

### Docker Compose

```sh
git clone https://github.com/arthurdanielp/velnacache-server.git
cd velnacache-server
docker compose up --build -d --wait
docker compose ps
```

Open [Swagger UI](http://127.0.0.1:8080/docs) or fetch [OpenAPI JSON](http://127.0.0.1:8080/openapi.json). Stop with `docker compose down`.

## HTTP examples

```sh
base=http://127.0.0.1:8080
curl -i -X PUT "$base/cache/user:1" -H 'Content-Type: application/json' \
  -d '{"value":{"name":"Arthur","active":true},"ttlSeconds":300}'
curl "$base/cache/user:1"
curl "$base/stats"
curl -i -X DELETE "$base/cache/user:1"
```

Runnable clients for [Java 17](examples/Client.java), [Python 3](examples/client.py), [Node.js 22](examples/client.mjs) and [cURL](examples/client.sh).

| HTTP | Contract |
| --- | --- |
| PUT `/cache/{key}` | 204 · Insert or replace |
| GET `/cache/{key}` | 200 · `{"value":...}` or 404 |
| DELETE `/cache/{key}` | 204 · Remove one key or return 404 |
| DELETE `/cache` | 204 · Clear entries, keep counters |
| GET `/stats` | 200 · hits, misses, hitRate, evictions, expirations, size |
| GET `/health` | 200 · `{"status":"ok"}` |
| GET `/info` | 200 · Public settings |
| GET `/docs` | 200 · Swagger UI |

Keys match `[A-Za-z0-9_:-][A-Za-z0-9._:-]{0,255}`. PUT requires uncompressed `application/json` with a `value` of any JSON type, including null. An optional integer `ttlSeconds` (1–9223372036) replaces the default for this write. Reads never refresh it. No extra fields or duplicate properties. Body depth is limited to 100. Errors such as `{"error":"invalid_ttl"}` use 400 for invalid input, 401 for authentication, 404 for absence, 413 for body overflow and 415 for unsupported media.

## Settings and authentication

| Variable | Default | Accepted values |
| --- | --- | --- |
| PORT | 8080 | 1–65535 |
| CACHE_MAX_SIZE | 1024 | 1–2147483647 entries |
| CACHE_POLICY | LRU | FIFO, LRU, LFU |
| CACHE_TTL_SECONDS | 0 | 0–9223372036 (0 = no default expiry) |
| MAX_REQUEST_SIZE_BYTES | 1048576 | 1–2147483639 bytes |
| API_KEY | unset | Empty disables auth, otherwise 1–512 visible ASCII characters without spaces |

Set a strong random `API_KEY` in the environment before starting Compose or pass `-e API_KEY` to docker run. Send `X-API-Key` for all cache and stats requests. Health, info and documentation remain public. The shell example assumes the variable is already set.

```sh
curl -H "X-API-Key: $API_KEY" http://127.0.0.1:8080/stats
```

The JVM listens on all interfaces. Restrict network access. Remote environments require TLS, for example at a reverse proxy, and additional access and resource controls. No unrestricted CORS is enabled. See [security guidance](SECURITY.md) before deployment.

## Architecture and tests

Javalin routes HTTP requests. Jackson validates JSON. One shared `Cache<String, JsonNode>` from VelnaCache 0.1.0 handles eviction, TTL and statistics. Docker and the bootstrap scripts fetch, verify, test and install the exact engine commit below because the library is not yet on Maven Central.

[6aabbfdc87c04c3fe383c391a2174f9d3f7b6b3c](https://github.com/arthurdanielp/velnacache/commit/6aabbfdc87c04c3fe383c391a2174f9d3f7b6b3c)

From the repository root with Git, JDK 17+, Maven 3.9+, Docker and Node.js 22+. On Windows use `.\scripts\install-engine.ps1` and `.\mvnw.cmd`.

```sh
sh scripts/install-engine.sh
./mvnw clean verify
docker build -t velnacache-server:test .
node scripts/smoke.mjs velnacache-server:test amd64
```

On native ARM64 replace `amd64` with `arm64`. Run without Docker using `java -cp "target/server.jar:target/lib/*" io.github.arthurdanielp.server.Server` (Windows classpath separator `;`).

## Limits and roadmap

The engine uses a single lock per cache. Expired references remain until the next operation. Capacity counts keys, so limit payloads and concurrency to fit the available heap. Each process is independent. No persistence, replication, clustering or Redis protocol. Future work includes profiling HTTP latency under contention and migrating the engine dependency to Maven Central.

[Contributing](CONTRIBUTING.md) · [Code of conduct](CODE_OF_CONDUCT.md) · [Changelog](CHANGELOG.md) · [MIT](LICENSE)
