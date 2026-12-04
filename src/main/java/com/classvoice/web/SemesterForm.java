package com.classvoice.web;

import com.classvoice.domain.Semester;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;

public class SemesterForm {

    @NotNull(message = "Choose an academic year")
    private Long academicYearId;

    @NotNull(message = "Semester number is required")
    @Min(value = 1, message = "1 to 12")
    @Max(value = 12, message = "1 to 12")
    private Integer semesterNumber;

    @NotBlank(message = "Display name is required")
    @Size(max = 60, message = "Max 60 characters")
    private String displayName;

    @NotNull(message = "Start date is required")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate startDate;

    @NotNull(message = "End date is required")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate endDate;

    @NotNull(message = "Promotion date is required")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate promotionDate;

    public SemesterForm() {
    }

    public SemesterForm(Semester s) {
        this.academicYearId = s.getAcademicYear().getId();
        this.semesterNumber = s.getSemesterNumber();
        this.displayName = s.getDisplayName();
        this.startDate = s.getStartDate();
        this.endDate = s.getEndDate();
        this.promotionDate = s.getPromotionDate();
    }

    public Long getAcademicYearId() {
        return academicYearId;
    }

    public void setAcademicYearId(Long academicYearId) {
        this.academicYearId = academicYearId;
    }

    public Integer getSemesterNumber() {
        return semesterNumber;
    }

    public void setSemesterNumber(Integer semesterNumber) {
        this.semesterNumber = semesterNumber;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public void setEndDate(LocalDate endDate) {
        this.endDate = endDate;
    }

    public LocalDate getPromotionDate() {
        return promotionDate;
    }

    public void setPromotionDate(LocalDate promotionDate) {
        this.promotionDate = promotionDate;
    }
}
