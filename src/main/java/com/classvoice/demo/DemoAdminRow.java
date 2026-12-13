package com.classvoice.demo;

import java.time.Instant;

/** One line of the admin table of demo sessions. reportUrl is the full private link. */
public record DemoAdminRow(String title, String code, Instant createdAt, int feedbackCount, String reportUrl) {

    public String getTitle() {
        return title;
    }

    public String getCode() {
        return code;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public int getFeedbackCount() {
        return feedbackCount;
    }

    public String getReportUrl() {
        return reportUrl;
    }
}
