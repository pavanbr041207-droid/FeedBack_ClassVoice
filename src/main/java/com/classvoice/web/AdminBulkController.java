package com.classvoice.web;

import com.classvoice.domain.Student;
import com.classvoice.domain.User;
import com.classvoice.service.BulkAccountService;
import com.classvoice.service.DepartmentService;
import jakarta.servlet.http.HttpSession;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

/**
 * Whole-class and whole-department tools. /admin/bulk/** is restricted to MAIN_ADMIN in SecurityConfig.
 * kind is "students" (a class or a semester) or "teachers" (a department).
 */
@Controller
@RequestMapping("/admin/bulk")
public class AdminBulkController {

    private static final String CSV_ATTR = "cv.bulk.csv";
    private static final String CSV_NAME = "cv.bulk.csv.name";

    private final BulkAccountService bulk;
    private final DepartmentService departments;
    private final ActorResolver actors;
    private final TransientStore transientStore;

    public AdminBulkController(BulkAccountService bulk, DepartmentService departments, ActorResolver actors,
                               TransientStore transientStore) {
        this.bulk = bulk;
        this.departments = departments;
        this.actors = actors;
        this.transientStore = transientStore;
    }

    // ---------- delete ----------

    @GetMapping("/{kind}/delete")
    public String deleteForm(@PathVariable String kind, @RequestParam(required = false) Long sectionId,
                             @RequestParam(required = false) Long semesterId,
                             @RequestParam(required = false) Long departmentId, Model model) {
        boolean students = isStudents(kind);
        selection(model, students, sectionId, semesterId, departmentId);
        return "admin/bulk/delete";
    }

    @PostMapping("/{kind}/delete")
    public String delete(@PathVariable String kind, @RequestParam(required = false) Long sectionId,
                         @RequestParam(required = false) Long semesterId,
                         @RequestParam(required = false) Long departmentId, Principal principal) {
        Long actor = actors.id(principal);
        if (isStudents(kind)) {
            if ((sectionId == null) == (semesterId == null)) {
                return "redirect:/admin/bulk/students/delete?error";
            }
            int n = bulk.deleteStudents(actor, sectionId, semesterId);
            return "redirect:/admin/students?bulkDeleted=" + n;
        }
        BulkAccountService.DeleteResult r = bulk.deleteTeachers(actor, departmentId);
        return "redirect:/admin/teachers?bulkDeleted=" + r.deleted() + "&skipped=" + r.skipped().size();
    }

    // ---------- passwords ----------

    @GetMapping("/{kind}/reset")
    public String resetForm(@PathVariable String kind, @RequestParam(required = false) Long sectionId,
                            @RequestParam(required = false) Long semesterId,
                            @RequestParam(required = false) Long departmentId, Model model) {
        boolean students = isStudents(kind);
        selection(model, students, sectionId, semesterId, departmentId);
        return "admin/bulk/reset";
    }

    @PostMapping("/{kind}/reset")
    public String reset(@PathVariable String kind, @RequestParam(required = false) Long sectionId,
                        @RequestParam(required = false) Long semesterId,
                        @RequestParam(required = false) Long departmentId,
                        @RequestParam(defaultValue = "different") String mode,
                        @RequestParam(required = false) String sharedPassword,
                        Principal principal, HttpSession session, Model model) {
        boolean students = isStudents(kind);
        String shared = null;
        if ("same".equals(mode)) {
            shared = BulkAccountService.checkShared(sharedPassword);
            if (shared == null) {
                selection(model, students, sectionId, semesterId, departmentId);
                model.addAttribute("error", "For the same temporary password, type one of 10 to 100 characters.");
                return "admin/bulk/reset";
            }
        }
        Long actor = actors.id(principal);
        BulkAccountService.ResetResult result;
        if (students) {
            if ((sectionId == null) == (semesterId == null)) {
                return "redirect:/admin/bulk/students/reset?error";
            }
            result = bulk.resetStudents(actor, sectionId, semesterId, shared);
        } else {
            result = bulk.resetTeachers(actor, departmentId, shared);
        }
        transientStore.remove(session.getAttribute(CSV_ATTR));
        session.removeAttribute(CSV_ATTR);
        if (!result.shared() && result.count() > 0) {
            // The list lives in memory only (never in the database session) and can be downloaded once.
            session.setAttribute(CSV_ATTR, transientStore.put(BulkAccountService.csv(result.credentials())));
            session.setAttribute(CSV_NAME, students ? "student-passwords.csv" : "teacher-passwords.csv");
        }
        model.addAttribute("kind", kind);
        model.addAttribute("students", students);
        model.addAttribute("result", result);
        model.addAttribute("canDownload", session.getAttribute(CSV_ATTR) != null);
        return "admin/bulk/result";
    }

    /** The one-time sheet. A second request finds nothing. */
    @GetMapping("/credentials.csv")
    public ResponseEntity<byte[]> credentials(HttpSession session) {
        Object key = session.getAttribute(CSV_ATTR);
        Object csv = transientStore.get(key);
        String name = String.valueOf(session.getAttribute(CSV_NAME));
        transientStore.remove(key);
        session.removeAttribute(CSV_ATTR);
        session.removeAttribute(CSV_NAME);
        if (!(csv instanceof String text)) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + name.replaceAll("[^A-Za-z0-9._-]", "") + "\"")
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(text.getBytes(StandardCharsets.UTF_8));
    }

    // ---------- helpers ----------

    private static boolean isStudents(String kind) {
        if ("students".equals(kind)) {
            return true;
        }
        if ("teachers".equals(kind)) {
            return false;
        }
        throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    /** Fills the page: the choices, the chosen one, how many people it covers and the first few names. */
    private void selection(Model model, boolean students, Long sectionId, Long semesterId, Long departmentId) {
        model.addAttribute("kind", students ? "students" : "teachers");
        model.addAttribute("students", students);
        List<String> preview = new ArrayList<>();
        int count = 0;
        boolean chosen;
        if (students) {
            model.addAttribute("sections", bulk.sectionOptions());
            model.addAttribute("semesters", bulk.semesterOptions());
            // exactly one choice counts: a section wins over a semester
            Long sec = sectionId;
            Long sem = sectionId != null ? null : semesterId;
            chosen = sec != null || sem != null;
            if (chosen) {
                List<Student> list = bulk.studentsIn(sec, sem);
                count = list.size();
                for (Student s : list) {
                    if (preview.size() < 8) {
                        preview.add(s.getUsn() + " · " + s.getFullName());
                    }
                }
            }
            model.addAttribute("selectedSectionId", sec);
            model.addAttribute("selectedSemesterId", sem);
        } else {
            model.addAttribute("departments", departments.all());
            List<User> list = bulk.teachersIn(departmentId);
            count = list.size();
            chosen = true;
            for (User t : list) {
                if (preview.size() < 8) {
                    preview.add(t.getUsername() + " · " + t.getDisplayName());
                }
            }
            model.addAttribute("selectedDepartmentId", departmentId);
        }
        model.addAttribute("chosen", chosen);
        model.addAttribute("count", count);
        model.addAttribute("preview", preview);
    }
}
