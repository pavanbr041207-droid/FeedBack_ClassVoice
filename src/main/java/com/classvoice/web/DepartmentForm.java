package com.classvoice.web;

import com.classvoice.domain.Department;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class DepartmentForm {

    @NotBlank(message = "Code is required")
    @Pattern(regexp = "[A-Za-z0-9-]{2,16}", message = "2 to 16 letters, digits or dashes")
    private String code;

    @NotBlank(message = "Name is required")
    @Size(min = 2, max = 120, message = "2 to 120 characters")
    private String name;

    public DepartmentForm() {
    }

    public DepartmentForm(Department d) {
        this.code = d.getCode();
        this.name = d.getName();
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
