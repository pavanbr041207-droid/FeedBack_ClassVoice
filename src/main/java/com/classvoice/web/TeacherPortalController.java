package com.classvoice.web;

import com.classvoice.domain.FeedbackSession;
import com.classvoice.domain.SessionStatus;
import com.classvoice.domain.User;
import com.classvoice.repo.UserRepository;
import com.classvoice.service.AssignmentService;
import com.classvoice.service.FeedbackSessionService;
import com.classvoice.service.UserService;
import java.security.Principal;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class TeacherPortalController {

    private final UserRepository users;
    private final AssignmentService assignments;
    private final FeedbackSessionService sessions;

    public TeacherPortalController(UserRepository users, AssignmentService assignments, FeedbackSessionService sessions) {
        this.users = users;
        this.assignments = assignments;
        this.sessions = sessions;
    }

    @GetMapping("/teacher/home")
    public String home(Principal principal, Model model) {
        User teacher = users.findByUsername(UserService.normalize(principal.getName())).orElse(null);
        List<SessionRow> active = new ArrayList<>();
        List<SessionRow> upcoming = new ArrayList<>();
        List<SessionRow> closed = new ArrayList<>();
        if (teacher != null) {
            model.addAttribute("assignments", assignments.forTeacher(teacher.getId()));
            for (FeedbackSession s : sessions.forTeacher(teacher.getId())) {
                SessionStatus st = sessions.status(s);
                SessionRow row = new SessionRow(s, st, sessions.submissionCount(s.getId()));
                switch (st) {
                    case ACTIVE -> active.add(row);
                    case NOT_STARTED -> upcoming.add(row);
                    default -> closed.add(row);
                }
            }
        } else {
            model.addAttribute("assignments", List.of());
        }
        model.addAttribute("teacher", teacher);
        model.addAttribute("username", principal.getName());
        model.addAttribute("active", active);
        model.addAttribute("upcoming", upcoming);
        model.addAttribute("closed", closed);
        return "teacher/home";
    }
}
