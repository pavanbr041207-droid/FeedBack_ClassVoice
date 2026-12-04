package com.classvoice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.classvoice.domain.AcademicYear;
import com.classvoice.domain.Department;
import com.classvoice.domain.Section;
import com.classvoice.domain.Semester;
import com.classvoice.domain.Subject;
import com.classvoice.repo.AcademicYearRepository;
import com.classvoice.repo.AuditLogRepository;
import com.classvoice.repo.DepartmentRepository;
import com.classvoice.repo.SectionRepository;
import com.classvoice.repo.SemesterRepository;
import com.classvoice.repo.SubjectRepository;
import java.time.LocalDate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SectionsSubjectsTest {

    @Autowired MockMvc mvc;
    @Autowired DepartmentRepository deptRepo;
    @Autowired AcademicYearRepository yearRepo;
    @Autowired SemesterRepository semRepo;
    @Autowired SectionRepository sectionRepo;
    @Autowired SubjectRepository subjectRepo;
    @Autowired AuditLogRepository auditRepo;

    private Department cse;
    private Department ece;
    private Semester sem1;
    private Semester sem2;

    private RequestPostProcessor admin() {
        return user("a").roles("COLLEGE_ADMIN");
    }

    private void wipe() {
        subjectRepo.deleteAll();
        sectionRepo.deleteAll();
        semRepo.deleteAll();
        yearRepo.deleteAll();
        deptRepo.deleteAll();
        auditRepo.deleteAll();
    }

    @BeforeEach
    void setUp() {
        wipe();
        cse = deptRepo.save(new Department("CSE", "Computer Science"));
        ece = deptRepo.save(new Department("ECE", "Electronics"));
        AcademicYear year = yearRepo.save(new AcademicYear("2026-27", LocalDate.of(2026, 6, 1), LocalDate.of(2027, 5, 31)));
        sem1 = semRepo.save(new Semester(year, 1, "Semester 1", LocalDate.of(2026, 6, 1),
                LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 5)));
        sem2 = semRepo.save(new Semester(year, 2, "Semester 2", LocalDate.of(2026, 12, 1),
                LocalDate.of(2027, 4, 30), LocalDate.of(2027, 5, 5)));
    }

    @AfterEach
    void tearDown() {
        wipe();
    }

    private MockHttpServletRequestBuilder postSection(String path, Long dept, Long sem, String name) {
        return post(path).with(csrf()).with(admin())
                .param("departmentId", dept == null ? "" : String.valueOf(dept))
                .param("semesterId", sem == null ? "" : String.valueOf(sem))
                .param("name", name);
    }

    private MockHttpServletRequestBuilder postSubject(String path, Long dept, Long sem, String code, String name) {
        return post(path).with(csrf()).with(admin())
                .param("departmentId", dept == null ? "" : String.valueOf(dept))
                .param("semesterId", sem == null ? "" : String.valueOf(sem))
                .param("code", code)
                .param("name", name);
    }

    // ---------- access ----------

    @Test
    void onlyAdminCanOpenSectionAndSubjectPages() throws Exception {
        for (String path : new String[] {"/admin/sections", "/admin/sections/new",
                "/admin/subjects", "/admin/subjects/new", "/admin/departments/" + cse.getId()}) {
            mvc.perform(get(path).with(admin())).andExpect(status().isOk());
            mvc.perform(get(path).with(user("t").roles("TEACHER"))).andExpect(status().isForbidden());
            mvc.perform(get(path).with(user("s").roles("STUDENT"))).andExpect(status().isForbidden());
            mvc.perform(get(path)).andExpect(status().is3xxRedirection());
        }
    }

    @Test
    void teacherCannotCreateSectionOrSubject() throws Exception {
        mvc.perform(postSection("/admin/sections", cse.getId(), sem1.getId(), "A")
                .with(user("t").roles("TEACHER"))).andExpect(status().isForbidden());
        mvc.perform(postSubject("/admin/subjects", cse.getId(), sem1.getId(), "CS101", "Data Structures")
                .with(user("t").roles("TEACHER"))).andExpect(status().isForbidden());
        assertThat(sectionRepo.count()).isZero();
        assertThat(subjectRepo.count()).isZero();
    }

    @Test
    void postWithoutCsrfIsForbidden() throws Exception {
        mvc.perform(post("/admin/sections").with(admin())
                .param("departmentId", String.valueOf(cse.getId()))
                .param("semesterId", String.valueOf(sem1.getId())).param("name", "A"))
                .andExpect(status().isForbidden());
        assertThat(sectionRepo.count()).isZero();
    }

    // ---------- sections ----------

    @Test
    void createSectionAndAudit() throws Exception {
        mvc.perform(postSection("/admin/sections", cse.getId(), sem1.getId(), "  A  "))
                .andExpect(redirectedUrl("/admin/sections?created"));
        Section s = sectionRepo.findByDepartment_IdAndSemester_IdAndNameIgnoreCase(cse.getId(), sem1.getId(), "A")
                .orElseThrow();
        assertThat(s.isActive()).isTrue();
        assertThat(auditRepo.countByAction("SECTION_CREATED")).isEqualTo(1);
        mvc.perform(get("/admin/sections").with(admin()))
                .andExpect(content().string(containsString("Semester 1")))
                .andExpect(content().string(containsString("CSE")));
    }

    @Test
    void duplicateSectionNameInSameDepartmentAndSemesterIsRejectedIgnoringCase() throws Exception {
        sectionRepo.save(new Section(cse, sem1, "A"));
        mvc.perform(postSection("/admin/sections", cse.getId(), sem1.getId(), "a")).andExpect(status().isOk());
        assertThat(sectionRepo.count()).isEqualTo(1);
    }

    @Test
    void sameSectionNameIsAllowedInAnotherDepartmentOrSemester() throws Exception {
        sectionRepo.save(new Section(cse, sem1, "A"));
        mvc.perform(postSection("/admin/sections", ece.getId(), sem1.getId(), "A"))
                .andExpect(redirectedUrl("/admin/sections?created"));
        mvc.perform(postSection("/admin/sections", cse.getId(), sem2.getId(), "A"))
                .andExpect(redirectedUrl("/admin/sections?created"));
        assertThat(sectionRepo.count()).isEqualTo(3);
    }

    @Test
    void invalidSectionInputIsRejected() throws Exception {
        mvc.perform(postSection("/admin/sections", cse.getId(), sem1.getId(), "   ")).andExpect(status().isOk());
        mvc.perform(postSection("/admin/sections", cse.getId(), sem1.getId(), "x".repeat(61))).andExpect(status().isOk());
        mvc.perform(postSection("/admin/sections", null, sem1.getId(), "A")).andExpect(status().isOk());
        mvc.perform(postSection("/admin/sections", cse.getId(), null, "A")).andExpect(status().isOk());
        mvc.perform(postSection("/admin/sections", 999999L, sem1.getId(), "A")).andExpect(status().isOk());
        assertThat(sectionRepo.count()).isZero();
    }

    @Test
    void sectionCannotBeCreatedInInactiveDepartmentOrSemester() throws Exception {
        ece.setActive(false);
        deptRepo.save(ece);
        sem2.setActive(false);
        semRepo.save(sem2);
        mvc.perform(postSection("/admin/sections", ece.getId(), sem1.getId(), "A")).andExpect(status().isOk());
        mvc.perform(postSection("/admin/sections", cse.getId(), sem2.getId(), "A")).andExpect(status().isOk());
        assertThat(sectionRepo.count()).isZero();
    }

    @Test
    void renameSectionKeepsId() throws Exception {
        Section s = sectionRepo.save(new Section(cse, sem1, "A"));
        mvc.perform(get("/admin/sections/" + s.getId() + "/edit").with(admin())).andExpect(status().isOk());
        mvc.perform(postSection("/admin/sections/" + s.getId(), cse.getId(), sem1.getId(), "Morning"))
                .andExpect(redirectedUrl("/admin/sections?updated"));
        assertThat(sectionRepo.findById(s.getId()).orElseThrow().getName()).isEqualTo("Morning");
        assertThat(auditRepo.countByAction("SECTION_UPDATED")).isEqualTo(1);
    }

    @Test
    void renamingSectionToAnExistingNameIsRejectedButSavingOwnNameIsAllowed() throws Exception {
        sectionRepo.save(new Section(cse, sem1, "A"));
        Section b = sectionRepo.save(new Section(cse, sem1, "B"));
        mvc.perform(postSection("/admin/sections/" + b.getId(), cse.getId(), sem1.getId(), "A")).andExpect(status().isOk());
        mvc.perform(postSection("/admin/sections/" + b.getId(), cse.getId(), sem1.getId(), "B"))
                .andExpect(redirectedUrl("/admin/sections?updated"));
    }

    @Test
    void deactivateAndReactivateSection() throws Exception {
        Section s = sectionRepo.save(new Section(cse, sem1, "A"));
        mvc.perform(post("/admin/sections/" + s.getId() + "/status").with(csrf()).with(admin()).param("active", "false"))
                .andExpect(redirectedUrl("/admin/sections?updated"));
        assertThat(sectionRepo.findById(s.getId()).orElseThrow().isActive()).isFalse();
        mvc.perform(post("/admin/sections/" + s.getId() + "/status").with(csrf()).with(admin()).param("active", "true"));
        assertThat(sectionRepo.findById(s.getId()).orElseThrow().isActive()).isTrue();
        assertThat(auditRepo.countByAction("SECTION_STATUS_CHANGED")).isEqualTo(2);
        assertThat(sectionRepo.count()).isEqualTo(1);
    }

    @Test
    void sectionFilterByDepartmentShowsOnlyThatDepartment() throws Exception {
        sectionRepo.save(new Section(cse, sem1, "CSE-Sec"));
        sectionRepo.save(new Section(ece, sem1, "ECE-Sec"));
        mvc.perform(get("/admin/sections").param("departmentId", String.valueOf(cse.getId())).with(admin()))
                .andExpect(content().string(containsString("CSE-Sec")))
                .andExpect(content().string(not(containsString("ECE-Sec"))));
        mvc.perform(get("/admin/sections").with(admin()))
                .andExpect(content().string(containsString("CSE-Sec")))
                .andExpect(content().string(containsString("ECE-Sec")));
    }

    @Test
    void unknownSectionIsNotFound() throws Exception {
        mvc.perform(get("/admin/sections/999999/edit").with(admin())).andExpect(status().isNotFound());
    }

    // ---------- subjects ----------

    @Test
    void createSubjectNormalisesCodeAndAudits() throws Exception {
        mvc.perform(postSubject("/admin/subjects", cse.getId(), sem1.getId(), "cs101", "  Data Structures "))
                .andExpect(redirectedUrl("/admin/subjects?created"));
        Subject s = subjectRepo.findByDepartment_IdAndSemester_IdAndCodeIgnoreCase(cse.getId(), sem1.getId(), "CS101")
                .orElseThrow();
        assertThat(s.getCode()).isEqualTo("CS101");
        assertThat(s.getName()).isEqualTo("Data Structures");
        assertThat(auditRepo.countByAction("SUBJECT_CREATED")).isEqualTo(1);
        mvc.perform(get("/admin/subjects").with(admin()))
                .andExpect(content().string(containsString("Data Structures")))
                .andExpect(content().string(containsString("2026-27")));
    }

    @Test
    void duplicateSubjectCodeInSameDepartmentAndSemesterIsRejected() throws Exception {
        subjectRepo.save(new Subject(cse, sem1, "CS101", "Data Structures"));
        mvc.perform(postSubject("/admin/subjects", cse.getId(), sem1.getId(), "cs101", "Other")).andExpect(status().isOk());
        assertThat(subjectRepo.count()).isEqualTo(1);
    }

    @Test
    void sameSubjectCodeIsAllowedInAnotherDepartmentOrSemester() throws Exception {
        subjectRepo.save(new Subject(cse, sem1, "CS101", "Data Structures"));
        mvc.perform(postSubject("/admin/subjects", ece.getId(), sem1.getId(), "CS101", "Intro"))
                .andExpect(redirectedUrl("/admin/subjects?created"));
        mvc.perform(postSubject("/admin/subjects", cse.getId(), sem2.getId(), "CS101", "Intro"))
                .andExpect(redirectedUrl("/admin/subjects?created"));
        assertThat(subjectRepo.count()).isEqualTo(3);
    }

    @Test
    void invalidSubjectInputIsRejected() throws Exception {
        mvc.perform(postSubject("/admin/subjects", cse.getId(), sem1.getId(), "C", "Name")).andExpect(status().isOk());
        mvc.perform(postSubject("/admin/subjects", cse.getId(), sem1.getId(), "C S 1", "Name")).andExpect(status().isOk());
        mvc.perform(postSubject("/admin/subjects", cse.getId(), sem1.getId(), "CS101", " ")).andExpect(status().isOk());
        mvc.perform(postSubject("/admin/subjects", null, sem1.getId(), "CS101", "Name")).andExpect(status().isOk());
        mvc.perform(postSubject("/admin/subjects", cse.getId(), null, "CS101", "Name")).andExpect(status().isOk());
        assertThat(subjectRepo.count()).isZero();
    }

    @Test
    void subjectCannotBeCreatedInInactiveDepartmentOrSemester() throws Exception {
        ece.setActive(false);
        deptRepo.save(ece);
        sem2.setActive(false);
        semRepo.save(sem2);
        mvc.perform(postSubject("/admin/subjects", ece.getId(), sem1.getId(), "EC101", "Circuits")).andExpect(status().isOk());
        mvc.perform(postSubject("/admin/subjects", cse.getId(), sem2.getId(), "CS201", "Algorithms")).andExpect(status().isOk());
        assertThat(subjectRepo.count()).isZero();
    }

    @Test
    void editSubjectChangesNameAndCode() throws Exception {
        Subject s = subjectRepo.save(new Subject(cse, sem1, "CS101", "Data Structures"));
        mvc.perform(get("/admin/subjects/" + s.getId() + "/edit").with(admin()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Data Structures")));
        mvc.perform(postSubject("/admin/subjects/" + s.getId(), cse.getId(), sem1.getId(), "cs102", "Advanced Data Structures"))
                .andExpect(redirectedUrl("/admin/subjects?updated"));
        Subject after = subjectRepo.findById(s.getId()).orElseThrow();
        assertThat(after.getCode()).isEqualTo("CS102");
        assertThat(after.getName()).isEqualTo("Advanced Data Structures");
        assertThat(auditRepo.countByAction("SUBJECT_UPDATED")).isEqualTo(1);
    }

    @Test
    void editingSubjectToAnotherCodeCollisionIsRejected() throws Exception {
        subjectRepo.save(new Subject(cse, sem1, "CS101", "Data Structures"));
        Subject b = subjectRepo.save(new Subject(cse, sem1, "CS102", "Algorithms"));
        mvc.perform(postSubject("/admin/subjects/" + b.getId(), cse.getId(), sem1.getId(), "CS101", "Algorithms"))
                .andExpect(status().isOk());
        assertThat(subjectRepo.findById(b.getId()).orElseThrow().getCode()).isEqualTo("CS102");
    }

    @Test
    void deactivateSubject() throws Exception {
        Subject s = subjectRepo.save(new Subject(cse, sem1, "CS101", "Data Structures"));
        mvc.perform(post("/admin/subjects/" + s.getId() + "/status").with(csrf()).with(admin()).param("active", "false"))
                .andExpect(redirectedUrl("/admin/subjects?updated"));
        assertThat(subjectRepo.findById(s.getId()).orElseThrow().isActive()).isFalse();
        assertThat(auditRepo.countByAction("SUBJECT_STATUS_CHANGED")).isEqualTo(1);
    }

    @Test
    void subjectFilterByDepartment() throws Exception {
        subjectRepo.save(new Subject(cse, sem1, "CS101", "Only-CSE-Subject"));
        subjectRepo.save(new Subject(ece, sem1, "EC101", "Only-ECE-Subject"));
        mvc.perform(get("/admin/subjects").param("departmentId", String.valueOf(ece.getId())).with(admin()))
                .andExpect(content().string(containsString("Only-ECE-Subject")))
                .andExpect(content().string(not(containsString("Only-CSE-Subject"))));
    }

    // ---------- department view and dashboard ----------

    @Test
    void departmentPageListsItsSectionsAndSubjectsOnly() throws Exception {
        sectionRepo.save(new Section(cse, sem1, "CSE-Section-A"));
        sectionRepo.save(new Section(ece, sem1, "ECE-Section-A"));
        subjectRepo.save(new Subject(cse, sem1, "CS101", "CSE-Subject"));
        subjectRepo.save(new Subject(ece, sem1, "EC101", "ECE-Subject"));
        mvc.perform(get("/admin/departments/" + cse.getId()).with(admin()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Computer Science")))
                .andExpect(content().string(containsString("CSE-Section-A")))
                .andExpect(content().string(containsString("CSE-Subject")))
                .andExpect(content().string(not(containsString("ECE-Section-A"))))
                .andExpect(content().string(not(containsString("ECE-Subject"))));
    }

    @Test
    void emptyDepartmentPageShowsEmptyMessages() throws Exception {
        mvc.perform(get("/admin/departments/" + ece.getId()).with(admin()))
                .andExpect(content().string(containsString("No sections yet.")))
                .andExpect(content().string(containsString("No subjects yet.")));
    }

    @Test
    void unknownDepartmentPageIsNotFound() throws Exception {
        mvc.perform(get("/admin/departments/999999").with(admin())).andExpect(status().isNotFound());
    }

    @Test
    void dashboardShowsTilesForAllAcademicPages() throws Exception {
        mvc.perform(get("/admin/home").with(admin()))
                .andExpect(content().string(containsString("nav-tile")))
                .andExpect(content().string(containsString("/admin/sections")))
                .andExpect(content().string(containsString("/admin/subjects")));
    }
}
