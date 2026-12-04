package com.classvoice.web;

import com.classvoice.domain.User;

public class TeacherEditForm {

    private String fullName;
    private String mobile;
    private String email;
    private Long departmentId;

    public TeacherEditForm() {
    }

    public TeacherEditForm(User t) {
        this.fullName = t.getDisplayName();
        this.mobile = t.getMobile();
        this.email = t.getEmail();
        this.departmentId = t.getDepartment() == null ? null : t.getDepartment().getId();
    }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getMobile() { return mobile; }
    public void setMobile(String mobile) { this.mobile = mobile; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }
}
