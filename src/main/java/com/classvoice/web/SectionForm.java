package com.classvoice.web;

import com.classvoice.domain.Section;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class SectionForm {

    @NotNull(message = "Choose a department")
    private Long departmentId;

    @NotNull(message = "Choose a semester")
    private Long semesterId;

    @NotBlank(message = "Section name is required")
    @Size(max = 60, message = "Max 60 characters")
    private String name;

    public SectionForm() {
    }

    public SectionForm(Section s) {
        this.departmentId = s.getDepartment().getId();
        this.semesterId = s.getSemester().getId();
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

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }
}
