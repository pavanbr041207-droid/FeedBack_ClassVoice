package com.classvoice.demo;

import com.classvoice.domain.QuestionType;
import java.util.Arrays;
import java.util.List;

/** One question of the fixed demo question set. The number is also the form field suffix (q_1, q_2, ...). */
public record DemoQuestion(int no, String category, String questionText, QuestionType qtype, String options,
                           boolean required) {

    public int getId() {
        return no;
    }

    public int getNo() {
        return no;
    }

    public String getCategory() {
        return category;
    }

    public String getQuestionText() {
        return questionText;
    }

    public QuestionType getQtype() {
        return qtype;
    }

    public String getOptions() {
        return options;
    }

    public boolean isRequired() {
        return required;
    }

    public List<String> getChoices() {
        if (qtype == QuestionType.YES_NO) {
            return List.of("Yes", "No");
        }
        if (qtype == QuestionType.MCQ && options != null && !options.isBlank()) {
            return Arrays.stream(options.split("\\|")).map(String::trim).filter(o -> !o.isEmpty()).toList();
        }
        return List.of();
    }
}
