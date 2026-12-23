package io.github.arthurdanielp.server;

import io.github.arthurdanielp.velnacache.EvictionPolicy;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;

final class Config {
    static final long MAX_TTL = Long.MAX_VALUE / 1_000_000_000L;
    final int port, capacity, limit;
    final long ttl;
    final EvictionPolicy policy;
    private final byte[] secret;

    Config(Map<String, String> env) {
        port = (int) number(env, "PORT", 8080, 1, 65535);
        capacity = (int) number(env, "CACHE_MAX_SIZE", 1024, 1, Integer.MAX_VALUE);
        ttl = number(env, "CACHE_TTL_SECONDS", 0, 0, MAX_TTL);
        limit = (int) number(env, "MAX_REQUEST_SIZE_BYTES", 1048576, 1, Integer.MAX_VALUE - 8);
        try {
            policy = EvictionPolicy.valueOf(env.getOrDefault("CACHE_POLICY", "LRU"));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("CACHE_POLICY must be FIFO, LRU or LFU");
        }
        String key = env.getOrDefault("API_KEY", "");
        if (!key.matches("[!-~]{0,512}")) {
            throw new IllegalArgumentException("Invalid API_KEY format");
        }
        secret = key.getBytes(StandardCharsets.US_ASCII);
    }

    private static long number(Map<String, String> env, String name, long fallback, long min, long max) {
        String raw = env.get(name);
        if (raw == null) return fallback;
        try {
            long n = Long.parseLong(raw);
            if (raw.matches("[0-9]+") && n >= min && n <= max) return n;
        } catch (NumberFormatException ignored) {
            // Use the same diagnostic for overflow and malformed input.
        }
        throw new IllegalArgumentException(name + " must be an integer in [" + min + ", " + max + "]");
    }

    boolean authenticated() {
        return secret.length != 0;
    }

    boolean accepts(String header) {
        return !authenticated() || (header != null &&
                MessageDigest.isEqual(secret, header.getBytes(StandardCharsets.UTF_8)));
    }

    Map<String, Object> info() {
        return Map.of("version", "0.1.0", "engine", "VelnaCache 0.1.0", "port", port,
                "maxSize", capacity, "policy", policy.name(), "ttlSeconds", ttl,
                "maxRequestSizeBytes", limit, "authentication", authenticated());
    }
}
