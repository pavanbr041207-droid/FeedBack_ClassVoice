package com.classvoice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.classvoice.domain.Student;
import com.classvoice.domain.User;
import com.classvoice.domain.UserStatus;
import com.classvoice.service.UserService;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** S-13D: instant delete, whole-class tools and shared temporary passwords (main admin only). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BulkToolsTest extends FlowTestBase {

    private static final String SHARED = "ClassTemp#2026";

    @Autowired PasswordEncoder encoder;

    private RequestPostProcessor main() {
        return user("admin1").roles("COLLEGE_ADMIN", "MAIN_ADMIN");
    }

    private User userOf(String username) {
        return userRepo.findByUsername(UserService.normalize(username)).orElse(null);
    }

    private static final String HDR = "usn,full_name,department_code,academic_year,semester_number,section_name\n";

    private String rows(String prefix, int n) {
        StringBuilder sb = new StringBuilder(HDR);
        for (int i = 1; i <= n; i++) {
            sb.append("1AB23CS").append(prefix).append(i).append(",Student ").append(prefix).append(i)
                    .append(",CSE,2026-27,1,A\n");
        }
        return sb.toString();
    }

    // ---------- instant delete ----------

    @Test
    void instantDeleteNeedsNoTypingAndAnswersNoContentToTheScript() throws Exception {
        Student st = student("stu1", secA);
        Long userId = st.getUser().getId();
        mvc.perform(post("/admin/students/" + st.getId() + "/delete-now").with(csrf()).with(main())
                        .header("X-Requested-With", "fetch"))
                .andExpect(status().isNoContent());
        assertThat(studentRepo.findById(st.getId())).isEmpty();
        assertThat(userRepo.findById(userId)).isEmpty();
        assertThat(auditRepo.findAll()).anyMatch(a -> "STUDENT_DELETED".equals(a.getAction()));
        // deleting again is harmless
        mvc.perform(post("/admin/students/" + st.getId() + "/delete-now").with(csrf()).with(main())
                        .header("X-Requested-With", "fetch"))
                .andExpect(status().isNoContent());
    }

    @Test
    void instantDeleteWithoutJavascriptGoesBackToTheList() throws Exception {
        Student st = student("stu2", secA);
        mvc.perform(post("/admin/students/" + st.getId() + "/delete-now").with(csrf()).with(main()))
                .andExpect(redirectedUrl("/admin/students?deleted"));
        assertThat(studentRepo.findById(st.getId())).isEmpty();
    }

    @Test
    void onlyTheMainAdminWithATokenMayInstantDelete() throws Exception {
        Student st = student("stu3", secA);
        String url = "/admin/students/" + st.getId() + "/delete-now";
        for (RequestPostProcessor who : new RequestPostProcessor[] {
                user("sub").roles("COLLEGE_ADMIN"), user("t").roles("TEACHER"), user("s").roles("STUDENT")}) {
            mvc.perform(post(url).with(csrf()).with(who)).andExpect(status().isForbidden());
        }
        mvc.perform(post(url).with(main())).andExpect(status().isForbidden());
        assertThat(studentRepo.findById(st.getId())).isPresent();
        mvc.perform(post("/admin/teachers/" + teacher2.getId() + "/delete-now").with(csrf())
                .with(user("sub").roles("COLLEGE_ADMIN"))).andExpect(status().isForbidden());
    }

    @Test
    void aTeacherWithSessionsIsRefusedButOneWithoutIsDeleted() throws Exception {
        activeSession("BULKT00001");
        mvc.perform(post("/admin/teachers/" + teacher1.getId() + "/delete-now").with(csrf()).with(main())
                        .header("X-Requested-With", "fetch"))
                .andExpect(status().isConflict())
                .andExpect(content().string(containsString("Suspend")));
        assertThat(userRepo.findById(teacher1.getId())).isPresent();
        mvc.perform(post("/admin/teachers/" + teacher1.getId() + "/delete-now").with(csrf()).with(main()))
                .andExpect(redirectedUrl("/admin/teachers?cannotDelete"));
        mvc.perform(post("/admin/teachers/" + teacher2.getId() + "/delete-now").with(csrf()).with(main())
                        .header("X-Requested-With", "fetch"))
                .andExpect(status().isNoContent());
        assertThat(userRepo.findById(teacher2.getId())).isEmpty();
    }

    // ---------- delete a whole class ----------

    @Test
    void bulkDeleteRemovesOnlyTheChosenClass() throws Exception {
        student("a1", secA);
        student("a2", secA);
        student("a3", secA);
        Student b1 = student("b1", secB);
        mvc.perform(get("/admin/bulk/students/delete").param("sectionId", String.valueOf(secA.getId())).with(main()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Yes, delete all 3")));
        mvc.perform(post("/admin/bulk/students/delete").param("sectionId", String.valueOf(secA.getId()))
                        .with(csrf()).with(main()))
                .andExpect(redirectedUrl("/admin/students?bulkDeleted=3"));
        assertThat(userOf("a1")).isNull();
        assertThat(userOf("a3")).isNull();
        assertThat(studentRepo.findById(b1.getId())).isPresent();
        assertThat(auditRepo.findAll()).anyMatch(a -> "STUDENTS_BULK_DELETED".equals(a.getAction())
                && "count=3".equals(a.getDetail()));
    }

    @Test
    void bulkDeleteBySemesterRemovesEverySectionOfIt() throws Exception {
        student("a1", secA);
        student("b1", secB);
        mvc.perform(post("/admin/bulk/students/delete").param("semesterId", String.valueOf(sem.getId()))
                        .with(csrf()).with(main()))
                .andExpect(redirectedUrl("/admin/students?bulkDeleted=2"));
        assertThat(studentRepo.count()).isZero();
    }

    @Test
    void bulkDeleteNeedsExactlyOneChoice() throws Exception {
        student("a1", secA);
        mvc.perform(post("/admin/bulk/students/delete").with(csrf()).with(main()))
                .andExpect(redirectedUrl("/admin/bulk/students/delete?error"));
        mvc.perform(post("/admin/bulk/students/delete").param("sectionId", String.valueOf(secA.getId()))
                        .param("semesterId", String.valueOf(sem.getId())).with(csrf()).with(main()))
                .andExpect(redirectedUrl("/admin/bulk/students/delete?error"));
        assertThat(studentRepo.count()).isEqualTo(1);
    }

    @Test
    void bulkDeleteOfTeachersSkipsThoseWithFeedbackSessions() throws Exception {
        activeSession("BULKT00002");
        mvc.perform(get("/admin/bulk/teachers/delete").with(main())).andExpect(status().isOk())
                .andExpect(content().string(containsString("skipped")));
        mvc.perform(post("/admin/bulk/teachers/delete").with(csrf()).with(main()))
                .andExpect(redirectedUrl("/admin/teachers?bulkDeleted=1&skipped=1"));
        assertThat(userRepo.findById(teacher1.getId())).isPresent();
        assertThat(userRepo.findById(teacher2.getId())).isEmpty();
    }

    @Test
    void bulkPagesAndPostsAreForTheMainAdminOnly() throws Exception {
        String[] pages = {"/admin/bulk/students/delete", "/admin/bulk/students/reset",
                "/admin/bulk/teachers/delete", "/admin/bulk/teachers/reset", "/admin/bulk/credentials.csv"};
        for (RequestPostProcessor who : new RequestPostProcessor[] {
                user("sub").roles("COLLEGE_ADMIN"), user("t").roles("TEACHER"), user("s").roles("STUDENT")}) {
            for (String p : pages) {
                mvc.perform(get(p).with(who)).andExpect(status().isForbidden());
            }
            mvc.perform(post("/admin/bulk/students/delete").param("sectionId", "1").with(csrf()).with(who))
                    .andExpect(status().isForbidden());
            mvc.perform(post("/admin/bulk/students/reset").param("sectionId", "1").with(csrf()).with(who))
                    .andExpect(status().isForbidden());
        }
        mvc.perform(get("/admin/bulk/students/delete")).andExpect(status().is3xxRedirection());
        mvc.perform(post("/admin/bulk/students/delete").param("sectionId", "1").with(main()))
                .andExpect(status().isForbidden());
    }

    @Test
    void anUnknownKindIsNotFound() throws Exception {
        mvc.perform(get("/admin/bulk/parents/delete").with(main())).andExpect(status().isNotFound());
    }

    // ---------- shared temporary password at import ----------

    @Test
    void importWithTheSamePasswordGivesEveryoneThatPasswordAndForcesAChange() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "s.csv", "text/csv",
                rows("90", 3).getBytes(StandardCharsets.UTF_8));
        mvc.perform(multipart("/admin/students/import").file(file).param("tempMode", "same")
                        .param("sharedPassword", SHARED).with(csrf()).with(main()))
                .andExpect(status().isOk())
                .andExpect(model().attribute("sharedMode", true))
                .andExpect(content().string(containsString("same temporary password")));
        for (int i = 1; i <= 3; i++) {
            User u = userOf("1AB23CS90" + i);
            assertThat(u).isNotNull();
            assertThat(encoder.matches(SHARED, u.getPasswordHash())).isTrue();
            assertThat(u.isMustChangePassword()).isTrue();
        }
        assertThat(userOf("1AB23CS901").getPasswordHash()).isNotEqualTo(userOf("1AB23CS902").getPasswordHash());
    }

    @Test
    void importWithDifferentPasswordsStaysTheDefault() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "s.csv", "text/csv",
                rows("91", 2).getBytes(StandardCharsets.UTF_8));
        mvc.perform(multipart("/admin/students/import").file(file).with(csrf()).with(main()))
                .andExpect(status().isOk());
        assertThat(encoder.matches(SHARED, userOf("1AB23CS911").getPasswordHash())).isFalse();
        assertThat(userOf("1AB23CS911").isMustChangePassword()).isTrue();
    }

    @Test
    void aTooShortSharedPasswordImportsNobody() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "s.csv", "text/csv",
                rows("92", 2).getBytes(StandardCharsets.UTF_8));
        mvc.perform(multipart("/admin/students/import").file(file).param("tempMode", "same")
                        .param("sharedPassword", "short").with(csrf()).with(main()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("10 to 100")));
        assertThat(userOf("1AB23CS921")).isNull();
    }

    // ---------- new temporary passwords for a class or department ----------

    @Test
    void resetWithDifferentPasswordsGivesAOneTimeSheet() throws Exception {
        student("r1", secA);
        student("r2", secA);
        MockHttpSession session = new MockHttpSession();
        mvc.perform(post("/admin/bulk/students/reset").param("sectionId", String.valueOf(secA.getId()))
                        .param("mode", "different").session(session).with(csrf()).with(main()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/admin/bulk/credentials.csv")));
        String csv = mvc.perform(get("/admin/bulk/credentials.csv").session(session).with(main()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String[] lines = csv.trim().split("\\R");
        assertThat(lines[0]).isEqualTo("username,name,temporary_password");
        assertThat(lines).hasSize(3);
        String[] first = lines[1].split(",");
        User u = userOf(first[0]);
        assertThat(encoder.matches(first[2], u.getPasswordHash())).isTrue();
        assertThat(encoder.matches(PW, u.getPasswordHash())).isFalse();
        assertThat(u.isMustChangePassword()).isTrue();
        mvc.perform(get("/admin/bulk/credentials.csv").session(session).with(main())).andExpect(status().isNotFound());
    }

    @Test
    void resetWithTheSamePasswordChangesEveryActiveAccountAndExportsNothing() throws Exception {
        student("r3", secA);
        student("r4", secA);
        Student off = student("r5", secA);
        userService.setStatus(off.getUser().getId(), UserStatus.DISABLED);
        MockHttpSession session = new MockHttpSession();
        mvc.perform(post("/admin/bulk/students/reset").param("sectionId", String.valueOf(secA.getId()))
                        .param("mode", "same").param("sharedPassword", SHARED).session(session).with(csrf()).with(main()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(SHARED)));
        assertThat(encoder.matches(SHARED, userOf("r3").getPasswordHash())).isTrue();
        assertThat(encoder.matches(SHARED, userOf("r4").getPasswordHash())).isTrue();
        assertThat(encoder.matches(SHARED, userOf("r5").getPasswordHash())).isFalse();
        mvc.perform(get("/admin/bulk/credentials.csv").session(session).with(main())).andExpect(status().isNotFound());
    }

    @Test
    void aShortSharedPasswordChangesNobody() throws Exception {
        student("r6", secA);
        mvc.perform(post("/admin/bulk/students/reset").param("sectionId", String.valueOf(secA.getId()))
                        .param("mode", "same").param("sharedPassword", "x").with(csrf()).with(main()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("10 to 100")));
        assertThat(encoder.matches(PW, userOf("r6").getPasswordHash())).isTrue();
    }

    @Test
    void teachersGetNewPasswordsByDepartment() throws Exception {
        MockHttpSession session = new MockHttpSession();
        mvc.perform(post("/admin/bulk/teachers/reset").param("departmentId", String.valueOf(dept.getId()))
                        .param("mode", "different").session(session).with(csrf()).with(main()))
                .andExpect(status().isOk());
        String csv = mvc.perform(get("/admin/bulk/credentials.csv").session(session).with(main()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(csv).contains("teacher1").contains("teacher2");
        assertThat(encoder.matches(PW, userOf("teacher1").getPasswordHash())).isFalse();
        assertThat(userOf("teacher1").isMustChangePassword()).isTrue();
    }

    @Test
    void thePostsNeedACsrfToken() throws Exception {
        student("c1", secA);
        mvc.perform(post("/admin/bulk/students/delete").param("sectionId", String.valueOf(secA.getId())).with(main()))
                .andExpect(status().isForbidden());
        mvc.perform(post("/admin/bulk/students/reset").param("sectionId", String.valueOf(secA.getId())).with(main()))
                .andExpect(status().isForbidden());
        assertThat(studentRepo.count()).isEqualTo(1);
    }

    // ---------- the pages ----------

    @Test
    void theListsOfferTheNewToolsToTheMainAdminOnly() throws Exception {
        student("p1", secA);
        mvc.perform(get("/admin/students").with(main())).andExpect(status().isOk())
                .andExpect(content().string(containsString("/admin/bulk/students/delete")))
                .andExpect(content().string(containsString("instant-delete")));
        mvc.perform(get("/admin/teachers").with(main())).andExpect(status().isOk())
                .andExpect(content().string(containsString("/admin/bulk/teachers/reset")));
        // The page script is loaded for everyone; what a sub-admin must never get is the delete form or the bulk links.
        mvc.perform(get("/admin/students").with(user("sub").roles("COLLEGE_ADMIN"))).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("delete-now"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("/admin/bulk/"))));
        mvc.perform(get("/admin/teachers").with(user("sub").roles("COLLEGE_ADMIN"))).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("delete-now"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("/admin/bulk/"))));
    }
}
