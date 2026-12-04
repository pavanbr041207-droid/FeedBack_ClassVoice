package com.classvoice.web;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;

public class SessionForm {

    /** "subjectId:sectionId" of one of the teacher's assignments. */
    private String assignmentKey;
    private String title;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime opensAt;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime closesAt;

    private List<Long> questionIds = new ArrayList<>();
    private List<String> customText = new ArrayList<>();
    private List<String> customType = new ArrayList<>();
    private List<String> customOptions = new ArrayList<>();
    /** Slot numbers (0, 1, 2) of custom questions that are required. */
    private List<String> customRequired = new ArrayList<>();

    public String getAssignmentKey() { return assignmentKey; }
    public void setAssignmentKey(String assignmentKey) { this.assignmentKey = assignmentKey; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public LocalDateTime getOpensAt() { return opensAt; }
    public void setOpensAt(LocalDateTime opensAt) { this.opensAt = opensAt; }
    public LocalDateTime getClosesAt() { return closesAt; }
    public void setClosesAt(LocalDateTime closesAt) { this.closesAt = closesAt; }
    public List<Long> getQuestionIds() { return questionIds; }
    public void setQuestionIds(List<Long> questionIds) { this.questionIds = questionIds; }
    public List<String> getCustomText() { return customText; }
    public void setCustomText(List<String> customText) { this.customText = customText; }
    public List<String> getCustomType() { return customType; }
    public void setCustomType(List<String> customType) { this.customType = customType; }
    public List<String> getCustomOptions() { return customOptions; }
    public void setCustomOptions(List<String> customOptions) { this.customOptions = customOptions; }
    public List<String> getCustomRequired() { return customRequired; }
    public void setCustomRequired(List<String> customRequired) { this.customRequired = customRequired; }
}
