package com.classvoice.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "semesters")
public class Semester {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "academic_year_id", nullable = false)
    private AcademicYear academicYear;

    @Column(name = "semester_number", nullable = false)
    private int semesterNumber;

    @Column(name = "display_name", nullable = false, length = 60)
    private String displayName;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Column(name = "promotion_date", nullable = false)
    private LocalDate promotionDate;

    @Column(nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Semester() {
    }

    public Semester(AcademicYear academicYear, int semesterNumber, String displayName,
                    LocalDate startDate, LocalDate endDate, LocalDate promotionDate) {
        this.academicYear = academicYear;
        this.semesterNumber = semesterNumber;
        this.displayName = displayName;
        this.startDate = startDate;
        this.endDate = endDate;
        this.promotionDate = promotionDate;
        this.active = true;
        this.createdAt = Instant.now();
        this.updatedAt = this.createdAt;
    }

    public Long getId() {
        return id;
    }

    public AcademicYear getAcademicYear() {
        return academicYear;
    }

    public int getSemesterNumber() {
        return semesterNumber;
    }

    public String getDisplayName() {
        return displayName;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public LocalDate getPromotionDate() {
        return promotionDate;
    }

    public boolean isActive() {
        return active;
    }

    public void update(AcademicYear academicYear, int semesterNumber, String displayName,
                       LocalDate startDate, LocalDate endDate, LocalDate promotionDate) {
        this.academicYear = academicYear;
        this.semesterNumber = semesterNumber;
        this.displayName = displayName;
        this.startDate = startDate;
        this.endDate = endDate;
        this.promotionDate = promotionDate;
        this.updatedAt = Instant.now();
    }

    public void setActive(boolean active) {
        this.active = active;
        this.updatedAt = Instant.now();
    }
}
