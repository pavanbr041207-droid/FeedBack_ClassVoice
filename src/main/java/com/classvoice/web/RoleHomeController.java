package com.classvoice.web;

import com.classvoice.domain.RoleName;
import com.classvoice.domain.SessionStatus;
import com.classvoice.domain.UserStatus;
import com.classvoice.repo.AcademicYearRepository;
import com.classvoice.repo.DepartmentRepository;
import com.classvoice.repo.SectionRepository;
import com.classvoice.repo.SemesterRepository;
import com.classvoice.repo.StudentRepository;
import com.classvoice.repo.SubjectRepository;
import com.classvoice.repo.TeacherAssignmentRepository;
import com.classvoice.repo.UserRepository;
import com.classvoice.service.FeedbackSessionService;
import java.security.Principal;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** Admin dashboard. Teacher and student dashboards have their own controllers. */
@Controller
public class RoleHomeController {

    public record Step(String label, boolean done, String url) {
        public String getLabel() {
            return label;
        }

        public boolean isDone() {
            return done;
        }

        public String getUrl() {
            return url;
        }
    }

    private final UserRepository users;
    private final FeedbackSessionService sessions;
    private final DepartmentRepository departments;
    private final AcademicYearRepository years;
    private final SemesterRepository semesters;
    private final SectionRepository sections;
    private final SubjectRepository subjects;
    private final TeacherAssignmentRepository assignments;
    private final StudentRepository students;
    private final boolean demoEnabled;

    public RoleHomeController(UserRepository users, FeedbackSessionService sessions, DepartmentRepository departments,
                              AcademicYearRepository years, SemesterRepository semesters, SectionRepository sections,
                              SubjectRepository subjects, TeacherAssignmentRepository assignments,
                              StudentRepository students, @Value("${classvoice.demo.enabled:false}") boolean demoEnabled) {
        this.users = users;
        this.sessions = sessions;
        this.departments = departments;
        this.years = years;
        this.semesters = semesters;
        this.sections = sections;
        this.subjects = subjects;
        this.assignments = assignments;
        this.students = students;
        this.demoEnabled = demoEnabled;
    }

    @GetMapping("/admin/home")
    public String admin(Principal principal, Model model) {
        model.addAttribute("username", principal.getName());
        long activeTeachers = users.countByRole_NameAndStatus(RoleName.TEACHER, UserStatus.ACTIVE);
        model.addAttribute("activeStudents", users.countByRole_NameAndStatus(RoleName.STUDENT, UserStatus.ACTIVE));
        model.addAttribute("activeTeachers", activeTeachers);
        model.addAttribute("pendingTeachers", users.countByRole_NameAndStatus(RoleName.TEACHER, UserStatus.PENDING_APPROVAL));
        long active = sessions.all().stream().filter(s -> sessions.status(s) == SessionStatus.ACTIVE).count();
        model.addAttribute("activeSessions", active);
        long departmentCount = departments.count();
        model.addAttribute("departmentCount", departmentCount);
        List<Step> checklist = List.of(
                new Step("Add departments", departmentCount > 0, "/admin/departments"),
                new Step("Create the academic year", years.count() > 0, "/admin/quick-start"),
                new Step("Create semesters", semesters.count() > 0, "/admin/quick-start"),
                new Step("Create sections", sections.count() > 0, "/admin/quick-start"),
                new Step("Add subjects", subjects.count() > 0, "/admin/subjects"),
                new Step("Approve a teacher", activeTeachers > 0, "/admin/teachers"),
                new Step("Assign teachers to subjects", assignments.count() > 0, "/admin/assignments"),
                new Step("Add students", students.count() > 0, "/admin/students"));
        model.addAttribute("checklist", checklist);
        model.addAttribute("checklistDone", checklist.stream().allMatch(Step::done));
        model.addAttribute("demoEnabled", demoEnabled);
        return "admin/home";
    }
}
