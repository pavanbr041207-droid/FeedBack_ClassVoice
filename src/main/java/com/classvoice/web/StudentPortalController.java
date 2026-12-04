package com.classvoice.web;

import com.classvoice.domain.FeedbackParticipation;
import com.classvoice.domain.FeedbackSession;
import com.classvoice.domain.SessionStatus;
import com.classvoice.domain.Student;
import com.classvoice.domain.User;
import com.classvoice.repo.UserRepository;
import com.classvoice.service.FeedbackSessionService;
import com.classvoice.service.StudentService;
import com.classvoice.service.SubmissionService;
import com.classvoice.service.UserService;
import java.security.Principal;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class StudentPortalController {

    public record HistoryRow(FeedbackSession session, java.time.Instant submittedAt) {

        public FeedbackSession getSession() {
            return session;
        }

        public java.time.Instant getSubmittedAt() {
            return submittedAt;
        }
    }

    private final UserRepository users;
    private final StudentService students;
    private final FeedbackSessionService sessions;
    private final SubmissionService submissions;

    public StudentPortalController(UserRepository users, StudentService students, FeedbackSessionService sessions,
                                   SubmissionService submissions) {
        this.users = users;
        this.students = students;
        this.sessions = sessions;
        this.submissions = submissions;
    }

    @GetMapping("/student/home")
    public String home(Principal principal, Model model) {
        User user = users.findByUsername(UserService.normalize(principal.getName())).orElse(null);
        Student student = user == null ? null : students.forUser(user.getId());
        model.addAttribute("username", principal.getName());
        model.addAttribute("student", student);
        List<FeedbackSession> active = new ArrayList<>();
        List<FeedbackSession> upcoming = new ArrayList<>();
        List<HistoryRow> history = new ArrayList<>();
        if (student != null) {
            for (FeedbackSession s : sessions.forSection(student.getSection().getId())) {
                SessionStatus st = sessions.status(s);
                if (st == SessionStatus.NOT_STARTED) {
                    upcoming.add(s);
                } else if (st == SessionStatus.ACTIVE
                        && submissions.access(s, student) == SubmissionService.Access.OK) {
                    active.add(s);
                }
            }
            for (FeedbackParticipation p : submissions.historyOf(student)) {
                history.add(new HistoryRow(sessions.get(p.getSessionId()), p.getSubmittedAt()));
            }
        }
        model.addAttribute("active", active);
        model.addAttribute("upcoming", upcoming);
        model.addAttribute("history", history);
        return "student/home";
    }
}
