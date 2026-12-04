package com.classvoice.web;

import com.classvoice.service.DepartmentService;
import com.classvoice.service.FieldValidationException;
import com.classvoice.service.PromotionService;
import com.classvoice.service.SemesterService;
import java.security.Principal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Semester promotion for one department at a time: preview first, then confirm. */
@Controller
@RequestMapping("/admin/promotion")
public class PromotionController {

    private final PromotionService service;
    private final DepartmentService departments;
    private final SemesterService semesters;
    private final ActorResolver actors;

    public PromotionController(PromotionService service, DepartmentService departments, SemesterService semesters,
                               ActorResolver actors) {
        this.service = service;
        this.departments = departments;
        this.semesters = semesters;
        this.actors = actors;
    }

    @GetMapping
    public String form(Model model) {
        choices(model);
        return "admin/promotion/form";
    }

    @PostMapping("/preview")
    public String preview(@RequestParam(required = false) Long departmentId, @RequestParam(required = false) Long fromId,
                          @RequestParam(required = false) Long toId, @RequestParam(defaultValue = "promote") String mode,
                          Model model) {
        try {
            model.addAttribute("mode", mode);
            model.addAttribute("departmentId", departmentId);
            model.addAttribute("fromId", fromId);
            model.addAttribute("toId", toId);
            if ("graduate".equals(mode)) {
                model.addAttribute("graduation", service.previewGraduation(departmentId, fromId));
            } else {
                model.addAttribute("preview", service.preview(departmentId, fromId, toId));
            }
            return "admin/promotion/preview";
        } catch (FieldValidationException e) {
            choices(model);
            model.addAttribute("problem", e.getMessage());
            return "admin/promotion/form";
        }
    }

    @PostMapping("/run")
    public String run(@RequestParam Long departmentId, @RequestParam Long fromId,
                      @RequestParam(required = false) Long toId, @RequestParam(defaultValue = "promote") String mode,
                      @RequestParam(defaultValue = "false") boolean runEarly, Principal principal, Model model) {
        try {
            int n = "graduate".equals(mode)
                    ? service.graduate(actors.id(principal), departmentId, fromId, runEarly)
                    : service.promote(actors.id(principal), departmentId, fromId, toId, runEarly);
            return "redirect:/admin/promotion?done=" + n + "&mode=" + ("graduate".equals(mode) ? "graduate" : "promote");
        } catch (FieldValidationException e) {
            choices(model);
            model.addAttribute("problem", e.getMessage());
            return "admin/promotion/form";
        }
    }

    private void choices(Model model) {
        model.addAttribute("departments", departments.allActive());
        model.addAttribute("semesters", semesters.all());
    }
}
