package com.classvoice.web;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;

public class QuickStartForm {

    private String yearLabel;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate start;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate end;

    private int semesterCount = 2;
    private int firstNumber = 1;
    private List<Long> departmentIds = new ArrayList<>();
    private String sectionNames = "A, B";

    public String getYearLabel() { return yearLabel; }
    public void setYearLabel(String yearLabel) { this.yearLabel = yearLabel; }
    public LocalDate getStart() { return start; }
    public void setStart(LocalDate start) { this.start = start; }
    public LocalDate getEnd() { return end; }
    public void setEnd(LocalDate end) { this.end = end; }
    public int getSemesterCount() { return semesterCount; }
    public void setSemesterCount(int semesterCount) { this.semesterCount = semesterCount; }
    public int getFirstNumber() { return firstNumber; }
    public void setFirstNumber(int firstNumber) { this.firstNumber = firstNumber; }
    public List<Long> getDepartmentIds() { return departmentIds; }
    public void setDepartmentIds(List<Long> departmentIds) { this.departmentIds = departmentIds; }
    public String getSectionNames() { return sectionNames; }
    public void setSectionNames(String sectionNames) { this.sectionNames = sectionNames; }
}
