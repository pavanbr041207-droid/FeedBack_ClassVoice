package com.classvoice.web;

import com.classvoice.domain.FeedbackSession;
import com.classvoice.domain.SessionStatus;
import com.classvoice.service.DepartmentService;
import com.classvoice.service.FeedbackSessionService;
import com.classvoice.service.ReportService;
import com.classvoice.service.SemesterService;
import com.classvoice.service.CsvUtil;
import java.security.Principal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

/** Reports. A session report is visible only after the session has ended, and only to its teacher or an admin. */
@Controller
public class ReportController {

    private final ReportService reports;
    private final FeedbackSessionService sessions;
    private final DepartmentService departments;
    private final SemesterService semesters;
    private final ActorResolver actors;

    public ReportController(ReportService reports, FeedbackSessionService sessions, DepartmentService departments,
                            SemesterService semesters, ActorResolver actors) {
        this.reports = reports;
        this.sessions = sessions;
        this.departments = departments;
        this.semesters = semesters;
        this.actors = actors;
    }

    @GetMapping("/reports/session/{id}")
    public String session(@PathVariable Long id, Authentication auth, Model model) {
        FeedbackSession s = authorised(id, auth);
        model.addAttribute("report", reports.build(s));
        model.addAttribute("isAdmin", isAdmin(auth));
        return "reports/session";
    }

    @GetMapping("/reports/session/{id}/export.csv")
    public ResponseEntity<byte[]> export(@PathVariable Long id, Authentication auth) {
        FeedbackSession s = authorised(id, auth);
        return AdminStudentController.csv("report-" + s.getCode() + ".csv", reports.csv(reports.build(s)));
    }

    @GetMapping("/teacher/reports")
    public String teacherReports(Principal principal, Model model) {
        Long teacherId = actors.id(principal);
        model.addAttribute("rows", teacherId == null ? List.of() : reports.endedRows(teacherId, null, null));
        return "teacher/reports";
    }

    @GetMapping("/admin/reports")
    public String adminReports(@RequestParam(required = false) Long departmentId,
                               @RequestParam(required = false) Long semesterId, Model model) {
        List<ReportService.Row> rows = reports.endedRows(null, departmentId, semesterId);
        model.addAttribute("rows", rows);
        model.addAttribute("departmentRows", reports.byDepartment(rows));
        model.addAttribute("departments", departments.all());
        model.addAttribute("semesters", semesters.all());
        model.addAttribute("selectedDepartmentId", departmentId);
        model.addAttribute("selectedSemesterId", semesterId);
        return "admin/reports";
    }

    @GetMapping("/admin/reports/export.csv")
    public ResponseEntity<byte[]> adminExport(@RequestParam(required = false) Long departmentId,
                                              @RequestParam(required = false) Long semesterId) {
        StringBuilder sb = new StringBuilder(CsvUtil.line(List.of("session", "teacher", "department", "semester",
                "section", "subject", "eligible", "submissions", "participation_percent", "overall_average")));
        for (ReportService.Row r : reports.endedRows(null, departmentId, semesterId)) {
            FeedbackSession s = r.session();
            sb.append(CsvUtil.line(List.of(s.getTitle(),
                    s.getTeacher().getDisplayName() == null ? s.getTeacher().getUsername() : s.getTeacher().getDisplayName(),
                    s.getSection().getDepartment().getCode(), s.getSection().getSemester().getDisplayName(),
                    s.getSection().getName(), s.getSubject().getCode(), String.valueOf(r.eligible()),
                    String.valueOf(r.submissions()), String.valueOf(r.participationPercent()),
                    r.overallAverage() == null ? "" : String.valueOf(r.overallAverage()))));
        }
        return AdminStudentController.csv("college-report.csv", sb.toString());
    }

    private FeedbackSession authorised(Long id, Authentication auth) {
        FeedbackSession s = sessions.get(id);
        boolean admin = isAdmin(auth);
        boolean owner = auth != null && s.getTeacher().getUsername().equalsIgnoreCase(auth.getName());
        if (!admin && !owner) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        if (sessions.status(s) != SessionStatus.ENDED) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Reports open after the session ends");
        }
        return s;
    }

    private static boolean isAdmin(Authentication auth) {
        return auth != null && auth.getAuthorities().stream().anyMatch(a -> "ROLE_COLLEGE_ADMIN".equals(a.getAuthority()));
    }
}
