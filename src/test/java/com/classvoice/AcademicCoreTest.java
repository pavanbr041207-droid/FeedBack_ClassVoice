package com.classvoice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.classvoice.domain.AcademicYear;
import com.classvoice.domain.Department;
import com.classvoice.domain.Semester;
import com.classvoice.repo.AcademicYearRepository;
import com.classvoice.repo.AuditLogRepository;
import com.classvoice.repo.DepartmentRepository;
import com.classvoice.repo.SectionRepository;
import com.classvoice.repo.SemesterRepository;
import com.classvoice.repo.SubjectRepository;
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
class AcademicCoreTest {

    @Autowired MockMvc mvc;
    @Autowired DepartmentRepository deptRepo;
    @Autowired AcademicYearRepository yearRepo;
    @Autowired SemesterRepository semRepo;
    @Autowired SectionRepository sectionRepo;
    @Autowired SubjectRepository subjectRepo;
    @Autowired AuditLogRepository auditRepo;

    private RequestPostProcessor admin() {
        return user("a").roles("COLLEGE_ADMIN");
    }

    @BeforeEach
    void clean() {
        subjectRepo.deleteAll();
        sectionRepo.deleteAll();
        semRepo.deleteAll();
        yearRepo.deleteAll();
        deptRepo.deleteAll();
        auditRepo.deleteAll();
    }

    @AfterEach
    void cleanAfter() {
        clean();
    }

    // ---------- helpers ----------

    private MockHttpServletRequestBuilder postDept(String path, String code, String name) {
        return post(path).with(csrf()).with(admin()).param("code", code).param("name", name);
    }

    private MockHttpServletRequestBuilder postYear(String path, String label, String start, String end) {
        return post(path).with(csrf()).with(admin())
                .param("label", label).param("startDate", start).param("endDate", end);
    }

    private MockHttpServletRequestBuilder postSem(String path, Long yearId, String number, String name,
                                                  String start, String end, String promo) {
        return post(path).with(csrf()).with(admin())
                .param("academicYearId", yearId == null ? "" : String.valueOf(yearId))
                .param("semesterNumber", number)
                .param("displayName", name)
                .param("startDate", start)
                .param("endDate", end)
                .param("promotionDate", promo);
    }

    private Department dept(String code, String name) {
        return deptRepo.save(new Department(code, name));
    }

    private AcademicYear year(String label) {
        return yearRepo.save(new AcademicYear(label, java.time.LocalDate.of(2026, 6, 1),
                java.time.LocalDate.of(2027, 5, 31)));
    }

    // ---------- access control ----------

    @Test
    void onlyAdminCanOpenAcademicPages() throws Exception {
        for (String path : new String[] {"/admin/departments", "/admin/academic-years", "/admin/semesters",
                "/admin/departments/new", "/admin/academic-years/new", "/admin/semesters/new"}) {
            mvc.perform(get(path).with(admin())).andExpect(status().isOk());
            mvc.perform(get(path).with(user("t").roles("TEACHER"))).andExpect(status().isForbidden());
            mvc.perform(get(path).with(user("s").roles("STUDENT"))).andExpect(status().isForbidden());
            mvc.perform(get(path)).andExpect(status().is3xxRedirection());
        }
    }

    @Test
    void teacherCannotCreateOrChangeAnything() throws Exception {
        Department d = dept("CSE", "Computer Science");
        mvc.perform(post("/admin/departments").with(csrf()).with(user("t").roles("TEACHER"))
                .param("code", "ECE").param("name", "Electronics")).andExpect(status().isForbidden());
        mvc.perform(post("/admin/departments/" + d.getId() + "/status").with(csrf())
                .with(user("t").roles("TEACHER")).param("active", "false")).andExpect(status().isForbidden());
        assertThat(deptRepo.count()).isEqualTo(1);
        assertThat(deptRepo.findById(d.getId()).orElseThrow().isActive()).isTrue();
    }

    @Test
    void postWithoutCsrfIsForbidden() throws Exception {
        mvc.perform(post("/admin/departments").with(admin()).param("code", "CSE").param("name", "Computer Science"))
                .andExpect(status().isForbidden());
        assertThat(deptRepo.count()).isZero();
    }

    // ---------- departments ----------

    @Test
    void createDepartmentNormalisesCodeAndAudits() throws Exception {
        mvc.perform(postDept("/admin/departments", "cse", "  Computer Science  "))
                .andExpect(redirectedUrl("/admin/departments?created"));
        Department d = deptRepo.findByCodeIgnoreCase("CSE").orElseThrow();
        assertThat(d.getCode()).isEqualTo("CSE");
        assertThat(d.getName()).isEqualTo("Computer Science");
        assertThat(d.isActive()).isTrue();
        assertThat(auditRepo.countByAction("DEPARTMENT_CREATED")).isEqualTo(1);
        mvc.perform(get("/admin/departments").with(admin()))
                .andExpect(content().string(containsString("Computer Science")));
    }

    @Test
    void duplicateDepartmentCodeIsRejectedIgnoringCase() throws Exception {
        dept("CSE", "Computer Science");
        mvc.perform(postDept("/admin/departments", "cse", "Another Name")).andExpect(status().isOk());
        assertThat(deptRepo.count()).isEqualTo(1);
    }

    @Test
    void duplicateDepartmentNameIsRejectedIgnoringCase() throws Exception {
        dept("CSE", "Computer Science");
        mvc.perform(postDept("/admin/departments", "CS2", "computer science")).andExpect(status().isOk());
        assertThat(deptRepo.count()).isEqualTo(1);
    }

    @Test
    void invalidDepartmentInputIsRejected() throws Exception {
        mvc.perform(postDept("/admin/departments", "C", "Name")).andExpect(status().isOk());
        mvc.perform(postDept("/admin/departments", "C S E", "Name")).andExpect(status().isOk());
        mvc.perform(postDept("/admin/departments", "CSE", "   ")).andExpect(status().isOk());
        mvc.perform(postDept("/admin/departments", "CSE", "x".repeat(121))).andExpect(status().isOk());
        assertThat(deptRepo.count()).isZero();
    }

    @Test
    void editDepartmentKeepsIdAndAudits() throws Exception {
        Department d = dept("CSE", "Computer Science");
        mvc.perform(get("/admin/departments/" + d.getId() + "/edit").with(admin()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Computer Science")));
        mvc.perform(postDept("/admin/departments/" + d.getId(), "cs", "Computer Science and Engineering"))
                .andExpect(redirectedUrl("/admin/departments?updated"));
        Department after = deptRepo.findById(d.getId()).orElseThrow();
        assertThat(after.getCode()).isEqualTo("CS");
        assertThat(after.getName()).isEqualTo("Computer Science and Engineering");
        assertThat(auditRepo.countByAction("DEPARTMENT_UPDATED")).isEqualTo(1);
    }

    @Test
    void editToAnotherDepartmentsCodeIsRejected() throws Exception {
        dept("CSE", "Computer Science");
        Department ece = dept("ECE", "Electronics");
        mvc.perform(postDept("/admin/departments/" + ece.getId(), "CSE", "Electronics")).andExpect(status().isOk());
        assertThat(deptRepo.findById(ece.getId()).orElseThrow().getCode()).isEqualTo("ECE");
    }

    @Test
    void savingADepartmentWithItsOwnCodeIsAllowed() throws Exception {
        Department d = dept("CSE", "Computer Science");
        mvc.perform(postDept("/admin/departments/" + d.getId(), "CSE", "Computer Science"))
                .andExpect(redirectedUrl("/admin/departments?updated"));
    }

    @Test
    void deactivateAndReactivateDepartment() throws Exception {
        Department d = dept("CSE", "Computer Science");
        mvc.perform(post("/admin/departments/" + d.getId() + "/status").with(csrf()).with(admin())
                .param("active", "false")).andExpect(redirectedUrl("/admin/departments?updated"));
        assertThat(deptRepo.findById(d.getId()).orElseThrow().isActive()).isFalse();
        mvc.perform(post("/admin/departments/" + d.getId() + "/status").with(csrf()).with(admin())
                .param("active", "true")).andExpect(redirectedUrl("/admin/departments?updated"));
        assertThat(deptRepo.findById(d.getId()).orElseThrow().isActive()).isTrue();
        assertThat(auditRepo.countByAction("DEPARTMENT_STATUS_CHANGED")).isEqualTo(2);
        assertThat(deptRepo.count()).isEqualTo(1);
    }

    @Test
    void unknownDepartmentIsNotFound() throws Exception {
        mvc.perform(get("/admin/departments/999999/edit").with(admin())).andExpect(status().isNotFound());
        mvc.perform(post("/admin/departments/999999/status").with(csrf()).with(admin())
                .param("active", "false")).andExpect(status().isNotFound());
    }

    // ---------- academic years ----------

    @Test
    void createAcademicYear() throws Exception {
        mvc.perform(postYear("/admin/academic-years", "2026-27", "2026-06-01", "2027-05-31"))
                .andExpect(redirectedUrl("/admin/academic-years?created"));
        AcademicYear y = yearRepo.findByLabelIgnoreCase("2026-27").orElseThrow();
        assertThat(y.getStartDate().toString()).isEqualTo("2026-06-01");
        assertThat(y.isActive()).isTrue();
        assertThat(auditRepo.countByAction("ACADEMIC_YEAR_CREATED")).isEqualTo(1);
    }

    @Test
    void academicYearEndMustBeAfterStart() throws Exception {
        mvc.perform(postYear("/admin/academic-years", "2026-27", "2027-05-31", "2026-06-01"))
                .andExpect(status().isOk());
        mvc.perform(postYear("/admin/academic-years", "2026-27", "2026-06-01", "2026-06-01"))
                .andExpect(status().isOk());
        assertThat(yearRepo.count()).isZero();
    }

    @Test
    void duplicateAcademicYearLabelIsRejected() throws Exception {
        year("2026-27");
        mvc.perform(postYear("/admin/academic-years", "2026-27", "2027-06-01", "2028-05-31"))
                .andExpect(status().isOk());
        assertThat(yearRepo.count()).isEqualTo(1);
    }

    @Test
    void missingAcademicYearFieldsAreRejected() throws Exception {
        mvc.perform(postYear("/admin/academic-years", "", "2026-06-01", "2027-05-31")).andExpect(status().isOk());
        mvc.perform(postYear("/admin/academic-years", "2026-27", "", "2027-05-31")).andExpect(status().isOk());
        mvc.perform(postYear("/admin/academic-years", "2026-27", "not-a-date", "2027-05-31"))
                .andExpect(status().isOk());
        assertThat(yearRepo.count()).isZero();
    }

    @Test
    void editAndDeactivateAcademicYear() throws Exception {
        AcademicYear y = year("2026-27");
        mvc.perform(postYear("/admin/academic-years/" + y.getId(), "2026-2027", "2026-06-15", "2027-05-31"))
                .andExpect(redirectedUrl("/admin/academic-years?updated"));
        assertThat(yearRepo.findById(y.getId()).orElseThrow().getLabel()).isEqualTo("2026-2027");
        mvc.perform(post("/admin/academic-years/" + y.getId() + "/status").with(csrf()).with(admin())
                .param("active", "false")).andExpect(redirectedUrl("/admin/academic-years?updated"));
        assertThat(yearRepo.findById(y.getId()).orElseThrow().isActive()).isFalse();
        assertThat(auditRepo.countByAction("ACADEMIC_YEAR_UPDATED")).isEqualTo(1);
        assertThat(auditRepo.countByAction("ACADEMIC_YEAR_STATUS_CHANGED")).isEqualTo(1);
    }

    // ---------- semesters ----------

    @Test
    void createSemesterWithValidDates() throws Exception {
        AcademicYear y = year("2026-27");
        mvc.perform(postSem("/admin/semesters", y.getId(), "1", "Semester 1", "2026-06-01", "2026-11-30", "2026-12-05"))
                .andExpect(redirectedUrl("/admin/semesters?created"));
        Semester s = semRepo.findByAcademicYear_IdAndSemesterNumber(y.getId(), 1).orElseThrow();
        assertThat(s.getDisplayName()).isEqualTo("Semester 1");
        assertThat(s.getPromotionDate().toString()).isEqualTo("2026-12-05");
        assertThat(auditRepo.countByAction("SEMESTER_CREATED")).isEqualTo(1);
        mvc.perform(get("/admin/semesters").with(admin()))
                .andExpect(content().string(containsString("Semester 1")))
                .andExpect(content().string(containsString("2026-27")));
    }

    @Test
    void semesterPromotionDateOnEndDateIsAllowed() throws Exception {
        AcademicYear y = year("2026-27");
        mvc.perform(postSem("/admin/semesters", y.getId(), "1", "Semester 1", "2026-06-01", "2026-11-30", "2026-11-30"))
                .andExpect(redirectedUrl("/admin/semesters?created"));
    }

    @Test
    void semesterPromotionBeforeEndIsRejected() throws Exception {
        AcademicYear y = year("2026-27");
        mvc.perform(postSem("/admin/semesters", y.getId(), "1", "Semester 1", "2026-06-01", "2026-11-30", "2026-11-29"))
                .andExpect(status().isOk());
        assertThat(semRepo.count()).isZero();
    }

    @Test
    void semesterEndBeforeStartIsRejected() throws Exception {
        AcademicYear y = year("2026-27");
        mvc.perform(postSem("/admin/semesters", y.getId(), "1", "Semester 1", "2026-11-30", "2026-06-01", "2026-12-05"))
                .andExpect(status().isOk());
        assertThat(semRepo.count()).isZero();
    }

    @Test
    void semesterMustStayInsideItsAcademicYear() throws Exception {
        AcademicYear y = year("2026-27");
        mvc.perform(postSem("/admin/semesters", y.getId(), "1", "S1", "2026-05-31", "2026-11-30", "2026-12-05"))
                .andExpect(status().isOk());
        mvc.perform(postSem("/admin/semesters", y.getId(), "2", "S2", "2026-12-01", "2027-06-01", "2027-06-05"))
                .andExpect(status().isOk());
        assertThat(semRepo.count()).isZero();
    }

    @Test
    void semesterNumberMustBeOneToTwelve() throws Exception {
        AcademicYear y = year("2026-27");
        mvc.perform(postSem("/admin/semesters", y.getId(), "0", "S0", "2026-06-01", "2026-11-30", "2026-12-05"))
                .andExpect(status().isOk());
        mvc.perform(postSem("/admin/semesters", y.getId(), "13", "S13", "2026-06-01", "2026-11-30", "2026-12-05"))
                .andExpect(status().isOk());
        assertThat(semRepo.count()).isZero();
    }

    @Test
    void duplicateSemesterNumberInSameYearIsRejectedButAllowedInAnotherYear() throws Exception {
        AcademicYear y1 = year("2026-27");
        AcademicYear y2 = yearRepo.save(new AcademicYear("2027-28", java.time.LocalDate.of(2027, 6, 1),
                java.time.LocalDate.of(2028, 5, 31)));
        mvc.perform(postSem("/admin/semesters", y1.getId(), "1", "S1", "2026-06-01", "2026-11-30", "2026-12-05"))
                .andExpect(redirectedUrl("/admin/semesters?created"));
        mvc.perform(postSem("/admin/semesters", y1.getId(), "1", "S1 again", "2026-06-01", "2026-11-30", "2026-12-05"))
                .andExpect(status().isOk());
        mvc.perform(postSem("/admin/semesters", y2.getId(), "1", "S1", "2027-06-01", "2027-11-30", "2027-12-05"))
                .andExpect(redirectedUrl("/admin/semesters?created"));
        assertThat(semRepo.count()).isEqualTo(2);
    }

    @Test
    void semesterCannotBeCreatedInAnInactiveYear() throws Exception {
        AcademicYear y = year("2026-27");
        y.setActive(false);
        yearRepo.save(y);
        mvc.perform(postSem("/admin/semesters", y.getId(), "1", "S1", "2026-06-01", "2026-11-30", "2026-12-05"))
                .andExpect(status().isOk());
        assertThat(semRepo.count()).isZero();
    }

    @Test
    void semesterWithoutYearIsRejected() throws Exception {
        mvc.perform(postSem("/admin/semesters", null, "1", "S1", "2026-06-01", "2026-11-30", "2026-12-05"))
                .andExpect(status().isOk());
        assertThat(semRepo.count()).isZero();
    }

    @Test
    void editAndDeactivateSemester() throws Exception {
        AcademicYear y = year("2026-27");
        Semester s = semRepo.save(new Semester(y, 1, "Semester 1", java.time.LocalDate.of(2026, 6, 1),
                java.time.LocalDate.of(2026, 11, 30), java.time.LocalDate.of(2026, 12, 5)));
        mvc.perform(get("/admin/semesters/" + s.getId() + "/edit").with(admin()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Semester 1")));
        mvc.perform(postSem("/admin/semesters/" + s.getId(), y.getId(), "1", "Odd semester",
                        "2026-06-10", "2026-11-25", "2026-12-01"))
                .andExpect(redirectedUrl("/admin/semesters?updated"));
        assertThat(semRepo.findById(s.getId()).orElseThrow().getDisplayName()).isEqualTo("Odd semester");
        mvc.perform(post("/admin/semesters/" + s.getId() + "/status").with(csrf()).with(admin())
                .param("active", "false")).andExpect(redirectedUrl("/admin/semesters?updated"));
        assertThat(semRepo.findById(s.getId()).orElseThrow().isActive()).isFalse();
        assertThat(auditRepo.countByAction("SEMESTER_UPDATED")).isEqualTo(1);
        assertThat(auditRepo.countByAction("SEMESTER_STATUS_CHANGED")).isEqualTo(1);
    }

    @Test
    void editingASemesterToCollideWithAnotherNumberIsRejected() throws Exception {
        AcademicYear y = year("2026-27");
        semRepo.save(new Semester(y, 1, "S1", java.time.LocalDate.of(2026, 6, 1),
                java.time.LocalDate.of(2026, 11, 30), java.time.LocalDate.of(2026, 12, 5)));
        Semester second = semRepo.save(new Semester(y, 2, "S2", java.time.LocalDate.of(2026, 12, 1),
                java.time.LocalDate.of(2027, 4, 30), java.time.LocalDate.of(2027, 5, 5)));
        mvc.perform(postSem("/admin/semesters/" + second.getId(), y.getId(), "1", "S2",
                "2026-12-01", "2027-04-30", "2027-05-05")).andExpect(status().isOk());
        assertThat(semRepo.findById(second.getId()).orElseThrow().getSemesterNumber()).isEqualTo(2);
    }

    @Test
    void dashboardLinksToAcademicPages() throws Exception {
        mvc.perform(get("/admin/home").with(admin()))
                .andExpect(content().string(containsString("/admin/departments")))
                .andExpect(content().string(containsString("/admin/academic-years")))
                .andExpect(content().string(containsString("/admin/semesters")));
    }
}
