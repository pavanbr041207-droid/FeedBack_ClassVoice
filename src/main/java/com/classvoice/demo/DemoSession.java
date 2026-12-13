package com.classvoice.demo;

import java.time.Instant;

/**
 * A demo feedback session. The student code opens the feedback form; the teacher code (on the Reports page) opens the
 * report; the report token is the private part of the report address. closesAt may be null (rows from before V13).
 */
public record DemoSession(String code, String reportToken, String title, String subjectName, String sectionName,
                          Instant createdAt, Instant closesAt, String teacherCode) {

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

    public Instant getClosesAt() {
        return closesAt;
    }

    public String getTeacherCode() {
        return teacherCode;
    }

    /** The teacher code in two groups of five, easier to read and copy: ABCDE-FGHJK. */
    public String getTeacherCodeDisplay() {
        if (teacherCode == null || teacherCode.length() != 10) {
            return teacherCode;
        }
        return teacherCode.substring(0, 5) + "-" + teacherCode.substring(5);
    }
}
