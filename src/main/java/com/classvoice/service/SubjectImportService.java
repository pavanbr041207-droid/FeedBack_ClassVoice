package com.classvoice.service;

import com.classvoice.domain.Department;
import com.classvoice.domain.Semester;
import com.classvoice.repo.DepartmentRepository;
import com.classvoice.repo.SemesterRepository;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Service;

/** Bulk subject import from CSV. Every row is checked and imported (or rejected) on its own and reported. */
@Service
public class SubjectImportService {

    public static final int MAX_ROWS = 2000;
    public static final List<String> HEADER = List.of("code", "name", "department_code", "academic_year", "semester_number");

    public record Success(int row, String code, String name) {
        public int getRow() {
            return row;
        }

        public String getCode() {
            return code;
        }

        public String getName() {
            return name;
        }
    }

    public record Failure(int row, String code, String reason) {
        public int getRow() {
            return row;
        }

        public String getCode() {
            return code;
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

    private final SubjectService subjects;
    private final DepartmentRepository departments;
    private final SemesterRepository semesters;

    public SubjectImportService(SubjectService subjects, DepartmentRepository departments, SemesterRepository semesters) {
        this.subjects = subjects;
        this.departments = departments;
        this.semesters = semesters;
    }

    public static String template() {
        return CsvUtil.line(HEADER) + CsvUtil.line(List.of("CS101", "Data Structures", "CSE", "2026-27", "1"));
    }

    public Result importCsv(Long actor, byte[] bytes) {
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
        for (String h : HEADER) {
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
            String code = cell(cells, col, "code");
            try {
                String name = cell(cells, col, "name");
                if (code.isBlank() || name.isBlank()) {
                    throw new FieldValidationException("row", "Code and name are required");
                }
                Department dept = departments.findByCodeIgnoreCase(cell(cells, col, "department_code"))
                        .orElseThrow(() -> new FieldValidationException("row", "Unknown department code"));
                int number;
                try {
                    number = Integer.parseInt(cell(cells, col, "semester_number"));
                } catch (NumberFormatException e) {
                    throw new FieldValidationException("row", "Semester number must be a number");
                }
                Semester sem = semesters.findByYearLabelAndNumber(cell(cells, col, "academic_year"), number)
                        .orElseThrow(() -> new FieldValidationException("row", "No such academic year and semester"));
                subjects.create(actor, dept.getId(), sem.getId(), code, name);
                ok.add(new Success(rowNo, code.toUpperCase(Locale.ROOT), name));
            } catch (FieldValidationException e) {
                bad.add(new Failure(rowNo, code, e.getMessage()));
            } catch (RuntimeException e) {
                bad.add(new Failure(rowNo, code, "Could not import this row"));
            }
        }
        return new Result(ok, bad);
    }

    private static String cell(List<String> cells, Map<String, Integer> col, String name) {
        Integer idx = col.get(name);
        return idx == null || idx >= cells.size() ? "" : cells.get(idx).trim();
    }

    public static String errorsCsv(List<Failure> failures) {
        StringBuilder sb = new StringBuilder(CsvUtil.line(List.of("row", "code", "error")));
        for (Failure f : failures) {
            sb.append(CsvUtil.line(List.of(String.valueOf(f.row()), f.code(), f.reason())));
        }
        return sb.toString();
    }
}
