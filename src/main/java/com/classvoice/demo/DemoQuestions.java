package com.classvoice.demo;

import com.classvoice.domain.QuestionType;
import java.util.List;
import java.util.Optional;

/** The fixed demo question set (the same wording as the default question bank). */
public final class DemoQuestions {

    public static final List<DemoQuestion> ALL = List.of(
            new DemoQuestion(1, "Teaching quality", "The teacher explains concepts clearly.",
                    QuestionType.RATING, null, true),
            new DemoQuestion(2, "Subject knowledge", "The teacher shows strong knowledge of the subject.",
                    QuestionType.RATING, null, true),
            new DemoQuestion(3, "Punctuality", "The teacher starts and ends classes on time.",
                    QuestionType.RATING, null, true),
            new DemoQuestion(4, "Student interaction", "The teacher encourages questions and discussion.",
                    QuestionType.RATING, null, false),
            new DemoQuestion(5, "Teaching quality", "How would you describe the pace of teaching?",
                    QuestionType.MCQ, "Too slow|About right|Too fast", false),
            new DemoQuestion(6, "Overall experience", "Overall, I am satisfied with this course.",
                    QuestionType.RATING, null, true),
            new DemoQuestion(7, "Overall experience", "Would you recommend this class to other students?",
                    QuestionType.YES_NO, null, false),
            new DemoQuestion(8, "Overall experience", "What does the teacher do best?",
                    QuestionType.TEXT, null, false));

    public static final int MAX_TEXT = 500;

    private DemoQuestions() {
    }

    public static Optional<DemoQuestion> byNo(int no) {
        return ALL.stream().filter(q -> q.no() == no).findFirst();
    }
}
