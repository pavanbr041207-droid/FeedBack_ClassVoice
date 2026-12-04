package com.classvoice.web;

import com.classvoice.service.DepartmentService;
import com.classvoice.service.FieldValidationException;
import com.classvoice.service.QuickStartService;
import java.security.Principal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

/** One form for an academic year, its semesters and the sections of chosen departments. Preview, then create. */
@Controller
@RequestMapping("/admin/quick-start")
public class QuickStartController {

    private final QuickStartService service;
    private final DepartmentService departments;
    private final ActorResolver actors;

    public QuickStartController(QuickStartService service, DepartmentService departments, ActorResolver actors) {
        this.service = service;
        this.departments = departments;
        this.actors = actors;
    }

    @GetMapping
    public String form(Model model) {
        model.addAttribute("form", new QuickStartForm());
        model.addAttribute("departments", departments.allActive());
        return "admin/quickstart/form";
    }

    @PostMapping("/preview")
    public String preview(@ModelAttribute("form") QuickStartForm form, BindingResult result, Model model) {
        model.addAttribute("departments", departments.allActive());
        if (result.hasErrors()) {
            return "admin/quickstart/form";
        }
        try {
            model.addAttribute("plan", service.plan(input(form)));
            return "admin/quickstart/preview";
        } catch (FieldValidationException e) {
            model.addAttribute("problem", e.getMessage());
            return "admin/quickstart/form";
        }
    }

    @PostMapping("/run")
    public String run(@ModelAttribute("form") QuickStartForm form, BindingResult result, Principal principal, Model model) {
        model.addAttribute("departments", departments.allActive());
        if (result.hasErrors()) {
            return "admin/quickstart/form";
        }
        try {
            model.addAttribute("result", service.run(actors.id(principal), input(form)));
            return "admin/quickstart/result";
        } catch (FieldValidationException e) {
            model.addAttribute("problem", e.getMessage());
            return "admin/quickstart/form";
        }
    }

    private static QuickStartService.Input input(QuickStartForm f) {
        return new QuickStartService.Input(f.getYearLabel(), f.getStart(), f.getEnd(), f.getSemesterCount(),
                f.getFirstNumber(), f.getDepartmentIds(), f.getSectionNames());
    }
}
