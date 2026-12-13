package com.classvoice.demo;

/**
 * One line of the review page. field and value are set only for answered questions: the review page sends the
 * answers back in hidden fields, so the demo needs no server-side session to remember them.
 */
public record DemoReviewLine(String question, String answer, String field, String value) {

    public String getQuestion() {
        return question;
    }

    public String getAnswer() {
        return answer;
    }

    public String getField() {
        return field;
    }

    public String getValue() {
        return value;
    }
}
