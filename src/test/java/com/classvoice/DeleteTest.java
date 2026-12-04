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
class DeleteTest extends FlowTestBase {

    @Autowired SubmissionService submissions;
    @Autowired FeedbackSubmissionRepository submissionRepo;
    @Autowired FeedbackAnswerRepository answerRepo;
    @Autowired FeedbackParticipationRepository participationRepo;
    @Autowired IdentityMappingRepository mappingRepo;
    @Autowired NotificationRepository notificationRepo;

    private RequestPostProcessor main() {
        return user("admin1").roles("COLLEGE_ADMIN", "MAIN_ADMIN");
    }

    @Test
    void deletingAStudentKeepsTheFeedbackButCutsEveryLink() throws Exception {
        Student st = student("stu1", secA);
        Student other = student("stu2", secA);
        FeedbackSession s = activeSession("DELETE0001");
        List<SessionQuestion> qs = questionsOf(s);
        Map<Long, String> answers = new LinkedHashMap<>();
        answers.put(qs.get(0).getId(), "4");
        answers.put(qs.get(1).getId(), "Yes");
        submissions.submit(s.getCode(), st, answers);
        submissions.submit(s.getCode(), other, answers);
        Long userId = st.getUser().getId();
        auditRepo.save(new AuditLog(userId, "LOGIN_SUCCESS", "USER", String.valueOf(userId), "ip=1"));
        notificationRepo.save(new Notification(userId, "Hello", "Message", null));

        mvc.perform(get("/admin/students/" + st.getId() + "/delete").with(main())).andExpect(status().isOk())
                .andExpect(content().string(containsString("STU1")));
        mvc.perform(post("/admin/students/" + st.getId() + "/delete").with(csrf()).with(main()).param("confirm", "wrong"))
                .andExpect(status().isOk()).andExpect(content().string(containsString("Type the USN exactly")));
        assertThat(studentRepo.findById(st.getId())).isPresent();

        mvc.perform(post("/admin/students/" + st.getId() + "/delete").with(csrf()).with(main()).param("confirm", "stu1"))
                .andExpect(redirectedUrl("/admin/students?deleted"));

        assertThat(studentRepo.findById(st.getId())).isEmpty();
        assertThat(userRepo.findByUsername("stu1")).isEmpty();
        assertThat(userRepo.findByUsername("stu2")).isPresent();
        assertThat(submissionRepo.countBySessionId(s.getId())).isEqualTo(2);
        assertThat(answerRepo.findBySession(s.getId())).hasSize(4);
        assertThat(mappingRepo.count()).isEqualTo(1);
        assertThat(participationRepo.countBySessionId(s.getId())).isEqualTo(1);
        assertThat(notificationRepo.findTop100ByUserIdOrderByCreatedAtDesc(userId)).isEmpty();
        assertThat(auditRepo.findAll().stream().noneMatch(a -> userId.equals(a.getActorUserId()))).isTrue();
        assertThat(auditRepo.countByAction("STUDENT_DELETED")).isEqualTo(1);
        mvc.perform(post("/login").with(csrf()).param("username", "stu1").param("password", PW))
                .andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void deleteIsForTheMainAdminOnlyAndUnknownIdsGive404() throws Exception {
        Student st = student("stu1", secA);
        mvc.perform(get("/admin/students/" + st.getId() + "/delete").with(user("t").roles("TEACHER")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/admin/students/" + st.getId() + "/delete").with(csrf()).with(user("s").roles("STUDENT"))
                .param("confirm", "stu1")).andExpect(status().isForbidden());
        mvc.perform(post("/admin/students/" + st.getId() + "/delete").with(user("a").roles("COLLEGE_ADMIN", "MAIN_ADMIN"))
                .param("confirm", "stu1")).andExpect(status().isForbidden());
        mvc.perform(get("/admin/students/999999/delete").with(main())).andExpect(status().isNotFound());
        mvc.perform(get("/admin/teachers/999999/delete").with(main())).andExpect(status().isNotFound());
        assertThat(studentRepo.findById(st.getId())).isPresent();
    }

    @Test
    void aTeacherWithSessionsCannotBeDeleted() throws Exception {
        activeSession("DELETE0002");
        mvc.perform(get("/admin/teachers/" + teacher1.getId() + "/delete").with(main())).andExpect(status().isOk());
        mvc.perform(post("/admin/teachers/" + teacher1.getId() + "/delete").with(csrf()).with(main())
                        .param("confirm", "teacher1"))
                .andExpect(status().isOk()).andExpect(content().string(containsString("feedback sessions")));
        assertThat(userRepo.findByUsername("teacher1")).isPresent();
        assertThat(sessionRepo.count()).isEqualTo(1);
    }

    @Test
    void aTeacherWithoutSessionsCanBeDeletedAfterConfirming() throws Exception {
        assignRepo.save(new TeacherAssignment(teacher2, subject, secB));
        notificationRepo.save(new Notification(teacher2.getId(), "Hi", "Message", null));
        mvc.perform(post("/admin/teachers/" + teacher2.getId() + "/delete").with(csrf()).with(main()).param("confirm", "nope"))
                .andExpect(status().isOk()).andExpect(content().string(containsString("Type the username exactly")));
        assertThat(userRepo.findByUsername("teacher2")).isPresent();
        mvc.perform(post("/admin/teachers/" + teacher2.getId() + "/delete").with(csrf()).with(main()).param("confirm", "Teacher2"))
                .andExpect(redirectedUrl("/admin/teachers?deleted"));
        assertThat(userRepo.findByUsername("teacher2")).isEmpty();
        assertThat(assignRepo.findActiveForTeacher(teacher2.getId())).isEmpty();
        assertThat(userRepo.findByUsername("teacher1")).isPresent();
        assertThat(assignRepo.findActiveForTeacher(teacher1.getId())).hasSize(1);
        assertThat(auditRepo.countByAction("TEACHER_DELETED")).isEqualTo(1);
    }

    @Test
    void aPendingRegistrationCanBeDeleted() throws Exception {
        mvc.perform(post("/register/teacher").with(csrf()).param("fullName", "Pending Person").param("mobile", "9000000001")
                .param("departmentId", String.valueOf(dept.getId())).param("username", "pendingone")
                .param("password", "Long-Password-1").param("confirmPassword", "Long-Password-1"));
        User p = userRepo.findByUsername("pendingone").orElseThrow();
        mvc.perform(post("/admin/teachers/" + p.getId() + "/delete").with(csrf()).with(main()).param("confirm", "pendingone"))
                .andExpect(redirectedUrl("/admin/teachers?deleted"));
        assertThat(userRepo.findByUsername("pendingone")).isEmpty();
    }

    @Test
    void deleteButtonsAreShownToTheMainAdminOnly() throws Exception {
        student("stu1", secA);
        mvc.perform(get("/admin/students").with(main())).andExpect(content().string(containsString("/delete")));
        mvc.perform(get("/admin/students").with(user("limited1").roles("COLLEGE_ADMIN")))
                .andExpect(content().string(not(containsString("/delete"))));
        mvc.perform(get("/admin/teachers").with(main())).andExpect(content().string(containsString("/delete")));
        mvc.perform(get("/admin/teachers").with(user("limited1").roles("COLLEGE_ADMIN")))
                .andExpect(content().string(not(containsString("/delete"))));
    }
}
