package com.classvoice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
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
class SessionManagementTest extends FlowTestBase {

    @Autowired FeedbackSubmissionRepository submissionRepo;
    @Autowired FeedbackAnswerRepository answerRepo;
    @Autowired SubmissionService submissions;
    @Autowired LifecycleService lifecycle;
    @Autowired NotificationRepository notificationRepo;

    private RequestPostProcessor asTeacher() {
        return user("teacher1").roles("TEACHER");
    }

    private RequestPostProcessor asAdmin() {
        return user("limited1").roles("COLLEGE_ADMIN");
    }

    private FeedbackSession upcoming(String code) {
        Instant now = time.now();
        return makeSession(code, now.plus(Duration.ofDays(2)), now.plus(Duration.ofDays(4)));
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder edit(String path, RequestPostProcessor who,
            String title, Instant opens, Instant closes) {
        return post(path).with(csrf()).with(who).param("title", title).param("opensAt", time.input(opens))
                .param("closesAt", time.input(closes));
    }

    // ---------- edit before it opens ----------

    @Test
    void teacherEditsAnUpcomingSession() throws Exception {
        FeedbackSession s = upcoming("EDIT000001");
        Instant opens = time.now().plus(Duration.ofDays(3));
        mvc.perform(get("/teacher/sessions/" + s.getId() + "/edit").with(asTeacher())).andExpect(status().isOk())
                .andExpect(content().string(containsString("Midterm feedback")));
        mvc.perform(edit("/teacher/sessions/" + s.getId() + "/edit", asTeacher(), "Renamed session", opens,
                opens.plus(Duration.ofDays(2)))).andExpect(redirectedUrl("/teacher/sessions/" + s.getId() + "?edited"));
        FeedbackSession after = sessionRepo.findById(s.getId()).orElseThrow();
        assertThat(after.getTitle()).isEqualTo("Renamed session");
        assertThat(after.getOpensAt().isAfter(s.getOpensAt())).isTrue();
        assertThat(auditRepo.countByAction("SESSION_EDITED")).isEqualTo(1);
        mvc.perform(get("/teacher/sessions/" + s.getId()).with(asTeacher()))
                .andExpect(content().string(containsString("Edit title and times")));
    }

    @Test
    void aSessionThatHasOpenedCannotBeEdited() throws Exception {
        FeedbackSession s = activeSession("EDIT000002");
        mvc.perform(get("/teacher/sessions/" + s.getId() + "/edit").with(asTeacher()))
                .andExpect(redirectedUrl("/teacher/sessions/" + s.getId()));
        Instant now = time.now();
        mvc.perform(edit("/teacher/sessions/" + s.getId() + "/edit", asTeacher(), "Sneaky", now.plus(Duration.ofDays(1)),
                now.plus(Duration.ofDays(3)))).andExpect(status().isOk());
        assertThat(sessionRepo.findById(s.getId()).orElseThrow().getTitle()).isEqualTo("Midterm feedback");
    }

    @Test
    void editRulesAndOwnershipAreEnforced() throws Exception {
        FeedbackSession s = upcoming("EDIT000003");
        Instant opens = time.now().plus(Duration.ofDays(2));
        mvc.perform(edit("/teacher/sessions/" + s.getId() + "/edit", asTeacher(), "Too short", opens, opens.plus(Duration.ofHours(5))))
                .andExpect(status().isOk());
        mvc.perform(edit("/teacher/sessions/" + s.getId() + "/edit", asTeacher(), " ", opens, opens.plus(Duration.ofDays(2))))
                .andExpect(status().isOk());
        mvc.perform(edit("/teacher/sessions/" + s.getId() + "/edit", user("teacher2").roles("TEACHER"), "Not mine", opens,
                opens.plus(Duration.ofDays(2)))).andExpect(status().isNotFound());
        mvc.perform(edit("/teacher/sessions/" + s.getId() + "/edit", user("stu1").roles("STUDENT"), "Student", opens,
                opens.plus(Duration.ofDays(2)))).andExpect(status().isForbidden());
        assertThat(sessionRepo.findById(s.getId()).orElseThrow().getTitle()).isEqualTo("Midterm feedback");
    }

    @Test
    void adminCanEditAnUpcomingSession() throws Exception {
        FeedbackSession s = upcoming("EDIT000004");
        Instant opens = time.now().plus(Duration.ofDays(5));
        mvc.perform(edit("/admin/sessions/" + s.getId() + "/edit", asAdmin(), "Admin changed it", opens,
                opens.plus(Duration.ofDays(3)))).andExpect(redirectedUrl("/admin/sessions?edited"));
        assertThat(sessionRepo.findById(s.getId()).orElseThrow().getTitle()).isEqualTo("Admin changed it");
        mvc.perform(get("/admin/sessions").with(asAdmin())).andExpect(content().string(containsString("/edit")));
    }

    // ---------- extend ----------

    @Test
    void adminExtendsTheClosingTimeOfARunningSession() throws Exception {
        FeedbackSession s = activeSession("EXTEND0001");
        s.markReminded(time.now());
        sessionRepo.save(s);
        Instant later = s.getClosesAt().plus(Duration.ofDays(2));
        mvc.perform(post("/admin/sessions/" + s.getId() + "/extend").with(csrf()).with(asAdmin())
                .param("closesAt", time.input(later))).andExpect(redirectedUrl("/admin/sessions?extended"));
        FeedbackSession after = sessionRepo.findById(s.getId()).orElseThrow();
        assertThat(after.getClosesAt().isAfter(s.getClosesAt().plus(Duration.ofDays(1)))).isTrue();
        assertThat(after.getReminderNotifiedAt()).isNull();
        assertThat(auditRepo.countByAction("SESSION_EXTENDED")).isEqualTo(1);
    }

    @Test
    void extendRulesAreEnforced() throws Exception {
        FeedbackSession s = activeSession("EXTEND0002");
        // not later than now
        mvc.perform(post("/admin/sessions/" + s.getId() + "/extend").with(csrf()).with(asAdmin())
                .param("closesAt", time.input(s.getClosesAt().minus(Duration.ofHours(5))))).andExpect(redirectedUrl("/admin/sessions"));
        // beyond 30 days in total
        mvc.perform(post("/admin/sessions/" + s.getId() + "/extend").with(csrf()).with(asAdmin())
                .param("closesAt", time.input(s.getOpensAt().plus(Duration.ofDays(40))))).andExpect(redirectedUrl("/admin/sessions"));
        // an ended session cannot be reopened
        FeedbackSession ended = endedSession("EXTEND0003");
        mvc.perform(post("/admin/sessions/" + ended.getId() + "/extend").with(csrf()).with(asAdmin())
                .param("closesAt", time.input(time.now().plus(Duration.ofDays(5))))).andExpect(redirectedUrl("/admin/sessions"));
        // teachers cannot extend
        mvc.perform(post("/admin/sessions/" + s.getId() + "/extend").with(csrf()).with(asTeacher())
                .param("closesAt", time.input(s.getClosesAt().plus(Duration.ofDays(1))))).andExpect(status().isForbidden());
        assertThat(sessionRepo.findById(s.getId()).orElseThrow().getClosesAt().toEpochMilli()).isEqualTo(s.getClosesAt().toEpochMilli());
        assertThat(sessionRepo.findById(ended.getId()).orElseThrow().getClosesAt().toEpochMilli()).isEqualTo(ended.getClosesAt().toEpochMilli());
        assertThat(auditRepo.countByAction("SESSION_EXTENDED")).isZero();
    }

    // ---------- the close button teachers can see ----------

    @Test
    void teacherSeesAGreyedOutCloseButtonWithTheReason() throws Exception {
        FeedbackSession s = activeSession("CLOSE10001");
        mvc.perform(get("/teacher/sessions/" + s.getId()).with(asTeacher())).andExpect(status().isOk())
                .andExpect(content().string(containsString("Close session now")))
                .andExpect(content().string(containsString("disabled")))
                .andExpect(content().string(containsString("24 hours")));
        Instant now = time.now();
        FeedbackSession old = makeSession("CLOSE10002", now.minus(Duration.ofHours(30)), now.plus(Duration.ofHours(18)));
        mvc.perform(get("/teacher/sessions/" + old.getId()).with(asTeacher())).andExpect(status().isOk())
                .andExpect(content().string(not(containsString("disabled"))))
                .andExpect(content().string(containsString("Close session now")));
    }

    // ---------- minimum number of responses ----------

    private void addSubmission(FeedbackSession s, String text) {
        List<SessionQuestion> qs = questionsOf(s);
        FeedbackSubmission sub = submissionRepo.save(new FeedbackSubmission(s.getId()));
        answerRepo.save(new FeedbackAnswer(sub.getId(), qs.get(0).getId(), 4, null, null));
        answerRepo.save(new FeedbackAnswer(sub.getId(), qs.get(1).getId(), null, "Yes", null));
        answerRepo.save(new FeedbackAnswer(sub.getId(), qs.get(3).getId(), null, null, text));
    }

    @Test
    void writtenAnswersStayHiddenBelowFiveResponses() throws Exception {
        FeedbackSession s = endedSession("MINRESP0001");
        for (int i = 1; i <= 4; i++) {
            addSubmission(s, "Unique comment number " + i);
        }
        mvc.perform(get("/reports/session/" + s.getId()).with(asTeacher())).andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Unique comment number"))))
                .andExpect(content().string(containsString("hidden until at least")))
                .andExpect(content().string(containsString("4.0")));
        mvc.perform(get("/reports/session/" + s.getId() + "/export.csv").with(asTeacher())).andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Unique comment number"))));
        mvc.perform(get("/reports/session/" + s.getId()).with(user("admin1").roles("COLLEGE_ADMIN", "MAIN_ADMIN")))
                .andExpect(content().string(not(containsString("Unique comment number"))));

        addSubmission(s, "Unique comment number 5");
        mvc.perform(get("/reports/session/" + s.getId()).with(asTeacher())).andExpect(status().isOk())
                .andExpect(content().string(containsString("Unique comment number 5")))
                .andExpect(content().string(not(containsString("hidden until at least"))));
    }

    // ---------- closing-soon reminder (in-app) ----------

    @Test
    void closingSoonReminderGoesOnceToStudentsWhoHaveNotSubmitted() throws Exception {
        Student a = student("stu1", secA);
        Student b = student("stu2", secA);
        Instant now = time.now();
        FeedbackSession s = makeSession("REMIND0001", now.minus(Duration.ofHours(13)), now.plus(Duration.ofHours(11)));
        s.markNotified(now, 2);
        sessionRepo.save(s);
        List<SessionQuestion> qs = questionsOf(s);
        Map<Long, String> answers = new LinkedHashMap<>();
        answers.put(qs.get(0).getId(), "5");
        answers.put(qs.get(1).getId(), "Yes");
        submissions.submit(s.getCode(), b, answers);

        lifecycle.run();
        assertThat(notificationRepo.findTop100ByUserIdOrderByCreatedAtDesc(a.getUser().getId()))
                .anyMatch(n -> n.getTitle().startsWith("Closing soon"));
        assertThat(notificationRepo.findTop100ByUserIdOrderByCreatedAtDesc(b.getUser().getId())).isEmpty();
        assertThat(sessionRepo.findById(s.getId()).orElseThrow().getReminderNotifiedAt()).isNotNull();
        lifecycle.run();
        assertThat(notificationRepo.findTop100ByUserIdOrderByCreatedAtDesc(a.getUser().getId())).hasSize(1);
    }

    @Test
    void noReminderForSessionsThatCloseLaterOrAlreadyEnded() throws Exception {
        student("stu1", secA);
        Instant now = time.now();
        FeedbackSession far = makeSession("REMIND0002", now.minus(Duration.ofHours(13)), now.plus(Duration.ofDays(5)));
        far.markNotified(now, 1);
        sessionRepo.save(far);
        FeedbackSession ended = endedSession("REMIND0003");
        ended.markNotified(now, 1);
        sessionRepo.save(ended);
        lifecycle.run();
        assertThat(notificationRepo.count()).isZero();
    }
}
