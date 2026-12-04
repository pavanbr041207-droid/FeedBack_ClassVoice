package com.classvoice.web;

import com.classvoice.service.NotificationService;
import java.security.Principal;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class NotificationController {

    private final NotificationService service;
    private final ActorResolver actors;

    public NotificationController(NotificationService service, ActorResolver actors) {
        this.service = service;
        this.actors = actors;
    }

    @GetMapping("/notifications")
    public String list(Principal principal, Model model) {
        Long userId = actors.id(principal);
        if (userId == null) {
            model.addAttribute("items", List.of());
            return "notifications";
        }
        model.addAttribute("items", service.listFor(userId));
        // the page above shows them as they were; mark read for the next visit
        return renderAndMark(userId, model);
    }

    private String renderAndMark(Long userId, Model model) {
        // copy first so the view still shows which ones were new
        model.addAttribute("newCount", service.unreadCount(userId));
        service.markAllRead(userId);
        return "notifications";
    }
}
