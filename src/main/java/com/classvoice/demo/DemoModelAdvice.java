package com.classvoice.demo;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Small values for every page (the sign-in page and the admin navigation included):
 * demoSiteMode: true on the demo site.
 * demoLiveUrl: on the real site the optional address from CLASSVOICE_DEMO_URL for a "See live demo" link, otherwise null.
 * retentionDays: how long demo data is kept (shown in the demo banner).
 */
@ControllerAdvice
public class DemoModelAdvice {

    private final boolean enabled;
    private final String liveUrl;
    private final int retentionDays;

    public DemoModelAdvice(@Value("${classvoice.demo-site.enabled:false}") boolean enabled,
                           @Value("${classvoice.demo-site.url:}") String externalUrl,
                           @Value("${classvoice.demo-site.retention-days:7}") int retentionDays) {
        this.enabled = enabled;
        String trimmed = externalUrl == null ? "" : externalUrl.trim();
        this.liveUrl = enabled || trimmed.isEmpty() ? null : trimmed;
        this.retentionDays = retentionDays;
    }

    @ModelAttribute("demoSiteMode")
    public boolean demoSiteMode() {
        return enabled;
    }

    /** Null when there is nothing to link to: a Thymeleaf th:if treats an empty string as true, so never return "". */
    @ModelAttribute("demoLiveUrl")
    public String demoLiveUrl() {
        return liveUrl;
    }

    @ModelAttribute("retentionDays")
    public int retentionDays() {
        return retentionDays;
    }
}
