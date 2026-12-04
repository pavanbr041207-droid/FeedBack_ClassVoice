package com.classvoice.web;

import com.classvoice.domain.FeedbackSession;
import com.classvoice.domain.SessionStatus;
import com.classvoice.service.AppTime;
import com.classvoice.service.FeedbackSessionService;
import com.classvoice.service.FieldValidationException;
import java.security.Principal;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Admin oversight of all sessions. Cancel and close actions are audited. */
@Controller
@RequestMapping("/admin/sessions")
public class AdminSessionController {

    private final FeedbackSessionService service;
    private final ActorResolver actors;
    private final AppTime time;

    public AdminSessionController(FeedbackSessionService service, ActorResolver actors, AppTime time) {
        this.service = service;
        this.actors = actors;
        this.time = time;
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Model model, RedirectAttributes redirect) {
        FeedbackSession s = service.get(id);
        if (service.status(s) != SessionStatus.NOT_STARTED) {
            redirect.addFlashAttribute("problem", "A session can be edited only before it opens");
            return "redirect:/admin/sessions";
        }
        editModel(model, s);
        return "teacher/session-edit";
    }

    @PostMapping("/{id}/edit")
    public String edit(@PathVariable Long id, @ModelAttribute("form") SessionEditForm form, BindingResult result,
                       Principal principal, Model model) {
        FeedbackSession s = service.get(id);
        editModel(model, s);
        try {
            service.update(actors.id(principal), true, id, form.getTitle(), time.toInstant(form.getOpensAt()),
                    time.toInstant(form.getClosesAt()));
            return "redirect:/admin/sessions?edited";
        } catch (FieldValidationException e) {
            result.reject("invalid", e.getMessage());
            return "teacher/session-edit";
        }
    }

    @PostMapping("/{id}/extend")
    public String extend(@PathVariable Long id,
                         @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime closesAt,
                         Principal principal, RedirectAttributes redirect) {
        try {
            service.extend(actors.id(principal), id, time.toInstant(closesAt));
            return "redirect:/admin/sessions?extended";
        } catch (FieldValidationException e) {
            redirect.addFlashAttribute("problem", e.getMessage());
            return "redirect:/admin/sessions";
        }
    }

    private void editModel(Model model, FeedbackSession s) {
        if (!model.containsAttribute("form")) {
            SessionEditForm form = new SessionEditForm();
            form.setTitle(s.getTitle());
            form.setOpensAt(LocalDateTime.ofInstant(s.getOpensAt(), time.zone()).withSecond(0).withNano(0));
            form.setClosesAt(LocalDateTime.ofInstant(s.getClosesAt(), time.zone()).withSecond(0).withNano(0));
            model.addAttribute("form", form);
        }
        model.addAttribute("fs", s);
        model.addAttribute("action", "/admin/sessions/" + s.getId() + "/edit");
        model.addAttribute("backUrl", "/admin/sessions");
    }

    @GetMapping
    public String list(Model model) {
        List<SessionRow> rows = service.all().stream()
                .map(s -> new SessionRow(s, service.status(s), service.submissionCount(s.getId()))).toList();
        model.addAttribute("rows", rows);
        return "admin/sessions/list";
    }

    @PostMapping("/{id}/cancel")
    public String cancel(@PathVariable Long id, @RequestParam(defaultValue = "") String reason, Principal p,
                         RedirectAttributes redirect) {
        try {
            service.cancel(actors.id(p), id, reason);
            return "redirect:/admin/sessions?cancelled";
        } catch (FieldValidationException e) {
            redirect.addFlashAttribute("problem", e.getMessage());
            return "redirect:/admin/sessions";
        }
    }

    @PostMapping("/{id}/close")
    public String close(@PathVariable Long id, Principal p, RedirectAttributes redirect) {
        try {
            service.close(actors.id(p), true, id);
            return "redirect:/admin/sessions?closed";
        } catch (FieldValidationException e) {
            redirect.addFlashAttribute("problem", e.getMessage());
            return "redirect:/admin/sessions";
        }
    }
}
