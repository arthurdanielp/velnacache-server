package io.github.arthurdanielp.server;

import com.fasterxml.jackson.databind.*;
import io.javalin.Javalin;
import java.net.URI;
import java.net.http.*;
import java.net.http.HttpRequest.BodyPublishers;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import static org.junit.jupiter.api.Assertions.*;

class ServerTest {
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1).build();
    private static final ObjectMapper JSON = new ObjectMapper();
    private Javalin app;
    private String base;

    private void start(Map<String,String> settings) {
        app = new Server(new Config(settings)).app().start("127.0.0.1", 0);
        base = "http://127.0.0.1:" + app.port();
    }

    @AfterEach
    void stop() {
        if (app != null) app.stop();
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create(base + path)).timeout(Duration.ofSeconds(10));
    }

    private String send(HttpRequest req, int expected) throws Exception {
        var response = CLIENT.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(expected, response.statusCode(), response.body());
        if (expected >= 400) assertTrue(JSON.readTree(response.body()).has("error"));
        return response.body();
    }

    private JsonNode get(String path, int status) throws Exception {
        return JSON.readTree(send(request(path).GET().build(), status));
    }

    private void put(String key, String payload, int status) throws Exception {
        send(request("/cache/" + key).header("Content-Type", "application/json")
                .PUT(BodyPublishers.ofString(payload)).build(), status);
    }

    private void store(String key) throws Exception {
        put(key, "{\"value\":1}", 204);
    }

    @Test
    void roundTripsAndDeletes() throws Exception {
        start(Map.of());
        get("/cache/k", 404);
        for (String value : List.of("\"Arthur\"", "42", "0.25", "true", "false", "null",
                "[1,2]", "{\"nested\":[null,\"á\"]}")) {
            put("k", "{\"value\":" + value + "}", 204);
            assertEquals(JSON.readTree(value), get("/cache/k", 200).get("value"));
        }
        send(request("/cache/k").DELETE().build(), 204);
        send(request("/cache/k").DELETE().build(), 404);
        store("new");
        send(request("/cache").DELETE().build(), 204);
        var stats = get("/stats", 200);
        assertEquals(0, stats.get("size").asInt());
        assertEquals(8, stats.get("hits").asInt());
        assertEquals(1, stats.get("misses").asInt());
        assertEquals(8.0 / 9, stats.get("hitRate").asDouble());
    }

    @ParameterizedTest
    @CsvSource({"FIFO,a","LRU,b","LFU,c"})
    void delegatesToEngine(String policy, String victim) throws Exception {
        start(Map.of("CACHE_POLICY", policy, "CACHE_MAX_SIZE", "3"));
        store("a");
        store("b");
        get("/cache/b", 200);
        store("c");
        get("/cache/a", 200);
        store("d");
        get("/cache/" + victim, 404);
        assertEquals(1, get("/stats", 200).get("evictions").asInt());
    }

    @Test
    void expiration() throws Exception {
        start(Map.of("CACHE_TTL_SECONDS","2"));
        put("short", "{\"value\":0,\"ttlSeconds\":1}", 204);
        store("default");
        put("long", "{\"value\":0,\"ttlSeconds\":60}", 204);
        get("/cache/short", 200);
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(6);
        while (get("/stats", 200).get("expirations").asInt() < 2 && System.nanoTime() < deadline) {
            Thread.sleep(50);
        }
        get("/cache/short", 404);
        get("/cache/default", 404);
        get("/cache/long", 200);
        assertEquals(2, get("/stats", 200).get("expirations").asInt());
    }

    @Test
    void protectedAndPublicRoutes() throws Exception {
        String key = UUID.randomUUID().toString();
        start(Map.of("API_KEY", key));
        for (String method : List.of("GET", "PUT", "DELETE")) {
            send(request("/cache/a").method(method, BodyPublishers.noBody()).build(), 401);
        }
        send(request("/cache").DELETE().build(), 401);
        send(request("/stats").header("X-API-Key","wrong").build(), 401);
        send(request("/stats").header("X-API-Key",key).build(), 200);
        assertFalse(get("/info", 200).toString().contains(key));
        assertEquals("ok", get("/health", 200).path("status").asText());
        assertTrue(get("/openapi.json", 200).path("paths").has("/cache/{key}"));
        assertTrue(send(request("/docs").build(), 200).contains("SwaggerUIBundle"));
        for (String asset : List.of("/docs/ui.js", "/docs/ui.css")) {
            assertTrue(send(request(asset).build(), 200).length() > 10000);
        }
    }

    @Test
    void rejectsInvalidWritesAndStreamingOverflow() throws Exception {
        start(Map.of("MAX_REQUEST_SIZE_BYTES", "64"));
        for (String body : List.of("", "{", "null", "[]", "{}", "{\"value\":1}{}",
                "{\"value\":1,\"value\":2}", "{\"value\":1,\"typo\":0}")) put("a", body, 400);
        for (String ttl : List.of("null", "false", "\"3\"", "1.2", "0", "-1", "9223372037")) {
            put("a", "{\"value\":1,\"ttlSeconds\":" + ttl + "}", 400);
        }
        put("a".repeat(257), "{}", 400);
        put("bad%20key", "{\"value\":1}", 400);
        put("a", "x".repeat(65), 413);
        send(request("/cache/k").PUT(BodyPublishers.ofString("{}")).build(), 415);
        send(request("/cache/k").header("Content-Type","application/json")
                .PUT(BodyPublishers.ofInputStream(() -> new java.io.ByteArrayInputStream(new byte[65])))
                .build(), 413);
        assertEquals(0, get("/stats", 200).get("size").asInt());
    }

    @Test
    void simultaneousRequests() throws Exception {
        start(Map.of("CACHE_MAX_SIZE","16"));
        var pool = Executors.newFixedThreadPool(8);
        try {
            List<Callable<Void>> tasks = new ArrayList<>();
            for (int i = 0; i < 64; i++) {
                String key = "k" + i;
                tasks.add(() -> { store(key); return null; });
            }
            for (var result : pool.invokeAll(tasks)) result.get();
            var stats = get("/stats", 200);
            assertEquals(16, stats.get("size").asInt());
            assertEquals(48, stats.get("evictions").asInt());
        } finally {
            pool.shutdownNow();
        }
    }
}
