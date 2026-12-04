package com.classvoice.web;

import com.classvoice.domain.FeedbackSession;
import com.classvoice.domain.QuestionType;
import com.classvoice.domain.SessionStatus;
import com.classvoice.domain.TeacherAssignment;
import com.classvoice.service.AppTime;
import com.classvoice.service.AssignmentService;
import com.classvoice.service.FeedbackSessionService;
import com.classvoice.service.FieldValidationException;
import com.classvoice.service.NotFoundException;
import com.classvoice.service.QuestionBankService;
import jakarta.servlet.http.HttpServletRequest;
import java.security.Principal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/teacher/sessions")
public class TeacherSessionController {

    private static final String FORM = "teacher/session-form";
    private static final Set<String> FORM_FIELDS = Set.of("assignmentKey", "title", "opensAt", "closesAt");

    private final FeedbackSessionService sessions;
    private final AssignmentService assignments;
    private final QuestionBankService bank;
    private final AppTime time;
    private final ShareLinks links;
    private final ActorResolver actors;

    public TeacherSessionController(FeedbackSessionService sessions, AssignmentService assignments,
                                    QuestionBankService bank, AppTime time, ShareLinks links, ActorResolver actors) {
        this.sessions = sessions;
        this.assignments = assignments;
        this.bank = bank;
        this.time = time;
        this.links = links;
        this.actors = actors;
    }

    @GetMapping("/new")
    public String newForm(Principal principal, Model model) {
        SessionForm form = new SessionForm();
        form.setOpensAt(LocalDateTime.ofInstant(time.now(), time.zone()).withSecond(0).withNano(0));
        form.setClosesAt(LocalDateTime.ofInstant(time.now().plus(Duration.ofHours(72)), time.zone())
                .withSecond(0).withNano(0));
        model.addAttribute("form", form);
        choices(principal, model);
        return FORM;
    }

    @PostMapping
    public String create(@ModelAttribute("form") SessionForm form, BindingResult result, Principal principal,
                         Model model) {
        choices(principal, model);
        if (result.hasErrors()) {
            return FORM;
        }
        Long teacherId = actors.id(principal);
        try {
            String[] key = form.getAssignmentKey() == null ? new String[0] : form.getAssignmentKey().split(":");
            Long subjectId = key.length == 2 ? Long.valueOf(key[0]) : null;
            Long sectionId = key.length == 2 ? Long.valueOf(key[1]) : null;
            FeedbackSession s = sessions.create(teacherId, new FeedbackSessionService.NewSession(form.getTitle(),
                    subjectId, sectionId, time.toInstant(form.getOpensAt()), time.toInstant(form.getClosesAt()),
                    form.getQuestionIds(), customQuestions(form)));
            return "redirect:/teacher/sessions/" + s.getId();
        } catch (NumberFormatException e) {
            result.rejectValue("assignmentKey", "invalid", "Choose a subject and section");
        } catch (FieldValidationException e) {
            if (FORM_FIELDS.contains(e.getField())) {
                result.rejectValue(e.getField(), "invalid", e.getMessage());
            } else {
                result.reject("invalid", e.getMessage());
            }
        }
        return FORM;
    }

    @GetMapping("/{id}")
    public String details(@PathVariable Long id, Principal principal, HttpServletRequest request, Model model) {
        FeedbackSession s = owned(id, principal);
        SessionStatus status = sessions.status(s);
        model.addAttribute("fs", s);
        model.addAttribute("status", status);
        model.addAttribute("submissions", sessions.submissionCount(s.getId()));
        model.addAttribute("questions", sessions.questions(s.getId()));
        model.addAttribute("shareUrl", links.url(request, s.getCode()));
        Instant earliestClose = s.getOpensAt().plus(FeedbackSessionService.MIN_DURATION);
        model.addAttribute("canClose", status == SessionStatus.ACTIVE && !time.now().isBefore(earliestClose));
        model.addAttribute("earliestClose", earliestClose);
        model.addAttribute("canEdit", status == SessionStatus.NOT_STARTED);
        return "teacher/session-details";
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Principal principal, Model model, RedirectAttributes redirect) {
        FeedbackSession s = owned(id, principal);
        if (sessions.status(s) != SessionStatus.NOT_STARTED) {
            redirect.addFlashAttribute("problem", "A session can be edited only before it opens");
            return "redirect:/teacher/sessions/" + id;
        }
        editModel(model, s, "/teacher/sessions/" + id + "/edit", "/teacher/sessions/" + id);
        return "teacher/session-edit";
    }

    @PostMapping("/{id}/edit")
    public String edit(@PathVariable Long id, @ModelAttribute("form") SessionEditForm form, BindingResult result,
                       Principal principal, Model model) {
        FeedbackSession s = owned(id, principal);
        editModel(model, s, "/teacher/sessions/" + id + "/edit", "/teacher/sessions/" + id);
        try {
            sessions.update(actors.id(principal), false, id, form.getTitle(), time.toInstant(form.getOpensAt()),
                    time.toInstant(form.getClosesAt()));
            return "redirect:/teacher/sessions/" + id + "?edited";
        } catch (FieldValidationException e) {
            if (FORM_FIELDS.contains(e.getField())) {
                result.rejectValue(e.getField(), "invalid", e.getMessage());
            } else {
                result.reject("invalid", e.getMessage());
            }
            return "teacher/session-edit";
        }
    }

    private void editModel(Model model, FeedbackSession s, String action, String backUrl) {
        SessionEditForm form = new SessionEditForm();
        form.setTitle(s.getTitle());
        form.setOpensAt(LocalDateTime.ofInstant(s.getOpensAt(), time.zone()).withSecond(0).withNano(0));
        form.setClosesAt(LocalDateTime.ofInstant(s.getClosesAt(), time.zone()).withSecond(0).withNano(0));
        if (!model.containsAttribute("form")) {
            model.addAttribute("form", form);
        }
        model.addAttribute("fs", s);
        model.addAttribute("action", action);
        model.addAttribute("backUrl", backUrl);
    }

    @PostMapping("/{id}/close")
    public String close(@PathVariable Long id, Principal principal, RedirectAttributes redirect) {
        owned(id, principal);
        try {
            sessions.close(actors.id(principal), false, id);
            return "redirect:/teacher/sessions/" + id + "?closed";
        } catch (FieldValidationException e) {
            redirect.addFlashAttribute("problem", e.getMessage());
            return "redirect:/teacher/sessions/" + id;
        }
    }

    private FeedbackSession owned(Long id, Principal principal) {
        FeedbackSession s = sessions.get(id);
        Long me = actors.id(principal);
        if (me == null || !s.getTeacher().getId().equals(me)) {
            throw new NotFoundException("Session");
        }
        return s;
    }

    private void choices(Principal principal, Model model) {
        Long teacherId = actors.id(principal);
        List<TeacherAssignment> mine = teacherId == null ? List.of() : assignments.forTeacher(teacherId);
        model.addAttribute("assignments", mine);
        model.addAttribute("bank", bank.allActive());
    }

    private static List<FeedbackSessionService.CustomQuestion> customQuestions(SessionForm f) {
        List<FeedbackSessionService.CustomQuestion> out = new ArrayList<>();
        for (int i = 0; i < f.getCustomText().size(); i++) {
            String text = f.getCustomText().get(i);
            if (text == null || text.isBlank()) {
                continue;
            }
            String type = i < f.getCustomType().size() ? f.getCustomType().get(i) : "TEXT";
            String options = i < f.getCustomOptions().size() ? f.getCustomOptions().get(i) : "";
            boolean required = f.getCustomRequired().contains(String.valueOf(i));
            QuestionType qt;
            try {
                qt = QuestionType.valueOf(type);
            } catch (IllegalArgumentException e) {
                qt = QuestionType.TEXT;
            }
            out.add(new FeedbackSessionService.CustomQuestion("Custom", text, qt, options, required));
        }
        return out;
    }
}
