package org.delcom.ifs25006springbootpayroll.adapter.ai;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Cache in-memory berbatas waktu (TTL) untuk respons AI atas prompt ter-sanitasi yang identik.
 */
public class AiResponseCache {

    private record CacheEntry(String value, Instant expiresAt) {
    }

    private final Clock clock;
    private final long ttlSeconds;
    private final Map<String, CacheEntry> store = new ConcurrentHashMap<>();

    public AiResponseCache(Clock clock, long ttlSeconds) {
        this.clock = clock;
        this.ttlSeconds = Math.max(0L, ttlSeconds);
    }

    public static String cacheKey(String featureCode, String sanitizedPrompt) {
        return cacheKey("SHA-256", featureCode, sanitizedPrompt);
    }

    public static String cacheKey(String algorithm, String featureCode, String sanitizedPrompt) {
        try {
            MessageDigest md = MessageDigest.getInstance(algorithm);
            byte[] digest = md.digest((featureCode + "::" + sanitizedPrompt).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    public Optional<String> get(String key) {
        if (ttlSeconds == 0L || key == null) {
            return Optional.empty();
        }
        CacheEntry entry = store.get(key);
        if (entry == null) {
            return Optional.empty();
        }
        if (Instant.now(clock).isAfter(entry.expiresAt())) {
            store.remove(key);
            return Optional.empty();
        }
        return Optional.of(entry.value());
    }

    public void put(String key, String value) {
        if (ttlSeconds == 0L || key == null || value == null) {
            return;
        }
        if (store.size() >= 256) {
            store.clear();
        }
        store.put(key, new CacheEntry(value, Instant.now(clock).plusSeconds(ttlSeconds)));
    }

    public void clear() {
        store.clear();
    }

    public int size() {
        return store.size();
    }
}
