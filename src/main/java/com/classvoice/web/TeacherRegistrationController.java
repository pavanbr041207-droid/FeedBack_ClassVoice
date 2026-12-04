package com.classvoice.web;

import com.classvoice.service.DepartmentService;
import com.classvoice.service.FieldValidationException;
import com.classvoice.service.TeacherService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

/** Public teacher self-registration. The account stays PENDING_APPROVAL until an admin approves it. */
@Controller
@RequestMapping("/register/teacher")
public class TeacherRegistrationController {

    private static final String FORM = "register-teacher";

    private final TeacherService teachers;
    private final DepartmentService departments;

    public TeacherRegistrationController(TeacherService teachers, DepartmentService departments) {
        this.teachers = teachers;
        this.departments = departments;
    }

    @GetMapping
    public String form(Model model) {
        model.addAttribute("form", new TeacherRegistrationForm());
        model.addAttribute("departments", departments.allActive());
        return FORM;
    }

    @PostMapping
    public String submit(@ModelAttribute("form") TeacherRegistrationForm form, BindingResult result, Model model) {
        model.addAttribute("departments", departments.allActive());
        if (form.getPassword() == null || !form.getPassword().equals(form.getConfirmPassword())) {
            result.rejectValue("confirmPassword", "mismatch", "Passwords do not match");
            return FORM;
        }
        try {
            teachers.register(new TeacherService.Registration(form.getFullName(), form.getMobile(),
                    form.getDepartmentId(), form.getUsername(), form.getPassword(), form.getEmail()));
        } catch (FieldValidationException e) {
            String field = switch (e.getField()) {
                case "fullName", "mobile", "departmentId", "username", "password", "email" -> e.getField();
                default -> "fullName";
            };
            result.rejectValue(field, "invalid", e.getMessage());
            return FORM;
        }
        return "redirect:/login?registered";
    }
}
