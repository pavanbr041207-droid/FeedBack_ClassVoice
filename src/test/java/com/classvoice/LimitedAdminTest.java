package com.classvoice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.classvoice.domain.*;
import com.classvoice.repo.*;
import com.classvoice.service.*;
import com.classvoice.web.Credential;
import jakarta.servlet.http.Cookie;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
class LimitedAdminTest extends FlowTestBase {

    private RequestPostProcessor main() {
        return user("admin1").roles("COLLEGE_ADMIN", "MAIN_ADMIN");
    }

    private RequestPostProcessor limited() {
        return user("limited1").roles("COLLEGE_ADMIN");
    }

    private User makeLimited() {
        return userService.createAdmin("limited1", PW, "Limited One", AdminLevel.LIMITED, false);
    }

    private MockHttpSession signIn(String username) throws Exception {
        MvcResult r = mvc.perform(post("/login").with(csrf()).param("username", username).param("password", PW))
                .andExpect(redirectedUrl("/admin/home")).andReturn();
        return (MockHttpSession) r.getRequest().getSession();
    }

    @Test
    void mainAdminCreatesALimitedAdminWithAOneTimePassword() throws Exception {
        MvcResult res = mvc.perform(post("/admin/admins").with(csrf()).with(main())
                        .param("username", "limited1").param("displayName", "Limited One"))
                .andExpect(redirectedUrl("/admin/admins/credentials")).andReturn();
        Credential c = (Credential) res.getFlashMap().get("cred");
        User u = userRepo.findByUsername("limited1").orElseThrow();
        assertThat(u.getAdminLevel()).isEqualTo(AdminLevel.LIMITED);
        assertThat(u.isMustChangePassword()).isTrue();
        assertThat(u.getPasswordHash()).startsWith("$2").doesNotContain(c.password());
        mvc.perform(post("/login").with(csrf()).param("username", "limited1").param("password", c.password()))
                .andExpect(redirectedUrl("/account/password?required"));
        assertThat(auditRepo.countByAction("ADMIN_CREATED")).isEqualTo(1);
    }

    @Test
    void invalidLimitedAdminDetailsAreRejected() throws Exception {
        makeLimited();
        mvc.perform(post("/admin/admins").with(csrf()).with(main()).param("username", "limited1").param("displayName", "Dup"))
                .andExpect(status().isOk());
        mvc.perform(post("/admin/admins").with(csrf()).with(main()).param("username", "a b").param("displayName", "Bad"))
                .andExpect(status().isOk());
        mvc.perform(post("/admin/admins").with(csrf()).with(main()).param("username", "fine1").param("displayName", " "))
                .andExpect(status().isOk());
        assertThat(userRepo.findByRole_NameOrderByUsernameAsc(RoleName.COLLEGE_ADMIN)).hasSize(2);
    }

    @Test
    void limitedAdminSeesADashboardWithoutTheMainAdminTiles() throws Exception {
        makeLimited();
        MockHttpSession limitedSession = signIn("limited1");
        mvc.perform(get("/admin/home").session(limitedSession)).andExpect(status().isOk())
                .andExpect(content().string(containsString("Limited admin")))
                .andExpect(content().string(not(containsString("Audit log"))))
                .andExpect(content().string(not(containsString("Backup and restore"))))
                .andExpect(content().string(not(containsString("Limited admins"))));
        mvc.perform(get("/admin/audit").session(limitedSession)).andExpect(status().isForbidden());

        MockHttpSession mainSession = signIn("admin1");
        mvc.perform(get("/admin/home").session(mainSession)).andExpect(status().isOk())
                .andExpect(content().string(containsString("Main admin")))
                .andExpect(content().string(containsString("Audit log")))
                .andExpect(content().string(containsString("Backup and restore")))
                .andExpect(content().string(containsString("Limited admins")));
        mvc.perform(get("/admin/audit").session(mainSession)).andExpect(status().isOk());
    }

    @Test
    void limitedAdminCanUseTheEverydayPages() throws Exception {
        for (String path : new String[] {"/admin/students", "/admin/teachers", "/admin/assignments", "/admin/questions",
                "/admin/sessions", "/admin/reports", "/admin/promotion", "/admin/quick-start", "/admin/subjects",
                "/admin/departments", "/admin/academic-years", "/admin/semesters", "/admin/sections", "/admin/subjects/import"}) {
            mvc.perform(get(path).with(limited())).andExpect(status().isOk());
        }
    }

    @Test
    void limitedAdminIsBlockedFromMainAdminOnlyAreas() throws Exception {
        Student st = student("stu1", secA);
        for (String path : new String[] {"/admin/admins", "/admin/admins/new", "/admin/audit", "/admin/investigations",
                "/admin/settings", "/admin/backup", "/admin/students/" + st.getId() + "/delete",
                "/admin/teachers/" + teacher2.getId() + "/delete"}) {
            mvc.perform(get(path).with(limited())).andExpect(status().isForbidden());
        }
        mvc.perform(post("/admin/admins").with(csrf()).with(limited()).param("username", "x1234").param("displayName", "Nope"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/admin/backup/download").with(csrf()).with(limited())).andExpect(status().isForbidden());
        mvc.perform(post("/admin/students/" + st.getId() + "/delete").with(csrf()).with(limited()).param("confirm", "STU1"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/admin/teachers/" + teacher2.getId() + "/delete").with(csrf()).with(limited())
                .param("confirm", "teacher2")).andExpect(status().isForbidden());
        mvc.perform(post("/admin/settings/name").with(csrf()).with(limited()).param("displayName", "Hacked"))
                .andExpect(status().isForbidden());
        assertThat(studentRepo.count()).isEqualTo(1);
        assertThat(userRepo.findByUsername("teacher2")).isPresent();
    }

    @Test
    void mainAdminCanOpenTheMainAdminOnlyAreas() throws Exception {
        for (String path : new String[] {"/admin/admins", "/admin/admins/new", "/admin/audit", "/admin/investigations",
                "/admin/settings", "/admin/backup"}) {
            mvc.perform(get(path).with(main())).andExpect(status().isOk());
        }
    }

    @Test
    void teachersAndStudentsCannotOpenAdminAccounts() throws Exception {
        mvc.perform(get("/admin/admins").with(user("t").roles("TEACHER"))).andExpect(status().isForbidden());
        mvc.perform(get("/admin/admins").with(user("s").roles("STUDENT"))).andExpect(status().isForbidden());
        mvc.perform(get("/admin/admins")).andExpect(status().is3xxRedirection());
    }

    @Test
    void disablingALimitedAdminBlocksSignInAndEnablingRestoresIt() throws Exception {
        User l = makeLimited();
        mvc.perform(post("/admin/admins/" + l.getId() + "/status").with(csrf()).with(main()).param("active", "false"))
                .andExpect(redirectedUrl("/admin/admins?updated"));
        mvc.perform(post("/login").with(csrf()).param("username", "limited1").param("password", PW))
                .andExpect(redirectedUrl("/login?error"));
        mvc.perform(post("/admin/admins/" + l.getId() + "/status").with(csrf()).with(main()).param("active", "true"));
        mvc.perform(post("/login").with(csrf()).param("username", "limited1").param("password", PW))
                .andExpect(redirectedUrl("/admin/home"));
        assertThat(auditRepo.countByAction("ADMIN_STATUS_CHANGED")).isEqualTo(2);
    }

    @Test
    void aMainAdminCannotBeDisabledOrResetFromTheScreens() throws Exception {
        mvc.perform(post("/admin/admins/" + admin.getId() + "/status").with(csrf()).with(main()).param("active", "false"))
                .andExpect(redirectedUrl("/admin/admins"));
        mvc.perform(post("/admin/admins/" + admin.getId() + "/reset-password").with(csrf()).with(main()))
                .andExpect(redirectedUrl("/admin/admins"));
        assertThat(userRepo.findById(admin.getId()).orElseThrow().getStatus()).isEqualTo(UserStatus.ACTIVE);
        mvc.perform(post("/login").with(csrf()).param("username", "admin1").param("password", PW))
                .andExpect(redirectedUrl("/admin/home"));
    }

    @Test
    void resettingALimitedAdminsPasswordIssuesANewTemporaryOne() throws Exception {
        User l = makeLimited();
        MvcResult res = mvc.perform(post("/admin/admins/" + l.getId() + "/reset-password").with(csrf()).with(main()))
                .andExpect(redirectedUrl("/admin/admins/credentials")).andReturn();
        Credential c = (Credential) res.getFlashMap().get("cred");
        mvc.perform(post("/login").with(csrf()).param("username", "limited1").param("password", PW))
                .andExpect(redirectedUrl("/login?error"));
        mvc.perform(post("/login").with(csrf()).param("username", "limited1").param("password", c.password()))
                .andExpect(redirectedUrl("/account/password?required"));
        assertThat(auditRepo.countByAction("ADMIN_PASSWORD_RESET")).isEqualTo(1);
    }

    @Test
    void adminListShowsLevelsAndButtonsOnlyForLimitedAdmins() throws Exception {
        makeLimited();
        mvc.perform(get("/admin/admins").with(main())).andExpect(status().isOk())
                .andExpect(content().string(containsString("limited1")))
                .andExpect(content().string(containsString("LIMITED")))
                .andExpect(content().string(containsString("Main admin")));
    }

    // ---------- editing a teacher ----------

    @Test
    void adminEditsATeachersDetailsAndTeachersCannotEditThemselves() throws Exception {
        mvc.perform(post("/admin/teachers/" + teacher1.getId()).with(csrf()).with(limited())
                        .param("fullName", "Teacher Renamed").param("mobile", "9123456789")
                        .param("email", "teach@example.com").param("departmentId", String.valueOf(dept.getId())))
                .andExpect(redirectedUrl("/admin/teachers?updated"));
        User t = userRepo.findById(teacher1.getId()).orElseThrow();
        assertThat(t.getDisplayName()).isEqualTo("Teacher Renamed");
        assertThat(t.getMobile()).isEqualTo("9123456789");
        assertThat(t.getEmail()).isEqualTo("teach@example.com");
        assertThat(auditRepo.countByAction("TEACHER_UPDATED")).isEqualTo(1);
        mvc.perform(get("/admin/teachers/" + teacher1.getId() + "/edit").with(limited())).andExpect(status().isOk())
                .andExpect(content().string(containsString("Teacher Renamed")));
        mvc.perform(get("/admin/teachers/" + teacher1.getId() + "/edit").with(user("teacher1").roles("TEACHER")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/admin/teachers/" + teacher1.getId()).with(csrf()).with(user("teacher1").roles("TEACHER"))
                .param("fullName", "Self Edit").param("mobile", "9000000000")
                .param("departmentId", String.valueOf(dept.getId()))).andExpect(status().isForbidden());
    }

    @Test
    void invalidTeacherEditsAreRejected() throws Exception {
        String id = String.valueOf(teacher1.getId());
        mvc.perform(post("/admin/teachers/" + id).with(csrf()).with(limited()).param("fullName", "X")
                .param("mobile", "9123456789").param("departmentId", String.valueOf(dept.getId()))).andExpect(status().isOk());
        mvc.perform(post("/admin/teachers/" + id).with(csrf()).with(limited()).param("fullName", "Valid Name")
                .param("mobile", "abc").param("departmentId", String.valueOf(dept.getId()))).andExpect(status().isOk());
        mvc.perform(post("/admin/teachers/" + id).with(csrf()).with(limited()).param("fullName", "Valid Name")
                .param("mobile", "9123456789").param("email", "bad").param("departmentId", String.valueOf(dept.getId())))
                .andExpect(status().isOk());
        mvc.perform(post("/admin/teachers/" + id).with(csrf()).with(limited()).param("fullName", "Valid Name")
                .param("mobile", "9123456789").param("departmentId", "999999")).andExpect(status().isOk());
        assertThat(userRepo.findById(teacher1.getId()).orElseThrow().getDisplayName()).isEqualTo("Teacher One");
    }
}
