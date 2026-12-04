package com.classvoice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.classvoice.domain.*;
import com.classvoice.repo.*;
import com.classvoice.service.*;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = "classvoice.mail.from=noreply@test.local")
class EmailTest extends FlowTestBase {

    @MockitoBean JavaMailSender mailSender;

    @Autowired FeedbackSessionService sessionService;
    @Autowired SubmissionService submissions;
    @Autowired LifecycleService lifecycle;
    @Autowired EmailService emailService;
    @Autowired NotificationRepository notificationRepo;

    private RequestPostProcessor main() {
        return user("admin1").roles("COLLEGE_ADMIN", "MAIN_ADMIN");
    }

    private Student studentWithEmail(String usn, String email) {
        Student s = student(usn, secA);
        s.update(s.getFullName(), secA, 2026, null, null, email);
        return studentRepo.save(s);
    }

    private FeedbackSessionService.NewSession newSession() {
        Instant now = time.now();
        return new FeedbackSessionService.NewSession("Unit test session", subject.getId(), secA.getId(),
                now, now.plus(Duration.ofHours(48)), List.of(), List.of());
    }

    @Test
    void emailIsConfiguredInThisTest() {
        assertThat(emailService.enabled()).isTrue();
        assertThat(emailService.sessionReference("ABC123")).contains("ABC123");
    }

    @Test
    void openingASessionEmailsStudentsWhoHaveAnAddress() {
        studentWithEmail("stu1", "stu1@example.com");
        student("stu2", secA);
        FeedbackSession s = sessionService.create(teacher1.getId(), newSession());
        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender, times(1)).send(captor.capture());
        SimpleMailMessage m = captor.getValue();
        assertThat(m.getTo()).containsExactly("stu1@example.com");
        assertThat(m.getFrom()).isEqualTo("noreply@test.local");
        assertThat(m.getSubject()).contains("Unit test session");
        assertThat(m.getText()).contains(s.getCode());
        assertThat(notificationRepo.count()).isEqualTo(2);
    }

    @Test
    void aMailServerFailureNeverBreaksTheFlow() {
        studentWithEmail("stu1", "stu1@example.com");
        doThrow(new MailSendException("boom")).when(mailSender).send(any(SimpleMailMessage.class));
        FeedbackSession s = sessionService.create(teacher1.getId(), newSession());
        assertThat(sessionRepo.findById(s.getId())).isPresent();
        assertThat(notificationRepo.count()).isEqualTo(1);
    }

    @Test
    void approvingAndRejectingATeacherEmailsThem() throws Exception {
        User approved = userService.createUser("newteach1", PW, "New Teacher", RoleName.TEACHER,
                UserStatus.PENDING_APPROVAL, false, "9000000001", "newteach1@example.com", dept);
        User rejected = userService.createUser("newteach2", PW, "Other Teacher", RoleName.TEACHER,
                UserStatus.PENDING_APPROVAL, false, "9000000002", "newteach2@example.com", dept);
        mvc.perform(post("/admin/teachers/" + approved.getId() + "/approve").with(csrf()).with(main()))
                .andExpect(redirectedUrl("/admin/teachers?approved"));
        mvc.perform(post("/admin/teachers/" + rejected.getId() + "/reject").with(csrf()).with(main()))
                .andExpect(redirectedUrl("/admin/teachers?rejected"));
        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender, times(2)).send(captor.capture());
        assertThat(captor.getAllValues()).extracting(m -> m.getTo()[0])
                .containsExactlyInAnyOrder("newteach1@example.com", "newteach2@example.com");
        assertThat(captor.getAllValues()).extracting(SimpleMailMessage::getSubject)
                .anyMatch(x -> x.contains("approved")).anyMatch(x -> x.contains("registration"));
    }

    @Test
    void passwordsAreNeverSentByEmail() throws Exception {
        User t = userService.createUser("mailed1", PW, "Mailed Teacher", RoleName.TEACHER, UserStatus.ACTIVE, false,
                "9000000003", "mailed1@example.com", dept);
        mvc.perform(post("/admin/teachers/" + t.getId() + "/reset-password").with(csrf()).with(main()))
                .andExpect(redirectedUrl("/admin/teachers/credentials"));
        Student st = studentWithEmail("stu1", "stu1@example.com");
        mvc.perform(post("/admin/students/" + st.getId() + "/reset-password").with(csrf()).with(main()))
                .andExpect(redirectedUrl("/admin/students/credentials"));
        verify(mailSender, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void closingSoonReminderEmailsOnlyStudentsWhoHaveNotSubmittedAndOnlyOnce() {
        Student a = studentWithEmail("stu1", "stu1@example.com");
        Student b = studentWithEmail("stu2", "stu2@example.com");
        Instant now = time.now();
        FeedbackSession s = makeSession("REMIND0010", now.minus(Duration.ofHours(13)), now.plus(Duration.ofHours(11)));
        s.markNotified(now, 2);
        sessionRepo.save(s);
        List<SessionQuestion> qs = questionsOf(s);
        Map<Long, String> answers = new LinkedHashMap<>();
        answers.put(qs.get(0).getId(), "5");
        answers.put(qs.get(1).getId(), "Yes");
        submissions.submit(s.getCode(), b, answers);

        lifecycle.run();
        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender, times(1)).send(captor.capture());
        assertThat(captor.getValue().getTo()).containsExactly("stu1@example.com");
        assertThat(captor.getValue().getSubject()).startsWith("Closing soon");
        lifecycle.run();
        verify(mailSender, times(1)).send(any(SimpleMailMessage.class));
    }
}
