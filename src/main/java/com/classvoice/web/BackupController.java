package com.classvoice.web;

import com.classvoice.service.BackupService;
import com.classvoice.service.FieldValidationException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.security.Principal;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

/** Main admin only. The backup contains password hashes and the identity mapping: keep the file private. */
@Controller
@RequestMapping("/admin/backup")
public class BackupController {

    private final BackupService service;
    private final ActorResolver actors;

    public BackupController(BackupService service, ActorResolver actors) {
        this.service = service;
        this.actors = actors;
    }

    @GetMapping
    public String page() {
        return "admin/backup";
    }

    @PostMapping("/download")
    public ResponseEntity<byte[]> download(Principal principal) {
        byte[] zip = service.createBackup(actors.id(principal));
        String name = "classvoice-backup-" + java.time.LocalDate.now() + ".zip";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + name + "\"")
                .contentType(MediaType.parseMediaType("application/zip"))
                .body(zip);
    }

    @PostMapping("/restore")
    public String restore(@RequestParam("file") MultipartFile file,
                          @RequestParam(defaultValue = "") String confirm, Principal principal, Authentication auth,
                          HttpServletRequest request, HttpServletResponse response, Model model) throws IOException {
        try {
            if (!"RESTORE".equals(confirm.trim())) {
                throw new FieldValidationException("confirm", "Type RESTORE (capital letters) to confirm");
            }
            if (file.isEmpty()) {
                throw new FieldValidationException("file", "Choose the backup ZIP first");
            }
            service.restore(actors.id(principal), file.getBytes());
        } catch (FieldValidationException e) {
            model.addAttribute("problem", e.getMessage());
            return "admin/backup";
        }
        // the restored data replaces every account, so the current session is ended
        new SecurityContextLogoutHandler().logout(request, response, auth);
        return "redirect:/login?restored";
    }
}
