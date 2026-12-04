package com.classvoice.web;

import com.classvoice.domain.Student;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;

public class StudentForm {

    private String usn;
    private String fullName;
    private Long sectionId;
    private Integer admissionYear;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate expectedGraduationDate;

    private String mobile;
    private String email;

    public StudentForm() {
    }

    public StudentForm(Student s) {
        this.usn = s.getUser().getUsername();
        this.fullName = s.getFullName();
        this.sectionId = s.getSection().getId();
        this.admissionYear = s.getAdmissionYear();
        this.expectedGraduationDate = s.getExpectedGraduationDate();
        this.mobile = s.getMobile();
        this.email = s.getEmail();
    }

    public String getUsn() { return usn; }
    public void setUsn(String usn) { this.usn = usn; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public Long getSectionId() { return sectionId; }
    public void setSectionId(Long sectionId) { this.sectionId = sectionId; }
    public Integer getAdmissionYear() { return admissionYear; }
    public void setAdmissionYear(Integer admissionYear) { this.admissionYear = admissionYear; }
    public LocalDate getExpectedGraduationDate() { return expectedGraduationDate; }
    public void setExpectedGraduationDate(LocalDate d) { this.expectedGraduationDate = d; }
    public String getMobile() { return mobile; }
    public void setMobile(String mobile) { this.mobile = mobile; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
}
