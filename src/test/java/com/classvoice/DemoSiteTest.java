package com.classvoice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasToString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import com.classvoice.demo.DemoRateLimiter;
import com.classvoice.demo.DemoReport;
import com.classvoice.demo.DemoSession;
import com.classvoice.demo.DemoSiteService;
import com.classvoice.demo.DemoSubmitCookie;
import jakarta.servlet.http.Cookie;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * S-15: the public demo site, switched on. Checks go through status codes, redirects, view names, model attributes
 * and the database, not page wording, so the front end can restyle the pages freely.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "classvoice.demo-site.enabled=true",
        "classvoice.demo-site.max-sessions=3",
        "classvoice.demo-site.max-feedback-per-session=2",
        "classvoice.demo-site.rate.general-per-minute=100000",
        "classvoice.demo-site.rate.post-per-minute=100000",
        "classvoice.demo-site.rate.sessions-per-hour=100000"})
class DemoSiteTest {

    private static final RequestPostProcessor MAIN_ADMIN = user("a").roles("COLLEGE_ADMIN", "MAIN_ADMIN");
    private static final RequestPostProcessor SUB_ADMIN = user("s").roles("COLLEGE_ADMIN");
    private static final RequestPostProcessor TEACHER = user("t").roles("TEACHER");

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired DemoSiteService service;
    @Autowired DemoRateLimiter limiter;

    @BeforeEach
    void setUp() {
        jdbc.update("delete from demo_sessions");
        limiter.reset();
    }

    @AfterEach
    void tearDown() {
        jdbc.update("delete from demo_sessions");
    }

    // ---------- helpers ----------

    private MockHttpServletRequestBuilder create(String subject, String section, String title) {
        return post("/demo/teacher/sessions").with(csrf()).param("demoSubject", subject)
                .param("demoSection", section).param("sessionTitle", title);
    }

    private DemoSession newSession() {
        return service.createSession("Test session", "ds", "cse-a");
    }

    private MockHttpServletRequestBuilder answers(String path, String code, String rating) {
        return post("/demo/feedback/" + code + "/" + path).with(csrf())
                .param("q_1", rating).param("q_2", rating).param("q_3", rating).param("q_6", rating);
    }

    private MockHttpServletRequestBuilder review(String code, String rating) {
        return answers("review", code, rating);
    }

    private MockHttpServletRequestBuilder submit(String code, String rating) {
        return answers("submit", code, rating);
    }

    private static Cookie doneCookie(MvcResult result) {
        for (String header : result.getResponse().getHeaders("Set-Cookie")) {
            if (header.startsWith(DemoSubmitCookie.NAME + "=")) {
                String value = header.substring((DemoSubmitCookie.NAME + "=").length());
                int end = value.indexOf(';');
                return new Cookie(DemoSubmitCookie.NAME, end < 0 ? value : value.substring(0, end));
            }
        }
        return null;
    }

    private void closeNow(String code) {
        jdbc.update("update demo_sessions set closes_at = ? where code = ?",
                Timestamp.from(Instant.now().minusSeconds(5)), code);
    }

    private Timestamp closesAt(String code) {
        return jdbc.queryForObject("select closes_at from demo_sessions where code = ?", Timestamp.class, code);
    }

    private int count(String table) {
        Integer n = jdbc.queryForObject("select count(*) from " + table, Integer.class);
        return n == null ? 0 : n;
    }

    // ---------- public pages ----------

    @Test
    void publicPagesOpenWithoutSignIn() throws Exception {
        mvc.perform(get("/demo")).andExpect(status().isOk()).andExpect(view().name("demo/home"));
        mvc.perform(get("/demo/teacher")).andExpect(status().isOk()).andExpect(view().name("demo/teacher-create"))
                .andExpect(model().attributeExists("form", "demoSubjects", "demoSections"));
        mvc.perform(get("/demo/student")).andExpect(status().isOk()).andExpect(view().name("demo/student-enter"));
    }

    @Test
    void publicPagesCarryTheSiteAppearanceAndTheDemoValues() throws Exception {
        mvc.perform(get("/demo"))
                .andExpect(model().attributeExists("appearance", "collegeName", "retentionDays"))
                .andExpect(model().attribute("demoSiteMode", true));
    }

    @Test
    void demoPagesAreNotIndexedAndSendNoReferrer() throws Exception {
        mvc.perform(get("/demo")).andExpect(header().string("X-Robots-Tag", containsString("noindex")))
                .andExpect(header().string("Referrer-Policy", "no-referrer"));
    }


    // ---------- teacher side ----------

    @Test
    void creatingASessionRedirectsToItsPrivatePage() throws Exception {
        MvcResult result = mvc.perform(create("ds", "cse-a", "My session")).andExpect(status().is3xxRedirection())
                .andReturn();
        String target = result.getResponse().getRedirectedUrl();
        assertThat(target).startsWith("/demo/teacher/created/");
        assertThat(count("demo_sessions")).isEqualTo(1);
        mvc.perform(get(target)).andExpect(status().isOk()).andExpect(view().name("demo/teacher-created"))
                .andExpect(model().attributeExists("feedbackCode", "feedbackUrl", "qrImage", "reportUrl",
                        "sessionTitle", "teacherCode", "teacherCodeDisplay", "closesAt", "keptUntil"))
                .andExpect(header().string("Cache-Control", "no-store"));
    }

    @Test
    void anEmptyTitleGetsADefault() throws Exception {
        mvc.perform(create("os", "ece-a", "  ")).andExpect(status().is3xxRedirection());
        String title = jdbc.queryForObject("select title from demo_sessions", String.class);
        assertThat(title).contains("Operating Systems");
    }

    @Test
    void badInputShowsTheFormAgainWithFieldErrorsAndStoresNothing() throws Exception {
        mvc.perform(create("", "cse-a", "x")).andExpect(status().isOk()).andExpect(view().name("demo/teacher-create"))
                .andExpect(model().attributeHasFieldErrors("form", "demoSubject"));
        mvc.perform(create("ds", "nope", "x")).andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("form", "demoSection"));
        mvc.perform(create("ds", "cse-a", "x".repeat(61))).andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("form", "sessionTitle"));
        assertThat(count("demo_sessions")).isZero();
    }

    @Test
    void botsThatFillTheHiddenFieldCreateNothing() throws Exception {
        mvc.perform(create("ds", "cse-a", "x").param("website", "http://spam.example"))
                .andExpect(status().is3xxRedirection());
        assertThat(count("demo_sessions")).isZero();
    }

    @Test
    void thereIsALimitOnDemoSessions() throws Exception {
        for (int i = 0; i < 3; i++) {
            mvc.perform(create("ds", "cse-a", "s" + i)).andExpect(status().is3xxRedirection());
        }
        mvc.perform(create("ds", "cse-a", "one too many")).andExpect(status().isOk())
                .andExpect(view().name("demo/teacher-create")).andExpect(model().attributeHasErrors("form"));
        assertThat(count("demo_sessions")).isEqualTo(3);
    }

    @Test
    void postsNeedACsrfToken() throws Exception {
        mvc.perform(post("/demo/teacher/sessions").param("demoSubject", "ds").param("demoSection", "cse-a"))
                .andExpect(status().isForbidden());
        assertThat(count("demo_sessions")).isZero();
    }

    // ---------- student side ----------

    @Test
    void feedbackFormOpensByCodeInAnyCase() throws Exception {
        DemoSession s = newSession();
        mvc.perform(get("/demo/feedback/" + s.code())).andExpect(status().isOk())
                .andExpect(view().name("demo/feedback")).andExpect(model().attribute("state", hasToString("OPEN")))
                .andExpect(model().attributeExists("s", "questions", "raw", "errors"));
        mvc.perform(get("/demo/feedback/" + s.code().toLowerCase())).andExpect(status().isOk());
    }

    @Test
    void unknownCodesAreNotFound() throws Exception {
        mvc.perform(get("/demo/feedback/ZZZZZZZ")).andExpect(status().isNotFound())
                .andExpect(view().name("demo/feedback")).andExpect(model().attribute("state", hasToString("NOT_FOUND")));
        mvc.perform(get("/demo/feedback/ZZZZZZZ/thanks")).andExpect(status().isNotFound());
        mvc.perform(get("/demo/feedback/ZZZZZZZ/qr.png")).andExpect(status().isNotFound());
        mvc.perform(post("/demo/feedback/ZZZZZZZ/review").with(csrf())).andExpect(status().isNotFound());
        mvc.perform(post("/demo/feedback/ZZZZZZZ/submit").with(csrf())).andExpect(status().isNotFound());
    }

    @Test
    void enteringACodeFindsTheForm() throws Exception {
        DemoSession s = newSession();
        mvc.perform(post("/demo/student/enter").with(csrf()).param("code", " " + s.code().toLowerCase() + " "))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/demo/feedback/" + s.code()));
        mvc.perform(post("/demo/student/enter").with(csrf()).param("code", "NOPE123")).andExpect(status().isOk())
                .andExpect(view().name("demo/student-enter")).andExpect(model().attributeExists("codeError"));
        mvc.perform(post("/demo/student/enter").with(csrf()).param("code", " ")).andExpect(status().isOk())
                .andExpect(model().attributeExists("codeError"));
    }

    @Test
    void qrCodeIsAPng() throws Exception {
        DemoSession s = newSession();
        mvc.perform(get("/demo/feedback/" + s.code() + "/qr.png")).andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/png"));
    }

    @Test
    void reviewShowsTheAnswersAndStoresNothing() throws Exception {
        DemoSession s = newSession();
        mvc.perform(review(s.code(), "4").param("q_8", "Very clear")).andExpect(status().isOk())
                .andExpect(view().name("demo/feedback-review")).andExpect(model().attributeExists("s", "lines"));
        assertThat(count("demo_submissions")).isZero();
    }

    @Test
    void validFeedbackIsStoredAndThenBlockedInTheSameBrowser() throws Exception {
        DemoSession s = newSession();
        MvcResult first = mvc.perform(submit(s.code(), "4")).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/demo/feedback/" + s.code() + "/thanks")).andReturn();
        assertThat(count("demo_submissions")).isEqualTo(1);
        Cookie done = doneCookie(first);
        assertThat(done).isNotNull();

        mvc.perform(get("/demo/feedback/" + s.code() + "/thanks")).andExpect(view().name("demo/feedback"))
                .andExpect(model().attribute("state", hasToString("THANKS")));
        mvc.perform(submit(s.code(), "5").cookie(done)).andExpect(status().isOk())
                .andExpect(model().attribute("state", hasToString("ALREADY")));
        mvc.perform(review(s.code(), "5").cookie(done)).andExpect(model().attribute("state", hasToString("ALREADY")));
        mvc.perform(get("/demo/feedback/" + s.code()).cookie(done))
                .andExpect(model().attribute("state", hasToString("ALREADY")));
        assertThat(count("demo_submissions")).isEqualTo(1);
    }

    @Test
    void aForgedOrTamperedCookieDoesNotBlock() throws Exception {
        DemoSession s = newSession();
        Cookie forged = new Cookie(DemoSubmitCookie.NAME, s.code() + "~notasignature");
        mvc.perform(get("/demo/feedback/" + s.code()).cookie(forged))
                .andExpect(model().attribute("state", hasToString("OPEN")));
    }

    @Test
    void missingRequiredAnswersShowErrorsAndStoreNothing() throws Exception {
        DemoSession s = newSession();
        for (String step : new String[] {"review", "submit"}) {
            mvc.perform(post("/demo/feedback/" + s.code() + "/" + step).with(csrf()).param("q_1", "4"))
                    .andExpect(status().isOk()).andExpect(view().name("demo/feedback"))
                    .andExpect(model().attribute("state", hasToString("OPEN")))
                    .andExpect(model().attributeExists("errors"));
        }
        assertThat(count("demo_submissions")).isZero();
        assertThat(count("demo_answers")).isZero();
    }

    @Test
    void outOfRangeAndInvalidAnswersAreRejected() throws Exception {
        DemoSession s = newSession();
        mvc.perform(submit(s.code(), "9")).andExpect(status().isOk()).andExpect(view().name("demo/feedback"));
        mvc.perform(submit(s.code(), "abc")).andExpect(status().isOk()).andExpect(view().name("demo/feedback"));
        mvc.perform(submit(s.code(), "3").param("q_5", "Sideways")).andExpect(view().name("demo/feedback"));
        mvc.perform(submit(s.code(), "3").param("q_8", "x".repeat(501))).andExpect(view().name("demo/feedback"));
        assertThat(count("demo_submissions")).isZero();
    }

    @Test
    void botsThatFillTheHiddenFieldStoreNothing() throws Exception {
        DemoSession s = newSession();
        mvc.perform(review(s.code(), "4").param("website", "spam")).andExpect(status().is3xxRedirection());
        assertThat(count("demo_submissions")).isZero();
    }

    @Test
    void eachDemoSessionTakesALimitedNumberOfResponses() throws Exception {
        DemoSession s = newSession();
        mvc.perform(submit(s.code(), "4")).andExpect(status().is3xxRedirection());
        mvc.perform(submit(s.code(), "5")).andExpect(status().is3xxRedirection());
        mvc.perform(submit(s.code(), "3")).andExpect(status().isOk()).andExpect(view().name("demo/feedback"))
                .andExpect(model().attribute("state", hasToString("CLOSED")));
        assertThat(count("demo_submissions")).isEqualTo(2);
    }

    // ---------- reports ----------

    @Test
    void theReportOpensOnlyWithTheLongToken() throws Exception {
        DemoSession s = newSession();
        mvc.perform(get("/demo/report/" + s.reportToken())).andExpect(status().isOk())
                .andExpect(view().name("demo/report")).andExpect(model().attributeExists("report", "feedbackCount"))
                .andExpect(header().string("Cache-Control", "no-store"));
        mvc.perform(get("/demo/report/" + s.code())).andExpect(status().isNotFound())
                .andExpect(view().name("demo/error-notfound"));
        mvc.perform(get("/demo/report/" + "A".repeat(43))).andExpect(status().isNotFound());
        mvc.perform(get("/demo/report/short")).andExpect(status().isNotFound());
    }

    @Test
    void theReportCountsTheResponsesAndAveragesThem() throws Exception {
        DemoSession s = newSession();
        mvc.perform(submit(s.code(), "4").param("q_8", "Very clear and helpful"));
        mvc.perform(submit(s.code(), "2"));
        MvcResult result = mvc.perform(get("/demo/report/" + s.reportToken())).andExpect(status().isOk())
                .andExpect(model().attribute("feedbackCount", 2)).andReturn();
        DemoReport report = (DemoReport) result.getModelAndView().getModel().get("report");
        assertThat(report.submissions()).isEqualTo(2);
        assertThat(report.overallAverage()).isEqualTo(3.0);
        assertThat(report.session().getSubject().getName()).isEqualTo("Data Structures");
        assertThat(report.questions().get(7).texts()).containsExactly("Very clear and helpful");
        assertThat(report.insights()).isNotEmpty();
    }

    @Test
    void anEmptyReportSaysThereAreNoResponsesYet() throws Exception {
        DemoSession s = newSession();
        MvcResult result = mvc.perform(get("/demo/report/" + s.reportToken()))
                .andExpect(model().attribute("feedbackCount", 0)).andReturn();
        DemoReport report = (DemoReport) result.getModelAndView().getModel().get("report");
        assertThat(report.submissions()).isZero();
        assertThat(report.overallAverage()).isNull();
    }

    @Test
    void aSessionNeverShowsAnotherSessionsAnswers() throws Exception {
        DemoSession a = newSession();
        DemoSession b = service.createSession("Other", "os", "ece-a");
        mvc.perform(submit(a.code(), "5"));
        MvcResult result = mvc.perform(get("/demo/report/" + b.reportToken())).andReturn();
        DemoReport report = (DemoReport) result.getModelAndView().getModel().get("report");
        assertThat(report.submissions()).isZero();
    }

    // ---------- timing and the teacher code (S-15b) ----------

    @Test
    void aNewSessionStaysOpenForTenMinutesByDefaultOrForTheChosenTime() throws Exception {
        mvc.perform(create("ds", "cse-a", "default")).andExpect(status().is3xxRedirection());
        mvc.perform(create("ds", "cse-a", "half hour").param("sessionDuration", "30"))
                .andExpect(status().is3xxRedirection());
        long tenMinutes = jdbc.queryForObject("select count(*) from demo_sessions where title = 'default'", Long.class);
        assertThat(tenMinutes).isEqualTo(1);
        for (String[] row : new String[][] {{"default", "10"}, {"half hour", "30"}}) {
            Timestamp created = jdbc.queryForObject("select created_at from demo_sessions where title = ?",
                    Timestamp.class, row[0]);
            Timestamp closes = jdbc.queryForObject("select closes_at from demo_sessions where title = ?",
                    Timestamp.class, row[0]);
            long minutes = Duration.between(created.toInstant(), closes.toInstant()).toMinutes();
            assertThat(minutes).isEqualTo(Long.parseLong(row[1]));
        }
    }

    @Test
    void anUnknownDurationIsRejected() throws Exception {
        mvc.perform(create("ds", "cse-a", "x").param("sessionDuration", "99999")).andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("form", "sessionDuration"));
        assertThat(count("demo_sessions")).isZero();
    }

    @Test
    void aClosedSessionTakesNoFeedback() throws Exception {
        DemoSession s = newSession();
        closeNow(s.code());
        mvc.perform(get("/demo/feedback/" + s.code())).andExpect(status().isOk())
                .andExpect(view().name("demo/feedback")).andExpect(model().attribute("state", hasToString("CLOSED")));
        mvc.perform(review(s.code(), "4")).andExpect(model().attribute("state", hasToString("CLOSED")));
        mvc.perform(submit(s.code(), "4")).andExpect(model().attribute("state", hasToString("CLOSED")));
        assertThat(count("demo_submissions")).isZero();
        mvc.perform(get("/demo/report/" + s.reportToken())).andExpect(status().isOk())
                .andExpect(model().attribute("sessionOpen", false));
    }

    @Test
    void theTeacherCodeIsSeparateFromTheStudentCodeAndTheReportToken() throws Exception {
        DemoSession s = newSession();
        assertThat(s.teacherCode()).hasSize(10).isNotEqualTo(s.code());
        assertThat(s.teacherCode()).doesNotContain(s.reportToken());
        mvc.perform(post("/demo/teacher/reports").with(csrf()).param("teacherCode", s.code()))
                .andExpect(status().isOk()).andExpect(model().attributeExists("teacherCodeError"))
                .andExpect(model().attribute("openSession", false));
    }

    @Test
    void theReportsPageOpensTheReportOfAClosedSessionByTeacherCode() throws Exception {
        DemoSession s = newSession();
        closeNow(s.code());
        mvc.perform(get("/demo/teacher/reports")).andExpect(status().isOk())
                .andExpect(view().name("demo/teacher-reports"));
        String typed = " " + s.teacherCode().substring(0, 5).toLowerCase() + "-" + s.teacherCode().substring(5) + " ";
        mvc.perform(post("/demo/teacher/reports").with(csrf()).param("teacherCode", typed))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/demo/report/" + s.reportToken()));
    }

    @Test
    void theReportsPageOffersToEndAnOpenSessionAndOpenTheReport() throws Exception {
        DemoSession s = newSession();
        mvc.perform(post("/demo/teacher/reports").with(csrf()).param("teacherCode", s.teacherCode()))
                .andExpect(status().isOk()).andExpect(view().name("demo/teacher-reports"))
                .andExpect(model().attribute("openSession", true))
                .andExpect(model().attributeExists("s", "closesAt", "responseCount"));
        assertThat(closesAt(s.code()).toInstant()).isAfter(Instant.now());
        mvc.perform(post("/demo/teacher/reports/end").with(csrf()).param("teacherCode", s.teacherCode()))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/demo/report/" + s.reportToken()));
        assertThat(closesAt(s.code()).toInstant()).isBeforeOrEqualTo(Instant.now());
        mvc.perform(get("/demo/feedback/" + s.code())).andExpect(model().attribute("state", hasToString("CLOSED")));
    }

    @Test
    void aWrongOrMissingTeacherCodeShowsAnError() throws Exception {
        mvc.perform(post("/demo/teacher/reports").with(csrf()).param("teacherCode", "ZZZZZZZZZZ"))
                .andExpect(status().isOk()).andExpect(model().attributeExists("teacherCodeError"));
        mvc.perform(post("/demo/teacher/reports").with(csrf())).andExpect(model().attributeExists("teacherCodeError"));
        mvc.perform(post("/demo/teacher/reports/end").with(csrf()).param("teacherCode", "nope"))
                .andExpect(status().isOk()).andExpect(model().attributeExists("teacherCodeError"));
    }

    @Test
    void theReportKeepsTheStudentLinkAndQrCodeWhileTheSessionIsOpenOnly() throws Exception {
        DemoSession s = newSession();
        String qr = "/demo/feedback/" + s.code() + "/qr.png";
        mvc.perform(get("/demo/report/" + s.reportToken())).andExpect(status().isOk())
                .andExpect(model().attributeExists("feedbackUrl", "qrImage"))
                .andExpect(content().string(containsString(qr)))
                .andExpect(content().string(containsString(s.code())));
        closeNow(s.code());
        mvc.perform(get("/demo/report/" + s.reportToken())).andExpect(status().isOk())
                .andExpect(content().string(not(containsString(qr))));
    }

    @Test
    void theTeacherCanEndTheSessionFromTheReportPage() throws Exception {
        DemoSession s = newSession();
        mvc.perform(get("/demo/report/" + s.reportToken())).andExpect(model().attribute("sessionOpen", true))
                .andExpect(model().attributeExists("closesAt", "keptUntil"));
        mvc.perform(post("/demo/report/" + s.reportToken() + "/end").with(csrf()))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/demo/report/" + s.reportToken()));
        mvc.perform(get("/demo/report/" + s.reportToken())).andExpect(model().attribute("sessionOpen", false));
        mvc.perform(post("/demo/report/" + "A".repeat(43) + "/end").with(csrf())).andExpect(status().isNotFound());
    }

    // ---------- admin pages ----------

    @Test
    void sessionsPageIsForTheMainAdminOnly() throws Exception {
        newSession();
        mvc.perform(get("/admin/demo")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/admin/demo").with(TEACHER)).andExpect(status().isForbidden());
        mvc.perform(get("/admin/demo").with(SUB_ADMIN)).andExpect(status().isForbidden());
        mvc.perform(get("/admin/demo").with(MAIN_ADMIN)).andExpect(status().isOk())
                .andExpect(view().name("admin/demo-sessions"))
                .andExpect(model().attributeExists("sessions", "totalSessions", "totalFeedback", "retentionDays"))
                .andExpect(model().attribute("totalSessions", 1));
    }

    @Test
    void deleteNeedsTheMainAdminAndACsrfToken() throws Exception {
        newSession();
        mvc.perform(get("/admin/demo/delete").with(MAIN_ADMIN)).andExpect(status().isOk())
                .andExpect(view().name("admin/demo-purge"));
        mvc.perform(post("/admin/demo/delete").with(MAIN_ADMIN)).andExpect(status().isForbidden());
        mvc.perform(post("/admin/demo/delete").with(SUB_ADMIN).with(csrf())).andExpect(status().isForbidden());
        assertThat(count("demo_sessions")).isEqualTo(1);
        mvc.perform(post("/admin/demo/delete").with(MAIN_ADMIN).with(csrf())).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/demo?deleted=1"));
        assertThat(count("demo_sessions")).isZero();
        mvc.perform(get("/admin/demo").param("deleted", "1").with(MAIN_ADMIN))
                .andExpect(model().attribute("deletedCount", 1));
    }

    // ---------- clean-up ----------

    @Test
    void oldDemoDataIsDeletedWithItsAnswersAndNewDataStays() throws Exception {
        DemoSession old = newSession();
        DemoSession fresh = service.createSession("Fresh", "cn", "cse-b");
        mvc.perform(submit(old.code(), "4"));
        mvc.perform(submit(fresh.code(), "4"));
        jdbc.update("update demo_sessions set created_at = ? where code = ?",
                Timestamp.from(Instant.now().minus(Duration.ofDays(10))), old.code());
        int removed = service.purgeOlderThan(7);
        assertThat(removed).isEqualTo(1);
        assertThat(count("demo_sessions")).isEqualTo(1);
        assertThat(count("demo_submissions")).isEqualTo(1);
        assertThat(count("demo_answers")).isEqualTo(4);
    }

    @Test
    void demoTablesNeverTouchRealCollegeTables() throws Exception {
        Integer users = jdbc.queryForObject("select count(*) from users", Integer.class);
        newSession();
        Integer after = jdbc.queryForObject("select count(*) from users", Integer.class);
        assertThat(after).isEqualTo(users);
        assertThat(count("feedback_sessions")).isZero();
    }
}
