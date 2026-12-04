package com.classvoice.web;

import com.classvoice.domain.Subject;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class SubjectForm {

    @NotNull(message = "Choose a department")
    private Long departmentId;

    @NotNull(message = "Choose a semester")
    private Long semesterId;

    @NotBlank(message = "Subject code is required")
    @Pattern(regexp = "[A-Za-z0-9-]{2,24}", message = "2 to 24 letters, digits or dashes")
    private String code;

    @NotBlank(message = "Subject name is required")
    @Size(min = 2, max = 120, message = "2 to 120 characters")
    private String name;

    public SubjectForm() {
    }

    public SubjectForm(Subject s) {
        this.departmentId = s.getDepartment().getId();
        this.semesterId = s.getSemester().getId();
        this.code = s.getCode();
        this.name = s.getName();
    }

    public Long getDepartmentId() {
        return departmentId;
    }

    public void setDepartmentId(Long departmentId) {
        this.departmentId = departmentId;
    }

    public Long getSemesterId() {
        return semesterId;
    }

    public void setSemesterId(Long semesterId) {
        this.semesterId = semesterId;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }
}
