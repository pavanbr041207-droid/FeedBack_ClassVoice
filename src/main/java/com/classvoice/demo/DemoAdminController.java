package com.classvoice.demo;

import com.classvoice.service.AuditService;
import com.classvoice.web.ActorResolver;
import jakarta.servlet.http.HttpServletRequest;
import java.security.Principal;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Everything that happened on the demo site, for the main admin of the demo deployment (SecurityConfig: MAIN_ADMIN). */
@Controller
@RequestMapping("/admin/demo")
@ConditionalOnProperty(name = "classvoice.demo-site.enabled", havingValue = "true")
public class DemoAdminController {

    private final DemoSiteService service;
    private final DemoLinks links;
    private final AuditService audit;
    private final ActorResolver actors;

    public DemoAdminController(DemoSiteService service, DemoLinks links, AuditService audit, ActorResolver actors) {
        this.service = service;
        this.links = links;
        this.audit = audit;
        this.actors = actors;
    }

    @GetMapping
    public String sessions(@RequestParam(required = false) String deleted, HttpServletRequest request, Model model) {
        List<DemoAdminRow> rows = service.rows().stream()
                .map(r -> new DemoAdminRow(r.title(), r.code(), r.createdAt(), r.feedbackCount(),
                        links.reportUrl(request, r.reportToken())))
                .toList();
        model.addAttribute("sessions", rows);
        model.addAttribute("totalSessions", service.countSessions());
        model.addAttribute("totalFeedback", service.countSubmissions());
        model.addAttribute("maxSessions", service.getMaxSessions());
        model.addAttribute("maxFeedbackPerSession", service.getMaxFeedbackPerSession());
        model.addAttribute("retentionDays", service.getRetentionDays());
        model.addAttribute("deletedCount", parseCount(deleted));
        return "admin/demo-sessions";
    }

    @GetMapping("/delete")
    public String confirmDelete(Model model) {
        model.addAttribute("totalSessions", service.countSessions());
        model.addAttribute("totalFeedback", service.countSubmissions());
        return "admin/demo-purge";
    }

    @PostMapping("/delete")
    public String delete(Principal principal) {
        int removed = service.purgeAll();
        audit.log(actors.id(principal), "DEMO_DATA_PURGED", "DEMO", null, "sessions=" + removed);
        return "redirect:/admin/demo?deleted=" + removed;
    }

    private static Integer parseCount(String text) {
        if (text == null || text.length() > 9) {
            return null;
        }
        try {
            return Integer.valueOf(text.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
