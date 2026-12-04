package com.classvoice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.classvoice.domain.RoleName;
import com.classvoice.domain.Student;
import com.classvoice.domain.User;
import com.classvoice.domain.UserStatus;
import com.classvoice.repo.NotificationRepository;
import com.classvoice.repo.TeacherAssignmentRepository;
import com.classvoice.service.LifecycleService;
import com.classvoice.service.StudentData;
import com.classvoice.service.StudentImportService;
import com.classvoice.service.StudentService;
import com.classvoice.web.Credential;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PeopleFlowTest extends FlowTestBase {

    @Autowired StudentService studentService;
    @Autowired LifecycleService lifecycle;
    @Autowired NotificationRepository notifications;
    @Autowired TeacherAssignmentRepository assignments;

    private RequestPostProcessor asAdmin() {
        return user("admin1").roles("COLLEGE_ADMIN", "MAIN_ADMIN");
    }

    private StudentService.Created createStudent(String usn) {
        return studentService.create(admin.getId(), new StudentData(usn, "Asha Rao", secA.getId(), 2026, null, null, null));
    }

    // ---------- student accounts ----------

    @Test
    void creatingAStudentShowsTheTemporaryPasswordOnceAndStoresOnlyAHash() throws Exception {
        MvcResult res = mvc.perform(post("/admin/students").with(csrf()).with(asAdmin())
                        .param("usn", "1AB23CS001").param("fullName", "Asha Rao")
                        .param("sectionId", String.valueOf(secA.getId())).param("admissionYear", "2026")
                        .param("mobile", "9876543210").param("email", "asha@example.com"))
                .andExpect(redirectedUrl("/admin/students/credentials")).andReturn();
        Credential c = (Credential) res.getFlashMap().get("cred");
        assertThat(c.username()).isEqualTo("1AB23CS001");
        assertThat(c.password()).hasSize(12);
        User u = userRepo.findByUsername("1ab23cs001").orElseThrow();
        assertThat(u.isMustChangePassword()).isTrue();
        assertThat(u.getPasswordHash()).startsWith("$2").doesNotContain(c.password());
        mvc.perform(get("/admin/students/credentials").flashAttr("cred", c).with(asAdmin()))
                .andExpect(status().isOk()).andExpect(content().string(containsString(c.password())));
        mvc.perform(get("/admin/students/credentials").with(asAdmin())).andExpect(redirectedUrl("/admin/students"));
        assertThat(auditRepo.countByAction("STUDENT_CREATED")).isEqualTo(1);
        auditRepo.findAll().forEach(a -> assertThat(String.valueOf(a.getDetail())).doesNotContain(c.password()));
    }

    @Test
    void firstSignInForcesAPasswordChange() throws Exception {
        String temp = createStudent("1ab23cs001").temporaryPassword();
        MvcResult login = mvc.perform(post("/login").with(csrf()).param("username", "1ab23cs001").param("password", temp))
                .andExpect(redirectedUrl("/account/password?required")).andReturn();
        MockHttpSession session = (MockHttpSession) login.getRequest().getSession();
        mvc.perform(get("/student/home").session(session)).andExpect(redirectedUrl("/account/password?required"));
        mvc.perform(get("/account/password").param("required", "").session(session)).andExpect(status().isOk())
                .andExpect(content().string(containsString("temporary password")));
        mvc.perform(post("/account/password").session(session).with(csrf())
                        .param("currentPassword", temp).param("newPassword", "Brand-New-Pass-1")
                        .param("confirmPassword", "Brand-New-Pass-1"))
                .andExpect(redirectedUrl("/login?pwchanged"));
        mvc.perform(post("/login").with(csrf()).param("username", "1ab23cs001").param("password", temp))
                .andExpect(redirectedUrl("/login?error"));
        mvc.perform(post("/login").with(csrf()).param("username", "1ab23cs001").param("password", "Brand-New-Pass-1"))
                .andExpect(redirectedUrl("/student/home"));
    }

    @Test
    void invalidStudentDataIsRejectedWithoutLeavingAnAccountBehind() throws Exception {
        createStudent("1ab23cs001");
        long before = userRepo.findByRole_NameOrderByUsernameAsc(RoleName.STUDENT).size();
        String[][] bad = {
            {"1AB23CS001", "Dup Upper", String.valueOf(secA.getId()), ""},
            {"a b", "Bad Usn", String.valueOf(secA.getId()), ""},
            {"1AB23CS002", "Unknown Section", "999999", ""},
            {"1AB23CS003", "No Section", "", ""},
            {"1AB23CS004", "Bad Email", String.valueOf(secA.getId()), "not-an-email"},
            {"1AB23CS005", "X", String.valueOf(secA.getId()), ""}
        };
        for (String[] b : bad) {
            mvc.perform(post("/admin/students").with(csrf()).with(asAdmin())
                    .param("usn", b[0]).param("fullName", b[1]).param("sectionId", b[2]).param("email", b[3]))
                    .andExpect(status().isOk());
        }
        assertThat(userRepo.findByRole_NameOrderByUsernameAsc(RoleName.STUDENT)).hasSize((int) before);
    }

    @Test
    void studentCannotBeCreatedInAnInactiveSection() throws Exception {
        secB.setActive(false);
        sectionRepo.save(secB);
        mvc.perform(post("/admin/students").with(csrf()).with(asAdmin())
                .param("usn", "1AB23CS009").param("fullName", "Late Joiner")
                .param("sectionId", String.valueOf(secB.getId()))).andExpect(status().isOk());
        assertThat(studentRepo.count()).isZero();
    }

    @Test
    void editingAStudentCanCorrectTheUsnAndTransferTheSection() throws Exception {
        Student s = student("oldusn1", secA);
        mvc.perform(post("/admin/students/" + s.getId()).with(csrf()).with(asAdmin())
                        .param("usn", "NewUsn1").param("fullName", "Renamed Student")
                        .param("sectionId", String.valueOf(secB.getId())))
                .andExpect(redirectedUrl("/admin/students?updated"));
        assertThat(userRepo.findByUsername("oldusn1")).isEmpty();
        assertThat(userRepo.findByUsername("newusn1")).isPresent();
        Student after = studentRepo.findById(s.getId()).orElseThrow();
        assertThat(after.getSection().getId()).isEqualTo(secB.getId());
        assertThat(after.getFullName()).isEqualTo("Renamed Student");
        mvc.perform(post("/login").with(csrf()).param("username", "newusn1").param("password", PW))
                .andExpect(redirectedUrl("/student/home"));
    }

    @Test
    void editingToAnotherStudentsUsnIsRejected() throws Exception {
        student("first1", secA);
        Student second = student("second1", secA);
        mvc.perform(post("/admin/students/" + second.getId()).with(csrf()).with(asAdmin())
                .param("usn", "first1").param("fullName", "Second").param("sectionId", String.valueOf(secA.getId())))
                .andExpect(status().isOk());
        assertThat(userRepo.findByUsername("second1")).isPresent();
    }

    @Test
    void deactivatingAStudentBlocksSignInAndReactivatingRestoresIt() throws Exception {
        Student s = student("stu1", secA);
        mvc.perform(post("/admin/students/" + s.getId() + "/status").with(csrf()).with(asAdmin()).param("active", "false"))
                .andExpect(redirectedUrl("/admin/students?updated"));
        mvc.perform(post("/login").with(csrf()).param("username", "stu1").param("password", PW))
                .andExpect(redirectedUrl("/login?error"));
        mvc.perform(post("/admin/students/" + s.getId() + "/status").with(csrf()).with(asAdmin()).param("active", "true"));
        mvc.perform(post("/login").with(csrf()).param("username", "stu1").param("password", PW))
                .andExpect(redirectedUrl("/student/home"));
        assertThat(auditRepo.countByAction("STUDENT_STATUS_CHANGED")).isEqualTo(2);
    }

    @Test
    void adminPasswordResetIssuesANewTemporaryPasswordAndTheOldOneStopsWorking() throws Exception {
        Student s = student("stu1", secA);
        MvcResult res = mvc.perform(post("/admin/students/" + s.getId() + "/reset-password").with(csrf()).with(asAdmin()))
                .andExpect(redirectedUrl("/admin/students/credentials")).andReturn();
        Credential c = (Credential) res.getFlashMap().get("cred");
        mvc.perform(post("/login").with(csrf()).param("username", "stu1").param("password", PW))
                .andExpect(redirectedUrl("/login?error"));
        mvc.perform(post("/login").with(csrf()).param("username", "stu1").param("password", c.password()))
                .andExpect(redirectedUrl("/account/password?required"));
        assertThat(auditRepo.countByAction("STUDENT_PASSWORD_RESET")).isEqualTo(1);
    }

    @Test
    void onlyAdminsCanManageStudents() throws Exception {
        mvc.perform(get("/admin/students").with(user("t").roles("TEACHER"))).andExpect(status().isForbidden());
        mvc.perform(get("/admin/students").with(user("s").roles("STUDENT"))).andExpect(status().isForbidden());
        mvc.perform(post("/admin/students").with(csrf()).with(user("t").roles("TEACHER"))
                .param("usn", "x1234").param("fullName", "Nope").param("sectionId", String.valueOf(secA.getId())))
                .andExpect(status().isForbidden());
        mvc.perform(get("/admin/students")).andExpect(status().is3xxRedirection());
    }

    @Test
    void studentListCanBeSearchedAndFiltered() throws Exception {
        student("alpha1", secA);
        student("beta22", secB);
        mvc.perform(get("/admin/students").param("q", "alpha").with(asAdmin()))
                .andExpect(content().string(containsString("ALPHA1")))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("BETA22"))));
        mvc.perform(get("/admin/students").param("departmentId", String.valueOf(dept.getId())).with(asAdmin()))
                .andExpect(content().string(containsString("BETA22")));
    }

    // ---------- CSV import / export ----------

    private static final String HEADER =
            "usn,full_name,department_code,academic_year,semester_number,section_name,admission_year,expected_graduation_date,mobile,email\n";

    private MvcResult importCsv(String csv) throws Exception {
        return mvc.perform(multipart("/admin/students/import")
                .file(new MockMultipartFile("file", "students.csv", "text/csv", csv.getBytes()))
                .with(csrf()).with(asAdmin())).andExpect(status().isOk()).andReturn();
    }

    @Test
    void importReportsEveryRowAndImportsTheGoodOnes() throws Exception {
        MvcResult res = importCsv(HEADER
                + "1AB23CS010,Asha Rao,CSE,2026-27,1,A,2026,2030-06-30,9876543210,asha@example.com\n"
                + "1AB23CS011,Bad Section,CSE,2026-27,1,Z,2026,,,\n"
                + "1AB23CS010,Duplicate,CSE,2026-27,1,A,2026,,,\n"
                + "1AB23CS012,Ravi Kumar,CSE,2026-27,1,B,,,,\n");
        StudentImportService.Result r = (StudentImportService.Result) res.getModelAndView().getModel().get("result");
        assertThat(r.successes()).hasSize(2);
        assertThat(r.failures()).hasSize(2);
        assertThat(r.failures().get(0).row()).isEqualTo(3);
        assertThat(r.failures().get(1).row()).isEqualTo(4);
        assertThat(studentRepo.count()).isEqualTo(2);
        Student asha = studentRepo.findByUser_Id(userRepo.findByUsername("1ab23cs010").orElseThrow().getId()).orElseThrow();
        assertThat(asha.getExpectedGraduationDate()).isEqualTo(LocalDate.of(2030, 6, 30));
        assertThat(userRepo.findByUsername("1ab23cs010").orElseThrow().isMustChangePassword()).isTrue();
    }

    @Test
    void importCredentialsCanBeDownloadedOnlyOnce() throws Exception {
        MvcResult res = importCsv(HEADER + "1AB23CS010,Asha Rao,CSE,2026-27,1,A,,,,\n");
        MockHttpSession session = (MockHttpSession) res.getRequest().getSession(false);
        mvc.perform(get("/admin/students/import/errors.csv").session(session).with(asAdmin()))
                .andExpect(status().isOk()).andExpect(content().string(containsString("row,usn,error")));
        mvc.perform(get("/admin/students/import/credentials.csv").session(session).with(asAdmin()))
                .andExpect(status().isOk()).andExpect(content().string(containsString("1AB23CS010")));
        mvc.perform(get("/admin/students/import/credentials.csv").session(session).with(asAdmin()))
                .andExpect(status().isNotFound());
    }

    @Test
    void importRejectsAFileWithMissingColumns() throws Exception {
        MvcResult res = importCsv("full_name,department_code\nAsha,CSE\n");
        StudentImportService.Result r = (StudentImportService.Result) res.getModelAndView().getModel().get("result");
        assertThat(r.successes()).isEmpty();
        assertThat(r.failures()).hasSize(1);
        assertThat(r.failures().get(0).reason()).contains("usn");
        assertThat(studentRepo.count()).isZero();
    }

    @Test
    void importRejectsAnEmptyUploadAndTooManyRows() throws Exception {
        mvc.perform(multipart("/admin/students/import").file(new MockMultipartFile("file", "e.csv", "text/csv", new byte[0]))
                .with(csrf()).with(asAdmin())).andExpect(status().isOk())
                .andExpect(content().string(containsString("Choose a CSV file")));
        StringBuilder big = new StringBuilder(HEADER);
        for (int i = 0; i < 2001; i++) {
            big.append("U").append(i).append("X,Name Here,CSE,2026-27,1,A,,,,\n");
        }
        MvcResult res = importCsv(big.toString());
        StudentImportService.Result r = (StudentImportService.Result) res.getModelAndView().getModel().get("result");
        assertThat(r.successes()).isEmpty();
        assertThat(r.failures().get(0).reason()).contains("Too many rows");
    }

    @Test
    void importHandlesQuotedFieldsAndWindowsLineEndings() throws Exception {
        MvcResult res = importCsv(HEADER.replace("\n", "\r\n")
                + "1AB23CS020,\"Rao, Asha\",CSE,2026-27,1,A,,,,\r\n");
        StudentImportService.Result r = (StudentImportService.Result) res.getModelAndView().getModel().get("result");
        assertThat(r.successes()).hasSize(1);
        assertThat(r.successes().get(0).fullName()).isEqualTo("Rao, Asha");
    }

    @Test
    void templateAndExportAreCsvAndExportNeutralisesFormulas() throws Exception {
        mvc.perform(get("/admin/students/template.csv").with(asAdmin())).andExpect(status().isOk())
                .andExpect(content().string(containsString("usn,full_name,department_code")));
        User u = userService.createUser("evil1", PW, "=SUM(A1)", RoleName.STUDENT);
        studentRepo.save(new Student(u, "=SUM(A1)", secA, 2026, null, null, null));
        mvc.perform(get("/admin/students/export.csv").with(asAdmin())).andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andExpect(content().string(containsString("EVIL1")))
                .andExpect(content().string(containsString("'=SUM(A1)")));
    }

    // ---------- teachers ----------

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder register(String username, String pw, String confirm) {
        return post("/register/teacher").with(csrf())
                .param("fullName", "New Teacher").param("mobile", "9000000001")
                .param("departmentId", String.valueOf(dept.getId())).param("username", username)
                .param("password", pw).param("confirmPassword", confirm).param("email", "");
    }

    @Test
    void teacherRegistersWaitsForApprovalThenSignsIn() throws Exception {
        mvc.perform(register("newteach", "Long-Password-1", "Long-Password-1")).andExpect(redirectedUrl("/login?registered"));
        User t = userRepo.findByUsername("newteach").orElseThrow();
        assertThat(t.getStatus()).isEqualTo(UserStatus.PENDING_APPROVAL);
        assertThat(t.getDepartment().getId()).isEqualTo(dept.getId());
        assertThat(notifications.countByUserIdAndReadAtIsNull(admin.getId())).isEqualTo(1);
        mvc.perform(post("/login").with(csrf()).param("username", "newteach").param("password", "Long-Password-1"))
                .andExpect(redirectedUrl("/login?error"));
        mvc.perform(post("/admin/teachers/" + t.getId() + "/approve").with(csrf()).with(asAdmin()))
                .andExpect(redirectedUrl("/admin/teachers?approved"));
        mvc.perform(post("/login").with(csrf()).param("username", "newteach").param("password", "Long-Password-1"))
                .andExpect(redirectedUrl("/teacher/home"));
        assertThat(auditRepo.countByAction("TEACHER_REGISTERED")).isEqualTo(1);
        assertThat(auditRepo.countByAction("TEACHER_APPROVED")).isEqualTo(1);
    }

    @Test
    void invalidRegistrationsAreRejected() throws Exception {
        mvc.perform(register("newteach", "Long-Password-1", "Different-Pass-2")).andExpect(status().isOk());
        mvc.perform(register("newteach", "short", "short")).andExpect(status().isOk());
        mvc.perform(register("teacher1", "Long-Password-1", "Long-Password-1")).andExpect(status().isOk());
        mvc.perform(register("a b", "Long-Password-1", "Long-Password-1")).andExpect(status().isOk());
        mvc.perform(post("/register/teacher").with(csrf()).param("fullName", "X Y").param("mobile", "9000000001")
                .param("departmentId", "999999").param("username", "okname1")
                .param("password", "Long-Password-1").param("confirmPassword", "Long-Password-1")).andExpect(status().isOk());
        assertThat(userRepo.findByUsername("newteach")).isEmpty();
        assertThat(userRepo.findByUsername("okname1")).isEmpty();
    }

    @Test
    void registrationPageIsPublicAndRegistrationNeedsCsrf() throws Exception {
        mvc.perform(get("/register/teacher")).andExpect(status().isOk());
        mvc.perform(post("/register/teacher").param("username", "x")).andExpect(status().isForbidden());
    }

    @Test
    void adminCanRejectSuspendReactivateAndResetATeacher() throws Exception {
        mvc.perform(register("rejectme", "Long-Password-1", "Long-Password-1"));
        User r = userRepo.findByUsername("rejectme").orElseThrow();
        mvc.perform(post("/admin/teachers/" + r.getId() + "/reject").with(csrf()).with(asAdmin()))
                .andExpect(redirectedUrl("/admin/teachers?rejected"));
        assertThat(userRepo.findById(r.getId()).orElseThrow().getStatus()).isEqualTo(UserStatus.REJECTED);

        mvc.perform(post("/admin/teachers/" + teacher2.getId() + "/suspend").with(csrf()).with(asAdmin()))
                .andExpect(redirectedUrl("/admin/teachers?suspended"));
        mvc.perform(post("/login").with(csrf()).param("username", "teacher2").param("password", PW))
                .andExpect(redirectedUrl("/login?error"));
        mvc.perform(post("/admin/teachers/" + teacher2.getId() + "/reactivate").with(csrf()).with(asAdmin()))
                .andExpect(redirectedUrl("/admin/teachers?reactivated"));
        MvcResult res = mvc.perform(post("/admin/teachers/" + teacher2.getId() + "/reset-password").with(csrf()).with(asAdmin()))
                .andExpect(redirectedUrl("/admin/teachers/credentials")).andReturn();
        Credential c = (Credential) res.getFlashMap().get("cred");
        mvc.perform(post("/login").with(csrf()).param("username", "teacher2").param("password", c.password()))
                .andExpect(redirectedUrl("/account/password?required"));
    }

    @Test
    void approvingATeacherWhoIsNotPendingIsRefused() throws Exception {
        mvc.perform(post("/admin/teachers/" + teacher1.getId() + "/approve").with(csrf()).with(asAdmin()))
                .andExpect(redirectedUrl("/admin/teachers"));
        assertThat(userRepo.findById(teacher1.getId()).orElseThrow().getStatus()).isEqualTo(UserStatus.ACTIVE);
    }

    @Test
    void onlyAdminsSeeTheTeacherList() throws Exception {
        mvc.perform(get("/admin/teachers").with(asAdmin())).andExpect(status().isOk())
                .andExpect(content().string(containsString("teacher1")));
        mvc.perform(get("/admin/teachers").with(user("t").roles("TEACHER"))).andExpect(status().isForbidden());
        mvc.perform(post("/admin/teachers/" + teacher1.getId() + "/suspend").with(csrf()).with(user("t").roles("TEACHER")))
                .andExpect(status().isForbidden());
    }

    // ---------- assignments ----------

    @Test
    void adminAssignsATeacherToASubjectAndSection() throws Exception {
        mvc.perform(post("/admin/assignments").with(csrf()).with(asAdmin())
                        .param("teacherId", String.valueOf(teacher2.getId()))
                        .param("subjectId", String.valueOf(subject.getId())).param("sectionId", String.valueOf(secB.getId())))
                .andExpect(redirectedUrl("/admin/assignments?created"));
        assertThat(assignments.findActiveForTeacher(teacher2.getId())).hasSize(1);
        mvc.perform(get("/admin/assignments").with(asAdmin())).andExpect(content().string(containsString("CS101")));
        assertThat(auditRepo.countByAction("ASSIGNMENT_CREATED")).isEqualTo(1);
    }

    @Test
    void assignmentRulesAreEnforced() throws Exception {
        // duplicate of the fixture assignment
        mvc.perform(post("/admin/assignments").with(csrf()).with(asAdmin())
                .param("teacherId", String.valueOf(teacher1.getId()))
                .param("subjectId", String.valueOf(subject.getId())).param("sectionId", String.valueOf(secA.getId())))
                .andExpect(status().isOk());
        // pending teacher
        mvc.perform(register("pendingone", "Long-Password-1", "Long-Password-1"));
        User pending = userRepo.findByUsername("pendingone").orElseThrow();
        mvc.perform(post("/admin/assignments").with(csrf()).with(asAdmin())
                .param("teacherId", String.valueOf(pending.getId()))
                .param("subjectId", String.valueOf(subject.getId())).param("sectionId", String.valueOf(secA.getId())))
                .andExpect(status().isOk());
        // section from a different semester
        com.classvoice.domain.Semester other = semRepo.save(new com.classvoice.domain.Semester(year, 2, "Semester 2",
                LocalDate.of(2026, 12, 1), LocalDate.of(2027, 4, 30), LocalDate.of(2027, 5, 5)));
        com.classvoice.domain.Section otherSection = sectionRepo.save(new com.classvoice.domain.Section(dept, other, "A"));
        mvc.perform(post("/admin/assignments").with(csrf()).with(asAdmin())
                .param("teacherId", String.valueOf(teacher2.getId()))
                .param("subjectId", String.valueOf(subject.getId())).param("sectionId", String.valueOf(otherSection.getId())))
                .andExpect(status().isOk());
        assertThat(assignments.count()).isEqualTo(1);
    }

    @Test
    void assignmentCanBeDeactivated() throws Exception {
        Long id = assignments.findActiveForTeacher(teacher1.getId()).get(0).getId();
        mvc.perform(post("/admin/assignments/" + id + "/status").with(csrf()).with(asAdmin()).param("active", "false"))
                .andExpect(redirectedUrl("/admin/assignments?updated"));
        assertThat(assignments.findActiveForTeacher(teacher1.getId())).isEmpty();
    }

    @Test
    void onlyAdminsManageAssignments() throws Exception {
        mvc.perform(get("/admin/assignments").with(user("t").roles("TEACHER"))).andExpect(status().isForbidden());
        mvc.perform(get("/admin/assignments/new").with(user("s").roles("STUDENT"))).andExpect(status().isForbidden());
    }

    // ---------- lifecycle and sessions ----------

    @Test
    void studentsPastTheirGraduationDateAreDeactivatedAutomatically() {
        Student old = student("grad1", secA);
        old.update(old.getFullName(), secA, 2022, LocalDate.now().minusDays(1), null, null);
        studentRepo.save(old);
        Student current = student("stay1", secA);
        current.update(current.getFullName(), secA, 2024, LocalDate.now().plusYears(2), null, null);
        studentRepo.save(current);
        lifecycle.run();
        assertThat(userRepo.findByUsername("grad1").orElseThrow().getStatus()).isEqualTo(UserStatus.DISABLED);
        assertThat(userRepo.findByUsername("stay1").orElseThrow().getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(studentRepo.findById(old.getId())).isPresent();
        assertThat(auditRepo.countByAction("STUDENT_GRADUATED")).isEqualTo(1);
    }

    @Test
    void aSecondSignInEndsTheFirstStudentSession() throws Exception {
        student("stu1", secA);
        MvcResult first = mvc.perform(post("/login").with(csrf()).param("username", "stu1").param("password", PW))
                .andExpect(redirectedUrl("/student/home")).andReturn();
        MockHttpSession s1 = (MockHttpSession) first.getRequest().getSession();
        mvc.perform(get("/student/home").session(s1)).andExpect(status().isOk());
        MvcResult second = mvc.perform(post("/login").with(csrf()).param("username", "stu1").param("password", PW))
                .andExpect(redirectedUrl("/student/home")).andReturn();
        MockHttpSession s2 = (MockHttpSession) second.getRequest().getSession();
        mvc.perform(get("/student/home").session(s1)).andExpect(redirectedUrl("/login?replaced"));
        mvc.perform(get("/student/home").session(s2)).andExpect(status().isOk());
    }

    @Test
    void teachersAndAdminsMaySignInOnMoreThanOneDevice() throws Exception {
        MvcResult first = mvc.perform(post("/login").with(csrf()).param("username", "teacher1").param("password", PW))
                .andReturn();
        MockHttpSession s1 = (MockHttpSession) first.getRequest().getSession();
        mvc.perform(post("/login").with(csrf()).param("username", "teacher1").param("password", PW));
        mvc.perform(get("/teacher/home").session(s1)).andExpect(status().isOk());
    }

    @Test
    void deactivatedStudentIsSignedOutOnTheNextRequest() throws Exception {
        Student s = student("stu1", secA);
        MvcResult login = mvc.perform(post("/login").with(csrf()).param("username", "stu1").param("password", PW)).andReturn();
        MockHttpSession session = (MockHttpSession) login.getRequest().getSession();
        mvc.perform(post("/admin/students/" + s.getId() + "/status").with(csrf()).with(asAdmin()).param("active", "false"));
        mvc.perform(get("/student/home").session(session)).andExpect(redirectedUrl("/login?replaced"));
    }
}
