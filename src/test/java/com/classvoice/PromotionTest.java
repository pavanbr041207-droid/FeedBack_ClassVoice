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
class PromotionTest extends FlowTestBase {

    Semester from;
    Semester to;
    Section fromA;
    Section fromB;
    Section toA;
    Section toB;

    @org.junit.jupiter.api.BeforeEach
    void promotionSetUp() {
        from = semRepo.save(new Semester(year, 3, "Semester 3", LocalDate.of(2026, 6, 1), LocalDate.of(2026, 11, 30),
                LocalDate.now().minusDays(1)));
        to = semRepo.save(new Semester(year, 4, "Semester 4", LocalDate.of(2026, 12, 1), LocalDate.of(2027, 4, 30),
                LocalDate.of(2027, 5, 5)));
        fromA = sectionRepo.save(new Section(dept, from, "A"));
        fromB = sectionRepo.save(new Section(dept, from, "B"));
        toA = sectionRepo.save(new Section(dept, to, "A"));
        toB = sectionRepo.save(new Section(dept, to, "B"));
    }

    private RequestPostProcessor asAdmin() {
        return user("limited1").roles("COLLEGE_ADMIN");
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder run(Semester f, Semester t, String mode, boolean early) {
        return post("/admin/promotion/run").with(csrf()).with(asAdmin())
                .param("departmentId", String.valueOf(dept.getId())).param("fromId", String.valueOf(f.getId()))
                .param("toId", t == null ? "" : String.valueOf(t.getId())).param("mode", mode)
                .param("runEarly", String.valueOf(early));
    }

    private Section sectionOf(Student s) {
        return studentRepo.findById(s.getId()).orElseThrow().getSection();
    }

    @Test
    void studentsMoveToTheSameNamedSectionInTheNextSemester() throws Exception {
        Student a = student("stuA", fromA);
        Student b = student("stuB", fromB);
        mvc.perform(run(from, to, "promote", false)).andExpect(redirectedUrl("/admin/promotion?done=2&mode=promote"));
        assertThat(sectionOf(a).getId()).isEqualTo(toA.getId());
        assertThat(sectionOf(b).getId()).isEqualTo(toB.getId());
        assertThat(auditRepo.countByAction("PROMOTION_BATCH")).isEqualTo(1);
    }

    @Test
    void studentsWithoutAMatchingSectionStayAndAreListed() throws Exception {
        toB.setActive(false);
        sectionRepo.save(toB);
        Student a = student("stuA", fromA);
        Student b = student("stuB", fromB);
        mvc.perform(post("/admin/promotion/preview").with(csrf()).with(asAdmin())
                        .param("departmentId", String.valueOf(dept.getId())).param("fromId", String.valueOf(from.getId()))
                        .param("toId", String.valueOf(to.getId())).param("mode", "promote"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("STUA")))
                .andExpect(content().string(containsString("is inactive")));
        mvc.perform(run(from, to, "promote", false)).andExpect(redirectedUrl("/admin/promotion?done=1&mode=promote"));
        assertThat(sectionOf(a).getId()).isEqualTo(toA.getId());
        assertThat(sectionOf(b).getId()).isEqualTo(fromB.getId());
    }

    @Test
    void previewChangesNothing() throws Exception {
        Student a = student("stuA", fromA);
        mvc.perform(post("/admin/promotion/preview").with(csrf()).with(asAdmin())
                        .param("departmentId", String.valueOf(dept.getId())).param("fromId", String.valueOf(from.getId()))
                        .param("toId", String.valueOf(to.getId())).param("mode", "promote"))
                .andExpect(status().isOk()).andExpect(content().string(containsString("STUA")))
                .andExpect(content().string(containsString("Confirm and apply")));
        assertThat(sectionOf(a).getId()).isEqualTo(fromA.getId());
        assertThat(auditRepo.countByAction("PROMOTION_BATCH")).isZero();
    }

    @Test
    void beforeThePromotionDateItIsRefusedUnlessRunEarlyIsTicked() throws Exception {
        Semester future = semRepo.save(new Semester(year, 5, "Semester 5", LocalDate.of(2026, 6, 1),
                LocalDate.of(2026, 11, 30), LocalDate.now().plusDays(30)));
        Section futureA = sectionRepo.save(new Section(dept, future, "A"));
        Student a = student("stuA", futureA);
        mvc.perform(run(future, to, "promote", false)).andExpect(status().isOk())
                .andExpect(content().string(containsString("promotion date")));
        assertThat(sectionOf(a).getId()).isEqualTo(futureA.getId());
        mvc.perform(run(future, to, "promote", true)).andExpect(redirectedUrl("/admin/promotion?done=1&mode=promote"));
        assertThat(sectionOf(a).getId()).isEqualTo(toA.getId());
        assertThat(auditRepo.findAll().stream().anyMatch(x -> "PROMOTION_BATCH".equals(x.getAction())
                && x.getDetail().contains("early=true"))).isTrue();
    }

    @Test
    void onlyActiveStudentsOfTheChosenDepartmentMove() throws Exception {
        Student inactive = student("gone1", fromA);
        userService.setStatus(inactive.getUser().getId(), UserStatus.DISABLED);
        Department other = deptRepo.save(new Department("ECE", "Electronics"));
        Section otherFrom = sectionRepo.save(new Section(other, from, "A"));
        Student otherStudent = student("ece1", otherFrom);
        Student mine = student("mine1", fromA);
        mvc.perform(run(from, to, "promote", false)).andExpect(redirectedUrl("/admin/promotion?done=1&mode=promote"));
        assertThat(sectionOf(mine).getId()).isEqualTo(toA.getId());
        assertThat(sectionOf(inactive).getId()).isEqualTo(fromA.getId());
        assertThat(sectionOf(otherStudent).getId()).isEqualTo(otherFrom.getId());
    }

    @Test
    void graduationDeactivatesAccountsButKeepsTheStudentRecords() throws Exception {
        Student a = student("stuA", fromA);
        mvc.perform(run(from, null, "graduate", false)).andExpect(redirectedUrl("/admin/promotion?done=1&mode=graduate"));
        assertThat(studentRepo.findById(a.getId())).isPresent();
        assertThat(userRepo.findByUsername("stua").orElseThrow().getStatus()).isEqualTo(UserStatus.DISABLED);
        assertThat(auditRepo.countByAction("GRADUATION_BATCH")).isEqualTo(1);
        mvc.perform(post("/login").with(csrf()).param("username", "stua").param("password", PW))
                .andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void invalidChoicesAreExplained() throws Exception {
        mvc.perform(run(from, from, "promote", false)).andExpect(status().isOk())
                .andExpect(content().string(containsString("different semester")));
        to.setActive(false);
        semRepo.save(to);
        mvc.perform(run(from, to, "promote", false)).andExpect(status().isOk())
                .andExpect(content().string(containsString("inactive")));
        mvc.perform(post("/admin/promotion/run").with(csrf()).with(asAdmin()).param("departmentId", "999999")
                .param("fromId", String.valueOf(from.getId())).param("toId", String.valueOf(to.getId())))
                .andExpect(status().isOk()).andExpect(content().string(containsString("Choose a department")));
    }

    @Test
    void formIsForAdminsOnlyAndShowsTheResultMessage() throws Exception {
        mvc.perform(get("/admin/promotion").with(asAdmin())).andExpect(status().isOk());
        mvc.perform(get("/admin/promotion").param("done", "3").param("mode", "promote").with(asAdmin()))
                .andExpect(content().string(containsString("3 student(s) promoted")));
        mvc.perform(get("/admin/promotion").with(user("t").roles("TEACHER"))).andExpect(status().isForbidden());
        mvc.perform(run(from, to, "promote", false).with(user("s").roles("STUDENT"))).andExpect(status().isForbidden());
    }
}
