package com.classvoice.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** All date/time conversion in one place. Also exposed to templates as @appTime. */
@Component("appTime")
public class AppTime {

    private static final DateTimeFormatter DISPLAY = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm");
    private static final DateTimeFormatter INPUT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");

    private final Clock clock;
    private final ZoneId zone;

    public AppTime(Clock clock, @Value("${classvoice.zone:Asia/Kolkata}") String zoneId) {
        this.clock = clock;
        this.zone = ZoneId.of(zoneId);
    }

    public Instant now() {
        return clock.instant();
    }

    public ZoneId zone() {
        return zone;
    }

    public String format(Instant instant) {
        return instant == null ? "" : DISPLAY.withZone(zone).format(instant);
    }

    public String input(Instant instant) {
        return instant == null ? "" : INPUT.withZone(zone).format(instant);
    }

    public Instant toInstant(LocalDateTime local) {
        return local == null ? null : local.atZone(zone).toInstant();
    }
}
