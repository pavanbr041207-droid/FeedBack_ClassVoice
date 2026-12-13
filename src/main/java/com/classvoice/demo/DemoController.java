package com.classvoice.demo;

import com.classvoice.service.QrService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * The public demo pages (S-15). No sign-in, no real data. Exists only on the demo deployment.
 * See docs/CONTRACT_S15.md for every route, form field and model attribute used by the templates.
 */
@Controller
@RequestMapping("/demo")
@ConditionalOnProperty(name = "classvoice.demo-site.enabled", havingValue = "true")
public class DemoController {

    /** The five looks of the feedback page (one template, demo/feedback). */
    public enum State {
        OPEN, THANKS, ALREADY, NOT_FOUND, CLOSED
    }

    private final DemoSiteService service;
    private final DemoReportService reports;
    private final DemoLinks links;
    private final DemoSubmitCookie doneCookie;
    private final QrService qr;

    public DemoController(DemoSiteService service, DemoReportService reports, DemoLinks links,
                          DemoSubmitCookie doneCookie, QrService qr) {
        this.service = service;
        this.reports = reports;
        this.links = links;
        this.doneCookie = doneCookie;
        this.qr = qr;
    }

    // ---------- landing ----------

    @GetMapping({"", "/"})
    public String home() {
        return "demo/home";
    }

    // ---------- teacher side ----------

    @GetMapping("/teacher")
    public String teacherForm(Model model) {
        model.addAttribute("form", new DemoCreateForm());
        return createForm(model);
    }

    @PostMapping("/teacher/sessions")
    public String createSession(@ModelAttribute("form") DemoCreateForm form, BindingResult result,
                                @RequestParam(required = false) String website, Model model) {
        if (website != null && !website.isBlank()) {
            // the hidden field is filled in only by bots
            return "redirect:/demo";
        }
        if (DemoCatalog.subject(form.getDemoSubject()).isEmpty()) {
            result.rejectValue("demoSubject", "demo.subject", "Please choose a subject.");
        }
        if (DemoCatalog.section(form.getDemoSection()).isEmpty()) {
            result.rejectValue("demoSection", "demo.section", "Please choose a section.");
        }
        String title = form.getSessionTitle() == null ? "" : form.getSessionTitle().trim();
        if (title.length() > DemoSiteService.MAX_TITLE) {
            result.rejectValue("sessionTitle", "demo.title",
                    "Please keep the title under " + DemoSiteService.MAX_TITLE + " characters.");
        }
        String durationText = form.getSessionDuration() == null || form.getSessionDuration().isBlank()
                ? String.valueOf(DemoCatalog.DEFAULT_DURATION_MINUTES) : form.getSessionDuration().trim();
        Integer minutes = DemoCatalog.durationMinutes(durationText).orElse(null);
        if (minutes == null) {
            result.rejectValue("sessionDuration", "demo.duration", "Please choose how long the session stays open.");
        }
        if (!result.hasErrors()) {
            try {
                DemoSession created = service.createSession(title, form.getDemoSubject(), form.getDemoSection(),
                        minutes);
                return "redirect:/demo/teacher/created/" + created.reportToken();
            } catch (DemoSiteService.InvalidInputException e) {
                result.reject("demo.invalid", e.getMessage());
            } catch (DemoSiteService.DemoFullException e) {
                result.reject("demo.full",
                        "The demo is full right now. Old demo data is deleted automatically, so please try again later.");
            }
        }
        return createForm(model);
    }

    @GetMapping("/teacher/created/{token}")
    public String created(@PathVariable String token, HttpServletRequest request, HttpServletResponse response,
                          Model model) {
        DemoSession s = service.findByToken(token).orElse(null);
        if (s == null) {
            return notFoundPage(response);
        }
        response.setHeader("Cache-Control", "no-store");
        model.addAttribute("s", s);
        model.addAttribute("sessionTitle", s.title());
        model.addAttribute("feedbackCode", s.code());
        model.addAttribute("feedbackUrl", links.feedbackUrl(request, s.code()));
        model.addAttribute("feedbackPath", "/demo/feedback/" + s.code());
        model.addAttribute("qrImage", "/demo/feedback/" + s.code() + "/qr.png");
        model.addAttribute("reportUrl", links.reportUrl(request, s.reportToken()));
        model.addAttribute("reportPath", "/demo/report/" + s.reportToken());
        model.addAttribute("teacherCode", s.teacherCode());
        model.addAttribute("teacherCodeDisplay", s.getTeacherCodeDisplay());
        model.addAttribute("closesAt", s.closesAt());
        model.addAttribute("sessionOpen", service.isOpen(s));
        model.addAttribute("keptUntil", service.keptUntil(s));
        return "demo/teacher-created";
    }

    @GetMapping("/report/{token}")
    public String report(@PathVariable String token, HttpServletRequest request, HttpServletResponse response,
                         Model model) {
        DemoSession s = service.findByToken(token).orElse(null);
        if (s == null) {
            return notFoundPage(response);
        }
        response.setHeader("Cache-Control", "no-store");
        DemoReport report = reports.build(s);
        model.addAttribute("s", s);
        model.addAttribute("report", report);
        model.addAttribute("feedbackCount", report.submissions());
        model.addAttribute("feedbackUrl", links.feedbackUrl(request, s.code()));
        model.addAttribute("feedbackPath", "/demo/feedback/" + s.code());
        model.addAttribute("qrImage", "/demo/feedback/" + s.code() + "/qr.png");
        model.addAttribute("sessionOpen", service.isOpen(s));
        model.addAttribute("closesAt", s.closesAt());
        model.addAttribute("keptUntil", service.keptUntil(s));
        return "demo/report";
    }

    /** The teacher closes the session from the report page. */
    @PostMapping("/report/{token}/end")
    public String endFromReport(@PathVariable String token, HttpServletResponse response) {
        DemoSession s = service.findByToken(token).orElse(null);
        if (s == null) {
            return notFoundPage(response);
        }
        service.endNow(s);
        return "redirect:/demo/report/" + s.reportToken();
    }

    // ---------- teacher Reports page: open a report with the teacher code ----------

    @GetMapping("/teacher/reports")
    public String reportsPage(Model model) {
        model.addAttribute("teacherCode", "");
        model.addAttribute("teacherCodeError", null);
        model.addAttribute("openSession", false);
        return "demo/teacher-reports";
    }

    /** A closed session goes straight to its report. An open one asks: end it and open the report, or just look. */
    @PostMapping("/teacher/reports")
    public String reportsLookup(@RequestParam(required = false) String teacherCode, Model model) {
        DemoSession s = service.findByTeacherCode(teacherCode).orElse(null);
        if (s == null) {
            return reportsNotFound(model, teacherCode);
        }
        if (!service.isOpen(s)) {
            return "redirect:/demo/report/" + s.reportToken();
        }
        model.addAttribute("teacherCode", s.teacherCode());
        model.addAttribute("teacherCodeError", null);
        model.addAttribute("openSession", true);
        model.addAttribute("s", s);
        model.addAttribute("closesAt", s.closesAt());
        model.addAttribute("responseCount", service.countSubmissions(s.code()));
        return "demo/teacher-reports";
    }

    @PostMapping("/teacher/reports/end")
    public String reportsEnd(@RequestParam(required = false) String teacherCode, Model model) {
        DemoSession s = service.findByTeacherCode(teacherCode).orElse(null);
        if (s == null) {
            return reportsNotFound(model, teacherCode);
        }
        service.endNow(s);
        return "redirect:/demo/report/" + s.reportToken();
    }

    // ---------- student side ----------

    @GetMapping("/student")
    public String studentPage(@RequestParam(required = false) String code, Model model) {
        if (code == null || code.isBlank()) {
            model.addAttribute("code", "");
            model.addAttribute("codeError", null);
            return "demo/student-enter";
        }
        return enter(code, model);
    }

    @PostMapping("/student/enter")
    public String studentEnter(@RequestParam(required = false) String code, Model model) {
        return enter(code, model);
    }

    private String enter(String code, Model model) {
        String typed = code == null ? "" : code.trim();
        DemoSession s = service.findByCode(typed).orElse(null);
        if (s == null) {
            model.addAttribute("code", typed);
            model.addAttribute("codeError",
                    typed.isEmpty() ? "Please type the feedback code." : "No demo session has that code. Check it and try again.");
            return "demo/student-enter";
        }
        return "redirect:/demo/feedback/" + s.code();
    }

    @GetMapping("/feedback/{code}")
    public String feedbackForm(@PathVariable String code, HttpServletRequest request, HttpServletResponse response,
                               Model model) {
        DemoSession s = service.findByCode(code).orElse(null);
        if (s == null) {
            response.setStatus(404);
            return state(model, State.NOT_FOUND, null);
        }
        if (!service.isOpen(s)) {
            return state(model, State.CLOSED, s);
        }
        if (doneCookie.has(request, s.code())) {
            return state(model, State.ALREADY, s);
        }
        return openForm(s, model, Map.of(), Map.of());
    }

    /** Step 1 of 2: check the answers and show them for confirmation. Nothing is stored yet. */
    @PostMapping("/feedback/{code}/review")
    public String review(@PathVariable String code, @RequestParam(required = false) String website,
                         HttpServletRequest request, HttpServletResponse response, Model model) {
        DemoSession s = service.findByCode(code).orElse(null);
        if (s == null) {
            response.setStatus(404);
            return state(model, State.NOT_FOUND, null);
        }
        if (!service.isOpen(s)) {
            return state(model, State.CLOSED, s);
        }
        if (doneCookie.has(request, s.code())) {
            return state(model, State.ALREADY, s);
        }
        if (website != null && !website.isBlank()) {
            return "redirect:/demo/feedback/" + s.code() + "/thanks";
        }
        Map<Integer, String> raw = rawAnswers(request);
        DemoSiteService.Validation validation = service.validate(raw);
        if (!validation.valid()) {
            return openForm(s, model, raw, validation.errors());
        }
        model.addAttribute("s", s);
        model.addAttribute("lines", reviewLines(validation.answers()));
        return "demo/feedback-review";
    }

    /** Step 2 of 2: the review page sends the answers again (hidden fields); they are checked again and stored. */
    @PostMapping("/feedback/{code}/submit")
    public String submit(@PathVariable String code, HttpServletRequest request, HttpServletResponse response,
                         Model model) {
        DemoSession s = service.findByCode(code).orElse(null);
        if (s == null) {
            response.setStatus(404);
            return state(model, State.NOT_FOUND, null);
        }
        if (!service.isOpen(s)) {
            return state(model, State.CLOSED, s);
        }
        if (doneCookie.has(request, s.code())) {
            return state(model, State.ALREADY, s);
        }
        Map<Integer, String> raw = rawAnswers(request);
        DemoSiteService.Validation validation = service.validate(raw);
        if (!validation.valid()) {
            return openForm(s, model, raw, validation.errors());
        }
        switch (service.submit(s.code(), validation.answers())) {
            case NOT_FOUND:
                response.setStatus(404);
                return state(model, State.NOT_FOUND, null);
            case FULL:
            case CLOSED:
                return state(model, State.CLOSED, s);
            default:
                doneCookie.add(request, response, s.code());
                return "redirect:/demo/feedback/" + s.code() + "/thanks";
        }
    }

    @GetMapping("/feedback/{code}/thanks")
    public String thanks(@PathVariable String code, HttpServletResponse response, Model model) {
        DemoSession s = service.findByCode(code).orElse(null);
        if (s == null) {
            response.setStatus(404);
            return state(model, State.NOT_FOUND, null);
        }
        return state(model, State.THANKS, s);
    }

    @GetMapping("/feedback/{code}/qr.png")
    public ResponseEntity<byte[]> qrPng(@PathVariable String code, HttpServletRequest request) {
        DemoSession s = service.findByCode(code).orElse(null);
        if (s == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok().contentType(MediaType.IMAGE_PNG)
                .cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePublic())
                .body(qr.png(links.feedbackUrl(request, s.code()), 360));
    }

    // ---------- the "too many requests" page (the rate limit filter forwards here) ----------

    @RequestMapping("/error/429")
    public String tooManyRequests(HttpServletResponse response, Model model) {
        response.setStatus(429);
        model.addAttribute("retryAfterSeconds", 60);
        return "demo/error-429";
    }

    // ---------- helpers ----------

    private String reportsNotFound(Model model, String typed) {
        model.addAttribute("teacherCode", typed == null ? "" : typed.trim());
        model.addAttribute("teacherCodeError", typed == null || typed.isBlank()
                ? "Please type your teacher code."
                : "No demo session has that teacher code. Check it and try again. (The student code does not open reports.)");
        model.addAttribute("openSession", false);
        return "demo/teacher-reports";
    }

    private String createForm(Model model) {
        model.addAttribute("demoSubjects", DemoCatalog.SUBJECTS);
        model.addAttribute("demoSections", DemoCatalog.SECTIONS);
        model.addAttribute("demoDurations", DemoCatalog.DURATIONS);
        return "demo/teacher-create";
    }

    private String openForm(DemoSession s, Model model, Map<Integer, String> raw, Map<Integer, String> errors) {
        model.addAttribute("s", s);
        model.addAttribute("state", State.OPEN);
        model.addAttribute("questions", DemoQuestions.ALL);
        model.addAttribute("raw", raw);
        model.addAttribute("errors", errors);
        return "demo/feedback";
    }

    private String state(Model model, State state, DemoSession s) {
        model.addAttribute("state", state);
        if (s != null) {
            model.addAttribute("s", s);
        }
        return "demo/feedback";
    }

    private static List<DemoReviewLine> reviewLines(Map<Integer, DemoSiteService.AnswerValue> answers) {
        List<DemoReviewLine> lines = new ArrayList<>();
        for (DemoQuestion q : DemoQuestions.ALL) {
            DemoSiteService.AnswerValue a = answers.get(q.no());
            if (a == null) {
                lines.add(new DemoReviewLine(q.questionText(), "No answer", null, null));
            } else if (a.rating() != null) {
                lines.add(new DemoReviewLine(q.questionText(), a.rating() + " / 5", "q_" + q.no(),
                        String.valueOf(a.rating())));
            } else if (a.choice() != null) {
                lines.add(new DemoReviewLine(q.questionText(), a.choice(), "q_" + q.no(), a.choice()));
            } else {
                lines.add(new DemoReviewLine(q.questionText(), a.text(), "q_" + q.no(), a.text()));
            }
        }
        return lines;
    }

    private static Map<Integer, String> rawAnswers(HttpServletRequest request) {
        Map<Integer, String> raw = new LinkedHashMap<>();
        for (DemoQuestion q : DemoQuestions.ALL) {
            String v = request.getParameter("q_" + q.no());
            if (v != null) {
                raw.put(q.no(), v);
            }
        }
        return raw;
    }

    private static String notFoundPage(HttpServletResponse response) {
        response.setStatus(404);
        return "demo/error-notfound";
    }
}
