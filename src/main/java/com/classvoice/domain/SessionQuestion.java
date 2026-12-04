package com.classvoice.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "session_questions")
public class SessionQuestion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "session_id", nullable = false)
    private Long sessionId;

    @Column(nullable = false, length = 60)
    private String category;

    @Column(name = "question_text", nullable = false, length = 300)
    private String questionText;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private QuestionType qtype;

    @Column(length = 500)
    private String options;

    @Column(nullable = false)
    private boolean required;

    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    @Column(nullable = false)
    private boolean custom;

    protected SessionQuestion() {
    }

    public SessionQuestion(Long sessionId, String category, String questionText, QuestionType qtype,
                           String options, boolean required, int displayOrder, boolean custom) {
        this.sessionId = sessionId;
        this.category = category;
        this.questionText = questionText;
        this.qtype = qtype;
        this.options = options;
        this.required = required;
        this.displayOrder = displayOrder;
        this.custom = custom;
    }

    public Long getId() { return id; }
    public Long getSessionId() { return sessionId; }
    public String getCategory() { return category; }
    public String getQuestionText() { return questionText; }
    public QuestionType getQtype() { return qtype; }
    public String getOptions() { return options; }
    public boolean isRequired() { return required; }
    public int getDisplayOrder() { return displayOrder; }
    public boolean isCustom() { return custom; }

    public java.util.List<String> getChoices() {
        if (qtype == QuestionType.YES_NO) {
            return java.util.List.of("Yes", "No");
        }
        if (qtype == QuestionType.MCQ && options != null && !options.isBlank()) {
            return java.util.Arrays.stream(options.split("\\|")).map(String::trim).filter(o -> !o.isEmpty()).toList();
        }
        return java.util.List.of();
    }
}
