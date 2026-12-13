package com.classvoice.demo;

import com.classvoice.service.AppTime;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The public demo site (S-15). Everything here uses the three demo_* tables only: no real user, student, teacher
 * or feedback data is read or written. Exists only when classvoice.demo-site.enabled=true.
 */
@Service
@ConditionalOnProperty(name = "classvoice.demo-site.enabled", havingValue = "true")
public class DemoSiteService {

    public static final int MAX_TITLE = 60;

    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int CODE_LENGTH = 7;
    private static final Pattern CODE_FORMAT = Pattern.compile("^[A-Z0-9]{1,12}$");
    private static final Pattern TOKEN_FORMAT = Pattern.compile("^[A-Za-z0-9_-]{20,64}$");
    private static final SecureRandom RANDOM = new SecureRandom();

    private static final int TEACHER_CODE_LENGTH = 10;
    private static final Pattern TEACHER_CODE_FORMAT = Pattern.compile("^[A-Z0-9]{" + TEACHER_CODE_LENGTH + "}$");
    private static final String SESSION_COLUMNS =
            "code, report_token, title, subject_name, section_name, created_at, closes_at, teacher_code";

    private static final RowMapper<DemoSession> SESSION_MAPPER = (rs, n) -> {
        Timestamp closes = rs.getTimestamp("closes_at");
        return new DemoSession(rs.getString("code"), rs.getString("report_token"), rs.getString("title"),
                rs.getString("subject_name"), rs.getString("section_name"), rs.getTimestamp("created_at").toInstant(),
                closes == null ? null : closes.toInstant(), rs.getString("teacher_code"));
    };

    /** The demo is full (too many demo sessions). Shown to the visitor as a friendly message. */
    public static class DemoFullException extends RuntimeException {
        public DemoFullException() {
            super("The demo is full right now");
        }
    }

    /** A visitor mistake in the create form. The message is safe to show. */
    public static class InvalidInputException extends RuntimeException {
        public InvalidInputException(String message) {
            super(message);
        }
    }

    public enum SubmitResult {
        OK, NOT_FOUND, FULL, CLOSED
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

    public record Validation(Map<Integer, AnswerValue> answers, Map<Integer, String> errors) {

        public boolean valid() {
            return errors.isEmpty();
        }

        public Map<Integer, AnswerValue> getAnswers() {
            return answers;
        }

        public Map<Integer, String> getErrors() {
            return errors;
        }
    }

    /** One stored answer, read back for the report. */
    public record AnswerRow(int questionNo, Integer rating, String choice, String text) {
    }

    /** One line of the admin activity table. */
    public record Row(String title, String code, String subjectName, String sectionName, Instant createdAt,
                      int feedbackCount, String reportToken) {

        public String getTitle() {
            return title;
        }

        public String getCode() {
            return code;
        }

        public String getSubjectName() {
            return subjectName;
        }

        public String getSectionName() {
            return sectionName;
        }

        public Instant getCreatedAt() {
            return createdAt;
        }

        public int getFeedbackCount() {
            return feedbackCount;
        }

        public String getReportToken() {
            return reportToken;
        }

        public String getReportPath() {
            return "/demo/report/" + reportToken;
        }

        public String getFeedbackPath() {
            return "/demo/feedback/" + code;
        }
    }

    private final JdbcTemplate jdbc;
    private final AppTime time;
    private final int maxSessions;
    private final int maxFeedbackPerSession;
    private final int retentionDays;

    public DemoSiteService(JdbcTemplate jdbc, AppTime time,
                           @Value("${classvoice.demo-site.max-sessions:200}") int maxSessions,
                           @Value("${classvoice.demo-site.max-feedback-per-session:50}") int maxFeedbackPerSession,
                           @Value("${classvoice.demo-site.retention-days:7}") int retentionDays) {
        this.jdbc = jdbc;
        this.time = time;
        this.maxSessions = maxSessions;
        this.maxFeedbackPerSession = maxFeedbackPerSession;
        this.retentionDays = retentionDays;
    }

    public int getMaxSessions() {
        return maxSessions;
    }

    public int getMaxFeedbackPerSession() {
        return maxFeedbackPerSession;
    }

    public int getRetentionDays() {
        return retentionDays;
    }

    // ---------- sessions ----------

    /** Creates a session that stays open for the default time (10 minutes). */
    public DemoSession createSession(String title, String subjectId, String sectionId) {
        return createSession(title, subjectId, sectionId, DemoCatalog.DEFAULT_DURATION_MINUTES);
    }

    /** No transaction on purpose: a clash on a unique code must not abort a whole PostgreSQL transaction. */
    public DemoSession createSession(String title, String subjectId, String sectionId, int openMinutes) {
        DemoCatalog.Option subject = DemoCatalog.subject(subjectId)
                .orElseThrow(() -> new InvalidInputException("Please choose a subject."));
        DemoCatalog.Option section = DemoCatalog.section(sectionId)
                .orElseThrow(() -> new InvalidInputException("Please choose a class."));
        if (DemoCatalog.durationMinutes(String.valueOf(openMinutes)).isEmpty()) {
            throw new InvalidInputException("Please choose how long the session stays open.");
        }
        String clean = title == null ? "" : title.replaceAll("\\p{Cntrl}", " ").trim().replaceAll("\\s+", " ");
        if (clean.length() > MAX_TITLE) {
            throw new InvalidInputException("Please keep the title under " + MAX_TITLE + " characters.");
        }
        if (clean.isEmpty()) {
            clean = subject.name() + " feedback";
        }
        if (countSessions() >= maxSessions) {
            throw new DemoFullException();
        }
        Instant now = time.now();
        Instant closes = now.plus(Duration.ofMinutes(openMinutes));
        for (int attempt = 0; attempt < 5; attempt++) {
            String code = randomCode(CODE_LENGTH);
            String token = randomToken();
            String teacherCode = randomCode(TEACHER_CODE_LENGTH);
            try {
                jdbc.update("insert into demo_sessions (code, report_token, title, subject_name, section_name, "
                        + "created_at, closes_at, teacher_code) values (?, ?, ?, ?, ?, ?, ?, ?)", code, token, clean,
                        subject.name(), section.name(), Timestamp.from(now), Timestamp.from(closes), teacherCode);
                return new DemoSession(code, token, clean, subject.name(), section.name(), now, closes, teacherCode);
            } catch (DuplicateKeyException e) {
                // an astronomically unlikely clash: try new random values
            }
        }
        throw new IllegalStateException("Could not create a demo session");
    }

    @Transactional(readOnly = true)
    public Optional<DemoSession> findByCode(String code) {
        String c = code == null ? "" : code.trim().toUpperCase(java.util.Locale.ROOT);
        if (!CODE_FORMAT.matcher(c).matches()) {
            return Optional.empty();
        }
        return jdbc.query("select " + SESSION_COLUMNS + " from demo_sessions where code = ?", SESSION_MAPPER, c)
                .stream().findFirst();
    }

    @Transactional(readOnly = true)
    public Optional<DemoSession> findByToken(String token) {
        if (token == null || !TOKEN_FORMAT.matcher(token).matches()) {
            return Optional.empty();
        }
        return jdbc.query("select " + SESSION_COLUMNS + " from demo_sessions where report_token = ?", SESSION_MAPPER,
                token).stream().findFirst();
    }

    /** The teacher code may be typed with spaces, hyphens or small letters (ABCDE-FGHJK). */
    @Transactional(readOnly = true)
    public Optional<DemoSession> findByTeacherCode(String teacherCode) {
        String c = normaliseTeacherCode(teacherCode);
        if (!TEACHER_CODE_FORMAT.matcher(c).matches()) {
            return Optional.empty();
        }
        return jdbc.query("select " + SESSION_COLUMNS + " from demo_sessions where teacher_code = ?", SESSION_MAPPER,
                c).stream().findFirst();
    }

    public static String normaliseTeacherCode(String text) {
        return text == null ? "" : text.replaceAll("[\\s-]", "").toUpperCase(java.util.Locale.ROOT);
    }

    /** True while the session still takes feedback. A session without a closing time (older rows) stays open. */
    public boolean isOpen(DemoSession session) {
        return session.closesAt() == null || time.now().isBefore(session.closesAt());
    }

    /** Closes the session now. Does nothing if it is already closed. */
    @Transactional
    public void endNow(DemoSession session) {
        Instant now = time.now();
        jdbc.update("update demo_sessions set closes_at = ? where code = ? and (closes_at is null or closes_at > ?)",
                Timestamp.from(now), session.code(), Timestamp.from(now));
    }

    /** Until when the demo data of a session is kept (then the daily clean-up deletes it). */
    public Instant keptUntil(DemoSession session) {
        return session.createdAt().plus(Duration.ofDays(retentionDays));
    }

    @Transactional(readOnly = true)
    public int countSessions() {
        Integer n = jdbc.queryForObject("select count(*) from demo_sessions", Integer.class);
        return n == null ? 0 : n;
    }

    @Transactional(readOnly = true)
    public int countSubmissions() {
        Integer n = jdbc.queryForObject("select count(*) from demo_submissions", Integer.class);
        return n == null ? 0 : n;
    }

    @Transactional(readOnly = true)
    public int countSubmissions(String sessionCode) {
        Integer n = jdbc.queryForObject("select count(*) from demo_submissions where session_code = ?", Integer.class,
                sessionCode);
        return n == null ? 0 : n;
    }

    @Transactional(readOnly = true)
    public List<Row> rows() {
        return jdbc.query("select s.code, s.report_token, s.title, s.subject_name, s.section_name, s.created_at, "
                + "count(b.id) as n from demo_sessions s left join demo_submissions b on b.session_code = s.code "
                + "group by s.code, s.report_token, s.title, s.subject_name, s.section_name, s.created_at "
                + "order by s.created_at desc limit 500",
                (rs, i) -> new Row(rs.getString("title"), rs.getString("code"), rs.getString("subject_name"),
                        rs.getString("section_name"), rs.getTimestamp("created_at").toInstant(), rs.getInt("n"),
                        rs.getString("report_token")));
    }

    // ---------- feedback ----------

    public Validation validate(Map<Integer, String> raw) {
        Map<Integer, AnswerValue> ok = new LinkedHashMap<>();
        Map<Integer, String> errors = new LinkedHashMap<>();
        for (DemoQuestion q : DemoQuestions.ALL) {
            String value = raw.get(q.no());
            String v = value == null ? "" : value.trim();
            if (v.isEmpty()) {
                if (q.required()) {
                    errors.put(q.no(), "This question is required");
                }
                continue;
            }
            switch (q.qtype()) {
                case RATING:
                    try {
                        int n = Integer.parseInt(v);
                        if (n < 1 || n > 5) {
                            errors.put(q.no(), "Choose a rating from 1 to 5");
                        } else {
                            ok.put(q.no(), new AnswerValue(n, null, null));
                        }
                    } catch (NumberFormatException e) {
                        errors.put(q.no(), "Choose a rating from 1 to 5");
                    }
                    break;
                case MCQ:
                case YES_NO:
                    if (q.getChoices().contains(v)) {
                        ok.put(q.no(), new AnswerValue(null, v, null));
                    } else {
                        errors.put(q.no(), "Choose one of the options");
                    }
                    break;
                default:
                    if (v.length() > DemoQuestions.MAX_TEXT) {
                        errors.put(q.no(), "Please keep this under " + DemoQuestions.MAX_TEXT + " characters");
                    } else {
                        ok.put(q.no(), new AnswerValue(null, null, v));
                    }
                    break;
            }
        }
        return new Validation(ok, errors);
    }

    /** Stores one anonymous submission. The caller has already validated the answers. */
    @Transactional
    public SubmitResult submit(String code, Map<Integer, AnswerValue> answers) {
        Optional<DemoSession> found = findByCode(code);
        if (found.isEmpty()) {
            return SubmitResult.NOT_FOUND;
        }
        String sessionCode = found.get().code();
        if (!isOpen(found.get())) {
            return SubmitResult.CLOSED;
        }
        if (countSubmissions(sessionCode) >= maxFeedbackPerSession) {
            return SubmitResult.FULL;
        }
        String id = UUID.randomUUID().toString();
        jdbc.update("insert into demo_submissions (id, session_code, submitted_at) values (?, ?, ?)", id, sessionCode,
                Timestamp.from(time.now()));
        for (Map.Entry<Integer, AnswerValue> e : answers.entrySet()) {
            AnswerValue a = e.getValue();
            jdbc.update("insert into demo_answers (submission_id, question_no, rating_value, choice_value, text_value) "
                    + "values (?, ?, ?, ?, ?)", ps -> {
                ps.setString(1, id);
                ps.setInt(2, e.getKey());
                if (a.rating() == null) {
                    ps.setNull(3, Types.INTEGER);
                } else {
                    ps.setInt(3, a.rating());
                }
                if (a.choice() == null) {
                    ps.setNull(4, Types.VARCHAR);
                } else {
                    ps.setString(4, a.choice());
                }
                if (a.text() == null) {
                    ps.setNull(5, Types.VARCHAR);
                } else {
                    ps.setString(5, a.text());
                }
            });
        }
        return SubmitResult.OK;
    }

    @Transactional(readOnly = true)
    public List<AnswerRow> answers(String sessionCode) {
        return jdbc.query("select a.question_no, a.rating_value, a.choice_value, a.text_value from demo_answers a "
                + "join demo_submissions s on s.id = a.submission_id where s.session_code = ? order by a.id",
                (rs, i) -> {
                    int rating = rs.getInt("rating_value");
                    Integer ratingValue = rs.wasNull() ? null : rating;
                    return new AnswerRow(rs.getInt("question_no"), ratingValue, rs.getString("choice_value"),
                            rs.getString("text_value"));
                }, sessionCode);
    }

    // ---------- clean-up ----------

    /** Deletes every demo session, with its submissions and answers. Returns how many sessions were removed. */
    @Transactional
    public int purgeAll() {
        return jdbc.update("delete from demo_sessions");
    }

    /** Deletes demo sessions created more than the given number of days ago. */
    @Transactional
    public int purgeOlderThan(int days) {
        Instant limit = time.now().minus(Duration.ofDays(days));
        return jdbc.update("delete from demo_sessions where created_at < ?", Timestamp.from(limit));
    }

    @Transactional
    public int purgeExpired() {
        return purgeOlderThan(retentionDays);
    }

    // ---------- random values ----------

    private static String randomCode(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(CODE_ALPHABET.charAt(RANDOM.nextInt(CODE_ALPHABET.length())));
        }
        return sb.toString();
    }

    /** 256 random bits, URL-safe. This is the only thing that opens a demo report. */
    private static String randomToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
