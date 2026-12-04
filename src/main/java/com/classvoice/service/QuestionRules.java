package com.classvoice.service;

import com.classvoice.domain.QuestionType;
import java.util.ArrayList;
import java.util.List;

/** Shared validation for question-bank questions and teacher custom questions. */
public final class QuestionRules {

    private QuestionRules() {
    }

    /** Raw options come one per line or separated by '|'. Returns the normalised "a|b|c" string, or null for non-MCQ. */
    public static String normalizeOptions(QuestionType type, String raw) {
        if (type != QuestionType.MCQ) {
            return null;
        }
        List<String> opts = new ArrayList<>();
        if (raw != null) {
            for (String part : raw.split("[\\r\\n|]+")) {
                String o = part.trim();
                if (!o.isEmpty()) {
                    opts.add(o);
                }
            }
        }
        if (opts.size() < 2 || opts.size() > 8) {
            throw new FieldValidationException("options", "Give between 2 and 8 answer options, one per line");
        }
        for (String o : opts) {
            if (o.length() > 60) {
                throw new FieldValidationException("options", "Each option must be 60 characters or fewer");
            }
        }
        long distinct = opts.stream().map(String::toLowerCase).distinct().count();
        if (distinct != opts.size()) {
            throw new FieldValidationException("options", "Options must be different from each other");
        }
        return String.join("|", opts);
    }

    public static void checkText(String text) {
        String t = text == null ? "" : text.trim();
        if (t.length() < 5 || t.length() > 300) {
            throw new FieldValidationException("questionText", "Question text must be 5 to 300 characters");
        }
    }
}
