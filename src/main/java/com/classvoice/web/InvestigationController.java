package com.classvoice.web;

import com.classvoice.domain.FeedbackSession;
import com.classvoice.domain.Student;
import com.classvoice.service.FeedbackSessionService;
import com.classvoice.service.FieldValidationException;
import com.classvoice.service.InvestigationService;
import com.classvoice.service.NotFoundException;
import java.security.Principal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Identity lookups for serious misuse only. Every reveal needs a written reason and is logged. */
@Controller
@RequestMapping("/admin/investigations")
public class InvestigationController {

    private final InvestigationService service;
    private final FeedbackSessionService sessions;
    private final ActorResolver actors;

    public InvestigationController(InvestigationService service, FeedbackSessionService sessions, ActorResolver actors) {
        this.service = service;
        this.sessions = sessions;
        this.actors = actors;
    }

    @GetMapping
    public String index(@RequestParam(required = false) String code, Model model) {
        model.addAttribute("lookups", service.recent());
        model.addAttribute("code", code == null ? "" : code);
        if (code != null && !code.isBlank()) {
            FeedbackSession s = sessions.findByCode(code).orElse(null);
            if (s == null) {
                model.addAttribute("problem", "No session has that code.");
            } else {
                model.addAttribute("sess", s);
                model.addAttribute("submissions", service.submissionsOf(s.getId()));
            }
        }
        return "admin/investigations";
    }

    @PostMapping("/reveal")
    public String reveal(@RequestParam Long submissionId, @RequestParam(defaultValue = "") String reason,
                         Principal principal, Model model) {
        try {
            Student student = service.reveal(actors.id(principal), submissionId, reason);
            model.addAttribute("student", student);
            model.addAttribute("submissionId", submissionId);
            return "admin/identity";
        } catch (FieldValidationException e) {
            model.addAttribute("problem", e.getMessage());
            model.addAttribute("lookups", service.recent());
            model.addAttribute("code", "");
            return "admin/investigations";
        } catch (NotFoundException e) {
            model.addAttribute("problem", "That submission was not found.");
            model.addAttribute("lookups", service.recent());
            model.addAttribute("code", "");
            return "admin/investigations";
        }
    }
}
