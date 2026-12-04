package com.classvoice.service;

import com.classvoice.domain.FeedbackSession;
import com.classvoice.domain.QuestionBankItem;
import com.classvoice.domain.QuestionType;
import com.classvoice.domain.RoleName;
import com.classvoice.domain.SessionQuestion;
import com.classvoice.domain.SessionStatus;
import com.classvoice.domain.Student;
import com.classvoice.domain.TeacherAssignment;
import com.classvoice.domain.User;
import com.classvoice.domain.UserStatus;
import com.classvoice.repo.FeedbackParticipationRepository;
import com.classvoice.repo.FeedbackSessionRepository;
import com.classvoice.repo.FeedbackSubmissionRepository;
import com.classvoice.repo.QuestionBankRepository;
import com.classvoice.repo.SessionQuestionRepository;
import com.classvoice.repo.StudentRepository;
import com.classvoice.repo.TeacherAssignmentRepository;
import com.classvoice.repo.UserRepository;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FeedbackSessionService {

    public record CustomQuestion(String category, String text, QuestionType type, String options, boolean required) {

        public String getCategory() {
            return category;
        }

        public String getText() {
            return text;
        }

        public QuestionType getType() {
            return type;
        }

        public String getOptions() {
            return options;
        }

        public boolean getRequired() {
            return required;
        }
    }

    public record NewSession(String title, Long subjectId, Long sectionId, Instant opensAt, Instant closesAt,
                             List<Long> questionIds, List<CustomQuestion> custom) {

        public String getTitle() {
            return title;
        }

        public Long getSubjectId() {
            return subjectId;
        }

        public Long getSectionId() {
            return sectionId;
        }

        public Instant getOpensAt() {
            return opensAt;
        }

        public Instant getClosesAt() {
            return closesAt;
        }

        public List<Long> getQuestionIds() {
            return questionIds;
        }

        public List<CustomQuestion> getCustom() {
            return custom;
        }
    }

    public static final Duration MIN_DURATION = Duration.ofHours(24);
    public static final Duration MAX_DURATION = Duration.ofDays(30);
    public static final int MAX_CUSTOM = 10;
    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final FeedbackSessionRepository sessions;
    private final SessionQuestionRepository sessionQuestions;
    private final QuestionBankRepository bank;
    private final TeacherAssignmentRepository assignments;
    private final StudentRepository students;
    private final FeedbackSubmissionRepository submissions;
    private final FeedbackParticipationRepository participation;
    private final UserRepository users;
    private final NotificationService notifications;
    private final AuditService audit;
    private final AppTime time;
    private final EmailService email;

    public FeedbackSessionService(FeedbackSessionRepository sessions, SessionQuestionRepository sessionQuestions,
                                  QuestionBankRepository bank, TeacherAssignmentRepository assignments,
                                  StudentRepository students, FeedbackSubmissionRepository submissions,
                                  UserRepository users, NotificationService notifications, AuditService audit,
                                  AppTime time, EmailService email, FeedbackParticipationRepository participation) {
        this.sessions = sessions;
        this.sessionQuestions = sessionQuestions;
        this.bank = bank;
        this.assignments = assignments;
        this.students = students;
        this.submissions = submissions;
        this.users = users;
        this.notifications = notifications;
        this.audit = audit;
        this.time = time;
        this.email = email;
        this.participation = participation;
    }

    public SessionStatus status(FeedbackSession s) {
        return s.statusAt(time.now());
    }

    @Transactional(readOnly = true)
    public Optional<FeedbackSession> findByCode(String code) {
        return code == null ? Optional.empty() : sessions.findByCode(code.trim().toUpperCase(java.util.Locale.ROOT));
    }

    @Transactional(readOnly = true)
    public FeedbackSession get(Long id) {
        return sessions.findById(id).orElseThrow(() -> new NotFoundException("Session"));
    }

    @Transactional(readOnly = true)
    public List<FeedbackSession> all() {
        return sessions.findAllNewestFirst();
    }

    @Transactional(readOnly = true)
    public List<FeedbackSession> forTeacher(Long teacherId) {
        return sessions.findForTeacher(teacherId);
    }

    @Transactional(readOnly = true)
    public List<FeedbackSession> forSection(Long sectionId) {
        return sessions.findForSection(sectionId);
    }

    @Transactional(readOnly = true)
    public long submissionCount(Long sessionId) {
        return submissions.countBySessionId(sessionId);
    }

    @Transactional(readOnly = true)
    public List<SessionQuestion> questions(Long sessionId) {
        return sessionQuestions.findBySessionIdOrderByDisplayOrderAscIdAsc(sessionId);
    }

    @Transactional
    public FeedbackSession create(Long teacherId, NewSession d) {
        User teacher = teacherId == null ? null : users.findById(teacherId).orElse(null);
        if (teacher == null || !RoleName.TEACHER.equals(teacher.getRole().getName())
                || teacher.getStatus() != UserStatus.ACTIVE) {
            throw new FieldValidationException("session", "Only approved teachers can create sessions");
        }
        TeacherAssignment assignment = (d.subjectId() == null || d.sectionId() == null) ? null
                : assignments.findByTeacher_IdAndSubject_IdAndSection_Id(teacherId, d.subjectId(), d.sectionId())
                        .filter(TeacherAssignment::isActive).orElse(null);
        if (assignment == null) {
            throw new FieldValidationException("assignmentKey", "You are not assigned to teach this subject in this section");
        }
        if (!assignment.getSubject().isActive() || !assignment.getSection().isActive()
                || !assignment.getSection().getSemester().isActive()
                || !assignment.getSection().getDepartment().isActive()) {
            throw new FieldValidationException("assignmentKey", "This subject or section is no longer active");
        }
        String title = d.title() == null ? "" : d.title().trim();
        if (title.length() < 3 || title.length() > 150) {
            throw new FieldValidationException("title", "Title must be 3 to 150 characters");
        }
        Instant now = time.now();
        if (d.opensAt() == null || d.closesAt() == null) {
            throw new FieldValidationException("opensAt", "Choose the opening and closing date and time");
        }
        if (!d.closesAt().isAfter(now)) {
            throw new FieldValidationException("closesAt", "The closing time must be in the future");
        }
        Duration length = Duration.between(d.opensAt(), d.closesAt());
        if (length.compareTo(MIN_DURATION) < 0) {
            throw new FieldValidationException("closesAt", "A session must stay open for at least 24 hours");
        }
        if (length.compareTo(MAX_DURATION) > 0) {
            throw new FieldValidationException("closesAt", "A session can stay open for at most 30 days");
        }
        List<CustomQuestion> custom = d.custom() == null ? List.of() : d.custom();
        if (custom.size() > MAX_CUSTOM) {
            throw new FieldValidationException("custom", "At most " + MAX_CUSTOM + " custom questions");
        }

        // standard questions: every active mandatory question is always included
        Set<Long> chosen = new LinkedHashSet<>();
        for (QuestionBankItem q : bank.findAllByActiveTrueOrderByDisplayOrderAscIdAsc()) {
            if (q.isMandatory()) {
                chosen.add(q.getId());
            }
        }
        if (d.questionIds() != null) {
            chosen.addAll(d.questionIds());
        }
        List<QuestionBankItem> picked = new ArrayList<>();
        for (QuestionBankItem q : bank.findAllByActiveTrueOrderByDisplayOrderAscIdAsc()) {
            if (chosen.contains(q.getId())) {
                picked.add(q);
            }
        }

        List<CustomQuestion> cleanedCustom = new ArrayList<>();
        for (CustomQuestion c : custom) {
            if (c.text() == null || c.text().isBlank()) {
                continue;
            }
            QuestionRules.checkText(c.text());
            String options = QuestionRules.normalizeOptions(c.type(), c.options());
            String cat = c.category() == null || c.category().isBlank() ? "Custom" : c.category().trim();
            cleanedCustom.add(new CustomQuestion(cat.length() > 60 ? cat.substring(0, 60) : cat,
                    c.text().trim(), c.type(), options, c.required()));
        }

        int eligible = (int) students.countActiveInSection(assignment.getSection().getId());
        FeedbackSession session = sessions.save(new FeedbackSession(uniqueCode(), title, teacher,
                assignment.getSubject(), assignment.getSection(), d.opensAt(), d.closesAt(), eligible));

        int order = 10;
        for (QuestionBankItem q : picked) {
            sessionQuestions.save(new SessionQuestion(session.getId(), q.getCategory(), q.getQuestionText(),
                    q.getQtype(), q.getOptions(), q.isRequired(), order, false));
            order += 10;
        }
        for (CustomQuestion c : cleanedCustom) {
            sessionQuestions.save(new SessionQuestion(session.getId(), c.category(), c.text(), c.type(),
                    c.options(), c.required(), order, true));
            order += 10;
        }
        sessionQuestions.save(new SessionQuestion(session.getId(), "Additional feedback",
                "Any additional feedback or suggestions? (optional)", QuestionType.TEXT, null, false, order, false));

        audit.log(teacherId, "SESSION_CREATED", "SESSION", String.valueOf(session.getId()), "code=" + session.getCode());
        if (!d.opensAt().isAfter(now)) {
            notifyOpen(session);
        }
        return session;
    }

    /** Teacher closes early (only after the 24 h minimum) or admin overrides. Always audited. */
    @Transactional
    public void close(Long actorUserId, boolean admin, Long sessionId) {
        FeedbackSession s = get(sessionId);
        if (!admin && !s.getTeacher().getId().equals(actorUserId)) {
            throw new NotFoundException("Session");
        }
        if (status(s) != SessionStatus.ACTIVE) {
            throw new FieldValidationException("session", "Only an active session can be closed");
        }
        Instant now = time.now();
        if (!admin && Duration.between(s.getOpensAt(), now).compareTo(MIN_DURATION) < 0) {
            throw new FieldValidationException("session",
                    "A session can be closed early only after it has been open for 24 hours");
        }
        s.close(now);
        audit.log(actorUserId, admin ? "SESSION_CLOSED_BY_ADMIN" : "SESSION_CLOSED_EARLY", "SESSION",
                String.valueOf(sessionId), "code=" + s.getCode());
    }

    @Transactional
    public void cancel(Long adminId, Long sessionId, String reason) {
        FeedbackSession s = get(sessionId);
        String r = reason == null ? "" : reason.trim();
        if (r.length() < 5 || r.length() > 300) {
            throw new FieldValidationException("reason", "Give a reason of 5 to 300 characters");
        }
        SessionStatus st = status(s);
        if (st == SessionStatus.ENDED || st == SessionStatus.CANCELLED) {
            throw new FieldValidationException("session", "This session has already ended or been cancelled");
        }
        s.cancel(time.now());
        audit.log(adminId, "SESSION_CANCELLED", "SESSION", String.valueOf(sessionId), "reason=" + r);
    }

    /** Sends the in-app "session is open" notification to every active student of the section, once. */
    @Transactional
    public void notifyOpen(FeedbackSession session) {
        FeedbackSession s = sessions.findById(session.getId()).orElse(session);
        if (s.getNotifiedAt() != null) {
            return;
        }
        List<Student> eligible = students.findActiveInSection(s.getSection().getId());
        if (status(s) == SessionStatus.ACTIVE) {
            String message = s.getSubject().getName() + " · section " + s.getSection().getName()
                    + " · closes " + time.format(s.getClosesAt());
            for (Student st : eligible) {
                notifications.notify(st.getUser().getId(), "Feedback open: " + s.getTitle(), message,
                        "/s/" + s.getCode());
                email.send(st.getEmail(), "Feedback is open: " + s.getTitle(),
                        "Hello " + st.getFullName() + ",\n\nA feedback session is open for " + s.getSubject().getName()
                                + ". It closes " + time.format(s.getClosesAt()) + ".\n\n"
                                + email.sessionReference(s.getCode()) + "\n\nClassVoice");
            }
        }
        s.markNotified(time.now(), eligible.size());
    }

    /** Changes title and times of a session that has not opened yet. Teacher (own session) or admin. */
    @Transactional
    public void update(Long actorUserId, boolean admin, Long sessionId, String title, Instant opensAt, Instant closesAt) {
        FeedbackSession s = get(sessionId);
        if (!admin && !s.getTeacher().getId().equals(actorUserId)) {
            throw new NotFoundException("Session");
        }
        if (status(s) != SessionStatus.NOT_STARTED) {
            throw new FieldValidationException("session", "A session can be edited only before it opens");
        }
        String t = title == null ? "" : title.trim();
        if (t.length() < 3 || t.length() > 150) {
            throw new FieldValidationException("title", "Title must be 3 to 150 characters");
        }
        checkWindow(opensAt, closesAt);
        s.reschedule(t, opensAt, closesAt);
        audit.log(actorUserId, "SESSION_EDITED", "SESSION", String.valueOf(sessionId), "code=" + s.getCode());
    }

    /** Admin override: moves the closing time later. Only for sessions that have not ended. */
    @Transactional
    public void extend(Long adminId, Long sessionId, Instant newClosesAt) {
        FeedbackSession s = get(sessionId);
        SessionStatus st = status(s);
        if (st != SessionStatus.ACTIVE && st != SessionStatus.NOT_STARTED) {
            throw new FieldValidationException("session", "Only a session that has not ended can be extended");
        }
        if (newClosesAt == null || !newClosesAt.isAfter(s.getClosesAt())) {
            throw new FieldValidationException("closesAt", "The new closing time must be later than the current one");
        }
        if (Duration.between(s.getOpensAt(), newClosesAt).compareTo(MAX_DURATION) > 0) {
            throw new FieldValidationException("closesAt", "A session can stay open for at most 30 days in total");
        }
        Instant old = s.getClosesAt();
        s.extendTo(newClosesAt);
        audit.log(adminId, "SESSION_EXTENDED", "SESSION", String.valueOf(sessionId),
                "from=" + old + ";to=" + newClosesAt);
    }

    /** "Closing soon" reminder for students who have not submitted yet. Sent once per closing time. */
    @Transactional
    public void sendClosingReminder(FeedbackSession session) {
        FeedbackSession s = sessions.findById(session.getId()).orElse(session);
        if (s.getReminderNotifiedAt() != null || status(s) != SessionStatus.ACTIVE) {
            return;
        }
        String message = s.getSubject().getName() + " · closes " + time.format(s.getClosesAt());
        for (Student st : students.findActiveInSection(s.getSection().getId())) {
            if (participation.existsBySessionIdAndStudentId(s.getId(), st.getId())) {
                continue;
            }
            notifications.notify(st.getUser().getId(), "Closing soon: " + s.getTitle(), message, "/s/" + s.getCode());
            email.send(st.getEmail(), "Closing soon: " + s.getTitle(),
                    "Hello " + st.getFullName() + ",\n\nThe feedback session for " + s.getSubject().getName()
                            + " closes " + time.format(s.getClosesAt()) + " and we have not received your response yet.\n\n"
                            + email.sessionReference(s.getCode()) + "\n\nClassVoice");
        }
        s.markReminded(time.now());
    }

    private void checkWindow(Instant opensAt, Instant closesAt) {
        if (opensAt == null || closesAt == null) {
            throw new FieldValidationException("opensAt", "Choose the opening and closing date and time");
        }
        if (!closesAt.isAfter(time.now())) {
            throw new FieldValidationException("closesAt", "The closing time must be in the future");
        }
        Duration length = Duration.between(opensAt, closesAt);
        if (length.compareTo(MIN_DURATION) < 0) {
            throw new FieldValidationException("closesAt", "A session must stay open for at least 24 hours");
        }
        if (length.compareTo(MAX_DURATION) > 0) {
            throw new FieldValidationException("closesAt", "A session can stay open for at most 30 days");
        }
    }

    private String uniqueCode() {
        for (int attempt = 0; attempt < 20; attempt++) {
            StringBuilder sb = new StringBuilder(10);
            for (int i = 0; i < 10; i++) {
                sb.append(CODE_ALPHABET.charAt(RANDOM.nextInt(CODE_ALPHABET.length())));
            }
            if (!sessions.existsByCode(sb.toString())) {
                return sb.toString();
            }
        }
        throw new IllegalStateException("Could not generate a unique session code");
    }
}
