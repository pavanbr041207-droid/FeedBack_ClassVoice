package com.classvoice.web;

import com.classvoice.domain.FeedbackSession;
import com.classvoice.domain.SessionQuestion;
import com.classvoice.domain.SessionStatus;
import com.classvoice.domain.Student;
import com.classvoice.repo.UserRepository;
import com.classvoice.security.RoleHomeSuccessHandler;
import com.classvoice.security.RoleRoutes;
import com.classvoice.service.FeedbackSessionService;
import com.classvoice.service.QrService;
import com.classvoice.service.StudentService;
import com.classvoice.service.SubmissionService;
import com.classvoice.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * The permanent session URL (/s/CODE) and the student submission flow.
 * The URL always loads: ended sessions say "Session Ended! You are late.", never a broken page.
 */
@Controller
@RequestMapping("/s/{code}")
public class SessionPublicController {

    public record ReviewLine(String question, String answer) {

        public String getQuestion() {
            return question;
        }

        public String getAnswer() {
            return answer;
        }
    }

    private static final String PENDING = "cv.pending.";
    private static final String CAPTCHA = "cv.captcha.";

    private final TransientStore transientStore;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final FeedbackSessionService sessions;
    private final SubmissionService submissions;
    private final StudentService students;
    private final UserRepository users;
    private final QrService qr;
    private final ShareLinks links;

    public SessionPublicController(FeedbackSessionService sessions, SubmissionService submissions,
                                   StudentService students, UserRepository users, QrService qr, ShareLinks links,
                                   TransientStore transientStore) {
        this.transientStore = transientStore;
        this.sessions = sessions;
        this.submissions = submissions;
        this.students = students;
        this.users = users;
        this.qr = qr;
        this.links = links;
    }

    @GetMapping
    public String open(@PathVariable String code, Authentication auth, HttpSession session,
                       HttpServletResponse response, Model model) {
        FeedbackSession s = sessions.findByCode(code).orElse(null);
        if (s == null) {
            response.setStatus(404);
            return "session/notfound";
        }
        model.addAttribute("s", s);
        SessionStatus status = sessions.status(s);
        switch (status) {
            case ENDED:
                return "session/ended";
            case CANCELLED:
                return "session/unavailable";
            case NOT_STARTED:
                return "session/not-started";
            default:
                break;
        }
        if (auth == null || auth instanceof AnonymousAuthenticationToken) {
            session.setAttribute(RoleHomeSuccessHandler.NEXT_ATTR, "/s/" + s.getCode());
            return "redirect:/login?next";
        }
        if (!"/student/home".equals(RoleRoutes.homeFor(auth.getAuthorities()))) {
            return "session/students-only";
        }
        Student student = student(auth);
        SubmissionService.Access access = submissions.access(s, student);
        switch (access) {
            case ALREADY_SUBMITTED:
                return "session/already";
            case NOT_ELIGIBLE:
                return "session/not-eligible";
            case OK:
                return form(s, session, model, Map.of(), Map.of(), null);
            default:
                return "redirect:/s/" + s.getCode();
        }
    }

    @GetMapping("/qr.png")
    public ResponseEntity<byte[]> qrPng(@PathVariable String code, HttpServletRequest request) {
        FeedbackSession s = sessions.findByCode(code).orElse(null);
        if (s == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok().contentType(MediaType.IMAGE_PNG)
                .cacheControl(CacheControl.maxAge(java.time.Duration.ofHours(1)).cachePublic())
                .body(qr.png(links.url(request, s.getCode()), 360));
    }

    @PostMapping("/review")
    public String review(@PathVariable String code, Authentication auth, HttpSession session,
                         HttpServletRequest request, Model model) {
        FeedbackSession s = sessions.findByCode(code).orElse(null);
        if (s == null) {
            return "redirect:/";
        }
        Student student = student(auth);
        if (submissions.access(s, student) != SubmissionService.Access.OK) {
            return "redirect:/s/" + s.getCode();
        }
        List<SessionQuestion> qs = sessions.questions(s.getId());
        Map<Long, String> raw = rawAnswers(qs, request);
        SubmissionService.Validation validation = submissions.validate(qs, raw);
        Map<Long, String> errors = new LinkedHashMap<>(validation.errors());
        boolean captchaOk = checkCaptcha(session, s.getCode(), request.getParameter("captcha"));
        if (!validation.valid() || !captchaOk) {
            return form(s, session, model, raw, errors, captchaOk ? null : "Please answer the sum correctly.");
        }
        transientStore.remove(session.getAttribute(PENDING + s.getCode()));
        session.setAttribute(PENDING + s.getCode(), transientStore.put(new HashMap<>(raw)));
        List<ReviewLine> lines = new ArrayList<>();
        for (SessionQuestion q : qs) {
            SubmissionService.AnswerValue a = validation.answers().get(q.getId());
            String shown = a == null ? "(no answer)"
                    : a.rating() != null ? a.rating() + " / 5" : a.choice() != null ? a.choice() : a.text();
            lines.add(new ReviewLine(q.getQuestionText(), shown));
        }
        model.addAttribute("s", s);
        model.addAttribute("lines", lines);
        return "session/confirm";
    }

    @SuppressWarnings("unchecked")
    @PostMapping("/submit")
    public String submit(@PathVariable String code, Authentication auth, HttpSession session, Model model) {
        FeedbackSession s = sessions.findByCode(code).orElse(null);
        if (s == null) {
            return "redirect:/";
        }
        Object pending = transientStore.get(session.getAttribute(PENDING + s.getCode()));
        if (!(pending instanceof Map)) {
            // a repeated click or a refresh: show the real state (already submitted, ended, or the form)
            return "redirect:/s/" + s.getCode();
        }
        model.addAttribute("s", s);
        try {
            submissions.submit(s.getCode(), student(auth), (Map<Long, String>) pending);
            dropPending(session, s.getCode());
            return "session/success";
        } catch (SubmissionService.AlreadySubmittedException e) {
            dropPending(session, s.getCode());
            return "session/already";
        } catch (SubmissionService.NotOpenException e) {
            dropPending(session, s.getCode());
            return "redirect:/s/" + s.getCode();
        } catch (SubmissionService.InvalidAnswersException e) {
            dropPending(session, s.getCode());
            return "redirect:/s/" + s.getCode();
        }
    }

    // ---------- helpers ----------

    private void dropPending(HttpSession session, String code) {
        transientStore.remove(session.getAttribute(PENDING + code));
        session.removeAttribute(PENDING + code);
    }

    private String form(FeedbackSession s, HttpSession session, Model model, Map<Long, String> raw,
                        Map<Long, String> errors, String captchaError) {
        model.addAttribute("s", s);
        model.addAttribute("questions", sessions.questions(s.getId()));
        model.addAttribute("raw", raw);
        model.addAttribute("errors", errors);
        model.addAttribute("captchaError", captchaError);
        model.addAttribute("captchaQuestion", newCaptcha(session, s.getCode()));
        return "session/form";
    }

    private Student student(Authentication auth) {
        if (auth == null) {
            return null;
        }
        return users.findByUsername(UserService.normalize(auth.getName()))
                .map(u -> students.forUser(u.getId())).orElse(null);
    }

    private static Map<Long, String> rawAnswers(List<SessionQuestion> qs, HttpServletRequest request) {
        Map<Long, String> raw = new LinkedHashMap<>();
        for (SessionQuestion q : qs) {
            String v = request.getParameter("q_" + q.getId());
            if (v != null) {
                raw.put(q.getId(), v);
            }
        }
        return raw;
    }

    private static String newCaptcha(HttpSession session, String code) {
        int a = RANDOM.nextInt(9) + 1;
        int b = RANDOM.nextInt(9) + 1;
        session.setAttribute(CAPTCHA + code, a + b);
        return a + " + " + b + " = ?";
    }

    private static boolean checkCaptcha(HttpSession session, String code, String given) {
        Object expected = session.getAttribute(CAPTCHA + code);
        session.removeAttribute(CAPTCHA + code);
        return expected instanceof Integer i && given != null && given.trim().equals(String.valueOf(i));
    }
}
