package com.classvoice.service;

import com.classvoice.domain.AcademicYear;
import com.classvoice.domain.Department;
import com.classvoice.domain.Semester;
import com.classvoice.repo.AcademicYearRepository;
import com.classvoice.repo.DepartmentRepository;
import com.classvoice.repo.SectionRepository;
import com.classvoice.repo.SemesterRepository;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;

/**
 * Sets up an academic year, its semesters and the sections of chosen departments in one go. Existing items are
 * reused or skipped, never duplicated. The plan is built and validated first so it can be shown before anything is created.
 */
@Service
public class QuickStartService {

    public record Input(String yearLabel, LocalDate start, LocalDate end, int semesterCount, int firstNumber,
                        List<Long> departmentIds, String sectionNames) {
    }

    public record PlannedSemester(int number, String name, LocalDate start, LocalDate end, LocalDate promotion) {
        public int getNumber() {
            return number;
        }

        public String getName() {
            return name;
        }

        public LocalDate getStart() {
            return start;
        }

        public LocalDate getEnd() {
            return end;
        }

        public LocalDate getPromotion() {
            return promotion;
        }
    }

    public record Plan(Input input, List<PlannedSemester> semesters, List<Department> departments,
                       List<String> sections) {
        public Input getInput() {
            return input;
        }

        public List<PlannedSemester> getSemesters() {
            return semesters;
        }

        public List<Department> getDepartments() {
            return departments;
        }

        public List<String> getSections() {
            return sections;
        }
    }

    public record Result(int years, int semesters, int sections, int skipped, List<String> problems) {
        public int getYears() {
            return years;
        }

        public int getSemesters() {
            return semesters;
        }

        public int getSections() {
            return sections;
        }

        public int getSkipped() {
            return skipped;
        }

        public List<String> getProblems() {
            return problems;
        }
    }

    private final AcademicYearRepository years;
    private final SemesterRepository semesterRepo;
    private final SectionRepository sectionRepo;
    private final DepartmentRepository departmentRepo;
    private final AcademicYearService yearService;
    private final SemesterService semesterService;
    private final SectionService sectionService;

    public QuickStartService(AcademicYearRepository years, SemesterRepository semesterRepo, SectionRepository sectionRepo,
                             DepartmentRepository departmentRepo, AcademicYearService yearService,
                             SemesterService semesterService, SectionService sectionService) {
        this.years = years;
        this.semesterRepo = semesterRepo;
        this.sectionRepo = sectionRepo;
        this.departmentRepo = departmentRepo;
        this.yearService = yearService;
        this.semesterService = semesterService;
        this.sectionService = sectionService;
    }

    public Plan plan(Input in) {
        String label = in.yearLabel() == null ? "" : in.yearLabel().trim();
        if (label.length() < 3 || label.length() > 20) {
            throw new FieldValidationException("yearLabel", "Label must be 3 to 20 characters");
        }
        if (in.start() == null || in.end() == null || !in.end().isAfter(in.start())) {
            throw new FieldValidationException("end", "The end date must be after the start date");
        }
        int count = in.semesterCount();
        if (count < 1 || count > 4) {
            throw new FieldValidationException("semesterCount", "Choose 1 to 4 semesters per year");
        }
        if (in.firstNumber() < 1 || in.firstNumber() + count - 1 > 12) {
            throw new FieldValidationException("firstNumber", "Semester numbers must stay between 1 and 12");
        }
        long totalDays = ChronoUnit.DAYS.between(in.start(), in.end()) + 1;
        long each = totalDays / count;
        if (each < 14) {
            throw new FieldValidationException("end", "The year is too short for that many semesters");
        }
        List<PlannedSemester> planned = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            LocalDate s = in.start().plusDays(i * each);
            LocalDate e = i == count - 1 ? in.end() : in.start().plusDays((i + 1) * each - 1);
            int number = in.firstNumber() + i;
            planned.add(new PlannedSemester(number, "Semester " + number, s, e, e.plusDays(5)));
        }
        Set<String> names = new LinkedHashSet<>();
        if (in.sectionNames() != null) {
            for (String part : in.sectionNames().split(",")) {
                String n = part.trim();
                if (!n.isEmpty()) {
                    if (n.length() > 60) {
                        throw new FieldValidationException("sectionNames", "A section name can be at most 60 characters");
                    }
                    names.add(n);
                }
            }
        }
        if (names.size() > 10) {
            throw new FieldValidationException("sectionNames", "At most 10 section names at a time");
        }
        List<Department> depts = new ArrayList<>();
        if (in.departmentIds() != null) {
            for (Long id : in.departmentIds()) {
                Department d = departmentRepo.findById(id).orElse(null);
                if (d != null && d.isActive()) {
                    depts.add(d);
                }
            }
        }
        if (!names.isEmpty() && depts.isEmpty()) {
            throw new FieldValidationException("departmentIds", "Choose at least one department for the sections");
        }
        return new Plan(new Input(label, in.start(), in.end(), count, in.firstNumber(), in.departmentIds(), in.sectionNames()),
                planned, depts, new ArrayList<>(names));
    }

    public Result run(Long actor, Input input) {
        Plan plan = plan(input);
        List<String> problems = new ArrayList<>();
        int createdYears = 0;
        int createdSemesters = 0;
        int createdSections = 0;
        int skipped = 0;

        AcademicYear year = years.findByLabelIgnoreCase(plan.input().yearLabel()).orElse(null);
        if (year == null) {
            year = yearService.create(actor, plan.input().yearLabel(), plan.input().start(), plan.input().end());
            createdYears++;
        } else {
            skipped++;
        }
        List<Semester> yearSemesters = new ArrayList<>();
        for (PlannedSemester ps : plan.semesters()) {
            Semester existing = semesterRepo.findByAcademicYear_IdAndSemesterNumber(year.getId(), ps.number()).orElse(null);
            if (existing != null) {
                skipped++;
                yearSemesters.add(existing);
                continue;
            }
            try {
                yearSemesters.add(semesterService.create(actor, year.getId(), ps.number(), ps.name(), ps.start(),
                        ps.end(), ps.promotion()));
                createdSemesters++;
            } catch (FieldValidationException e) {
                problems.add("Semester " + ps.number() + ": " + e.getMessage());
            }
        }
        for (Department d : plan.departments()) {
            for (Semester sem : yearSemesters) {
                for (String name : plan.sections()) {
                    if (sectionRepo.findByDepartment_IdAndSemester_IdAndNameIgnoreCase(d.getId(), sem.getId(), name).isPresent()) {
                        skipped++;
                        continue;
                    }
                    try {
                        sectionService.create(actor, d.getId(), sem.getId(), name);
                        createdSections++;
                    } catch (FieldValidationException e) {
                        problems.add(d.getCode() + " " + sem.getDisplayName() + " section " + name + ": " + e.getMessage());
                    }
                }
            }
        }
        return new Result(createdYears, createdSemesters, createdSections, skipped, problems);
    }
}
