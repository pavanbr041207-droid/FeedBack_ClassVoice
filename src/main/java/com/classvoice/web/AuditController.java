package com.classvoice.web;

import com.classvoice.domain.AuditLog;
import com.classvoice.repo.AuditLogRepository;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class AuditController {

    private final AuditLogRepository repository;

    public AuditController(AuditLogRepository repository) {
        this.repository = repository;
    }

    @GetMapping("/admin/audit")
    public String list(@RequestParam(required = false) String prefix, Model model) {
        String p = prefix == null ? "" : prefix.trim().toUpperCase(java.util.Locale.ROOT);
        List<AuditLog> rows = p.isEmpty() ? repository.findTop200ByOrderByIdDesc()
                : repository.findTop200ByActionStartingWithOrderByIdDesc(p);
        model.addAttribute("rows", rows);
        model.addAttribute("prefix", p);
        return "admin/audit";
    }
}
