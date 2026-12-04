package com.classvoice.web;

import com.classvoice.service.SubjectImportService;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.security.Principal;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

@Controller
@RequestMapping("/admin/subjects/import")
public class SubjectImportController {

    private static final String ATTR = "cv.subjectImport";

    private final SubjectImportService service;
    private final ActorResolver actors;
    private final TransientStore transientStore;

    public SubjectImportController(SubjectImportService service, ActorResolver actors, TransientStore transientStore) {
        this.service = service;
        this.actors = actors;
        this.transientStore = transientStore;
    }

    @GetMapping
    public String form() {
        return "admin/subjects/import";
    }

    @PostMapping
    public String upload(@RequestParam("file") MultipartFile file, Principal principal, Model model, HttpSession session)
            throws IOException {
        if (file.isEmpty()) {
            model.addAttribute("error", "Choose a CSV file first.");
            return "admin/subjects/import";
        }
        SubjectImportService.Result result = service.importCsv(actors.id(principal), file.getBytes());
        transientStore.remove(session.getAttribute(ATTR));
        session.setAttribute(ATTR, transientStore.put(result));
        model.addAttribute("result", result);
        return "admin/subjects/import-result";
    }

    @GetMapping("/errors.csv")
    public ResponseEntity<byte[]> errors(HttpSession session) {
        Object r = transientStore.get(session.getAttribute(ATTR));
        if (!(r instanceof SubjectImportService.Result result)) {
            return ResponseEntity.notFound().build();
        }
        return AdminStudentController.csv("subject-import-errors.csv", SubjectImportService.errorsCsv(result.failures()));
    }

    @GetMapping("/template.csv")
    public ResponseEntity<byte[]> template() {
        return AdminStudentController.csv("subject-import-template.csv", SubjectImportService.template());
    }
}
