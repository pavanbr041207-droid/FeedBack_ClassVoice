package com.classvoice.service;

import com.classvoice.domain.FeedbackAnswer;
import com.classvoice.domain.FeedbackParticipation;
import com.classvoice.domain.FeedbackSession;
import com.classvoice.domain.FeedbackSubmission;
import com.classvoice.domain.IdentityMapping;
import com.classvoice.domain.QuestionType;
import com.classvoice.domain.SessionQuestion;
import com.classvoice.domain.SessionStatus;
import com.classvoice.domain.Student;
import com.classvoice.repo.FeedbackAnswerRepository;
import com.classvoice.repo.FeedbackParticipationRepository;
import com.classvoice.repo.FeedbackSubmissionRepository;
import com.classvoice.repo.IdentityMappingRepository;
import com.classvoice.repo.SessionQuestionRepository;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Feedback submission. Answers are stored without the student's identity; the identity mapping and the
 * "has this student submitted" record live in separate tables. The student/session unique constraint makes
 * the submission final and idempotent.
 */
@Service
public class SubmissionService {

    public enum Access {
        OK, NOT_STARTED, ENDED, CANCELLED, NOT_ELIGIBLE, ALREADY_SUBMITTED
    }

    public record AnswerValue(Integer rating, String choice, String text) {

        public Integer getRating() {
            return rating;
        }

        public String getChoice() {
            return choice;
        }

        public String getText() {
            return text;
        }
    }

    public record Validation(Map<Long, AnswerValue> answers, Map<Long, String> errors) {
        public boolean valid() {
            return errors.isEmpty();
        }
    
        public Map<Long, AnswerValue> getAnswers() {
            return answers;
        }

        public Map<Long, String> getErrors() {
            return errors;
        }
}

    public static class AlreadySubmittedException extends RuntimeException {
        public AlreadySubmittedException() {
            super("Already submitted");
        }
    }

    public static class NotOpenException extends RuntimeException {
        private final Access access;

        public NotOpenException(Access access) {
            super("Session not open: " + access);
            this.access = access;
        }

        public Access getAccess() {
            return access;
        }
    }

    public static class InvalidAnswersException extends RuntimeException {
        private final Map<Long, String> errors;

        public InvalidAnswersException(Map<Long, String> errors) {
            super("Invalid answers");
            this.errors = errors;
        }

        public Map<Long, String> getErrors() {
            return errors;
        }
    }

    private final FeedbackSessionService sessions;
    private final SessionQuestionRepository questions;
    private final FeedbackParticipationRepository participation;
    private final FeedbackSubmissionRepository submissions;
    private final FeedbackAnswerRepository answers;
    private final IdentityMappingRepository mappings;

    public SubmissionService(FeedbackSessionService sessions, SessionQuestionRepository questions,
                             FeedbackParticipationRepository participation, FeedbackSubmissionRepository submissions,
                             FeedbackAnswerRepository answers, IdentityMappingRepository mappings) {
        this.sessions = sessions;
        this.questions = questions;
        this.participation = participation;
        this.submissions = submissions;
        this.answers = answers;
        this.mappings = mappings;
    }

    @Transactional(readOnly = true)
    public Access access(FeedbackSession session, Student student) {
        SessionStatus status = sessions.status(session);
        switch (status) {
            case CANCELLED:
                return Access.CANCELLED;
            case ENDED:
                return Access.ENDED;
            case NOT_STARTED:
                return Access.NOT_STARTED;
            default:
                break;
        }
        if (student == null || !student.isActive()
                || !student.getSection().getId().equals(session.getSection().getId())) {
            return Access.NOT_ELIGIBLE;
        }
        if (participation.existsBySessionIdAndStudentId(session.getId(), student.getId())) {
            return Access.ALREADY_SUBMITTED;
        }
        return Access.OK;
    }

    public Validation validate(List<SessionQuestion> qs, Map<Long, String> raw) {
        Map<Long, AnswerValue> ok = new LinkedHashMap<>();
        Map<Long, String> errors = new LinkedHashMap<>();
        for (SessionQuestion q : qs) {
            String value = raw.get(q.getId());
            String v = value == null ? "" : value.trim();
            if (v.isEmpty()) {
                if (q.isRequired()) {
                    errors.put(q.getId(), q.getQtype() == QuestionType.TEXT
                            ? "Please write an answer" : "This question is required");
                }
                continue;
            }
            switch (q.getQtype()) {
                case RATING:
                    try {
                        int n = Integer.parseInt(v);
                        if (n < 1 || n > 5) {
                            errors.put(q.getId(), "Choose a rating from 1 to 5");
                        } else {
                            ok.put(q.getId(), new AnswerValue(n, null, null));
                        }
                    } catch (NumberFormatException e) {
                        errors.put(q.getId(), "Choose a rating from 1 to 5");
                    }
                    break;
                case MCQ:
                case YES_NO:
                    if (q.getChoices().contains(v)) {
                        ok.put(q.getId(), new AnswerValue(null, v, null));
                    } else {
                        errors.put(q.getId(), "Choose one of the options");
                    }
                    break;
                default:
                    if (v.length() > 2000) {
                        errors.put(q.getId(), "Please keep this under 2000 characters");
                    } else {
                        ok.put(q.getId(), new AnswerValue(null, null, v));
                    }
                    break;
            }
        }
        return new Validation(ok, errors);
    }

    /** Validates again on the server, then stores the submission. Throws instead of returning a status. */
    @Transactional(rollbackFor = RuntimeException.class)
    public void submit(String code, Student student, Map<Long, String> raw) {
        FeedbackSession session = sessions.findByCode(code).orElseThrow(() -> new NotFoundException("Session"));
        Access access = access(session, student);
        if (access == Access.ALREADY_SUBMITTED) {
            throw new AlreadySubmittedException();
        }
        if (access != Access.OK) {
            throw new NotOpenException(access);
        }
        Validation validation = validate(sessions.questions(session.getId()), raw);
        if (!validation.valid()) {
            throw new InvalidAnswersException(validation.errors());
        }
        try {
            participation.saveAndFlush(new FeedbackParticipation(session.getId(), student.getId()));
        } catch (DataIntegrityViolationException e) {
            throw new AlreadySubmittedException();
        }
        FeedbackSubmission submission = submissions.save(new FeedbackSubmission(session.getId()));
        for (Map.Entry<Long, AnswerValue> e : validation.answers().entrySet()) {
            AnswerValue a = e.getValue();
            answers.save(new FeedbackAnswer(submission.getId(), e.getKey(), a.rating(), a.choice(), a.text()));
        }
        mappings.save(new IdentityMapping(submission.getId(), student.getId()));
    }

    @Transactional(readOnly = true)
    public List<FeedbackParticipation> historyOf(Student student) {
        return participation.findByStudentIdOrderBySubmittedAtDesc(student.getId());
    }
}
