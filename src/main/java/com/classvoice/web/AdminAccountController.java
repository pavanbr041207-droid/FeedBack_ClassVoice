package com.classvoice.web;

import com.classvoice.service.AdminAccountService;
import com.classvoice.service.FieldValidationException;
import com.classvoice.service.NotFoundException;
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
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Main admin only (see SecurityConfig): create and manage limited admins. */
@Controller
@RequestMapping("/admin/admins")
public class AdminAccountController {

    private final AdminAccountService service;
    private final ActorResolver actors;

    public AdminAccountController(AdminAccountService service, ActorResolver actors) {
        this.service = service;
        this.actors = actors;
    }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("items", service.all());
        return "admin/admins/list";
    }

    @GetMapping("/new")
    public String form(Model model) {
        model.addAttribute("form", new AdminAccountForm());
        return "admin/admins/form";
    }

    @PostMapping
    public String create(@ModelAttribute("form") AdminAccountForm form, BindingResult result, Principal principal,
                         RedirectAttributes redirect) {
        try {
            AdminAccountService.Created c = service.createLimited(actors.id(principal), form.getUsername(), form.getDisplayName());
            redirect.addFlashAttribute("cred", new Credential("Limited admin created", c.admin().getUsername(),
                    c.temporaryPassword()));
            return "redirect:/admin/admins/credentials";
        } catch (FieldValidationException e) {
            result.rejectValue("username".equals(e.getField()) ? "username" : "displayName", "invalid", e.getMessage());
            return "admin/admins/form";
        }
    }

    @GetMapping("/credentials")
    public String credentials(Model model) {
        return model.containsAttribute("cred") ? "admin/credentials" : "redirect:/admin/admins";
    }

    @PostMapping("/{id}/status")
    public String status(@PathVariable Long id, @RequestParam boolean active, Principal principal, RedirectAttributes redirect) {
        try {
            service.setActive(actors.id(principal), id, active);
            return "redirect:/admin/admins?updated";
        } catch (FieldValidationException e) {
            redirect.addFlashAttribute("problem", e.getMessage());
            return "redirect:/admin/admins";
        }
    }

    @PostMapping("/{id}/reset-password")
    public String reset(@PathVariable Long id, Principal principal, RedirectAttributes redirect) {
        try {
            String temp = service.resetPassword(actors.id(principal), id);
            String username = service.all().stream().filter(a -> a.getId().equals(id)).findFirst()
                    .orElseThrow(() -> new NotFoundException("Admin")).getUsername();
            redirect.addFlashAttribute("cred", new Credential("Temporary password issued", username, temp));
            return "redirect:/admin/admins/credentials";
        } catch (FieldValidationException e) {
            redirect.addFlashAttribute("problem", e.getMessage());
            return "redirect:/admin/admins";
        }
    }
}
