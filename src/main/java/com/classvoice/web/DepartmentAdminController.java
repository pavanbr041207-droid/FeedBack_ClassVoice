package com.classvoice.web;

import com.classvoice.service.DepartmentService;
import com.classvoice.service.FieldValidationException;
import com.classvoice.service.SectionService;
import com.classvoice.service.SubjectService;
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
@RequestMapping("/admin/departments")
public class DepartmentAdminController {

    private static final String LIST = "admin/departments/list";
    private static final String FORM = "admin/departments/form";

    private static final String VIEW = "admin/departments/view";

    private final DepartmentService service;
    private final SectionService sections;
    private final SubjectService subjects;
    private final ActorResolver actors;

    public DepartmentAdminController(DepartmentService service, SectionService sections,
                                     SubjectService subjects, ActorResolver actors) {
        this.service = service;
        this.sections = sections;
        this.subjects = subjects;
        this.actors = actors;
    }

    @GetMapping("/{id}")
    public String view(@PathVariable Long id, Model model) {
        model.addAttribute("department", service.get(id));
        model.addAttribute("sections", sections.list(id));
        model.addAttribute("subjects", subjects.list(id));
        return VIEW;
    }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("items", service.all());
        return LIST;
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        model.addAttribute("form", new DepartmentForm());
        model.addAttribute("editing", false);
        return FORM;
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("form") DepartmentForm form, BindingResult result,
                         Principal principal, Model model) {
        model.addAttribute("editing", false);
        if (result.hasErrors()) {
            return FORM;
        }
        try {
            service.create(actors.id(principal), form.getCode(), form.getName());
        } catch (FieldValidationException e) {
            result.rejectValue(e.getField(), "invalid", e.getMessage());
            return FORM;
        }
        return "redirect:/admin/departments?created";
    }

    @PostMapping("/add-common")
    public String addCommon(Principal principal) {
        int added = service.addCommonBranches(actors.id(principal));
        return "redirect:/admin/departments?added=" + added;
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Model model) {
        model.addAttribute("form", new DepartmentForm(service.get(id)));
        model.addAttribute("editing", true);
        model.addAttribute("id", id);
        return FORM;
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("form") DepartmentForm form,
                         BindingResult result, Principal principal, Model model) {
        model.addAttribute("editing", true);
        model.addAttribute("id", id);
        service.get(id);
        if (result.hasErrors()) {
            return FORM;
        }
        try {
            service.update(actors.id(principal), id, form.getCode(), form.getName());
        } catch (FieldValidationException e) {
            result.rejectValue(e.getField(), "invalid", e.getMessage());
            return FORM;
        }
        return "redirect:/admin/departments?updated";
    }

    @PostMapping("/{id}/status")
    public String status(@PathVariable Long id, @RequestParam boolean active, Principal principal) {
        service.setActive(actors.id(principal), id, active);
        return "redirect:/admin/departments?updated";
    }
}
