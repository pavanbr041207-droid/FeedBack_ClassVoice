package com.classvoice.web;

import com.classvoice.service.DemoDataService;
import java.security.Principal;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

/** Local testing only: exists when classvoice.demo.enabled=true. Main admin only (see SecurityConfig). */
@Controller
@RequestMapping("/admin/dev/demo-data")
@ConditionalOnProperty(name = "classvoice.demo.enabled", havingValue = "true")
public class DemoDataController {

    private final DemoDataService service;
    private final ActorResolver actors;

    public DemoDataController(DemoDataService service, ActorResolver actors) {
        this.service = service;
        this.actors = actors;
    }

    @GetMapping
    public String page() {
        return "admin/demo";
    }

    @PostMapping
    public String load(Principal principal, Model model) {
        model.addAttribute("result", service.load(actors.id(principal)));
        return "admin/demo";
    }
}
