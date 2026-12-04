package com.classvoice.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "students")
public class Student {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "full_name", nullable = false, length = 120)
    private String fullName;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "section_id", nullable = false)
    private Section section;

    @Column(name = "admission_year")
    private Integer admissionYear;

    @Column(name = "expected_graduation_date")
    private LocalDate expectedGraduationDate;

    @Column(length = 20)
    private String mobile;

    @Column(length = 120)
    private String email;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Student() {
    }

    public Student(User user, String fullName, Section section, Integer admissionYear,
                   LocalDate expectedGraduationDate, String mobile, String email) {
        this.user = user;
        this.fullName = fullName;
        this.section = section;
        this.admissionYear = admissionYear;
        this.expectedGraduationDate = expectedGraduationDate;
        this.mobile = mobile;
        this.email = email;
        this.createdAt = Instant.now();
        this.updatedAt = this.createdAt;
    }

    public void update(String fullName, Section section, Integer admissionYear,
                       LocalDate expectedGraduationDate, String mobile, String email) {
        this.fullName = fullName;
        this.section = section;
        this.admissionYear = admissionYear;
        this.expectedGraduationDate = expectedGraduationDate;
        this.mobile = mobile;
        this.email = email;
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public String getFullName() { return fullName; }
    public Section getSection() { return section; }
    public Integer getAdmissionYear() { return admissionYear; }
    public LocalDate getExpectedGraduationDate() { return expectedGraduationDate; }
    public String getMobile() { return mobile; }
    public String getEmail() { return email; }
    public String getUsn() { return user.getUsername().toUpperCase(java.util.Locale.ROOT); }
    public boolean isActive() { return user.getStatus() == UserStatus.ACTIVE; }
}
