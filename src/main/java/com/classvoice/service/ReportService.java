package com.classvoice.service;

import com.classvoice.domain.FeedbackAnswer;
import com.classvoice.domain.FeedbackSession;
import com.classvoice.domain.QuestionType;
import com.classvoice.domain.SessionQuestion;
import com.classvoice.domain.SessionStatus;
import com.classvoice.repo.FeedbackAnswerRepository;
import com.classvoice.repo.FeedbackSessionRepository;
import com.classvoice.repo.FeedbackSubmissionRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reports and analytics. Nothing here touches the identity mapping. Insights are rule-based, not an external AI. */
@Service
public class ReportService {

    public record Bar(String label, int count, int percent) {

        public String getLabel() {
            return label;
        }

        public int getCount() {
            return count;
        }

        public int getPercent() {
            return percent;
        }
    }

    public record QuestionStat(SessionQuestion question, int responses, Double average, int averagePercent,
                               List<Bar> bars, List<String> texts) {

        public SessionQuestion getQuestion() {
            return question;
        }

        public int getResponses() {
            return responses;
        }

        public Double getAverage() {
            return average;
        }

        public int getAveragePercent() {
            return averagePercent;
        }

        public List<Bar> getBars() {
            return bars;
        }

        public List<String> getTexts() {
            return texts;
        }
    }

    public record CategoryStat(String category, Double average, int averagePercent, int questions) {

        public String getCategory() {
            return category;
        }

        public Double getAverage() {
            return average;
        }

        public int getAveragePercent() {
            return averagePercent;
        }

        public int getQuestions() {
            return questions;
        }
    }

    public record Report(FeedbackSession session, int eligible, int submissions, int participationPercent,
                         List<QuestionStat> questions, List<CategoryStat> categories, Double overallAverage,
                         Double previousAverage, String previousTitle, List<String> insights,
                         boolean textsHidden, int minResponses) {

        public boolean isTextsHidden() {
            return textsHidden;
        }

        public int getMinResponses() {
            return minResponses;
        }

        public FeedbackSession getSession() {
            return session;
        }

        public int getEligible() {
            return eligible;
        }

        public int getSubmissions() {
            return submissions;
        }

        public int getParticipationPercent() {
            return participationPercent;
        }

        public List<QuestionStat> getQuestions() {
            return questions;
        }

        public List<CategoryStat> getCategories() {
            return categories;
        }

        public Double getOverallAverage() {
            return overallAverage;
        }

        public Double getPreviousAverage() {
            return previousAverage;
        }

        public String getPreviousTitle() {
            return previousTitle;
        }

        public List<String> getInsights() {
            return insights;
        }
    }

    public record Row(FeedbackSession session, int eligible, int submissions, int participationPercent,
                      Double overallAverage) {

        public FeedbackSession getSession() {
            return session;
        }

        public int getEligible() {
            return eligible;
        }

        public int getSubmissions() {
            return submissions;
        }

        public int getParticipationPercent() {
            return participationPercent;
        }

        public Double getOverallAverage() {
            return overallAverage;
        }
    }

    public record DepartmentRow(String code, String name, int sessions, Double averageParticipation,
                                Double averageRating) {

        public String getCode() {
            return code;
        }

        public String getName() {
            return name;
        }

        public int getSessions() {
            return sessions;
        }

        public Double getAverageParticipation() {
            return averageParticipation;
        }

        public Double getAverageRating() {
            return averageRating;
        }
    }

    private static final List<String> POSITIVE = List.of("clear", "helpful", "excellent", "great", "good", "engaging",
            "patient", "supportive", "interesting", "knowledgeable", "friendly", "organised", "organized");
    private static final List<String> NEGATIVE = List.of("confusing", "boring", "fast", "slow", "late", "unclear",
            "difficult", "rude", "rushed", "unprepared", "noisy", "irregular");

    private final FeedbackSessionRepository sessions;
    private final FeedbackSessionService sessionService;
    private final FeedbackAnswerRepository answers;
    private final FeedbackSubmissionRepository submissions;
    private final AppTime time;
    private final int minResponses;

    public ReportService(FeedbackSessionRepository sessions, FeedbackSessionService sessionService,
                         FeedbackAnswerRepository answers, FeedbackSubmissionRepository submissions, AppTime time,
                         @Value("${classvoice.min-responses:5}") int minResponses) {
        this.minResponses = minResponses;
        this.sessions = sessions;
        this.sessionService = sessionService;
        this.answers = answers;
        this.submissions = submissions;
        this.time = time;
    }

    /** Caller must already have checked that the session has ended and that the viewer may see it. */
    @Transactional(readOnly = true)
    public Report build(FeedbackSession session) {
        List<SessionQuestion> qs = sessionService.questions(session.getId());
        Map<Long, List<FeedbackAnswer>> byQuestion = new LinkedHashMap<>();
        for (FeedbackAnswer a : answers.findBySession(session.getId())) {
            byQuestion.computeIfAbsent(a.getSessionQuestionId(), k -> new ArrayList<>()).add(a);
        }
        int count = (int) submissions.countBySessionId(session.getId());
        int eligible = session.getEligibleCount();
        int pct = eligible <= 0 ? 0 : Math.min(100, Math.round(count * 100f / eligible));

        List<QuestionStat> stats = new ArrayList<>();
        Map<String, List<Double>> byCategory = new LinkedHashMap<>();
        boolean belowMinimum = count < minResponses;
        boolean hiddenAny = false;
        for (SessionQuestion q : qs) {
            List<FeedbackAnswer> given = byQuestion.getOrDefault(q.getId(), List.of());
            QuestionStat st = stat(q, given);
            if (belowMinimum && q.getQtype() == QuestionType.TEXT) {
                hiddenAny = hiddenAny || !st.texts().isEmpty();
                st = new QuestionStat(q, st.responses(), null, 0, List.of(), List.of());
            }
            stats.add(st);
            if (q.getQtype() == QuestionType.RATING && !given.isEmpty()) {
                double avg = given.stream().mapToInt(a -> a.getRatingValue() == null ? 0 : a.getRatingValue()).average().orElse(0);
                byCategory.computeIfAbsent(q.getCategory(), k -> new ArrayList<>()).add(avg);
            }
        }
        List<CategoryStat> categories = new ArrayList<>();
        List<Double> allAverages = new ArrayList<>();
        for (Map.Entry<String, List<Double>> e : byCategory.entrySet()) {
            double avg = e.getValue().stream().mapToDouble(Double::doubleValue).average().orElse(0);
            allAverages.addAll(e.getValue());
            categories.add(new CategoryStat(e.getKey(), round(avg), percentOfFive(avg), e.getValue().size()));
        }
        Double overall = allAverages.isEmpty() ? null
                : round(allAverages.stream().mapToDouble(Double::doubleValue).average().orElse(0));

        Double previous = null;
        String previousTitle = null;
        List<FeedbackSession> earlier = sessions.findPreviousEnded(session.getTeacher().getId(),
                session.getSubject().getId(), session.getId(), time.now());
        for (FeedbackSession p : earlier) {
            if (p.getClosesAt().isBefore(session.getClosesAt()) || p.getClosedAt() != null) {
                Double prevAvg = overallAverage(p);
                if (prevAvg != null) {
                    previous = prevAvg;
                    previousTitle = p.getTitle();
                    break;
                }
            }
        }
        List<String> insights = insights(stats, count, pct, overall, previous, previousTitle);
        if (belowMinimum && count > 0) {
            insights.add("Written answers are hidden until at least " + minResponses
                    + " students respond, so nobody can be recognised in a very small group.");
        }
        return new Report(session, eligible, count, pct, stats, categories, overall, previous, previousTitle, insights,
                belowMinimum && hiddenAny, minResponses);
    }

    @Transactional(readOnly = true)
    public Double overallAverage(FeedbackSession session) {
        List<SessionQuestion> qs = sessionService.questions(session.getId());
        Map<Long, List<FeedbackAnswer>> byQuestion = new LinkedHashMap<>();
        for (FeedbackAnswer a : answers.findBySession(session.getId())) {
            byQuestion.computeIfAbsent(a.getSessionQuestionId(), k -> new ArrayList<>()).add(a);
        }
        List<Double> averages = new ArrayList<>();
        for (SessionQuestion q : qs) {
            if (q.getQtype() == QuestionType.RATING) {
                List<FeedbackAnswer> given = byQuestion.getOrDefault(q.getId(), List.of());
                if (!given.isEmpty()) {
                    averages.add(given.stream().mapToInt(a -> a.getRatingValue() == null ? 0 : a.getRatingValue())
                            .average().orElse(0));
                }
            }
        }
        return averages.isEmpty() ? null : round(averages.stream().mapToDouble(Double::doubleValue).average().orElse(0));
    }

    @Transactional(readOnly = true)
    public Row row(FeedbackSession s) {
        int count = (int) submissions.countBySessionId(s.getId());
        int pct = s.getEligibleCount() <= 0 ? 0 : Math.min(100, Math.round(count * 100f / s.getEligibleCount()));
        return new Row(s, s.getEligibleCount(), count, pct, overallAverage(s));
    }

    /** Ended sessions only. departmentId and semesterId are optional filters. */
    @Transactional(readOnly = true)
    public List<Row> endedRows(Long teacherId, Long departmentId, Long semesterId) {
        List<FeedbackSession> source = teacherId != null ? sessions.findForTeacher(teacherId) : sessions.findAllNewestFirst();
        List<Row> rows = new ArrayList<>();
        for (FeedbackSession s : source) {
            if (sessionService.status(s) != SessionStatus.ENDED) {
                continue;
            }
            if (departmentId != null && !s.getSection().getDepartment().getId().equals(departmentId)) {
                continue;
            }
            if (semesterId != null && !s.getSection().getSemester().getId().equals(semesterId)) {
                continue;
            }
            rows.add(row(s));
        }
        return rows;
    }

    /** Alphabetical by department code on purpose: this is context, not a ranking. */
    public List<DepartmentRow> byDepartment(List<Row> rows) {
        Map<String, List<Row>> grouped = new TreeMap<>();
        Map<String, String> names = new LinkedHashMap<>();
        for (Row r : rows) {
            String code = r.session().getSection().getDepartment().getCode();
            grouped.computeIfAbsent(code, k -> new ArrayList<>()).add(r);
            names.put(code, r.session().getSection().getDepartment().getName());
        }
        List<DepartmentRow> out = new ArrayList<>();
        for (Map.Entry<String, List<Row>> e : grouped.entrySet()) {
            double part = e.getValue().stream().mapToInt(Row::participationPercent).average().orElse(0);
            List<Double> avgs = e.getValue().stream().map(Row::overallAverage).filter(x -> x != null).toList();
            Double rating = avgs.isEmpty() ? null : round(avgs.stream().mapToDouble(Double::doubleValue).average().orElse(0));
            out.add(new DepartmentRow(e.getKey(), names.get(e.getKey()), e.getValue().size(), round(part), rating));
        }
        return out;
    }

    public String csv(Report r) {
        StringBuilder sb = new StringBuilder();
        FeedbackSession s = r.session();
        sb.append(CsvUtil.line(List.of("Session", s.getTitle())));
        sb.append(CsvUtil.line(List.of("Teacher", s.getTeacher().getDisplayName() == null ? s.getTeacher().getUsername() : s.getTeacher().getDisplayName())));
        sb.append(CsvUtil.line(List.of("Subject", s.getSubject().getCode() + " " + s.getSubject().getName())));
        sb.append(CsvUtil.line(List.of("Department", s.getSection().getDepartment().getCode())));
        sb.append(CsvUtil.line(List.of("Semester", s.getSection().getSemester().getDisplayName())));
        sb.append(CsvUtil.line(List.of("Section", s.getSection().getName())));
        sb.append(CsvUtil.line(List.of("Opens", time.format(s.getOpensAt()))));
        sb.append(CsvUtil.line(List.of("Closes", time.format(s.getClosedAt() != null ? s.getClosedAt() : s.getClosesAt()))));
        sb.append(CsvUtil.line(List.of("Eligible students", String.valueOf(r.eligible()))));
        sb.append(CsvUtil.line(List.of("Submissions", String.valueOf(r.submissions()))));
        sb.append(CsvUtil.line(List.of("Participation %", String.valueOf(r.participationPercent()))));
        sb.append('\n');
        sb.append(CsvUtil.line(List.of("Category", "Question", "Type", "Responses", "Average", "Distribution")));
        for (QuestionStat q : r.questions()) {
            if (q.question().getQtype() == QuestionType.TEXT) {
                continue;
            }
            StringBuilder dist = new StringBuilder();
            for (Bar b : q.bars()) {
                if (dist.length() > 0) {
                    dist.append("; ");
                }
                dist.append(b.label()).append('=').append(b.count());
            }
            sb.append(CsvUtil.line(List.of(q.question().getCategory(), q.question().getQuestionText(),
                    q.question().getQtype().name(), String.valueOf(q.responses()),
                    q.average() == null ? "" : String.valueOf(q.average()), dist.toString())));
        }
        sb.append('\n');
        sb.append(CsvUtil.line(List.of("Written feedback question", "Answer")));
        for (QuestionStat q : r.questions()) {
            if (q.question().getQtype() == QuestionType.TEXT) {
                for (String t : q.texts()) {
                    sb.append(CsvUtil.line(List.of(q.question().getQuestionText(), t)));
                }
            }
        }
        return sb.toString();
    }

    // ---------- internals ----------

    private QuestionStat stat(SessionQuestion q, List<FeedbackAnswer> given) {
        int n = given.size();
        switch (q.getQtype()) {
            case RATING: {
                int[] counts = new int[6];
                double sum = 0;
                for (FeedbackAnswer a : given) {
                    int v = a.getRatingValue() == null ? 0 : a.getRatingValue();
                    if (v >= 1 && v <= 5) {
                        counts[v]++;
                        sum += v;
                    }
                }
                List<Bar> bars = new ArrayList<>();
                for (int i = 1; i <= 5; i++) {
                    bars.add(new Bar(String.valueOf(i), counts[i], n == 0 ? 0 : Math.round(counts[i] * 100f / n)));
                }
                Double avg = n == 0 ? null : round(sum / n);
                return new QuestionStat(q, n, avg, avg == null ? 0 : percentOfFive(avg), bars, List.of());
            }
            case MCQ:
            case YES_NO: {
                Map<String, Integer> counts = new LinkedHashMap<>();
                for (String c : q.getChoices()) {
                    counts.put(c, 0);
                }
                for (FeedbackAnswer a : given) {
                    if (a.getChoiceValue() != null && counts.containsKey(a.getChoiceValue())) {
                        counts.merge(a.getChoiceValue(), 1, Integer::sum);
                    }
                }
                List<Bar> bars = new ArrayList<>();
                for (Map.Entry<String, Integer> e : counts.entrySet()) {
                    bars.add(new Bar(e.getKey(), e.getValue(), n == 0 ? 0 : Math.round(e.getValue() * 100f / n)));
                }
                return new QuestionStat(q, n, null, 0, bars, List.of());
            }
            default: {
                List<String> texts = new ArrayList<>();
                for (FeedbackAnswer a : given) {
                    if (a.getTextValue() != null && !a.getTextValue().isBlank()) {
                        texts.add(a.getTextValue());
                    }
                }
                // order by text so the order never reveals who submitted first
                texts.sort(Comparator.naturalOrder());
                return new QuestionStat(q, texts.size(), null, 0, List.of(), texts);
            }
        }
    }

    private List<String> insights(List<QuestionStat> stats, int submissionsCount, int pct, Double overall,
                                  Double previous, String previousTitle) {
        List<String> out = new ArrayList<>();
        if (submissionsCount == 0) {
            out.add("No responses were submitted, so there is nothing to analyse.");
            return out;
        }
        out.add(pct < 50
                ? "Participation is " + pct + "%. With fewer than half the class responding, treat these results with care."
                : "Participation is " + pct + "%.");
        List<QuestionStat> rated = stats.stream().filter(s -> s.average() != null).toList();
        rated.stream().filter(s -> s.average() >= 4.0)
                .sorted(Comparator.comparing(QuestionStat::average).reversed()).limit(2)
                .forEach(s -> out.add("Strength: \"" + s.question().getQuestionText() + "\" averaged "
                        + s.average() + " out of 5."));
        rated.stream().filter(s -> s.average() < 3.5)
                .sorted(Comparator.comparing(QuestionStat::average)).limit(2)
                .forEach(s -> out.add((s.average() < 3.0 ? "Needs attention: \"" : "Could improve: \"")
                        + s.question().getQuestionText() + "\" averaged " + s.average() + " out of 5."));
        for (QuestionStat s : rated) {
            int low = s.bars().get(0).count() + s.bars().get(1).count();
            if (s.responses() >= 5 && low * 100 / s.responses() >= 30 && s.average() >= 3.5) {
                out.add("Mixed opinions: \"" + s.question().getQuestionText() + "\" has a good average but "
                        + (low * 100 / s.responses()) + "% rated it 1 or 2.");
                break;
            }
        }
        if (overall != null && previous != null) {
            double delta = round(overall - previous);
            String where = previousTitle == null ? "the previous session" : "\"" + previousTitle + "\"";
            if (Math.abs(delta) < 0.05) {
                out.add("The overall average is unchanged compared with " + where + ".");
            } else {
                out.add("The overall average " + (delta > 0 ? "rose" : "fell") + " by " + Math.abs(delta)
                        + " compared with " + where + ".");
            }
        }
        Map<String, Integer> pos = new TreeMap<>();
        Map<String, Integer> neg = new TreeMap<>();
        for (QuestionStat s : stats) {
            for (String t : s.texts()) {
                for (String token : t.toLowerCase(Locale.ROOT).split("[^a-z]+")) {
                    if (POSITIVE.contains(token)) {
                        pos.merge(token, 1, Integer::sum);
                    } else if (NEGATIVE.contains(token)) {
                        neg.merge(token, 1, Integer::sum);
                    }
                }
            }
        }
        if (!pos.isEmpty()) {
            out.add("Written feedback often mentions: " + top(pos) + ".");
        }
        if (!neg.isEmpty()) {
            out.add("Written feedback also raises: " + top(neg) + ".");
        }
        return out;
    }

    private static String top(Map<String, Integer> counts) {
        return counts.entrySet().stream()
                .sorted((a, b) -> b.getValue() != a.getValue().intValue() ? b.getValue() - a.getValue() : a.getKey().compareTo(b.getKey()))
                .limit(3).map(e -> e.getKey() + " (" + e.getValue() + ")").reduce((a, b) -> a + ", " + b).orElse("");
    }

    private static int percentOfFive(double avg) {
        return (int) Math.round(avg * 20);
    }

    private static double round(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
