package com.classvoice.demo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Deletes demo data older than the retention period (default 7 days). Runs every 6 hours. */
@Component
@ConditionalOnProperty(name = "classvoice.demo-site.enabled", havingValue = "true")
public class DemoCleanupJob {

    private static final Logger log = LoggerFactory.getLogger(DemoCleanupJob.class);

    private final DemoSiteService service;

    public DemoCleanupJob(DemoSiteService service) {
        this.service = service;
    }

    @Scheduled(fixedDelayString = "${classvoice.demo-site.cleanup-interval-ms:21600000}",
            initialDelayString = "${classvoice.demo-site.cleanup-initial-delay-ms:120000}")
    public void run() {
        try {
            int removed = service.purgeExpired();
            if (removed > 0) {
                log.info("Demo clean-up removed {} old demo sessions", removed);
            }
        } catch (RuntimeException e) {
            log.warn("Demo clean-up failed: {}", e.getMessage());
        }
    }
}
