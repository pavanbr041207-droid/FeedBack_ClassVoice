package com.classvoice.demo;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Per-address limits for the public demo pages, kept in memory (one instance only, like the rest of the app):
 * any request per minute, POSTs per minute, and new demo sessions per hour. A restart forgets the counts.
 */
@Component
@ConditionalOnProperty(name = "classvoice.demo-site.enabled", havingValue = "true")
public class DemoRateLimiter {

    private static final long MINUTE = 60_000_000_000L;
    private static final long HOUR = 60 * MINUTE;
    private static final int CLEANUP_AT = 20_000;
    static final String CREATE_PATH = "/demo/teacher/sessions";

    private final int generalPerMinute;
    private final int postsPerMinute;
    private final int sessionsPerHour;
    private final LongSupplier nanoClock;
    private final ConcurrentHashMap<String, Deque<Long>> hits = new ConcurrentHashMap<>();

    @Autowired
    public DemoRateLimiter(@Value("${classvoice.demo-site.rate.general-per-minute:120}") int generalPerMinute,
                           @Value("${classvoice.demo-site.rate.post-per-minute:20}") int postsPerMinute,
                           @Value("${classvoice.demo-site.rate.sessions-per-hour:5}") int sessionsPerHour) {
        this(generalPerMinute, postsPerMinute, sessionsPerHour, System::nanoTime);
    }

    public DemoRateLimiter(int generalPerMinute, int postsPerMinute, int sessionsPerHour, LongSupplier nanoClock) {
        this.generalPerMinute = generalPerMinute;
        this.postsPerMinute = postsPerMinute;
        this.sessionsPerHour = sessionsPerHour;
        this.nanoClock = nanoClock;
    }

    /** True if this request may go on; false means answer 429. */
    public boolean allow(String address, String method, String path) {
        String who = address == null ? "unknown" : address;
        if (!hit("g|" + who, generalPerMinute, MINUTE)) {
            return false;
        }
        if ("POST".equalsIgnoreCase(method)) {
            if (!hit("p|" + who, postsPerMinute, MINUTE)) {
                return false;
            }
            if (CREATE_PATH.equals(path) && !hit("s|" + who, sessionsPerHour, HOUR)) {
                return false;
            }
        }
        return true;
    }

    public void reset() {
        hits.clear();
    }

    private boolean hit(String key, int limit, long windowNanos) {
        long now = nanoClock.getAsLong();
        if (hits.size() > CLEANUP_AT) {
            hits.entrySet().removeIf(e -> {
                synchronized (e.getValue()) {
                    return e.getValue().isEmpty() || now - e.getValue().peekLast() > HOUR;
                }
            });
        }
        Deque<Long> queue = hits.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (queue) {
            while (!queue.isEmpty() && now - queue.peekFirst() >= windowNanos) {
                queue.pollFirst();
            }
            if (queue.size() >= limit) {
                return false;
            }
            queue.addLast(now);
            return true;
        }
    }
}
