package com.classvoice.web;

import com.classvoice.service.DepartmentService;
import com.classvoice.service.FieldValidationException;
import com.classvoice.service.SemesterService;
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
@RequestMapping("/admin/subjects")
public class SubjectAdminController {

    private static final String LIST = "admin/subjects/list";
    private static final String FORM = "admin/subjects/form";

    private final SubjectService service;
    private final DepartmentService departments;
    private final SemesterService semesters;
    private final ActorResolver actors;

    public SubjectAdminController(SubjectService service, DepartmentService departments,
                                  SemesterService semesters, ActorResolver actors) {
        this.service = service;
        this.departments = departments;
        this.semesters = semesters;
        this.actors = actors;
    }

    @GetMapping
    public String list(@RequestParam(required = false) Long departmentId, Model model) {
        model.addAttribute("items", service.list(departmentId));
        model.addAttribute("departments", departments.all());
        model.addAttribute("selectedDepartmentId", departmentId);
        return LIST;
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        model.addAttribute("form", new SubjectForm());
        model.addAttribute("editing", false);
        activeChoices(model);
        return FORM;
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("form") SubjectForm form, BindingResult result,
                         Principal principal, Model model) {
        model.addAttribute("editing", false);
        activeChoices(model);
        if (result.hasErrors()) {
            return FORM;
        }
        try {
            service.create(actors.id(principal), form.getDepartmentId(), form.getSemesterId(),
                    form.getCode(), form.getName());
        } catch (FieldValidationException e) {
            result.rejectValue(e.getField(), "invalid", e.getMessage());
            return FORM;
        }
        return "redirect:/admin/subjects?created";
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Model model) {
        model.addAttribute("form", new SubjectForm(service.get(id)));
        model.addAttribute("editing", true);
        model.addAttribute("id", id);
        allChoices(model);
        return FORM;
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("form") SubjectForm form,
                         BindingResult result, Principal principal, Model model) {
        model.addAttribute("editing", true);
        model.addAttribute("id", id);
        allChoices(model);
        service.get(id);
        if (result.hasErrors()) {
            return FORM;
        }
        try {
            service.update(actors.id(principal), id, form.getDepartmentId(), form.getSemesterId(),
                    form.getCode(), form.getName());
        } catch (FieldValidationException e) {
            result.rejectValue(e.getField(), "invalid", e.getMessage());
            return FORM;
        }
        return "redirect:/admin/subjects?updated";
    }

    @PostMapping("/{id}/status")
    public String status(@PathVariable Long id, @RequestParam boolean active, Principal principal) {
        service.setActive(actors.id(principal), id, active);
        return "redirect:/admin/subjects?updated";
    }

    private void activeChoices(Model model) {
        model.addAttribute("departments", departments.allActive());
        model.addAttribute("semesters", semesters.allActive());
    }

    private void allChoices(Model model) {
        model.addAttribute("departments", departments.all());
        model.addAttribute("semesters", semesters.all());
    }
}
