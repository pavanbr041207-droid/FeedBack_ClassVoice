package com.classvoice.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "question_bank")
public class QuestionBankItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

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

    @Column(nullable = false)
    private boolean mandatory;

    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    @Column(nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected QuestionBankItem() {
    }

    public QuestionBankItem(String category, String questionText, QuestionType qtype, String options,
                            boolean required, boolean mandatory, int displayOrder) {
        this.category = category;
        this.questionText = questionText;
        this.qtype = qtype;
        this.options = options;
        this.required = required;
        this.mandatory = mandatory;
        this.displayOrder = displayOrder;
        this.active = true;
        this.createdAt = Instant.now();
        this.updatedAt = this.createdAt;
    }

    public void update(String category, String questionText, QuestionType qtype, String options,
                       boolean required, boolean mandatory, int displayOrder) {
        this.category = category;
        this.questionText = questionText;
        this.qtype = qtype;
        this.options = options;
        this.required = required;
        this.mandatory = mandatory;
        this.displayOrder = displayOrder;
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public String getCategory() { return category; }
    public String getQuestionText() { return questionText; }
    public QuestionType getQtype() { return qtype; }
    public String getOptions() { return options; }
    public boolean isRequired() { return required; }
    public boolean isMandatory() { return mandatory; }
    public int getDisplayOrder() { return displayOrder; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; this.updatedAt = Instant.now(); }
}
