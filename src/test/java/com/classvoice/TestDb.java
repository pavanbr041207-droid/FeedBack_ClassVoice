package com.classvoice;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** Test-only helper: empties the data tables in foreign-key order. Seeded roles, settings and questions stay. */
@Component
public class TestDb {

    private static final String[] TABLES = {
        "identity_lookups", "identity_mapping", "feedback_answers", "feedback_participation",
        "feedback_submissions", "session_questions", "feedback_sessions", "notifications",
        "teacher_assignments", "students", "subjects", "sections", "semesters", "academic_years",
        "audit_logs", "users", "departments"
    };

    @Autowired JdbcTemplate jdbc;

    public void clean() {
        for (String table : TABLES) {
            jdbc.update("delete from " + table);
        }
        jdbc.update("delete from question_bank where question_text like 'TEST %'");
        jdbc.update("update question_bank set active = true");
    }
}
