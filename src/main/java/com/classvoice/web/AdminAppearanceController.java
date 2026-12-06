package com.classvoice.web;

import com.classvoice.repo.UserRepository;
import com.classvoice.service.Appearance;
import com.classvoice.service.AppearanceService;
import com.classvoice.service.UserService;
import java.security.Principal;
import java.util.Map;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Site appearance. /admin/appearance/** is restricted to MAIN_ADMIN in SecurityConfig, like the college settings. */
@Controller
@RequestMapping("/admin/appearance")
public class AdminAppearanceController {

    private final AppearanceService appearance;
    private final UserRepository users;

    public AdminAppearanceController(AppearanceService appearance, UserRepository users) {
        this.appearance = appearance;
        this.users = users;
    }

    /** The page reads the current values from the global model attribute "appearance". */
    @GetMapping
    public String view(Model model) {
        model.addAttribute("customPalettes", appearance.customPalettes());
        return "admin/appearance";
    }

    @PostMapping
    public String save(@RequestParam Map<String, String> params, Principal principal) {
        Appearance wanted;
        try {
            wanted = new Appearance(
                    Integer.parseInt(required(params, "palette")), required(params, "bg"), required(params, "style"),
                    Integer.parseInt(required(params, "glass")), required(params, "corners"),
                    required(params, "buttons"), Integer.parseInt(required(params, "textSize")),
                    Integer.parseInt(required(params, "font")), required(params, "hover"), required(params, "layout"));
            appearance.save(wanted, actorId(principal));
        } catch (IllegalArgumentException e) {
            // NumberFormatException is an IllegalArgumentException: a missing, odd or out-of-list value saves nothing.
            return "redirect:/admin/appearance?error";
        }
        return "redirect:/admin/appearance?saved";
    }

    @PostMapping("/reset")
    public String reset(Principal principal) {
        appearance.reset(actorId(principal));
        return "redirect:/admin/appearance?reset";
    }

    /** Saves one custom colour slot. Any invalid or missing required value saves nothing. */
    @PostMapping("/custom")
    public String saveCustom(@RequestParam Map<String, String> params, Principal principal) {
        try {
            appearance.saveCustom(Integer.parseInt(required(params, "slot")), params.get("name"),
                    required(params, "main"), required(params, "accent"), params.get("deep"), params.get("soft"),
                    params.get("tint"), actorId(principal));
        } catch (IllegalArgumentException e) {
            return "redirect:/admin/appearance?customError";
        }
        return "redirect:/admin/appearance?customSaved";
    }

    @PostMapping("/custom/delete")
    public String deleteCustom(@RequestParam Map<String, String> params, Principal principal) {
        try {
            appearance.deleteCustom(Integer.parseInt(required(params, "slot")), actorId(principal));
        } catch (IllegalArgumentException e) {
            return "redirect:/admin/appearance?customError";
        }
        return "redirect:/admin/appearance?customDeleted";
    }

    private static String required(Map<String, String> params, String name) {
        String value = params.get(name);
        if (value == null) {
            throw new IllegalArgumentException("Missing " + name);
        }
        return value;
    }

    private Long actorId(Principal principal) {
        return users.findByUsername(UserService.normalize(principal.getName()))
                .map(u -> u.getId())
                .orElse(null);
    }
}
