package io.github.arthurdanielp.server;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import static org.junit.jupiter.api.Assertions.*;

class ConfigTest {
    @Test
    void defaultsAndOverrides() {
        Config d = new Config(Map.of());
        assertEquals(8080, d.port);
        assertEquals(1024, d.capacity);
        assertEquals(1048576, d.limit);
        assertEquals("LRU", d.policy.name());
        assertEquals(0, d.ttl);
        assertTrue(d.accepts(null));
        Config c = new Config(Map.of("PORT","9000","CACHE_POLICY","LFU","CACHE_MAX_SIZE","2",
                "API_KEY","example-only","MAX_REQUEST_SIZE_BYTES","99","CACHE_TTL_SECONDS","11"));
        assertEquals(9000, c.port);
        assertEquals(2, c.capacity);
        assertEquals(99, c.limit);
        assertEquals(11, c.ttl);
        assertEquals("LFU", c.policy.name());
        assertFalse(c.accepts(null));
        assertFalse(c.accepts("wrong"));
        assertTrue(c.accepts("example-only"));
        assertFalse(c.info().toString().contains("example-only"));
    }

    @ParameterizedTest
    @CsvSource({"PORT,0","PORT,65536","PORT,abc","CACHE_POLICY,random","CACHE_MAX_SIZE,0",
            "CACHE_TTL_SECONDS,-1","CACHE_TTL_SECONDS,9223372037","MAX_REQUEST_SIZE_BYTES,0",
            "MAX_REQUEST_SIZE_BYTES,2147483647","API_KEY,'bad secret'","PORT,''"})
    void rejectsMalformedSettings(String name, String value) {
        var error = assertThrows(IllegalArgumentException.class, () -> new Config(Map.of(name, value)));
        assertTrue(error.getMessage().contains(name));
        assertFalse(error.getMessage().contains("bad secret"));
    }
}
