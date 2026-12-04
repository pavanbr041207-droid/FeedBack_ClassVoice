package com.classvoice.web;

import com.classvoice.domain.QuestionBankItem;
import com.classvoice.domain.QuestionType;

public class QuestionForm {

    private String category;
    private String questionText;
    private QuestionType qtype = QuestionType.RATING;
    private String options;
    private boolean required = true;
    private boolean mandatory;
    private Integer displayOrder = 100;

    public QuestionForm() {
    }

    public QuestionForm(QuestionBankItem q) {
        this.category = q.getCategory();
        this.questionText = q.getQuestionText();
        this.qtype = q.getQtype();
        this.options = q.getOptions() == null ? "" : q.getOptions().replace("|", "\n");
        this.required = q.isRequired();
        this.mandatory = q.isMandatory();
        this.displayOrder = q.getDisplayOrder();
    }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getQuestionText() { return questionText; }
    public void setQuestionText(String questionText) { this.questionText = questionText; }
    public QuestionType getQtype() { return qtype; }
    public void setQtype(QuestionType qtype) { this.qtype = qtype; }
    public String getOptions() { return options; }
    public void setOptions(String options) { this.options = options; }
    public boolean isRequired() { return required; }
    public void setRequired(boolean required) { this.required = required; }
    public boolean isMandatory() { return mandatory; }
    public void setMandatory(boolean mandatory) { this.mandatory = mandatory; }
    public Integer getDisplayOrder() { return displayOrder; }
    public void setDisplayOrder(Integer displayOrder) { this.displayOrder = displayOrder; }
}
