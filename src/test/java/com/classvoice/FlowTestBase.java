package com.classvoice;

import com.classvoice.domain.AcademicYear;
import com.classvoice.domain.AdminLevel;
import com.classvoice.domain.Department;
import com.classvoice.domain.FeedbackSession;
import com.classvoice.domain.QuestionType;
import com.classvoice.domain.RoleName;
import com.classvoice.domain.Section;
import com.classvoice.domain.Semester;
import com.classvoice.domain.SessionQuestion;
import com.classvoice.domain.Student;
import com.classvoice.domain.Subject;
import com.classvoice.domain.TeacherAssignment;
import com.classvoice.domain.User;
import com.classvoice.domain.UserStatus;
import com.classvoice.repo.AcademicYearRepository;
import com.classvoice.repo.AuditLogRepository;
import com.classvoice.repo.DepartmentRepository;
import com.classvoice.repo.FeedbackSessionRepository;
import com.classvoice.repo.SectionRepository;
import com.classvoice.repo.SemesterRepository;
import com.classvoice.repo.SessionQuestionRepository;
import com.classvoice.repo.StudentRepository;
import com.classvoice.repo.SubjectRepository;
import com.classvoice.repo.TeacherAssignmentRepository;
import com.classvoice.repo.UserRepository;
import com.classvoice.security.LoginAttemptService;
import com.classvoice.service.AppTime;
import com.classvoice.service.UserService;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

/** Builds one college: a department, a year, a semester, two sections, a subject, an admin and two teachers. */
abstract class FlowTestBase {

    static final String PW = "Correct-Horse-9";

    @Autowired MockMvc mvc;
    @Autowired TestDb db;
    @Autowired UserService userService;
    @Autowired UserRepository userRepo;
    @Autowired StudentRepository studentRepo;
    @Autowired DepartmentRepository deptRepo;
    @Autowired AcademicYearRepository yearRepo;
    @Autowired SemesterRepository semRepo;
    @Autowired SectionRepository sectionRepo;
    @Autowired SubjectRepository subjectRepo;
    @Autowired TeacherAssignmentRepository assignRepo;
    @Autowired FeedbackSessionRepository sessionRepo;
    @Autowired SessionQuestionRepository questionRepo;
    @Autowired AuditLogRepository auditRepo;
    @Autowired LoginAttemptService attempts;
    @Autowired AppTime time;

    Department dept;
    AcademicYear year;
    Semester sem;
    Section secA;
    Section secB;
    Subject subject;
    User admin;
    User teacher1;
    User teacher2;

    @BeforeEach
    void baseSetUp() {
        db.clean();
        attempts.reset();
        dept = deptRepo.save(new Department("CSE", "Computer Science"));
        year = yearRepo.save(new AcademicYear("2026-27", LocalDate.of(2026, 6, 1), LocalDate.of(2027, 5, 31)));
        sem = semRepo.save(new Semester(year, 1, "Semester 1", LocalDate.of(2026, 6, 1),
                LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 5)));
        secA = sectionRepo.save(new Section(dept, sem, "A"));
        secB = sectionRepo.save(new Section(dept, sem, "B"));
        subject = subjectRepo.save(new Subject(dept, sem, "CS101", "Data Structures"));
        admin = userService.createAdmin("admin1", PW, "Admin One", AdminLevel.MAIN, false);
        teacher1 = userService.createUser("teacher1", PW, "Teacher One", RoleName.TEACHER,
                UserStatus.ACTIVE, false, "9876543210", null, dept);
        teacher2 = userService.createUser("teacher2", PW, "Teacher Two", RoleName.TEACHER,
                UserStatus.ACTIVE, false, "9876543211", null, dept);
        assignRepo.save(new TeacherAssignment(teacher1, subject, secA));
    }

    @AfterEach
    void baseTearDown() {
        db.clean();
    }

    Student student(String usn, Section section) {
        User u = userService.createUser(usn, PW, "Student " + usn, RoleName.STUDENT);
        return studentRepo.save(new Student(u, "Student " + usn, section, 2026, null, null, null));
    }

    /** A session with four questions: rating (required), yes/no (required), choice (optional), written (optional). */
    FeedbackSession makeSession(String code, Instant opens, Instant closes) {
        int eligible = (int) studentRepo.countActiveInSection(secA.getId());
        FeedbackSession s = sessionRepo.save(new FeedbackSession(code, "Midterm feedback", teacher1, subject, secA,
                opens, closes, eligible));
        questionRepo.save(new SessionQuestion(s.getId(), "Teaching quality", "The teacher explains clearly.",
                QuestionType.RATING, null, true, 10, false));
        questionRepo.save(new SessionQuestion(s.getId(), "Overall", "Would you recommend this class?",
                QuestionType.YES_NO, null, true, 20, false));
        questionRepo.save(new SessionQuestion(s.getId(), "Pace", "How is the pace?", QuestionType.MCQ,
                "Slow|Right|Fast", false, 30, false));
        questionRepo.save(new SessionQuestion(s.getId(), "Additional feedback", "Anything else?",
                QuestionType.TEXT, null, false, 40, false));
        return s;
    }

    FeedbackSession activeSession(String code) {
        Instant now = time.now();
        return makeSession(code, now.minus(Duration.ofHours(1)), now.plus(Duration.ofHours(47)));
    }

    FeedbackSession endedSession(String code) {
        Instant now = time.now();
        return makeSession(code, now.minus(Duration.ofDays(3)), now.minus(Duration.ofDays(1)));
    }

    List<SessionQuestion> questionsOf(FeedbackSession s) {
        return new ArrayList<>(questionRepo.findBySessionIdOrderByDisplayOrderAscIdAsc(s.getId()));
    }
}
