package com.classvoice.web;

import com.classvoice.domain.Section;
import com.classvoice.domain.Student;
import com.classvoice.service.CsvUtil;
import com.classvoice.service.DepartmentService;
import com.classvoice.service.BulkAccountService;
import com.classvoice.service.FieldValidationException;
import com.classvoice.service.NotFoundException;
import com.classvoice.service.SectionService;
import com.classvoice.service.StudentData;
import com.classvoice.service.StudentImportService;
import com.classvoice.service.StudentService;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/students")
public class AdminStudentController {

    private static final String LIST = "admin/students/list";
    private static final String FORM = "admin/students/form";
    private static final String IMPORT_ATTR = "cv.importResult";

    private final StudentService service;
    private final StudentImportService importer;
    private final SectionService sections;
    private final DepartmentService departments;
    private final ActorResolver actors;
    private final TransientStore transientStore;

    public AdminStudentController(StudentService service, StudentImportService importer, SectionService sections,
                                  DepartmentService departments, ActorResolver actors, TransientStore transientStore) {
        this.transientStore = transientStore;
        this.service = service;
        this.importer = importer;
        this.sections = sections;
        this.departments = departments;
        this.actors = actors;
    }

    @GetMapping
    public String list(@RequestParam(required = false) Long departmentId,
                       @RequestParam(required = false) String q, Model model) {
        model.addAttribute("items", service.search(departmentId, q));
        model.addAttribute("departments", departments.all());
        model.addAttribute("selectedDepartmentId", departmentId);
        model.addAttribute("q", q == null ? "" : q);
        return LIST;
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        model.addAttribute("form", new StudentForm());
        model.addAttribute("editing", false);
        sectionChoices(model, true);
        return FORM;
    }

    @PostMapping
    public String create(@ModelAttribute("form") StudentForm form, BindingResult result, Principal principal,
                         Model model, RedirectAttributes redirect) {
        model.addAttribute("editing", false);
        sectionChoices(model, true);
        if (result.hasErrors()) {
            return FORM;
        }
        try {
            StudentService.Created c = service.create(actors.id(principal), data(form));
            redirect.addFlashAttribute("cred", new Credential("Student account created", c.student().getUsn(),
                    c.temporaryPassword()));
        } catch (FieldValidationException e) {
            result.rejectValue(fieldOf(e), "invalid", e.getMessage());
            return FORM;
        }
        return "redirect:/admin/students/credentials";
    }

    @GetMapping("/credentials")
    public String credentials(Model model) {
        return model.containsAttribute("cred") ? "admin/credentials" : "redirect:/admin/students";
    }

    /** One click, no typing: used by the slide-out Delete button (JavaScript sends X-Requested-With: fetch). */
    @PostMapping(value = "/{id}/delete-now", headers = "X-Requested-With=fetch")
    public ResponseEntity<Void> deleteNowAjax(@PathVariable Long id, Principal principal) {
        try {
            service.deleteNow(actors.id(principal), id);
        } catch (NotFoundException e) {
            // already gone: the row can disappear
        }
        return ResponseEntity.noContent().build();
    }

    /** Same without JavaScript: delete, then back to the list. */
    @PostMapping("/{id}/delete-now")
    public String deleteNow(@PathVariable Long id, Principal principal) {
        service.deleteNow(actors.id(principal), id);
        return "redirect:/admin/students?deleted";
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Model model) {
        model.addAttribute("form", new StudentForm(service.get(id)));
        model.addAttribute("editing", true);
        model.addAttribute("id", id);
        sectionChoices(model, false);
        return FORM;
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id, @ModelAttribute("form") StudentForm form, BindingResult result,
                         Principal principal, Model model) {
        model.addAttribute("editing", true);
        model.addAttribute("id", id);
        sectionChoices(model, false);
        service.get(id);
        if (result.hasErrors()) {
            return FORM;
        }
        try {
            service.update(actors.id(principal), id, data(form));
        } catch (FieldValidationException e) {
            result.rejectValue(fieldOf(e), "invalid", e.getMessage());
            return FORM;
        }
        return "redirect:/admin/students?updated";
    }

    @PostMapping("/{id}/status")
    public String status(@PathVariable Long id, @RequestParam boolean active, Principal principal) {
        service.setActive(actors.id(principal), id, active);
        return "redirect:/admin/students?updated";
    }

    @PostMapping("/{id}/reset-password")
    public String resetPassword(@PathVariable Long id, Principal principal, RedirectAttributes redirect) {
        Student s = service.get(id);
        String temp = service.resetPassword(actors.id(principal), id);
        redirect.addFlashAttribute("cred", new Credential("Temporary password issued", s.getUsn(), temp));
        return "redirect:/admin/students/credentials";
    }

    @GetMapping("/{id}/delete")
    public String deleteForm(@PathVariable Long id, Model model) {
        Student s = service.get(id);
        deleteModel(model, s);
        return "admin/confirm-delete";
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, @RequestParam(defaultValue = "") String confirm, Principal principal,
                         Model model) {
        Student s = service.get(id);
        try {
            service.delete(actors.id(principal), id, confirm);
            return "redirect:/admin/students?deleted";
        } catch (FieldValidationException e) {
            deleteModel(model, s);
            model.addAttribute("problem", e.getMessage());
            return "admin/confirm-delete";
        }
    }

    private void deleteModel(Model model, Student s) {
        model.addAttribute("title", "Delete student");
        model.addAttribute("target", s.getUsn() + " · " + s.getFullName());
        model.addAttribute("confirmWord", s.getUsn());
        model.addAttribute("confirmLabel", "Type the USN to confirm");
        model.addAttribute("consequences", "The account and personal details are permanently removed. Feedback this student "
                + "submitted stays in the reports, but nothing links it to them any more. This cannot be undone.");
        model.addAttribute("action", "/admin/students/" + s.getId() + "/delete");
        model.addAttribute("backUrl", "/admin/students");
    }

    // ---------- import / export ----------

    @GetMapping("/import")
    public String importForm() {
        return "admin/students/import";
    }

    @PostMapping("/import")
    public String importFile(@RequestParam("file") MultipartFile file, Principal principal, Model model,
                             HttpSession session,
                             @RequestParam(value = "tempMode", defaultValue = "different") String tempMode,
                             @RequestParam(value = "sharedPassword", required = false) String sharedPassword)
            throws IOException {
        if (file.isEmpty()) {
            model.addAttribute("error", "Choose a CSV file first.");
            return "admin/students/import";
        }
        boolean same = "same".equals(tempMode);
        String shared = null;
        if (same) {
            shared = BulkAccountService.checkShared(sharedPassword);
            if (shared == null) {
                model.addAttribute("error", "For the same temporary password, type one of 10 to 100 characters.");
                return "admin/students/import";
            }
        }
        StudentImportService.Result result = importer.importCsv(actors.id(principal), file.getBytes(), shared);
        model.addAttribute("sharedMode", same);
        transientStore.remove(session.getAttribute(IMPORT_ATTR));
        session.setAttribute(IMPORT_ATTR, transientStore.put(result));
        model.addAttribute("result", result);
        return "admin/students/import-result";
    }

    @GetMapping("/import/errors.csv")
    public ResponseEntity<byte[]> importErrors(HttpSession session) {
        Object r = transientStore.get(session.getAttribute(IMPORT_ATTR));
        if (!(r instanceof StudentImportService.Result result)) {
            return ResponseEntity.notFound().build();
        }
        return csv("import-errors.csv", StudentImportService.errorsCsv(result.failures()));
    }

    /** One-time download: the temporary passwords are removed from the session once downloaded. */
    @GetMapping("/import/credentials.csv")
    public ResponseEntity<byte[]> importCredentials(HttpSession session) {
        Object r = transientStore.get(session.getAttribute(IMPORT_ATTR));
        if (!(r instanceof StudentImportService.Result result)) {
            return ResponseEntity.notFound().build();
        }
        transientStore.remove(session.getAttribute(IMPORT_ATTR));
        session.removeAttribute(IMPORT_ATTR);
        return csv("student-credentials.csv", StudentImportService.credentialsCsv(result.successes()));
    }

    @GetMapping("/template.csv")
    public ResponseEntity<byte[]> template() {
        return csv("student-import-template.csv", StudentImportService.template());
    }

    @GetMapping("/export.csv")
    public ResponseEntity<byte[]> export() {
        StringBuilder sb = new StringBuilder(CsvUtil.line(List.of("usn", "full_name", "department_code", "academic_year",
                "semester_number", "section_name", "admission_year", "expected_graduation_date", "mobile", "email",
                "status")));
        for (Student s : service.search(null, "")) {
            sb.append(CsvUtil.line(List.of(s.getUsn(), s.getFullName(), s.getSection().getDepartment().getCode(),
                    s.getSection().getSemester().getAcademicYear().getLabel(),
                    String.valueOf(s.getSection().getSemester().getSemesterNumber()), s.getSection().getName(),
                    s.getAdmissionYear() == null ? "" : String.valueOf(s.getAdmissionYear()),
                    s.getExpectedGraduationDate() == null ? "" : s.getExpectedGraduationDate().toString(),
                    s.getMobile() == null ? "" : s.getMobile(), s.getEmail() == null ? "" : s.getEmail(),
                    s.isActive() ? "ACTIVE" : "INACTIVE")));
        }
        return csv("students.csv", sb.toString());
    }

    // ---------- helpers ----------

    static ResponseEntity<byte[]> csv(String filename, String body) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(body.getBytes(StandardCharsets.UTF_8));
    }

    private void sectionChoices(Model model, boolean activeOnly) {
        List<Section> list = sections.list(null);
        model.addAttribute("sections", activeOnly ? list.stream().filter(Section::isActive).toList() : list);
    }

    private static StudentData data(StudentForm f) {
        return new StudentData(f.getUsn(), f.getFullName(), f.getSectionId(), f.getAdmissionYear(),
                f.getExpectedGraduationDate(), f.getMobile(), f.getEmail());
    }

    /** Maps a service error to a form field; unknown names fall back to the first field. */
    private static String fieldOf(FieldValidationException e) {
        return switch (e.getField()) {
            case "usn", "fullName", "sectionId", "admissionYear", "mobile", "email" -> e.getField();
            default -> "usn";
        };
    }
}
