package com.classvoice.web;

import com.classvoice.service.AcademicYearService;
import com.classvoice.service.FieldValidationException;
import jakarta.validation.Valid;
import java.security.Principal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/admin/academic-years")
public class AcademicYearAdminController {

    private static final String LIST = "admin/academic-years/list";
    private static final String FORM = "admin/academic-years/form";

    private final AcademicYearService service;
    private final ActorResolver actors;

    public AcademicYearAdminController(AcademicYearService service, ActorResolver actors) {
        this.service = service;
        this.actors = actors;
    }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("items", service.all());
        return LIST;
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        model.addAttribute("form", new AcademicYearForm());
        model.addAttribute("editing", false);
        return FORM;
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("form") AcademicYearForm form, BindingResult result,
                         Principal principal, Model model) {
        model.addAttribute("editing", false);
        if (result.hasErrors()) {
            return FORM;
        }
        try {
            service.create(actors.id(principal), form.getLabel(), form.getStartDate(), form.getEndDate());
        } catch (FieldValidationException e) {
            result.rejectValue(e.getField(), "invalid", e.getMessage());
            return FORM;
        }
        return "redirect:/admin/academic-years?created";
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Model model) {
        model.addAttribute("form", new AcademicYearForm(service.get(id)));
        model.addAttribute("editing", true);
        model.addAttribute("id", id);
        return FORM;
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("form") AcademicYearForm form,
                         BindingResult result, Principal principal, Model model) {
        model.addAttribute("editing", true);
        model.addAttribute("id", id);
        service.get(id);
        if (result.hasErrors()) {
            return FORM;
        }
        try {
            service.update(actors.id(principal), id, form.getLabel(), form.getStartDate(), form.getEndDate());
        } catch (FieldValidationException e) {
            result.rejectValue(e.getField(), "invalid", e.getMessage());
            return FORM;
        }
        return "redirect:/admin/academic-years?updated";
    }

    @PostMapping("/{id}/status")
    public String status(@PathVariable Long id, @RequestParam boolean active, Principal principal) {
        service.setActive(actors.id(principal), id, active);
        return "redirect:/admin/academic-years?updated";
    }
}
