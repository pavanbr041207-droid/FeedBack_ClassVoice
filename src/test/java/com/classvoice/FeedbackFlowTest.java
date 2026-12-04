package com.classvoice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.classvoice.domain.FeedbackAnswer;
import com.classvoice.domain.FeedbackSession;
import com.classvoice.domain.FeedbackSubmission;
import com.classvoice.domain.QuestionBankItem;
import com.classvoice.domain.QuestionType;
import com.classvoice.domain.SessionQuestion;
import com.classvoice.domain.Student;
import com.classvoice.repo.FeedbackAnswerRepository;
import com.classvoice.repo.FeedbackParticipationRepository;
import com.classvoice.repo.FeedbackSubmissionRepository;
import com.classvoice.repo.IdentityLookupRepository;
import com.classvoice.repo.IdentityMappingRepository;
import com.classvoice.repo.NotificationRepository;
import com.classvoice.repo.QuestionBankRepository;
import com.classvoice.service.LifecycleService;
import com.classvoice.service.QuestionBankService;
import com.classvoice.service.SubmissionService;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FeedbackFlowTest extends FlowTestBase {

    @Autowired SubmissionService submissions;
    @Autowired LifecycleService lifecycle;
    @Autowired FeedbackParticipationRepository participationRepo;
    @Autowired FeedbackSubmissionRepository submissionRepo;
    @Autowired FeedbackAnswerRepository answerRepo;
    @Autowired IdentityMappingRepository mappingRepo;
    @Autowired IdentityLookupRepository lookupRepo;
    @Autowired NotificationRepository notifications;
    @Autowired QuestionBankRepository bankRepo;
    @Autowired QuestionBankService bankService;

    private RequestPostProcessor asAdmin() {
        return user("admin1").roles("COLLEGE_ADMIN", "MAIN_ADMIN");
    }

    private RequestPostProcessor asTeacher() {
        return user("teacher1").roles("TEACHER");
    }

    private RequestPostProcessor asStudent(String username) {
        return user(username).roles("STUDENT");
    }

    // ---------- helpers ----------

    private MockHttpServletRequestBuilder createRequest(String key, String title, Instant opens, Instant closes) {
        return post("/teacher/sessions").with(csrf()).with(asTeacher())
                .param("assignmentKey", key).param("title", title)
                .param("opensAt", time.input(opens)).param("closesAt", time.input(closes));
    }

    private String key() {
        return subject.getId() + ":" + secA.getId();
    }

    private MockHttpSession openForm(String code, String username) throws Exception {
        MockHttpSession sess = new MockHttpSession();
        mvc.perform(get("/s/" + code).with(asStudent(username)).session(sess)).andExpect(status().isOk())
                .andExpect(content().string(containsString("Review your answers")));
        return sess;
    }

    private MockHttpServletRequestBuilder review(MockHttpSession sess, String code, String username, Map<Long, String> answers) {
        MockHttpServletRequestBuilder b = post("/s/" + code + "/review").with(csrf()).with(asStudent(username))
                .session(sess).param("captcha", String.valueOf(sess.getAttribute("cv.captcha." + code)));
        answers.forEach((id, v) -> b.param("q_" + id, v));
        return b;
    }

    private Map<Long, String> goodAnswers(FeedbackSession s, String rating) {
        List<SessionQuestion> qs = questionsOf(s);
        Map<Long, String> a = new LinkedHashMap<>();
        a.put(qs.get(0).getId(), rating);
        a.put(qs.get(1).getId(), "Yes");
        a.put(qs.get(2).getId(), "Right");
        a.put(qs.get(3).getId(), "Great and helpful teaching");
        return a;
    }

    private void addSubmission(FeedbackSession s, String rating, String yesNo, String pace, String text) {
        List<SessionQuestion> qs = questionsOf(s);
        FeedbackSubmission sub = submissionRepo.save(new FeedbackSubmission(s.getId()));
        answerRepo.save(new FeedbackAnswer(sub.getId(), qs.get(0).getId(), Integer.parseInt(rating), null, null));
        answerRepo.save(new FeedbackAnswer(sub.getId(), qs.get(1).getId(), null, yesNo, null));
        answerRepo.save(new FeedbackAnswer(sub.getId(), qs.get(2).getId(), null, pace, null));
        if (text != null) {
            answerRepo.save(new FeedbackAnswer(sub.getId(), qs.get(3).getId(), null, null, text));
        }
    }

    // ---------- creating sessions ----------

    @Test
    void teacherCreatesASessionWithMandatoryStandardAndCustomQuestions() throws Exception {
        Student a = student("stu1", secA);
        Student b = student("stu2", secA);
        student("other1", secB);
        Long paceId = bankRepo.findAllByOrderByDisplayOrderAscIdAsc().stream()
                .filter(q -> q.getQuestionText().contains("pace of teaching")).findFirst().orElseThrow().getId();
        Instant now = time.now();
        mvc.perform(createRequest(key(), "Unit 1 feedback", now, now.plus(Duration.ofHours(48)))
                        .param("questionIds", String.valueOf(paceId))
                        .param("customText", "Was the lab useful?").param("customText", "").param("customText", "")
                        .param("customType", "YES_NO").param("customType", "TEXT").param("customType", "TEXT")
                        .param("customOptions", "").param("customOptions", "").param("customOptions", "")
                        .param("customRequired", "0"))
                .andExpect(status().is3xxRedirection());
        FeedbackSession s = sessionRepo.findAllNewestFirst().get(0);
        assertThat(s.getCode()).hasSize(10).matches("[A-Z2-9]+");
        assertThat(s.getEligibleCount()).isEqualTo(2);
        List<SessionQuestion> qs = questionsOf(s);
        // 4 mandatory + 1 chosen + 1 custom + 1 automatic additional-feedback box
        assertThat(qs).hasSize(7);
        assertThat(qs.stream().filter(SessionQuestion::isCustom)).hasSize(1);
        assertThat(qs.get(qs.size() - 1).getQtype()).isEqualTo(QuestionType.TEXT);
        assertThat(qs.get(qs.size() - 1).isRequired()).isFalse();
        // eligible students are notified, other sections are not
        assertThat(notifications.findTop100ByUserIdOrderByCreatedAtDesc(a.getUser().getId())).hasSize(1);
        assertThat(notifications.findTop100ByUserIdOrderByCreatedAtDesc(b.getUser().getId())).hasSize(1);
        assertThat(notifications.count()).isEqualTo(2);
        assertThat(auditRepo.countByAction("SESSION_CREATED")).isEqualTo(1);
    }

    @Test
    void sessionRulesAreEnforced() throws Exception {
        Instant now = time.now();
        // shorter than 24 hours
        mvc.perform(createRequest(key(), "Too short", now, now.plus(Duration.ofHours(10)))).andExpect(status().isOk());
        // already over
        mvc.perform(createRequest(key(), "In the past", now.minus(Duration.ofDays(3)), now.minus(Duration.ofDays(1))))
                .andExpect(status().isOk());
        // longer than 30 days
        mvc.perform(createRequest(key(), "Too long", now, now.plus(Duration.ofDays(31)))).andExpect(status().isOk());
        // a section the teacher is not assigned to
        mvc.perform(createRequest(subject.getId() + ":" + secB.getId(), "Wrong section", now, now.plus(Duration.ofHours(48))))
                .andExpect(status().isOk());
        // malformed assignment
        mvc.perform(createRequest("garbage", "Bad key", now, now.plus(Duration.ofHours(48)))).andExpect(status().isOk());
        // blank title
        mvc.perform(createRequest(key(), "  ", now, now.plus(Duration.ofHours(48)))).andExpect(status().isOk());
        // multiple choice with a single option
        mvc.perform(createRequest(key(), "Bad custom", now, now.plus(Duration.ofHours(48)))
                .param("customText", "Pick one please").param("customType", "MCQ").param("customOptions", "Only one"))
                .andExpect(status().isOk());
        assertThat(sessionRepo.count()).isZero();
    }

    @Test
    void anotherTeacherCannotCreateASessionForSomeoneElsesClass() throws Exception {
        Instant now = time.now();
        mvc.perform(post("/teacher/sessions").with(csrf()).with(user("teacher2").roles("TEACHER"))
                .param("assignmentKey", key()).param("title", "Not mine")
                .param("opensAt", time.input(now)).param("closesAt", time.input(now.plus(Duration.ofHours(48)))))
                .andExpect(status().isOk());
        assertThat(sessionRepo.count()).isZero();
    }

    @Test
    void sessionCreationIsForTeachersOnly() throws Exception {
        Instant now = time.now();
        mvc.perform(post("/teacher/sessions").with(csrf()).with(asStudent("stu1")).param("title", "x"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/teacher/sessions").with(csrf()).with(asAdmin()).param("title", "x"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/teacher/sessions/new").with(asAdmin())).andExpect(status().isForbidden());
        mvc.perform(get("/teacher/sessions/new")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/teacher/sessions/new").with(asTeacher())).andExpect(status().isOk())
                .andExpect(content().string(containsString("Data Structures")));
        assertThat(sessionRepo.count()).isZero();
    }

    @Test
    void deactivatedQuestionsAreNotOfferedAndPastSessionsKeepTheirOwnCopy() throws Exception {
        QuestionBankItem q = bankService.create(admin.getId(), "Testing", "TEST Snapshot question",
                QuestionType.RATING, null, true, true, 5);
        Instant now = time.now();
        mvc.perform(createRequest(key(), "First", now, now.plus(Duration.ofHours(48)))).andExpect(status().is3xxRedirection());
        FeedbackSession first = sessionRepo.findAllNewestFirst().get(0);
        assertThat(questionsOf(first)).extracting(SessionQuestion::getQuestionText).contains("TEST Snapshot question");

        bankService.update(admin.getId(), q.getId(), "Testing", "TEST Edited question", QuestionType.RATING, null, true, true, 5);
        assertThat(questionsOf(first)).extracting(SessionQuestion::getQuestionText).contains("TEST Snapshot question")
                .doesNotContain("TEST Edited question");

        bankService.setActive(admin.getId(), q.getId(), false);
        mvc.perform(createRequest(key(), "Second", now, now.plus(Duration.ofHours(48)))).andExpect(status().is3xxRedirection());
        FeedbackSession second = sessionRepo.findAllNewestFirst().stream()
                .filter(s -> s.getTitle().equals("Second")).findFirst().orElseThrow();
        assertThat(questionsOf(second)).extracting(SessionQuestion::getQuestionText)
                .doesNotContain("TEST Snapshot question", "TEST Edited question");
    }

    // ---------- the public link and QR ----------

    @Test
    void unknownCodeShowsAFriendlyNotFoundPage() throws Exception {
        mvc.perform(get("/s/NOSUCHCODE")).andExpect(status().isNotFound())
                .andExpect(content().string(containsString("could not find")));
    }

    @Test
    void endedSessionLinkAlwaysLoadsAndSaysYouAreLate() throws Exception {
        FeedbackSession s = endedSession("ENDEDCODE1");
        mvc.perform(get("/s/" + s.getCode())).andExpect(status().isOk())
                .andExpect(content().string(containsString("Session Ended! You are late.")));
        mvc.perform(get("/s/" + s.getCode()).with(asStudent("anyone"))).andExpect(status().isOk())
                .andExpect(content().string(containsString("Session Ended! You are late.")));
    }

    @Test
    void notStartedAndCancelledLinksShowTheirOwnMessages() throws Exception {
        Instant now = time.now();
        FeedbackSession future = makeSession("FUTURE0001", now.plus(Duration.ofDays(1)), now.plus(Duration.ofDays(3)));
        mvc.perform(get("/s/" + future.getCode())).andExpect(status().isOk())
                .andExpect(content().string(containsString("has not opened yet")));
        FeedbackSession cancelled = activeSession("CANCELLED1");
        cancelled.cancel(now);
        sessionRepo.save(cancelled);
        mvc.perform(get("/s/" + cancelled.getCode())).andExpect(status().isOk())
                .andExpect(content().string(containsString("has been cancelled")));
    }

    @Test
    void anonymousVisitorOnAnActiveLinkIsSentToSignInAndComesBackAfterwards() throws Exception {
        student("stu1", secA);
        FeedbackSession s = activeSession("ACTIVE0001");
        MockHttpSession sess = new MockHttpSession();
        mvc.perform(get("/s/" + s.getCode()).session(sess)).andExpect(redirectedUrl("/login?next"));
        mvc.perform(post("/login").with(csrf()).session(sess).param("username", "stu1").param("password", PW))
                .andExpect(redirectedUrl("/s/ACTIVE0001"));
    }

    @Test
    void onlyStudentsOfTheSectionSeeTheForm() throws Exception {
        student("stu1", secA);
        student("other1", secB);
        FeedbackSession s = activeSession("ACTIVE0002");
        mvc.perform(get("/s/" + s.getCode()).with(asStudent("other1"))).andExpect(status().isOk())
                .andExpect(content().string(containsString("not for your section")));
        mvc.perform(get("/s/" + s.getCode()).with(asTeacher())).andExpect(status().isOk())
                .andExpect(content().string(containsString("Only students")));
        mvc.perform(get("/s/" + s.getCode()).with(asStudent("stu1"))).andExpect(status().isOk())
                .andExpect(content().string(containsString("The teacher explains clearly.")));
    }

    @Test
    void anInactiveStudentCannotGiveFeedback() throws Exception {
        Student st = student("stu1", secA);
        FeedbackSession s = activeSession("ACTIVE0003");
        userService.setStatus(st.getUser().getId(), com.classvoice.domain.UserStatus.DISABLED);
        mvc.perform(get("/s/" + s.getCode()).with(asStudent("stu1"))).andExpect(content().string(containsString("not for your section")));
    }

    @Test
    void qrCodeIsAPngAndUnknownCodesGive404() throws Exception {
        FeedbackSession s = activeSession("QRCODE0001");
        MvcResult res = mvc.perform(get("/s/" + s.getCode() + "/qr.png")).andExpect(status().isOk())
                .andExpect(content().contentType("image/png")).andReturn();
        byte[] png = res.getResponse().getContentAsByteArray();
        assertThat(png.length).isGreaterThan(200);
        assertThat(png[1]).isEqualTo((byte) 'P');
        assertThat(png[2]).isEqualTo((byte) 'N');
        mvc.perform(get("/s/NOPE000000/qr.png")).andExpect(status().isNotFound());
    }

    @Test
    void shareDetailsPageShowsTheLinkAndOnlyToTheOwner() throws Exception {
        FeedbackSession s = activeSession("SHARE00001");
        mvc.perform(get("/teacher/sessions/" + s.getId()).with(asTeacher())).andExpect(status().isOk())
                .andExpect(content().string(containsString("http://localhost/s/SHARE00001")))
                .andExpect(content().string(containsString("/s/SHARE00001/qr.png")));
        mvc.perform(get("/teacher/sessions/" + s.getId()).with(user("teacher2").roles("TEACHER")))
                .andExpect(status().isNotFound());
    }

    // ---------- submitting feedback ----------

    @Test
    void studentReviewsConfirmsAndSubmitsOnce() throws Exception {
        Student st = student("stu1", secA);
        FeedbackSession s = activeSession("SUBMIT0001");
        MockHttpSession sess = openForm(s.getCode(), "stu1");
        mvc.perform(review(sess, s.getCode(), "stu1", goodAnswers(s, "5"))).andExpect(status().isOk())
                .andExpect(content().string(containsString("Submit final feedback")))
                .andExpect(content().string(containsString("5 / 5")));
        assertThat(submissionRepo.count()).isZero();
        mvc.perform(post("/s/" + s.getCode() + "/submit").with(csrf()).with(asStudent("stu1")).session(sess))
                .andExpect(status().isOk()).andExpect(content().string(containsString("Feedback submitted")));
        assertThat(participationRepo.existsBySessionIdAndStudentId(s.getId(), st.getId())).isTrue();
        assertThat(submissionRepo.countBySessionId(s.getId())).isEqualTo(1);
        assertThat(answerRepo.findBySession(s.getId())).hasSize(4);
        assertThat(mappingRepo.count()).isEqualTo(1);

        // a second click on the same page does nothing
        mvc.perform(post("/s/" + s.getCode() + "/submit").with(csrf()).with(asStudent("stu1")).session(sess))
                .andExpect(redirectedUrl("/s/SUBMIT0001"));
        // opening the link again says so
        mvc.perform(get("/s/" + s.getCode()).with(asStudent("stu1"))).andExpect(content().string(containsString("Already Submitted")));
        assertThat(submissionRepo.countBySessionId(s.getId())).isEqualTo(1);
    }

    @Test
    void submittingTwiceThroughTheServiceIsRejected() {
        Student st = student("stu1", secA);
        FeedbackSession s = activeSession("SUBMIT0002");
        submissions.submit(s.getCode(), st, goodAnswers(s, "4"));
        assertThatThrownBy(() -> submissions.submit(s.getCode(), st, goodAnswers(s, "1")))
                .isInstanceOf(SubmissionService.AlreadySubmittedException.class);
        assertThat(submissionRepo.countBySessionId(s.getId())).isEqualTo(1);
        assertThat(participationRepo.countBySessionId(s.getId())).isEqualTo(1);
    }

    @Test
    void invalidAnswersAreSentBackWithMessagesAndNothingIsStored() throws Exception {
        student("stu1", secA);
        FeedbackSession s = activeSession("SUBMIT0003");
        List<SessionQuestion> qs = questionsOf(s);
        // required rating missing, yes/no outside the choices, choice outside the options
        MockHttpSession sess = openForm(s.getCode(), "stu1");
        Map<Long, String> bad = new LinkedHashMap<>();
        bad.put(qs.get(1).getId(), "Maybe");
        bad.put(qs.get(2).getId(), "Teleport");
        mvc.perform(review(sess, s.getCode(), "stu1", bad)).andExpect(status().isOk())
                .andExpect(content().string(containsString("This question is required")))
                .andExpect(content().string(containsString("Choose one of the options")))
                .andExpect(content().string(containsString("Review your answers")));
        // rating out of range and not a number
        for (String r : new String[] {"9", "0", "abc"}) {
            MockHttpSession again = openForm(s.getCode(), "stu1");
            Map<Long, String> a = goodAnswers(s, r);
            mvc.perform(review(again, s.getCode(), "stu1", a)).andExpect(status().isOk())
                    .andExpect(content().string(containsString("Choose a rating from 1 to 5")));
        }
        assertThat(submissionRepo.count()).isZero();
    }

    @Test
    void aWrongCaptchaAnswerIsRejected() throws Exception {
        student("stu1", secA);
        FeedbackSession s = activeSession("SUBMIT0004");
        MockHttpSession sess = openForm(s.getCode(), "stu1");
        MockHttpServletRequestBuilder b = post("/s/" + s.getCode() + "/review").with(csrf()).with(asStudent("stu1"))
                .session(sess).param("captcha", "999");
        goodAnswers(s, "5").forEach((id, v) -> b.param("q_" + id, v));
        mvc.perform(b).andExpect(status().isOk()).andExpect(content().string(containsString("answer the sum correctly")));
        assertThat(submissionRepo.count()).isZero();
    }

    @Test
    void submitWithoutReviewDoesNothing() throws Exception {
        student("stu1", secA);
        FeedbackSession s = activeSession("SUBMIT0005");
        mvc.perform(post("/s/" + s.getCode() + "/submit").with(csrf()).with(asStudent("stu1")))
                .andExpect(redirectedUrl("/s/SUBMIT0005"));
        assertThat(submissionRepo.count()).isZero();
    }

    @Test
    void studentPostsNeedStudentRoleAndCsrf() throws Exception {
        student("stu1", secA);
        FeedbackSession s = activeSession("SUBMIT0006");
        mvc.perform(post("/s/" + s.getCode() + "/review").with(csrf()).with(asTeacher())).andExpect(status().isForbidden());
        mvc.perform(post("/s/" + s.getCode() + "/submit").with(csrf())).andExpect(status().is3xxRedirection());
        mvc.perform(post("/s/" + s.getCode() + "/review").with(asStudent("stu1"))).andExpect(status().isForbidden());
    }

    @Test
    void aSessionThatEndsWhileTheFormIsOpenRefusesTheSubmission() throws Exception {
        Student st = student("stu1", secA);
        FeedbackSession s = activeSession("SUBMIT0007");
        MockHttpSession sess = openForm(s.getCode(), "stu1");
        mvc.perform(review(sess, s.getCode(), "stu1", goodAnswers(s, "5"))).andExpect(status().isOk());
        s.close(time.now());
        sessionRepo.save(s);
        mvc.perform(post("/s/" + s.getCode() + "/submit").with(csrf()).with(asStudent("stu1")).session(sess))
                .andExpect(redirectedUrl("/s/SUBMIT0007"));
        assertThat(submissionRepo.count()).isZero();
        assertThat(participationRepo.existsBySessionIdAndStudentId(s.getId(), st.getId())).isFalse();
    }

    @Test
    void answersAreStoredWithoutAnyStudentIdentity() {
        assertThat(java.util.Arrays.stream(FeedbackSubmission.class.getDeclaredFields()).map(java.lang.reflect.Field::getName))
                .doesNotContain("studentId", "student", "userId");
        assertThat(java.util.Arrays.stream(FeedbackAnswer.class.getDeclaredFields()).map(java.lang.reflect.Field::getName))
                .doesNotContain("studentId", "student", "userId");
    }

    // ---------- reports ----------

    @Test
    void reportShowsTheNumbersAndInsightsButNeverWhoWroteWhat() throws Exception {
        student("stu1", secA);
        student("stu2", secA);
        FeedbackSession s = endedSession("REPORT0001");
        addSubmission(s, "5", "Yes", "Right", "Very clear and helpful class");
        addSubmission(s, "3", "No", "Right", "Too fast sometimes");
        addSubmission(s, "4", "Yes", "Right", "Notes were useful");
        addSubmission(s, "4", "Yes", "Right", "Labs were fun");
        addSubmission(s, "4", "Yes", "Right", "Good examples");
        mvc.perform(get("/reports/session/" + s.getId()).with(asTeacher())).andExpect(status().isOk())
                .andExpect(content().string(containsString("4.0")))
                .andExpect(content().string(containsString("100%")))
                .andExpect(content().string(containsString("Very clear and helpful class")))
                .andExpect(content().string(containsString("Strength:")))
                .andExpect(content().string(containsString("helpful (1)")))
                .andExpect(content().string(containsString("fast (1)")))
                .andExpect(content().string(not(containsString("STU1"))))
                .andExpect(content().string(not(containsString("stu2"))));
        mvc.perform(get("/reports/session/" + s.getId() + "/export.csv").with(asTeacher())).andExpect(status().isOk())
                .andExpect(content().string(containsString("Participation %")))
                .andExpect(content().string(containsString("Too fast sometimes")))
                .andExpect(content().string(not(containsString("STU2"))));
    }

    @Test
    void reportAccessIsLimitedToTheOwnerAndAdmins() throws Exception {
        FeedbackSession s = endedSession("REPORT0002");
        mvc.perform(get("/reports/session/" + s.getId()).with(user("teacher2").roles("TEACHER"))).andExpect(status().isForbidden());
        mvc.perform(get("/reports/session/" + s.getId()).with(asStudent("stu1"))).andExpect(status().isForbidden());
        mvc.perform(get("/reports/session/" + s.getId()).with(asAdmin())).andExpect(status().isOk());
        mvc.perform(get("/reports/session/" + s.getId())).andExpect(status().is3xxRedirection());
        mvc.perform(get("/reports/session/99999999").with(asAdmin())).andExpect(status().isNotFound());
    }

    @Test
    void reportsStayClosedWhileTheSessionIsStillOpen() throws Exception {
        FeedbackSession s = activeSession("REPORT0003");
        addSubmission(s, "5", "Yes", "Right", "Secret early text");
        mvc.perform(get("/reports/session/" + s.getId()).with(asTeacher())).andExpect(status().isForbidden());
        mvc.perform(get("/reports/session/" + s.getId()).with(asAdmin())).andExpect(status().isForbidden());
        mvc.perform(get("/reports/session/" + s.getId() + "/export.csv").with(asTeacher())).andExpect(status().isForbidden());
    }

    @Test
    void reportWithNoResponsesSaysSo() throws Exception {
        FeedbackSession s = endedSession("REPORT0004");
        mvc.perform(get("/reports/session/" + s.getId()).with(asTeacher())).andExpect(status().isOk())
                .andExpect(content().string(containsString("No responses were submitted")));
    }

    @Test
    void reportComparesWithThePreviousSessionOfTheSameSubject() throws Exception {
        Instant now = time.now();
        FeedbackSession earlier = makeSession("REPORT0005", now.minus(Duration.ofDays(30)), now.minus(Duration.ofDays(27)));
        addSubmission(earlier, "3", "Yes", "Right", null);
        FeedbackSession later = endedSession("REPORT0006");
        addSubmission(later, "4", "Yes", "Right", null);
        mvc.perform(get("/reports/session/" + later.getId()).with(asTeacher())).andExpect(status().isOk())
                .andExpect(content().string(containsString("rose by 1.0")));
    }

    @Test
    void teacherReportListAndAdminReportsWork() throws Exception {
        FeedbackSession s = endedSession("REPORT0007");
        addSubmission(s, "5", "Yes", "Right", "ok");
        mvc.perform(get("/teacher/reports").with(asTeacher())).andExpect(status().isOk())
                .andExpect(content().string(containsString("Midterm feedback")));
        mvc.perform(get("/teacher/reports").with(asAdmin())).andExpect(status().isForbidden());
        mvc.perform(get("/admin/reports").with(asAdmin())).andExpect(status().isOk())
                .andExpect(content().string(containsString("Midterm feedback")))
                .andExpect(content().string(containsString("not ranked")));
        mvc.perform(get("/admin/reports").param("departmentId", String.valueOf(dept.getId())).with(asAdmin()))
                .andExpect(status().isOk());
        mvc.perform(get("/admin/reports/export.csv").with(asAdmin())).andExpect(status().isOk())
                .andExpect(content().string(containsString("participation_percent")));
        mvc.perform(get("/admin/reports").with(asTeacher())).andExpect(status().isForbidden());
    }

    // ---------- closing and cancelling ----------

    @Test
    void teacherCannotCloseBefore24HoursButCanAfter() throws Exception {
        FeedbackSession early = activeSession("CLOSE00001");
        mvc.perform(post("/teacher/sessions/" + early.getId() + "/close").with(csrf()).with(asTeacher()))
                .andExpect(redirectedUrl("/teacher/sessions/" + early.getId()));
        assertThat(sessionRepo.findById(early.getId()).orElseThrow().getClosedAt()).isNull();

        Instant now = time.now();
        FeedbackSession old = makeSession("CLOSE00002", now.minus(Duration.ofHours(25)), now.plus(Duration.ofHours(23)));
        mvc.perform(post("/teacher/sessions/" + old.getId() + "/close").with(csrf()).with(asTeacher()))
                .andExpect(redirectedUrl("/teacher/sessions/" + old.getId() + "?closed"));
        assertThat(sessionRepo.findById(old.getId()).orElseThrow().getClosedAt()).isNotNull();
        assertThat(auditRepo.countByAction("SESSION_CLOSED_EARLY")).isEqualTo(1);
        mvc.perform(get("/s/CLOSE00002")).andExpect(content().string(containsString("Session Ended! You are late.")));
    }

    @Test
    void anotherTeacherCannotCloseMySession() throws Exception {
        Instant now = time.now();
        FeedbackSession old = makeSession("CLOSE00003", now.minus(Duration.ofHours(30)), now.plus(Duration.ofHours(20)));
        mvc.perform(post("/teacher/sessions/" + old.getId() + "/close").with(csrf()).with(user("teacher2").roles("TEACHER")))
                .andExpect(status().isNotFound());
        assertThat(sessionRepo.findById(old.getId()).orElseThrow().getClosedAt()).isNull();
    }

    @Test
    void adminCanCloseAnytimeAndCancelWithAReason() throws Exception {
        FeedbackSession a = activeSession("ADMIN00001");
        mvc.perform(post("/admin/sessions/" + a.getId() + "/close").with(csrf()).with(asAdmin()))
                .andExpect(redirectedUrl("/admin/sessions?closed"));
        assertThat(auditRepo.countByAction("SESSION_CLOSED_BY_ADMIN")).isEqualTo(1);

        FeedbackSession b = activeSession("ADMIN00002");
        mvc.perform(post("/admin/sessions/" + b.getId() + "/cancel").with(csrf()).with(asAdmin()).param("reason", "no"))
                .andExpect(redirectedUrl("/admin/sessions"));
        assertThat(sessionRepo.findById(b.getId()).orElseThrow().getCancelledAt()).isNull();
        mvc.perform(post("/admin/sessions/" + b.getId() + "/cancel").with(csrf()).with(asAdmin())
                .param("reason", "Wrong section selected")).andExpect(redirectedUrl("/admin/sessions?cancelled"));
        assertThat(sessionRepo.findById(b.getId()).orElseThrow().getCancelledAt()).isNotNull();
        assertThat(auditRepo.countByAction("SESSION_CANCELLED")).isEqualTo(1);
        mvc.perform(get("/s/ADMIN00002")).andExpect(content().string(containsString("has been cancelled")));

        FeedbackSession ended = endedSession("ADMIN00003");
        mvc.perform(post("/admin/sessions/" + ended.getId() + "/cancel").with(csrf()).with(asAdmin())
                .param("reason", "Too late to cancel")).andExpect(redirectedUrl("/admin/sessions"));
        assertThat(sessionRepo.findById(ended.getId()).orElseThrow().getCancelledAt()).isNull();
    }

    @Test
    void sessionAdministrationIsForAdminsOnly() throws Exception {
        FeedbackSession a = activeSession("ADMIN00004");
        mvc.perform(get("/admin/sessions").with(asAdmin())).andExpect(status().isOk())
                .andExpect(content().string(containsString("ADMIN00004")));
        mvc.perform(get("/admin/sessions").with(asTeacher())).andExpect(status().isForbidden());
        mvc.perform(post("/admin/sessions/" + a.getId() + "/cancel").with(csrf()).with(asTeacher())
                .param("reason", "I would like to cancel")).andExpect(status().isForbidden());
        mvc.perform(post("/admin/sessions/" + a.getId() + "/close").with(csrf()).with(asStudent("stu1")))
                .andExpect(status().isForbidden());
    }

    // ---------- background lifecycle and notifications ----------

    @Test
    void lifecycleJobNotifiesEligibleStudentsOnceWhenASessionOpens() {
        Student a = student("stu1", secA);
        student("other1", secB);
        Instant now = time.now();
        FeedbackSession s = makeSession("LIFE000001", now.minus(Duration.ofMinutes(5)), now.plus(Duration.ofHours(48)));
        assertThat(s.getNotifiedAt()).isNull();
        lifecycle.run();
        assertThat(notifications.findTop100ByUserIdOrderByCreatedAtDesc(a.getUser().getId())).hasSize(1);
        assertThat(notifications.count()).isEqualTo(1);
        assertThat(sessionRepo.findById(s.getId()).orElseThrow().getNotifiedAt()).isNotNull();
        lifecycle.run();
        assertThat(notifications.count()).isEqualTo(1);
    }

    @Test
    void lifecycleJobSkipsSessionsThatAlreadyEndedOrWereCancelled() {
        student("stu1", secA);
        endedSession("LIFE000002");
        FeedbackSession cancelled = activeSession("LIFE000003");
        cancelled.cancel(time.now());
        sessionRepo.save(cancelled);
        lifecycle.run();
        assertThat(notifications.count()).isZero();
    }

    @Test
    void studentSeesNotificationsAndTheirDashboard() throws Exception {
        Student st = student("stu1", secA);
        FeedbackSession s = activeSession("PORTAL0001");
        lifecycle.run();
        mvc.perform(get("/notifications").with(asStudent("stu1"))).andExpect(status().isOk())
                .andExpect(content().string(containsString("Feedback open: Midterm feedback")));
        assertThat(notifications.countByUserIdAndReadAtIsNull(st.getUser().getId())).isZero();
        mvc.perform(get("/student/home").with(asStudent("stu1"))).andExpect(status().isOk())
                .andExpect(content().string(containsString("Give feedback")))
                .andExpect(content().string(containsString("Student stu1")));
        submissions.submit(s.getCode(), st, goodAnswers(s, "5"));
        mvc.perform(get("/student/home").with(asStudent("stu1"))).andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Give feedback"))))
                .andExpect(content().string(containsString("submitted")));
    }

    @Test
    void teacherDashboardListsAssignmentsAndSessions() throws Exception {
        activeSession("PORTAL0002");
        mvc.perform(get("/teacher/home").with(asTeacher())).andExpect(status().isOk())
                .andExpect(content().string(containsString("CS101")))
                .andExpect(content().string(containsString("Midterm feedback")))
                .andExpect(content().string(containsString("Create feedback session")));
    }

    @Test
    void adminDashboardShowsLiveCounts() throws Exception {
        student("stu1", secA);
        activeSession("PORTAL0003");
        mvc.perform(get("/admin/home").with(asAdmin())).andExpect(status().isOk())
                .andExpect(content().string(containsString("Active students")))
                .andExpect(content().string(containsString("Identity investigations")));
    }

    // ---------- identity protection ----------

    @Test
    void identityLookupNeedsAReasonIsLoggedAndIsAdminOnly() throws Exception {
        Student st = student("stu1", secA);
        FeedbackSession s = activeSession("IDENT00001");
        submissions.submit(s.getCode(), st, goodAnswers(s, "2"));
        Long submissionId = submissionRepo.findBySessionIdOrderByIdAsc(s.getId()).get(0).getId();

        mvc.perform(get("/admin/investigations").param("code", "IDENT00001").with(asAdmin())).andExpect(status().isOk())
                .andExpect(content().string(containsString("#" + submissionId)))
                .andExpect(content().string(not(containsString("STU1"))));

        mvc.perform(post("/admin/investigations/reveal").with(csrf()).with(asAdmin())
                        .param("submissionId", String.valueOf(submissionId)).param("reason", "too short"))
                .andExpect(status().isOk()).andExpect(content().string(containsString("20 to 500 characters")))
                .andExpect(content().string(not(containsString("STU1"))));
        assertThat(lookupRepo.count()).isZero();

        mvc.perform(post("/admin/investigations/reveal").with(csrf()).with(asAdmin())
                        .param("submissionId", String.valueOf(submissionId))
                        .param("reason", "Abusive and threatening language in the written answer"))
                .andExpect(status().isOk()).andExpect(content().string(containsString("STU1")))
                .andExpect(content().string(containsString("has been logged")));
        assertThat(lookupRepo.count()).isEqualTo(1);
        assertThat(auditRepo.countByAction("IDENTITY_LOOKUP")).isEqualTo(1);

        mvc.perform(post("/admin/investigations/reveal").with(csrf()).with(asAdmin())
                .param("submissionId", "999999").param("reason", "A reason that is long enough here"))
                .andExpect(status().isOk()).andExpect(content().string(containsString("not found")));

        mvc.perform(get("/admin/investigations").with(asTeacher())).andExpect(status().isForbidden());
        mvc.perform(post("/admin/investigations/reveal").with(csrf()).with(asTeacher())
                .param("submissionId", String.valueOf(submissionId))
                .param("reason", "Abusive and threatening language in the written answer"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/admin/investigations").with(asStudent("stu1"))).andExpect(status().isForbidden());
    }

    // ---------- question bank administration ----------

    @Test
    void adminManagesTheQuestionBank() throws Exception {
        mvc.perform(post("/admin/questions").with(csrf()).with(asAdmin())
                        .param("category", "Testing").param("questionText", "TEST Which topic helped most?")
                        .param("qtype", "MCQ").param("options", "Arrays\nTrees\nGraphs")
                        .param("required", "true").param("displayOrder", "500"))
                .andExpect(redirectedUrl("/admin/questions?created"));
        QuestionBankItem q = bankRepo.findAllByOrderByDisplayOrderAscIdAsc().stream()
                .filter(x -> x.getQuestionText().startsWith("TEST Which")).findFirst().orElseThrow();
        assertThat(q.getOptions()).isEqualTo("Arrays|Trees|Graphs");

        mvc.perform(get("/admin/questions").with(asAdmin())).andExpect(content().string(containsString("TEST Which topic")));
        mvc.perform(post("/admin/questions/" + q.getId()).with(csrf()).with(asAdmin())
                        .param("category", "Testing").param("questionText", "TEST Which topic helped the most?")
                        .param("qtype", "MCQ").param("options", "Arrays\nTrees").param("required", "true")
                        .param("displayOrder", "500"))
                .andExpect(redirectedUrl("/admin/questions?updated"));
        assertThat(bankRepo.findById(q.getId()).orElseThrow().getOptions()).isEqualTo("Arrays|Trees");
        mvc.perform(post("/admin/questions/" + q.getId() + "/status").with(csrf()).with(asAdmin()).param("active", "false"))
                .andExpect(redirectedUrl("/admin/questions?updated"));
        assertThat(bankRepo.findById(q.getId()).orElseThrow().isActive()).isFalse();
    }

    @Test
    void invalidBankQuestionsAreRejected() throws Exception {
        long before = bankRepo.count();
        mvc.perform(post("/admin/questions").with(csrf()).with(asAdmin()).param("category", "Testing")
                .param("questionText", "TEST Choice without options").param("qtype", "MCQ")).andExpect(status().isOk());
        mvc.perform(post("/admin/questions").with(csrf()).with(asAdmin()).param("category", "Testing")
                .param("questionText", "Hi").param("qtype", "TEXT")).andExpect(status().isOk());
        mvc.perform(post("/admin/questions").with(csrf()).with(asAdmin()).param("category", "")
                .param("questionText", "TEST Missing category here").param("qtype", "TEXT")).andExpect(status().isOk());
        mvc.perform(post("/admin/questions").with(csrf()).with(asAdmin()).param("category", "Testing")
                .param("questionText", "TEST Duplicate options").param("qtype", "MCQ").param("options", "Same\nsame"))
                .andExpect(status().isOk());
        assertThat(bankRepo.count()).isEqualTo(before);
    }

    @Test
    void questionBankIsAdminOnly() throws Exception {
        mvc.perform(get("/admin/questions").with(asTeacher())).andExpect(status().isForbidden());
        mvc.perform(post("/admin/questions").with(csrf()).with(asStudent("stu1")).param("category", "x"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/admin/questions").with(asAdmin())).andExpect(status().isOk())
                .andExpect(content().string(containsString("Mandatory questions")));
    }

    // ---------- audit log ----------

    @Test
    void auditLogCanBeFilteredAndIsAdminOnly() throws Exception {
        Instant now = time.now();
        mvc.perform(createRequest(key(), "Audited session", now, now.plus(Duration.ofHours(48)))).andExpect(status().is3xxRedirection());
        mvc.perform(get("/admin/audit").with(asAdmin())).andExpect(status().isOk())
                .andExpect(content().string(containsString("SESSION_CREATED")));
        mvc.perform(get("/admin/audit").param("prefix", "session").with(asAdmin()))
                .andExpect(content().string(containsString("SESSION_CREATED")));
        mvc.perform(get("/admin/audit").param("prefix", "NOTHING").with(asAdmin()))
                .andExpect(content().string(not(containsString("SESSION_CREATED"))));
        mvc.perform(get("/admin/audit").with(asTeacher())).andExpect(status().isForbidden());
    }
}
