package com.classvoice.demo;

import com.classvoice.domain.QuestionType;
import com.classvoice.service.ReportService.Bar;
import com.classvoice.service.ReportService.CategoryStat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Builds the report of one demo session from the demo_* tables. Rule-based, no external AI. */
@Service
@ConditionalOnProperty(name = "classvoice.demo-site.enabled", havingValue = "true")
public class DemoReportService {

    /** Fixed class size shown as "eligible", so the participation figure has something to compare with. */
    public static final int DEMO_CLASS_SIZE = 30;

    private static final List<String> POSITIVE = List.of("clear", "helpful", "excellent", "great", "good", "engaging",
            "patient", "supportive", "interesting", "knowledgeable", "friendly", "organised", "organized");
    private static final List<String> NEGATIVE = List.of("confusing", "boring", "fast", "slow", "late", "unclear",
            "difficult", "rude", "rushed", "unprepared", "noisy", "irregular");

    private final DemoSiteService service;
    private final int minResponses;

    public DemoReportService(DemoSiteService service,
                             @Value("${classvoice.demo-site.min-responses:1}") int minResponses) {
        this.service = service;
        this.minResponses = minResponses;
    }

    @Transactional(readOnly = true)
    public DemoReport build(DemoSession session) {
        Map<Integer, List<DemoSiteService.AnswerRow>> byQuestion = new LinkedHashMap<>();
        for (DemoSiteService.AnswerRow a : service.answers(session.code())) {
            byQuestion.computeIfAbsent(a.questionNo(), k -> new ArrayList<>()).add(a);
        }
        int count = service.countSubmissions(session.code());
        int pct = Math.min(100, Math.round(count * 100f / DEMO_CLASS_SIZE));
        boolean belowMinimum = count < minResponses;

        List<DemoReport.QuestionStat> stats = new ArrayList<>();
        Map<String, List<Double>> byCategory = new LinkedHashMap<>();
        boolean hiddenAny = false;
        for (DemoQuestion q : DemoQuestions.ALL) {
            List<DemoSiteService.AnswerRow> given = byQuestion.getOrDefault(q.no(), List.of());
            DemoReport.QuestionStat st = stat(q, given);
            if (belowMinimum && q.qtype() == QuestionType.TEXT) {
                hiddenAny = hiddenAny || !st.texts().isEmpty();
                st = new DemoReport.QuestionStat(q, st.responses(), null, 0, List.of(), List.of());
            }
            stats.add(st);
            if (q.qtype() == QuestionType.RATING && !given.isEmpty()) {
                double avg = given.stream().mapToInt(a -> a.rating() == null ? 0 : a.rating()).average().orElse(0);
                byCategory.computeIfAbsent(q.category(), k -> new ArrayList<>()).add(avg);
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
        List<String> insights = insights(stats, count, pct);
        return new DemoReport(session, DEMO_CLASS_SIZE, count, pct, stats, categories, overall, insights,
                belowMinimum && hiddenAny, minResponses);
    }

    private DemoReport.QuestionStat stat(DemoQuestion q, List<DemoSiteService.AnswerRow> given) {
        int n = given.size();
        switch (q.qtype()) {
            case RATING: {
                int[] counts = new int[6];
                double sum = 0;
                for (DemoSiteService.AnswerRow a : given) {
                    int v = a.rating() == null ? 0 : a.rating();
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
                return new DemoReport.QuestionStat(q, n, avg, avg == null ? 0 : percentOfFive(avg), bars, List.of());
            }
            case MCQ:
            case YES_NO: {
                Map<String, Integer> counts = new LinkedHashMap<>();
                for (String c : q.getChoices()) {
                    counts.put(c, 0);
                }
                for (DemoSiteService.AnswerRow a : given) {
                    if (a.choice() != null && counts.containsKey(a.choice())) {
                        counts.merge(a.choice(), 1, Integer::sum);
                    }
                }
                List<Bar> bars = new ArrayList<>();
                for (Map.Entry<String, Integer> e : counts.entrySet()) {
                    bars.add(new Bar(e.getKey(), e.getValue(), n == 0 ? 0 : Math.round(e.getValue() * 100f / n)));
                }
                return new DemoReport.QuestionStat(q, n, null, 0, bars, List.of());
            }
            default: {
                List<String> texts = new ArrayList<>();
                for (DemoSiteService.AnswerRow a : given) {
                    if (a.text() != null && !a.text().isBlank()) {
                        texts.add(a.text());
                    }
                }
                // alphabetical, so the order never reveals who wrote first
                texts.sort(Comparator.naturalOrder());
                return new DemoReport.QuestionStat(q, texts.size(), null, 0, List.of(), texts);
            }
        }
    }

    private List<String> insights(List<DemoReport.QuestionStat> stats, int submissionsCount, int pct) {
        List<String> out = new ArrayList<>();
        if (submissionsCount == 0) {
            out.add("No responses yet. Share the feedback code or QR code, submit a response, then reload this page.");
            return out;
        }
        out.add("Participation is " + pct + "% of a demo class of " + DEMO_CLASS_SIZE + ".");
        List<DemoReport.QuestionStat> rated = stats.stream().filter(s -> s.average() != null).toList();
        rated.stream().filter(s -> s.average() >= 4.0)
                .sorted(Comparator.comparing(DemoReport.QuestionStat::average).reversed()).limit(2)
                .forEach(s -> out.add("Strength: \"" + s.question().questionText() + "\" averaged " + s.average()
                        + " out of 5."));
        rated.stream().filter(s -> s.average() < 3.5)
                .sorted(Comparator.comparing(DemoReport.QuestionStat::average)).limit(2)
                .forEach(s -> out.add((s.average() < 3.0 ? "Needs attention: \"" : "Could improve: \"")
                        + s.question().questionText() + "\" averaged " + s.average() + " out of 5."));
        Map<String, Integer> pos = new TreeMap<>();
        Map<String, Integer> neg = new TreeMap<>();
        for (DemoReport.QuestionStat s : stats) {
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
                .sorted((a, b) -> !b.getValue().equals(a.getValue()) ? b.getValue() - a.getValue()
                        : a.getKey().compareTo(b.getKey()))
                .limit(3).map(e -> e.getKey() + " (" + e.getValue() + ")").reduce((a, b) -> a + ", " + b).orElse("");
    }

    private static int percentOfFive(double avg) {
        return (int) Math.round(avg * 20);
    }

    private static double round(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
