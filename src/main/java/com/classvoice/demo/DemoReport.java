package com.classvoice.demo;

import com.classvoice.service.ReportService.Bar;
import com.classvoice.service.ReportService.CategoryStat;
import java.util.List;

/** The demo report. Field names mirror the real report page so the same markup can be reused. */
public record DemoReport(DemoSession session, int eligible, int submissions, int participationPercent,
                         List<QuestionStat> questions, List<CategoryStat> categories, Double overallAverage,
                         List<String> insights, boolean textsHidden, int minResponses) {

    public record QuestionStat(DemoQuestion question, int responses, Double average, int averagePercent,
                               List<Bar> bars, List<String> texts) {

        public DemoQuestion getQuestion() {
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

    public DemoSession getSession() {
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

    public List<String> getInsights() {
        return insights;
    }

    public boolean isTextsHidden() {
        return textsHidden;
    }

    public int getMinResponses() {
        return minResponses;
    }
}
