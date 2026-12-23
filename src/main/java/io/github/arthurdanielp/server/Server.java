package io.github.arthurdanielp.server;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.StreamReadConstraints;
import com.fasterxml.jackson.databind.*;
import io.github.arthurdanielp.velnacache.*;
import io.javalin.Javalin;
import io.javalin.http.Context;
import io.javalin.http.Handler;
import io.javalin.http.HttpResponseException;
import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import java.util.regex.Pattern;

public final class Server {
    private static final Pattern KEY = Pattern.compile("[A-Za-z0-9_:-][A-Za-z0-9._:-]{0,255}");
    private static final ObjectMapper JSON = new ObjectMapper(JsonFactory.builder()
            .streamReadConstraints(StreamReadConstraints.builder().maxNestingDepth(100).build())
            .build())
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .enable(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY)
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS);

    private final Config config;
    private final Cache<String, JsonNode> cache;

    Server(Config config) {
        this.config = config;
        var builder = CacheBuilder.<String, JsonNode>newBuilder()
                .maximumSize(config.capacity).evictionPolicy(config.policy);
        if (config.ttl > 0) builder.expireAfterWrite(Duration.ofSeconds(config.ttl));
        cache = builder.build();
    }

    public static void main(String[] args) {
        Config config = new Config(System.getenv());
        Javalin app = new Server(config).app();
        Runtime.getRuntime().addShutdownHook(new Thread(app::stop));
        app.start(config.port);
    }

    Javalin app() {
        return Javalin.create(c -> {
            c.startup.showJavalinBanner = false;
            c.http.maxRequestSize = config.limit;
            var routes = c.routes;
            routes.before(ctx -> {
                ctx.header("Cache-Control", "no-store");
                ctx.header("X-Content-Type-Options", "nosniff");
                if (ctx.req().getContentLengthLong() > config.limit) {
                    fail(ctx, 413, "body_too_large");
                    ctx.skipRemainingHandlers();
                } else if (!"PUT".equals(ctx.req().getMethod()) &&
                        (ctx.req().getContentLengthLong() > 0 || ctx.header("Transfer-Encoding") != null)) {
                    fail(ctx, 400, "unexpected_body");
                    ctx.skipRemainingHandlers();
                }
            });
            routes.get("/health", ctx -> json(ctx, Map.of("status", "ok")));
            routes.get("/info", ctx -> json(ctx, config.info()));
            routes.get("/openapi.json", asset("/openapi.json", "application/json"));
            routes.get("/docs", asset("/docs.html", "text/html;charset=utf-8"));
            String ui = "/META-INF/resources/webjars/swagger-ui/5.36.0/swagger-ui";
            routes.get("/docs/ui.js", asset(ui + "-bundle.js", "application/javascript"));
            routes.get("/docs/ui.css", asset(ui + ".css", "text/css"));

            routes.put("/cache/{key}", secured(this::put));
            routes.get("/cache/{key}", secured(ctx -> {
                JsonNode value = cache.get(ctx.pathParam("key"));
                if (value == null) fail(ctx, 404, "not_found");
                else json(ctx, Map.of("value", value));
            }));
            routes.delete("/cache/{key}", secured(ctx -> {
                if (cache.remove(ctx.pathParam("key")) == null) fail(ctx, 404, "not_found");
                else ctx.status(204);
            }));
            routes.delete("/cache", secured(ctx -> {
                cache.clear();
                ctx.status(204);
            }));
            routes.get("/stats", secured(ctx -> {
                var s = cache.stats();
                json(ctx, Map.of("hits", s.hits(), "misses", s.misses(), "hitRate", s.hitRate(),
                        "evictions", s.evictions(), "expirations", s.expirations(), "size", s.size()));
            }));
            routes.exception(HttpResponseException.class, (e, ctx) ->
                    fail(ctx, e.getStatus(), e.getStatus() == 404 ? "not_found" : "request_error"));
            routes.exception(Exception.class, (e, ctx) -> fail(ctx, 500, "internal_error"));
        });
    }

    private Handler secured(Handler handler) {
        return ctx -> {
            if (!config.accepts(ctx.header("X-API-Key"))) {
                ctx.header("WWW-Authenticate", "ApiKey");
                fail(ctx, 401, "unauthorized");
            } else if (ctx.pathParamMap().containsKey("key") &&
                    !KEY.matcher(ctx.pathParam("key")).matches()) {
                fail(ctx, 400, "invalid_key");
            } else {
                handler.handle(ctx);
            }
        };
    }

    private void put(Context ctx) throws IOException {
        String type = ctx.header("Content-Type");
        if (type == null || !"application/json".equalsIgnoreCase(type.split(";", 2)[0].trim())
                || ctx.header("Content-Encoding") != null) {
            fail(ctx, 415, "expected_json");
            return;
        }
        // Bound streaming uploads even when Content-Length is absent.
        byte[] body = ctx.req().getInputStream().readNBytes(config.limit + 1);
        if (body.length > config.limit) {
            fail(ctx, 413, "body_too_large");
            return;
        }
        JsonNode input;
        try {
            input = JSON.readTree(body);
        } catch (IOException | ArithmeticException invalid) {
            fail(ctx, 400, "invalid_json");
            return;
        }
        if (!input.isObject() || !input.has("value") || input.size() != (input.has("ttlSeconds") ? 2 : 1)) {
            fail(ctx, 400, "invalid_payload");
            return;
        }
        String key = ctx.pathParam("key");
        JsonNode ttl = input.get("ttlSeconds");
        if (ttl == null) {
            cache.put(key, input.get("value"));
        } else if (ttl.isIntegralNumber() && ttl.canConvertToLong()
                && ttl.longValue() > 0 && ttl.longValue() <= Config.MAX_TTL) {
            cache.put(key, input.get("value"), Duration.ofSeconds(ttl.longValue()));
        } else {
            fail(ctx, 400, "invalid_ttl");
            return;
        }
        ctx.status(204);
    }

    private static Handler asset(String resource, String type) {
        return ctx -> ctx.contentType(type).result(Server.class.getResourceAsStream(resource));
    }

    private static void json(Context ctx, Object body) throws IOException {
        ctx.contentType("application/json").result(JSON.writeValueAsBytes(body));
    }

    private static void fail(Context ctx, int status, String error) {
        ctx.status(status);
        ctx.contentType("application/json").result(JSON.createObjectNode().put("error", error).toString());
    }
}
