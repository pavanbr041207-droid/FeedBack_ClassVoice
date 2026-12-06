package com.classvoice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assumptions.assumeThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.classvoice.repo.AuditLogRepository;
import com.classvoice.service.Appearance;
import com.classvoice.service.AppearanceService;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** S-13B: the site appearance setting (main admin only), stored and checked on the server. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AppearanceTest {

    private static final RequestPostProcessor MAIN_ADMIN = user("a").roles("COLLEGE_ADMIN", "MAIN_ADMIN");
    private static final RequestPostProcessor SUB_ADMIN = user("s").roles("COLLEGE_ADMIN");
    private static final RequestPostProcessor TEACHER = user("t").roles("TEACHER");
    private static final RequestPostProcessor STUDENT = user("st").roles("STUDENT");

    private static final String NEW_CODE = "7|tint|solid|35|soft|pill|120|3|lift|boxed|||||";

    @Autowired MockMvc mvc;
    @Autowired AppearanceService service;
    @Autowired AuditLogRepository auditRepo;
    @Autowired JdbcTemplate jdbc;

    private void clearCustomSlots() {
        jdbc.update("update custom_palettes set name = null, main = null, accent = null, deep = null, soft = null, tint = null");
    }

    @BeforeEach
    void setUp() {
        clearCustomSlots();
        service.reset(null);
        auditRepo.deleteAll();
    }

    @AfterEach
    void restore() {
        clearCustomSlots();
        service.reset(null);
        auditRepo.deleteAll();
    }

    private static Map<String, String> good() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("palette", "7");
        m.put("bg", "tint");
        m.put("style", "solid");
        m.put("glass", "35");
        m.put("corners", "soft");
        m.put("buttons", "pill");
        m.put("textSize", "120");
        m.put("font", "3");
        m.put("hover", "lift");
        m.put("layout", "boxed");
        return m;
    }

    private MockHttpServletRequestBuilder save(Map<String, String> fields, RequestPostProcessor who) {
        MockHttpServletRequestBuilder b = post("/admin/appearance").with(csrf()).with(who);
        fields.forEach(b::param);
        return b;
    }

    @Test
    void anonymousIsSentToLogin() throws Exception {
        mvc.perform(get("/admin/appearance")).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    void teacherStudentAndSubAdminAreRefused() throws Exception {
        for (RequestPostProcessor who : new RequestPostProcessor[] {TEACHER, STUDENT, SUB_ADMIN}) {
            mvc.perform(get("/admin/appearance").with(who)).andExpect(status().isForbidden());
            mvc.perform(save(good(), who)).andExpect(status().isForbidden());
            mvc.perform(post("/admin/appearance/reset").with(csrf()).with(who)).andExpect(status().isForbidden());
        }
        assertThat(service.get()).isEqualTo(Appearance.DEFAULTS);
    }

    @Test
    void mainAdminCanOpenThePageOnceTheTemplateExists() throws Exception {
        assumeThat(new ClassPathResource("templates/admin/appearance.html").exists())
                .as("skipped until the front end delivers admin/appearance.html").isTrue();
        mvc.perform(get("/admin/appearance").with(MAIN_ADMIN))
                .andExpect(status().isOk())
                .andExpect(model().attribute("appearance", Appearance.DEFAULTS));
    }

    @Test
    void validPostSavesAndWritesAnAuditEntry() throws Exception {
        mvc.perform(save(good(), MAIN_ADMIN)).andExpect(redirectedUrl("/admin/appearance?saved"));
        assertThat(service.get().code()).isEqualTo(NEW_CODE);
        assertThat(auditRepo.findAll()).anyMatch(a -> "APPEARANCE_CHANGED".equals(a.getAction())
                && NEW_CODE.equals(a.getDetail()));
    }

    @Test
    void everyValueOutsideTheListsIsRejectedAndNothingIsSaved() throws Exception {
        String[][] bad = {
            {"palette", "21"}, {"palette", "0"}, {"palette", "abc"}, {"palette", "7.5"},
            {"glass", "57"}, {"glass", "105"}, {"glass", ""},
            {"textSize", "89"}, {"textSize", "136"}, {"textSize", "185"},
            {"bg", "red"}, {"style", "x"}, {"corners", "x"}, {"buttons", "x"},
            {"font", "25"}, {"font", "0"}, {"palette", "41"}, {"hover", "x"}, {"layout", "x"},
            {"hover", "\"><script>alert(1)</script>"}
        };
        for (String[] pair : bad) {
            Map<String, String> fields = good();
            fields.put(pair[0], pair[1]);
            mvc.perform(save(fields, MAIN_ADMIN)).andExpect(redirectedUrl("/admin/appearance?error"));
        }
        assertThat(service.get()).isEqualTo(Appearance.DEFAULTS);
        assertThat(auditRepo.findAll()).noneMatch(a -> "APPEARANCE_CHANGED".equals(a.getAction()));
    }

    @Test
    void aMissingFieldIsRejected() throws Exception {
        for (String name : good().keySet()) {
            Map<String, String> fields = good();
            fields.remove(name);
            mvc.perform(save(fields, MAIN_ADMIN)).andExpect(redirectedUrl("/admin/appearance?error"));
        }
        assertThat(service.get()).isEqualTo(Appearance.DEFAULTS);
    }

    @Test
    void aPostWithoutTheCsrfTokenIsRefused() throws Exception {
        MockHttpServletRequestBuilder b = post("/admin/appearance").with(MAIN_ADMIN);
        good().forEach(b::param);
        mvc.perform(b).andExpect(status().isForbidden());
        assertThat(service.get()).isEqualTo(Appearance.DEFAULTS);
    }

    @Test
    void resetRestoresTheDefaultsAndIsAudited() throws Exception {
        mvc.perform(save(good(), MAIN_ADMIN)).andExpect(redirectedUrl("/admin/appearance?saved"));
        mvc.perform(post("/admin/appearance/reset").with(csrf()).with(MAIN_ADMIN))
                .andExpect(redirectedUrl("/admin/appearance?reset"));
        assertThat(service.get()).isEqualTo(Appearance.DEFAULTS);
        assertThat(auditRepo.findAll()).anyMatch(a -> "APPEARANCE_RESET".equals(a.getAction()));
    }

    @Test
    void defaultsAreReturnedWhenTheTableIsEmpty() {
        jdbc.update("delete from appearance_settings");
        service.clearCache();
        assertThat(service.get()).isEqualTo(Appearance.DEFAULTS);
        assertThat(service.get().code()).isEqualTo("1|cream|glass|60|classic|match|110|7|sweep|open|||||");
    }

    @Test
    void saveWorksAgainAfterTheRowWasDeleted() {
        jdbc.update("delete from appearance_settings");
        service.clearCache();
        service.save(new Appearance(7, "tint", "solid", 35, "soft", "pill", 120, 3, "lift", "boxed"), null);
        assertThat(service.get().code()).isEqualTo(NEW_CODE);
    }

    @Test
    void theDatabaseItselfRefusesABadRow() {
        assertThatThrownBy(() -> jdbc.update("update appearance_settings set palette = 41"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("update appearance_settings set glass = 57"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("update appearance_settings set font = 25"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("update appearance_settings set text_size = 185"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void theAppearanceAttributeIsOnPublicPagesAndTheErrorPage() throws Exception {
        mvc.perform(get("/login")).andExpect(status().isOk())
                .andExpect(model().attribute("appearance", Appearance.DEFAULTS));
        mvc.perform(get("/register/teacher")).andExpect(model().attributeExists("appearance"));
        mvc.perform(get("/error").accept(MediaType.TEXT_HTML)).andExpect(model().attributeExists("appearance"));
    }

    @Test
    void theMetaTagCarriesTheSavedCodeOnceTheFrontEndAddsIt() throws Exception {
        assumeThat(new ClassPathResource("templates/fragments/base.html").getContentAsString(
                java.nio.charset.StandardCharsets.UTF_8).contains("name=\"appearance\""))
                .as("skipped until the front end adds the meta tag to base.html").isTrue();
        mvc.perform(save(good(), MAIN_ADMIN)).andExpect(redirectedUrl("/admin/appearance?saved"));
        mvc.perform(get("/login")).andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"appearance\"")))
                .andExpect(content().string(containsString(NEW_CODE)));
    }
}
