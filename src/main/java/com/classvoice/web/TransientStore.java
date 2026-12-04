package com.classvoice.web;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Short-lived, in-memory holder for values that must NOT be written to the database-backed HTTP session:
 * one-time temporary passwords from a student import, and answers waiting for the final confirm click.
 * The session keeps only a random key. A restart forgets these values, which is the intended behaviour.
 */
@Component
public class TransientStore {

    private record Entry(Object value, Instant expires) { }

    private static final Duration TTL = Duration.ofMinutes(30);

    private final Map<String, Entry> entries = new ConcurrentHashMap<>();

    public String put(Object value) {
        purge();
        String key = UUID.randomUUID().toString();
        entries.put(key, new Entry(value, Instant.now().plus(TTL)));
        return key;
    }

    public Object get(Object key) {
        if (!(key instanceof String k)) {
            return null;
        }
        Entry e = entries.get(k);
        if (e == null) {
            return null;
        }
        if (e.expires().isBefore(Instant.now())) {
            entries.remove(k);
            return null;
        }
        return e.value();
    }

    public void remove(Object key) {
        if (key instanceof String k) {
            entries.remove(k);
        }
    }

    private void purge() {
        Instant now = Instant.now();
        entries.values().removeIf(e -> e.expires().isBefore(now));
    }
}
