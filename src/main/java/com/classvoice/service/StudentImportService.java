package com.classvoice.service;

import com.classvoice.domain.Section;
import com.classvoice.repo.SectionRepository;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

/**
 * Bulk student import. Every row is validated and imported (or rejected) on its own, and the result lists exactly
 * which rows succeeded and which failed. Successful rows carry a one-time temporary password.
 */
@Service
public class StudentImportService {

    public static final int MAX_ROWS = 2000;
    public static final List<String> HEADER = List.of("usn", "full_name", "department_code", "academic_year",
            "semester_number", "section_name", "admission_year", "expected_graduation_date", "mobile", "email");

    public record Success(int row, String usn, String fullName, String temporaryPassword) {

        public int getRow() {
            return row;
        }

        public String getUsn() {
            return usn;
        }

        public String getFullName() {
            return fullName;
        }

        public String getTemporaryPassword() {
            return temporaryPassword;
        }
    }

    public record Failure(int row, String usn, String reason) {

        public int getRow() {
            return row;
        }

        public String getUsn() {
            return usn;
        }

        public String getReason() {
            return reason;
        }
    }

    public record Result(List<Success> successes, List<Failure> failures) {

        public List<Success> getSuccesses() {
            return successes;
        }

        public List<Failure> getFailures() {
            return failures;
        }
    }

    private final StudentService students;
    private final SectionRepository sections;

    public StudentImportService(StudentService students, SectionRepository sections) {
        this.students = students;
        this.sections = sections;
    }

    public static String template() {
        return CsvUtil.line(HEADER)
                + CsvUtil.line(List.of("1AB23CS001", "Asha Rao", "CSE", "2026-27", "1", "A", "2026", "2030-06-30",
                "9876543210", "asha@example.com"));
    }

    public Result importCsv(Long actor, byte[] bytes) {
        return importCsv(actor, bytes, null);
    }

    /** sharedPassword null: every student gets a different random temporary password. Otherwise all get that one. */
    public Result importCsv(Long actor, byte[] bytes, String sharedPassword) {
        List<Success> ok = new ArrayList<>();
        List<Failure> bad = new ArrayList<>();
        List<List<String>> rows = CsvUtil.parse(new String(bytes, StandardCharsets.UTF_8));
        if (rows.isEmpty()) {
            bad.add(new Failure(0, "", "The file is empty"));
            return new Result(ok, bad);
        }
        Map<String, Integer> col = new HashMap<>();
        List<String> header = rows.get(0);
        for (int i = 0; i < header.size(); i++) {
            col.put(header.get(i).trim().toLowerCase(Locale.ROOT), i);
        }
        List<String> missing = new ArrayList<>();
        for (String h : List.of("usn", "full_name", "department_code", "academic_year", "semester_number", "section_name")) {
            if (!col.containsKey(h)) {
                missing.add(h);
            }
        }
        if (!missing.isEmpty()) {
            bad.add(new Failure(1, "", "Missing required column(s): " + String.join(", ", missing)));
            return new Result(ok, bad);
        }
        if (rows.size() - 1 > MAX_ROWS) {
            bad.add(new Failure(0, "", "Too many rows. The limit is " + MAX_ROWS + " per file"));
            return new Result(ok, bad);
        }
        for (int r = 1; r < rows.size(); r++) {
            List<String> cells = rows.get(r);
            int rowNo = r + 1;
            String usn = cell(cells, col, "usn");
            try {
                StudentData data = parseRow(cells, col);
                StudentService.Created created = students.create(actor, data, sharedPassword);
                ok.add(new Success(rowNo, created.student().getUsn(), created.student().getFullName(),
                        created.temporaryPassword()));
            } catch (FieldValidationException e) {
                bad.add(new Failure(rowNo, usn, e.getMessage()));
            } catch (DataIntegrityViolationException e) {
                bad.add(new Failure(rowNo, usn, "Duplicate or invalid record"));
            } catch (RuntimeException e) {
                bad.add(new Failure(rowNo, usn, "Could not import this row"));
            }
        }
        return new Result(ok, bad);
    }

    private StudentData parseRow(List<String> cells, Map<String, Integer> col) {
        require(cell(cells, col, "usn"), "USN is required");
        require(cell(cells, col, "full_name"), "Full name is required");
        String dept = require(cell(cells, col, "department_code"), "Department code is required");
        String year = require(cell(cells, col, "academic_year"), "Academic year is required");
        String semRaw = require(cell(cells, col, "semester_number"), "Semester number is required");
        String secName = require(cell(cells, col, "section_name"), "Section name is required");
        int sem;
        try {
            sem = Integer.parseInt(semRaw);
        } catch (NumberFormatException e) {
            throw new FieldValidationException("semester_number", "Semester number must be a number");
        }
        Section section = sections.findByReference(dept, year, sem, secName)
                .orElseThrow(() -> new FieldValidationException("section",
                        "No section matches department " + dept + ", year " + year + ", semester " + sem
                                + ", section " + secName));
        Integer admissionYear = null;
        String ay = cell(cells, col, "admission_year");
        if (!ay.isBlank()) {
            try {
                admissionYear = Integer.parseInt(ay);
            } catch (NumberFormatException e) {
                throw new FieldValidationException("admission_year", "Admission year must be a number");
            }
        }
        LocalDate grad = null;
        String gd = cell(cells, col, "expected_graduation_date");
        if (!gd.isBlank()) {
            try {
                grad = LocalDate.parse(gd);
            } catch (DateTimeParseException e) {
                throw new FieldValidationException("expected_graduation_date", "Use the format YYYY-MM-DD");
            }
        }
        return new StudentData(cell(cells, col, "usn"), cell(cells, col, "full_name"), section.getId(), admissionYear,
                grad, cell(cells, col, "mobile"), cell(cells, col, "email"));
    }

    private static String require(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new FieldValidationException("row", message);
        }
        return value;
    }

    private static String cell(List<String> cells, Map<String, Integer> col, String name) {
        Integer idx = col.get(name);
        if (idx == null || idx >= cells.size()) {
            return "";
        }
        return cells.get(idx).trim();
    }

    public static String errorsCsv(List<Failure> failures) {
        StringBuilder sb = new StringBuilder(CsvUtil.line(List.of("row", "usn", "error")));
        for (Failure f : failures) {
            sb.append(CsvUtil.line(List.of(String.valueOf(f.row()), f.usn(), f.reason())));
        }
        return sb.toString();
    }

    public static String credentialsCsv(List<Success> successes) {
        StringBuilder sb = new StringBuilder(CsvUtil.line(List.of("usn", "full_name", "temporary_password")));
        for (Success s : successes) {
            sb.append(CsvUtil.line(List.of(s.usn(), s.fullName(), s.temporaryPassword())));
        }
        return sb.toString();
    }
}
