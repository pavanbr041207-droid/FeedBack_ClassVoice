package com.classvoice.demo;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;

/** With the demo switch off (the real site) every demo address answers 404 with the plain "page not found" look. */
@Controller
@ConditionalOnProperty(name = "classvoice.demo-site.enabled", havingValue = "false", matchIfMissing = true)
public class DemoDisabledController {

    @RequestMapping({"/demo", "/demo/**", "/admin/demo", "/admin/demo/**"})
    public String notAvailable(HttpServletResponse response) {
        response.setStatus(404);
        return "demo/error-disabled";
    }
}
