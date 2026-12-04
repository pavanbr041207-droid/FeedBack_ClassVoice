package com.classvoice.web;

import com.classvoice.service.AcademicYearService;
import com.classvoice.service.FieldValidationException;
import com.classvoice.service.SemesterService;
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
@RequestMapping("/admin/semesters")
public class SemesterAdminController {

    private static final String LIST = "admin/semesters/list";
    private static final String FORM = "admin/semesters/form";

    private final SemesterService service;
    private final AcademicYearService years;
    private final ActorResolver actors;

    public SemesterAdminController(SemesterService service, AcademicYearService years, ActorResolver actors) {
        this.service = service;
        this.years = years;
        this.actors = actors;
    }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("items", service.all());
        return LIST;
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        model.addAttribute("form", new SemesterForm());
        model.addAttribute("editing", false);
        model.addAttribute("years", years.allActive());
        return FORM;
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("form") SemesterForm form, BindingResult result,
                         Principal principal, Model model) {
        model.addAttribute("editing", false);
        model.addAttribute("years", years.allActive());
        if (result.hasErrors()) {
            return FORM;
        }
        try {
            service.create(actors.id(principal), form.getAcademicYearId(), form.getSemesterNumber(),
                    form.getDisplayName(), form.getStartDate(), form.getEndDate(), form.getPromotionDate());
        } catch (FieldValidationException e) {
            result.rejectValue(e.getField(), "invalid", e.getMessage());
            return FORM;
        }
        return "redirect:/admin/semesters?created";
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Model model) {
        model.addAttribute("form", new SemesterForm(service.get(id)));
        model.addAttribute("editing", true);
        model.addAttribute("id", id);
        model.addAttribute("years", years.all());
        return FORM;
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("form") SemesterForm form,
                         BindingResult result, Principal principal, Model model) {
        model.addAttribute("editing", true);
        model.addAttribute("id", id);
        model.addAttribute("years", years.all());
        service.get(id);
        if (result.hasErrors()) {
            return FORM;
        }
        try {
            service.update(actors.id(principal), id, form.getAcademicYearId(), form.getSemesterNumber(),
                    form.getDisplayName(), form.getStartDate(), form.getEndDate(), form.getPromotionDate());
        } catch (FieldValidationException e) {
            result.rejectValue(e.getField(), "invalid", e.getMessage());
            return FORM;
        }
        return "redirect:/admin/semesters?updated";
    }

    @PostMapping("/{id}/status")
    public String status(@PathVariable Long id, @RequestParam boolean active, Principal principal) {
        service.setActive(actors.id(principal), id, active);
        return "redirect:/admin/semesters?updated";
    }
}
