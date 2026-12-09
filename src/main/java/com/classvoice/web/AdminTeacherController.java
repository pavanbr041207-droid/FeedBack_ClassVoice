package com.classvoice.web;

import com.classvoice.domain.User;
import com.classvoice.service.DepartmentService;
import com.classvoice.service.FieldValidationException;
import com.classvoice.service.TeacherService;
import java.security.Principal;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import com.classvoice.service.NotFoundException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/teachers")
public class AdminTeacherController {

    private final TeacherService service;
    private final DepartmentService departments;
    private final ActorResolver actors;

    public AdminTeacherController(TeacherService service, DepartmentService departments, ActorResolver actors) {
        this.service = service;
        this.departments = departments;
        this.actors = actors;
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Model model) {
        model.addAttribute("form", new TeacherEditForm(service.get(id)));
        model.addAttribute("id", id);
        model.addAttribute("departments", departments.all());
        return "admin/teachers/form";
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id, @ModelAttribute("form") TeacherEditForm form, BindingResult result,
                         Principal principal, Model model) {
        model.addAttribute("id", id);
        model.addAttribute("departments", departments.all());
        service.get(id);
        try {
            service.update(actors.id(principal), id, form.getFullName(), form.getMobile(), form.getEmail(),
                    form.getDepartmentId());
        } catch (FieldValidationException e) {
            String field = switch (e.getField()) {
                case "fullName", "mobile", "email", "departmentId" -> e.getField();
                default -> "fullName";
            };
            result.rejectValue(field, "invalid", e.getMessage());
            return "admin/teachers/form";
        }
        return "redirect:/admin/teachers?updated";
    }

    /** One click, no typing: used by the slide-out Delete button. A teacher with sessions is refused (409). */
    @PostMapping(value = "/{id}/delete-now", headers = "X-Requested-With=fetch")
    public ResponseEntity<String> deleteNowAjax(@PathVariable Long id, Principal principal) {
        try {
            service.deleteNow(actors.id(principal), id);
        } catch (NotFoundException e) {
            // already gone: the row can disappear
        } catch (FieldValidationException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).contentType(MediaType.TEXT_PLAIN).body(e.getMessage());
        }
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/delete-now")
    public String deleteNow(@PathVariable Long id, Principal principal) {
        try {
            service.deleteNow(actors.id(principal), id);
        } catch (FieldValidationException e) {
            return "redirect:/admin/teachers?cannotDelete";
        }
        return "redirect:/admin/teachers?deleted";
    }

    @GetMapping("/{id}/delete")
    public String deleteForm(@PathVariable Long id, Model model) {
        deleteModel(model, service.get(id));
        return "admin/confirm-delete";
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, @RequestParam(defaultValue = "") String confirm, Principal principal,
                         Model model) {
        User t = service.get(id);
        try {
            service.delete(actors.id(principal), id, confirm);
            return "redirect:/admin/teachers?deleted";
        } catch (FieldValidationException e) {
            deleteModel(model, t);
            model.addAttribute("problem", e.getMessage());
            return "admin/confirm-delete";
        }
    }

    private void deleteModel(Model model, User t) {
        model.addAttribute("title", "Delete teacher");
        model.addAttribute("target", t.getUsername() + " · " + t.getDisplayName());
        model.addAttribute("confirmWord", t.getUsername());
        model.addAttribute("confirmLabel", "Type the username to confirm");
        model.addAttribute("consequences", "The account is permanently removed. A teacher who has feedback sessions cannot be "
                + "deleted, because past reports would be lost: suspend the account instead. This cannot be undone.");
        model.addAttribute("action", "/admin/teachers/" + t.getId() + "/delete");
        model.addAttribute("backUrl", "/admin/teachers");
    }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("items", service.all());
        return "admin/teachers/list";
    }

    @PostMapping("/{id}/approve")
    public String approve(@PathVariable Long id, Principal p, RedirectAttributes r) {
        return run(() -> service.approve(actors.id(p), id), "approved", r);
    }

    @PostMapping("/{id}/reject")
    public String reject(@PathVariable Long id, Principal p, RedirectAttributes r) {
        return run(() -> service.reject(actors.id(p), id), "rejected", r);
    }

    @PostMapping("/{id}/suspend")
    public String suspend(@PathVariable Long id, Principal p, RedirectAttributes r) {
        return run(() -> service.suspend(actors.id(p), id), "suspended", r);
    }

    @PostMapping("/{id}/reactivate")
    public String reactivate(@PathVariable Long id, Principal p, RedirectAttributes r) {
        return run(() -> service.reactivate(actors.id(p), id), "reactivated", r);
    }

    @PostMapping("/{id}/reset-password")
    public String reset(@PathVariable Long id, Principal p, RedirectAttributes redirect) {
        User t = service.get(id);
        String temp = service.resetPassword(actors.id(p), id);
        redirect.addFlashAttribute("cred", new Credential("Temporary password issued", t.getUsername(), temp));
        return "redirect:/admin/teachers/credentials";
    }

    @GetMapping("/credentials")
    public String credentials(Model model) {
        return model.containsAttribute("cred") ? "admin/credentials" : "redirect:/admin/teachers";
    }

    private String run(Runnable action, String done, RedirectAttributes redirect) {
        try {
            action.run();
            return "redirect:/admin/teachers?" + done;
        } catch (FieldValidationException e) {
            redirect.addFlashAttribute("problem", e.getMessage());
            return "redirect:/admin/teachers";
        }
    }
}
