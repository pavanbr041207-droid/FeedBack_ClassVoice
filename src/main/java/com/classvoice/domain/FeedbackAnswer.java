package com.classvoice.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "feedback_answers")
public class FeedbackAnswer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "submission_id", nullable = false)
    private Long submissionId;

    @Column(name = "session_question_id", nullable = false)
    private Long sessionQuestionId;

    @Column(name = "rating_value")
    private Integer ratingValue;

    @Column(name = "choice_value", length = 200)
    private String choiceValue;

    @Column(name = "text_value", length = 2000)
    private String textValue;

    protected FeedbackAnswer() {
    }

    public FeedbackAnswer(Long submissionId, Long sessionQuestionId, Integer ratingValue,
                          String choiceValue, String textValue) {
        this.submissionId = submissionId;
        this.sessionQuestionId = sessionQuestionId;
        this.ratingValue = ratingValue;
        this.choiceValue = choiceValue;
        this.textValue = textValue;
    }

    public Long getSubmissionId() { return submissionId; }
    public Long getSessionQuestionId() { return sessionQuestionId; }
    public Integer getRatingValue() { return ratingValue; }
    public String getChoiceValue() { return choiceValue; }
    public String getTextValue() { return textValue; }
}
