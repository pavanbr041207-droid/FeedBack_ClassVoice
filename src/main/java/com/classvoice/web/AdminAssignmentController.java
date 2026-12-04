package com.classvoice.web;

import com.classvoice.domain.Section;
import com.classvoice.domain.Subject;
import com.classvoice.domain.UserStatus;
import com.classvoice.service.AssignmentService;
import com.classvoice.service.FieldValidationException;
import com.classvoice.service.SectionService;
import com.classvoice.service.SubjectService;
import com.classvoice.service.TeacherService;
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
@RequestMapping("/admin/assignments")
public class AdminAssignmentController {

    private final AssignmentService service;
    private final TeacherService teachers;
    private final SubjectService subjects;
    private final SectionService sections;
    private final ActorResolver actors;

    public AdminAssignmentController(AssignmentService service, TeacherService teachers, SubjectService subjects,
                                     SectionService sections, ActorResolver actors) {
        this.service = service;
        this.teachers = teachers;
        this.subjects = subjects;
        this.sections = sections;
        this.actors = actors;
    }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("items", service.all());
        return "admin/assignments/list";
    }

    @GetMapping("/new")
    public String form(Model model) {
        model.addAttribute("form", new AssignmentForm());
        choices(model);
        return "admin/assignments/form";
    }

    @PostMapping
    public String create(@ModelAttribute("form") AssignmentForm form, BindingResult result, Principal principal,
                         Model model) {
        choices(model);
        try {
            service.create(actors.id(principal), form.getTeacherId(), form.getSubjectId(), form.getSectionId());
        } catch (FieldValidationException e) {
            String field = switch (e.getField()) {
                case "teacherId", "subjectId", "sectionId" -> e.getField();
                default -> "teacherId";
            };
            result.rejectValue(field, "invalid", e.getMessage());
            return "admin/assignments/form";
        }
        return "redirect:/admin/assignments?created";
    }

    @PostMapping("/{id}/status")
    public String status(@PathVariable Long id, @RequestParam boolean active, Principal principal) {
        service.setActive(actors.id(principal), id, active);
        return "redirect:/admin/assignments?updated";
    }

    private void choices(Model model) {
        model.addAttribute("teachers", teachers.withStatus(UserStatus.ACTIVE));
        model.addAttribute("subjects", subjects.list(null).stream().filter(Subject::isActive).toList());
        model.addAttribute("sections", sections.list(null).stream().filter(Section::isActive).toList());
    }
}
