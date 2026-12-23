# VelnaCache Server

[![CI](https://github.com/arthurdanielp/velnacache-server/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/arthurdanielp/velnacache-server/actions/workflows/ci.yml)
[![Java 17+](https://img.shields.io/badge/Java-17%2B-165A85)](https://openjdk.org/projects/jdk/17/)
[![MIT](https://img.shields.io/badge/License-MIT-32735B)](LICENSE)

[English](README.md) · **Português brasileiro**

Compartilhe valores JSON temporários entre clientes via HTTP. Execute um cache de instância única para desenvolvimento local, protótipos e aplicações simples. Cada reinicialização elimina todos os dados.

[Server](https://github.com/arthurdanielp/velnacache-server) · [VelnaCache](https://github.com/arthurdanielp/velnacache) · [Docker Hub](https://hub.docker.com/r/arthurdanielp/velnacache-server) · [OpenAPI](src/main/resources/openapi.json)

## Execução local

Escolha uma das opções. Ambas publicam a porta apenas em localhost. Use o modo sem autenticação exclusivamente em um ambiente local confiável.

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

Abra o [Swagger UI](http://127.0.0.1:8080/docs) ou consulte o [OpenAPI JSON](http://127.0.0.1:8080/openapi.json). Encerre com `docker compose down`.

## Exemplos HTTP

```sh
base=http://127.0.0.1:8080
curl -i -X PUT "$base/cache/user:1" -H 'Content-Type: application/json' \
  -d '{"value":{"name":"Arthur","active":true},"ttlSeconds":300}'
curl "$base/cache/user:1"
curl "$base/stats"
curl -i -X DELETE "$base/cache/user:1"
```

Clientes executáveis em [Java 17](examples/Client.java), [Python 3](examples/client.py), [Node.js 22](examples/client.mjs) e [cURL](examples/client.sh).

| HTTP | Contrato |
| --- | --- |
| PUT `/cache/{key}` | 204 · Inserir ou atualizar |
| GET `/cache/{key}` | 200 · `{"value":...}` ou 404 |
| DELETE `/cache/{key}` | 204 · Remover uma chave ou retornar 404 |
| DELETE `/cache` | 204 · Limpar entradas e preservar contadores |
| GET `/stats` | 200 · hits, misses, hitRate, evictions, expirations, size |
| GET `/health` | 200 · `{"status":"ok"}` |
| GET `/info` | 200 · Configuração pública |
| GET `/docs` | 200 · Swagger UI |

As chaves seguem `[A-Za-z0-9_:-][A-Za-z0-9._:-]{0,255}`. PUT exige `application/json` sem compressão com `value` de qualquer tipo JSON, inclusive null. O inteiro opcional `ttlSeconds` (1–9223372036) substitui o padrão nessa gravação. Leituras não renovam o prazo. Campos extras e duplicados são rejeitados. A profundidade máxima do corpo é 100. Erros como `{"error":"invalid_ttl"}` usam 400 para entrada inválida, 401 para autenticação, 404 para ausência, 413 para excesso de bytes e 415 para mídia incompatível.

## Configuração e autenticação

| Variável | Padrão | Valores aceitos |
| --- | --- | --- |
| PORT | 8080 | 1–65535 |
| CACHE_MAX_SIZE | 1024 | 1–2147483647 entradas |
| CACHE_POLICY | LRU | FIFO, LRU, LFU |
| CACHE_TTL_SECONDS | 0 | 0–9223372036 (0 = sem expiração padrão) |
| MAX_REQUEST_SIZE_BYTES | 1048576 | 1–2147483639 bytes |
| API_KEY | ausente | Vazia desativa a autenticação. Caso contrário, 1–512 caracteres ASCII visíveis sem espaços |

Defina uma `API_KEY` aleatória forte no ambiente antes de iniciar o Compose ou passe `-e API_KEY` ao docker run. Envie `X-API-Key` em todas as operações de cache e estatísticas. Saúde, informações e documentação continuam públicas. O exemplo pressupõe a variável já definida.

```sh
curl -H "X-API-Key: $API_KEY" http://127.0.0.1:8080/stats
```

A JVM escuta em todas as interfaces. Restrinja o acesso de rede. Ambientes remotos exigem TLS, por exemplo em um proxy reverso, além de controles de acesso e recursos. CORS irrestrito não está ativo. Leia a [política de segurança](SECURITY.md) antes da implantação.

## Arquitetura e testes

O Javalin recebe as requisições HTTP. O Jackson valida JSON. Uma instância compartilhada de `Cache<String, JsonNode>` da VelnaCache 0.1.0 gerencia substituição, TTL e estatísticas. O Docker e os scripts baixam, verificam, testam e instalam a revisão exata abaixo porque a biblioteca ainda não está no Maven Central.

[6aabbfdc87c04c3fe383c391a2174f9d3f7b6b3c](https://github.com/arthurdanielp/velnacache/commit/6aabbfdc87c04c3fe383c391a2174f9d3f7b6b3c)

Na raiz do repositório com Git, JDK 17+, Maven 3.9+, Docker e Node.js 22+. No Windows use `.\scripts\install-engine.ps1` e `.\mvnw.cmd`.

```sh
sh scripts/install-engine.sh
./mvnw clean verify
docker build -t velnacache-server:test .
node scripts/smoke.mjs velnacache-server:test amd64
```

Em ARM64 nativo substitua `amd64` por `arm64`. Para executar sem Docker use `java -cp "target/server.jar:target/lib/*" io.github.arthurdanielp.server.Server` (no Windows o separador é `;`).

## Limitações e planos

O motor usa um bloqueio por cache. Referências vencidas permanecem até a próxima operação. A capacidade conta chaves, portanto limite os corpos e a concorrência conforme a memória disponível. Cada processo é independente. Não há persistência, replicação, cluster nem protocolo Redis. Os planos incluem medir a latência HTTP sob contenção e migrar a dependência para o Maven Central.

[Contributing](CONTRIBUTING.md) · [Code of conduct](CODE_OF_CONDUCT.md) · [Changelog](CHANGELOG.md) · [MIT](LICENSE)
