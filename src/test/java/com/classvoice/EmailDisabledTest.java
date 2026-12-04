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
class EmailDisabledTest extends FlowTestBase {

    @Autowired EmailService emailService;
    @Autowired FeedbackSessionService sessionService;
    @Autowired NotificationRepository notificationRepo;

    @Test
    void withoutMailSettingsEverythingStillWorks() {
        assertThat(emailService.enabled()).isFalse();
        Student s = student("stu1", secA);
        s.update(s.getFullName(), secA, 2026, null, null, "stu1@example.com");
        studentRepo.save(s);
        Instant now = time.now();
        FeedbackSession created = sessionService.create(teacher1.getId(), new FeedbackSessionService.NewSession(
                "No mail session", subject.getId(), secA.getId(), now, now.plus(Duration.ofHours(48)), List.of(), List.of()));
        assertThat(sessionRepo.findById(created.getId())).isPresent();
        assertThat(notificationRepo.count()).isEqualTo(1);
        emailService.send("someone@example.com", "Subject", "Body");
    }
}
