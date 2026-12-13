package com.classvoice.demo;

import java.time.Instant;

/** A demo feedback session. The code opens the feedback form; the report token opens the report. */
public record DemoSession(String code, String reportToken, String title, String subjectName, String sectionName,
                          Instant createdAt) {

    /** A name holder, so templates can write s.subject.name and s.section.name. */
    public record Label(String name) {

        public String getName() {
            return name;
        }
    }

    public Label getSubject() {
        return new Label(subjectName);
    }

    public Label getSection() {
        return new Label(sectionName);
    }

    public String getCode() {
        return code;
    }

    public String getReportToken() {
        return reportToken;
    }

    public String getTitle() {
        return title;
    }

    public String getSubjectName() {
        return subjectName;
    }

    public String getSectionName() {
        return sectionName;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
