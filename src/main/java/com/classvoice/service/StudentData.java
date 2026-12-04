package com.classvoice.service;

import java.time.LocalDate;

public record StudentData(String usn, String fullName, Long sectionId, Integer admissionYear,
                          LocalDate expectedGraduationDate, String mobile, String email) {

    public String getUsn() {
        return usn;
    }

    public String getFullName() {
        return fullName;
    }

    public Long getSectionId() {
        return sectionId;
    }

    public Integer getAdmissionYear() {
        return admissionYear;
    }

    public LocalDate getExpectedGraduationDate() {
        return expectedGraduationDate;
    }

    public String getMobile() {
        return mobile;
    }

    public String getEmail() {
        return email;
    }
}
