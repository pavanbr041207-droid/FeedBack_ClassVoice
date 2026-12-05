package com.classvoice.web;

import com.classvoice.repo.UserRepository;
import com.classvoice.security.RoleRoutes;
import com.classvoice.service.Appearance;
import com.classvoice.service.AppearanceService;
import com.classvoice.service.CollegeSettingsService;
import com.classvoice.service.NotificationService;
import com.classvoice.service.UserService;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public class GlobalModelAdvice {

    private final CollegeSettingsService settings;
    private final UserRepository users;
    private final NotificationService notifications;
    private final AppearanceService appearance;

    public GlobalModelAdvice(CollegeSettingsService settings, UserRepository users, NotificationService notifications,
                             AppearanceService appearance) {
        this.appearance = appearance;
        this.settings = settings;
        this.users = users;
        this.notifications = notifications;
    }

    /** The site look (S-13B). Never null: falls back to the defaults. Present on every page, public ones too. */
    @ModelAttribute("appearance")
    public Appearance appearance() {
        return appearance.get();
    }

    @ModelAttribute("collegeName")
    public String collegeName() {
        return settings.displayName();
    }

    /** Null when no logo has been uploaded. */
    @ModelAttribute("logoUrl")
    public String logoUrl() {
        return settings.logoUrl();
    }

    private Authentication auth() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        return (a == null || a instanceof AnonymousAuthenticationToken || !a.isAuthenticated()) ? null : a;
    }

    /** ADMIN, TEACHER, STUDENT or null for visitors. Used only to decide which navigation to show. */
    @ModelAttribute("role")
    public String role() {
        Authentication a = auth();
        if (a == null) {
            return null;
        }
        String home = RoleRoutes.homeFor(a.getAuthorities());
        return switch (home) {
            case "/admin/home" -> "ADMIN";
            case "/teacher/home" -> "TEACHER";
            case "/student/home" -> "STUDENT";
            default -> null;
        };
    }

    /** True for the main admin: used to show or hide the main-admin-only tiles and buttons. */
    @ModelAttribute("mainAdmin")
    public boolean mainAdmin() {
        Authentication a = auth();
        return a != null && a.getAuthorities().stream().anyMatch(x -> "ROLE_MAIN_ADMIN".equals(x.getAuthority()));
    }

    @ModelAttribute("homeUrl")
    public String homeUrl() {
        Authentication a = auth();
        return a == null ? "/login" : RoleRoutes.homeFor(a.getAuthorities());
    }

    @ModelAttribute("unreadCount")
    public long unreadCount() {
        Authentication a = auth();
        if (a == null) {
            return 0;
        }
        return users.findByUsername(UserService.normalize(a.getName()))
                .map(u -> notifications.unreadCount(u.getId())).orElse(0L);
    }
}
