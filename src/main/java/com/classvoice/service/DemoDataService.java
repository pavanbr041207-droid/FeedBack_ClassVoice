package com.classvoice.service;

import com.classvoice.domain.Department;
import com.classvoice.domain.RoleName;
import com.classvoice.domain.Section;
import com.classvoice.domain.Semester;
import com.classvoice.domain.Student;
import com.classvoice.domain.Subject;
import com.classvoice.domain.User;
import com.classvoice.domain.UserStatus;
import com.classvoice.repo.DepartmentRepository;
import com.classvoice.repo.SectionRepository;
import com.classvoice.repo.SemesterRepository;
import com.classvoice.repo.StudentRepository;
import com.classvoice.repo.SubjectRepository;
import com.classvoice.repo.UserRepository;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/**
 * Local testing helper. It exists only when classvoice.demo.enabled=true (the dev profile) and creates a ready
 * college with known demo logins. Never enable it online.
 */
@Service
@ConditionalOnProperty(name = "classvoice.demo.enabled", havingValue = "true")
public class DemoDataService {

    public static final String TEACHER_USERNAME = "demo.teacher";
    public static final String STUDENT_USERNAME = "demo.student";
    private static final String TEACHER_SECRET = "DemoTeacher#2026";
    private static final String STUDENT_SECRET = "DemoStudent#2026";

    public record Result(boolean alreadyLoaded, String teacherUsername, String teacherPassword,
                         String studentUsername, String studentPassword, String sessionCode) {
        public boolean isAlreadyLoaded() {
            return alreadyLoaded;
        }

        public String getTeacherUsername() {
            return teacherUsername;
        }

        public String getTeacherPassword() {
            return teacherPassword;
        }

        public String getStudentUsername() {
            return studentUsername;
        }

        public String getStudentPassword() {
            return studentPassword;
        }

        public String getSessionCode() {
            return sessionCode;
        }
    }

    private final DepartmentService departmentService;
    private final QuickStartService quickStart;
    private final SubjectService subjectService;
    private final AssignmentService assignmentService;
    private final FeedbackSessionService sessionService;
    private final UserService userService;
    private final UserRepository users;
    private final StudentRepository studentRepo;
    private final DepartmentRepository departments;
    private final SemesterRepository semesters;
    private final SectionRepository sections;
    private final SubjectRepository subjectRepo;
    private final AppTime time;

    public DemoDataService(DepartmentService departmentService, QuickStartService quickStart, SubjectService subjectService,
                           AssignmentService assignmentService, FeedbackSessionService sessionService,
                           UserService userService, UserRepository users, StudentRepository studentRepo,
                           DepartmentRepository departments, SemesterRepository semesters, SectionRepository sections,
                           SubjectRepository subjectRepo, AppTime time) {
        this.departmentService = departmentService;
        this.quickStart = quickStart;
        this.subjectService = subjectService;
        this.assignmentService = assignmentService;
        this.sessionService = sessionService;
        this.userService = userService;
        this.users = users;
        this.studentRepo = studentRepo;
        this.departments = departments;
        this.semesters = semesters;
        this.sections = sections;
        this.subjectRepo = subjectRepo;
        this.time = time;
    }

    public Result load(Long actor) {
        if (users.findByUsername(TEACHER_USERNAME).isPresent()) {
            return new Result(true, TEACHER_USERNAME, TEACHER_SECRET, STUDENT_USERNAME, STUDENT_SECRET, null);
        }
        departmentService.addCommonBranches(actor);
        Department cse = departments.findByCodeIgnoreCase("CSE").orElseThrow();
        quickStart.run(actor, new QuickStartService.Input("2026-27", LocalDate.of(2026, 6, 1), LocalDate.of(2027, 5, 31),
                2, 1, List.of(cse.getId()), "A, B"));
        Semester sem1 = semesters.findByYearLabelAndNumber("2026-27", 1)
                .orElseThrow(() -> new FieldValidationException("demo", "Semester 1 of 2026-27 could not be created"));
        Section sectionA = sections.findByDepartment_IdAndSemester_IdAndNameIgnoreCase(cse.getId(), sem1.getId(), "A")
                .orElseThrow(() -> new FieldValidationException("demo", "Section A could not be created"));
        Subject subject = subjectRepo.findByDepartment_IdAndSemester_IdAndCodeIgnoreCase(cse.getId(), sem1.getId(), "CS101")
                .orElseGet(() -> subjectService.create(actor, cse.getId(), sem1.getId(), "CS101", "Data Structures"));

        User teacher = userService.createUser(TEACHER_USERNAME, TEACHER_SECRET, "Demo Teacher", RoleName.TEACHER,
                UserStatus.ACTIVE, false, "9000000000", null, cse);
        assignmentService.create(actor, teacher.getId(), subject.getId(), sectionA.getId());

        makeStudent(STUDENT_USERNAME, "Demo Student", sectionA);
        makeStudent("demo.student2", "Demo Student Two", sectionA);

        Instant now = time.now();
        var session = sessionService.create(teacher.getId(), new FeedbackSessionService.NewSession(
                "Demo feedback session", subject.getId(), sectionA.getId(), now, now.plus(Duration.ofHours(72)),
                List.of(), List.of()));
        return new Result(false, TEACHER_USERNAME, TEACHER_SECRET, STUDENT_USERNAME, STUDENT_SECRET, session.getCode());
    }

    private void makeStudent(String username, String name, Section section) {
        User u = userService.createUser(username, STUDENT_SECRET, name, RoleName.STUDENT);
        studentRepo.save(new Student(u, name, section, 2026, null, null, null));
    }
}
