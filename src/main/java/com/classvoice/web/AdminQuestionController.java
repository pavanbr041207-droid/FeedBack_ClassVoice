package com.classvoice.web;

import com.classvoice.domain.QuestionType;
import com.classvoice.service.FieldValidationException;
import com.classvoice.service.QuestionBankService;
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
@RequestMapping("/admin/questions")
public class AdminQuestionController {

    private static final String FORM = "admin/questions/form";

    private final QuestionBankService service;
    private final ActorResolver actors;

    public AdminQuestionController(QuestionBankService service, ActorResolver actors) {
        this.service = service;
        this.actors = actors;
    }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("items", service.all());
        return "admin/questions/list";
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        model.addAttribute("form", new QuestionForm());
        model.addAttribute("editing", false);
        model.addAttribute("types", QuestionType.values());
        return FORM;
    }

    @PostMapping
    public String create(@ModelAttribute("form") QuestionForm form, BindingResult result, Principal p, Model model) {
        model.addAttribute("editing", false);
        model.addAttribute("types", QuestionType.values());
        if (result.hasErrors()) {
            return FORM;
        }
        try {
            service.create(actors.id(p), form.getCategory(), form.getQuestionText(), form.getQtype(),
                    form.getOptions(), form.isRequired(), form.isMandatory(), order(form));
        } catch (FieldValidationException e) {
            result.rejectValue(field(e), "invalid", e.getMessage());
            return FORM;
        }
        return "redirect:/admin/questions?created";
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Model model) {
        model.addAttribute("form", new QuestionForm(service.get(id)));
        model.addAttribute("editing", true);
        model.addAttribute("id", id);
        model.addAttribute("types", QuestionType.values());
        return FORM;
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id, @ModelAttribute("form") QuestionForm form, BindingResult result,
                         Principal p, Model model) {
        model.addAttribute("editing", true);
        model.addAttribute("id", id);
        model.addAttribute("types", QuestionType.values());
        service.get(id);
        if (result.hasErrors()) {
            return FORM;
        }
        try {
            service.update(actors.id(p), id, form.getCategory(), form.getQuestionText(), form.getQtype(),
                    form.getOptions(), form.isRequired(), form.isMandatory(), order(form));
        } catch (FieldValidationException e) {
            result.rejectValue(field(e), "invalid", e.getMessage());
            return FORM;
        }
        return "redirect:/admin/questions?updated";
    }

    @PostMapping("/{id}/status")
    public String status(@PathVariable Long id, @RequestParam boolean active, Principal p) {
        service.setActive(actors.id(p), id, active);
        return "redirect:/admin/questions?updated";
    }

    private static int order(QuestionForm f) {
        return f.getDisplayOrder() == null ? 100 : f.getDisplayOrder();
    }

    private static String field(FieldValidationException e) {
        return switch (e.getField()) {
            case "category", "questionText", "options" -> e.getField();
            default -> "questionText";
        };
    }
}
