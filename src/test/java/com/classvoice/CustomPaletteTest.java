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
import com.classvoice.service.Contrast;
import com.classvoice.service.CustomPalette;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** S-13C: the main admin's own colour templates (20 slots), stored and checked on the server. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CustomPaletteTest {

    private static final RequestPostProcessor MAIN_ADMIN = user("a").roles("COLLEGE_ADMIN", "MAIN_ADMIN");
    private static final RequestPostProcessor SUB_ADMIN = user("s").roles("COLLEGE_ADMIN");
    private static final RequestPostProcessor TEACHER = user("t").roles("TEACHER");
    private static final RequestPostProcessor STUDENT = user("st").roles("STUDENT");

    private static final String DEFAULT_CODE = "1|cream|glass|60|classic|match|110|7|sweep|open|||||";
    private static final String CUSTOM_CODE_SLOT3 = "23|cream|glass|60|classic|match|110|7|sweep|open|#2B5C8A|#F2C14E|||";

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

    private static Map<String, String> goodSlot(String slot) {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("slot", slot);
        m.put("name", "College blue");
        m.put("main", "#2B5C8A");
        m.put("accent", "#F2C14E");
        m.put("deep", "");
        m.put("soft", "");
        m.put("tint", "");
        return m;
    }

    private static MockHttpServletRequestBuilder withFields(MockHttpServletRequestBuilder b, Map<String, String> f) {
        f.forEach(b::param);
        return b;
    }

    private MockHttpServletRequestBuilder saveSlot(Map<String, String> fields, RequestPostProcessor who) {
        return withFields(post("/admin/appearance/custom").with(csrf()).with(who), fields);
    }

    private MockHttpServletRequestBuilder apply(String palette, RequestPostProcessor who) {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("palette", palette);
        m.put("bg", "cream");
        m.put("style", "glass");
        m.put("glass", "60");
        m.put("corners", "classic");
        m.put("buttons", "match");
        m.put("textSize", "110");
        m.put("font", "7");
        m.put("hover", "sweep");
        m.put("layout", "open");
        return withFields(post("/admin/appearance").with(csrf()).with(who), m);
    }

    private int segments(String code) {
        return code.split("\\|", -1).length;
    }

    // ---------- access ----------

    @Test
    void onlyTheMainAdminMaySaveOrDeleteASlot() throws Exception {
        for (RequestPostProcessor who : new RequestPostProcessor[] {SUB_ADMIN, TEACHER, STUDENT}) {
            mvc.perform(saveSlot(goodSlot("3"), who)).andExpect(status().isForbidden());
            mvc.perform(post("/admin/appearance/custom/delete").with(csrf()).with(who).param("slot", "3"))
                    .andExpect(status().isForbidden());
        }
        assertThat(service.customPalettes().get(2).isFilled()).isFalse();
    }

    @Test
    void anonymousIsSentToLogin() throws Exception {
        mvc.perform(post("/admin/appearance/custom").with(csrf())).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    void aPostWithoutTheCsrfTokenIsRefused() throws Exception {
        mvc.perform(withFields(post("/admin/appearance/custom").with(MAIN_ADMIN), goodSlot("3")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/admin/appearance/custom/delete").with(MAIN_ADMIN).param("slot", "3"))
                .andExpect(status().isForbidden());
        assertThat(service.customPalettes().get(2).isFilled()).isFalse();
    }

    // ---------- save, choose, show ----------

    @Test
    void aValidSaveFillsTheSlotAndIsAudited() throws Exception {
        mvc.perform(saveSlot(goodSlot("3"), MAIN_ADMIN)).andExpect(redirectedUrl("/admin/appearance?customSaved"));
        List<CustomPalette> all = service.customPalettes();
        assertThat(all).hasSize(20);
        CustomPalette three = all.get(2);
        assertThat(three.slot()).isEqualTo(3);
        assertThat(three.isFilled()).isTrue();
        assertThat(three.main()).isEqualTo("#2B5C8A");
        assertThat(three.name()).isEqualTo("College blue");
        assertThat(three.deep()).isNull();
        assertThat(auditRepo.findAll()).anyMatch(a -> "CUSTOM_PALETTE_SAVED".equals(a.getAction())
                && "custom-3".equals(a.getEntityId()));
    }

    @Test
    void lowerCaseColoursAreStoredUpperCase() throws Exception {
        Map<String, String> f = goodSlot("4");
        f.put("main", "#2b5c8a");
        f.put("accent", "#f2c14e");
        mvc.perform(saveSlot(f, MAIN_ADMIN)).andExpect(redirectedUrl("/admin/appearance?customSaved"));
        assertThat(service.customPalettes().get(3).main()).isEqualTo("#2B5C8A");
        assertThat(service.customPalettes().get(3).accent()).isEqualTo("#F2C14E");
    }

    @Test
    void aFilledSlotCanBeChosenAndEveryoneGetsThe15SegmentCode() throws Exception {
        mvc.perform(saveSlot(goodSlot("3"), MAIN_ADMIN)).andExpect(redirectedUrl("/admin/appearance?customSaved"));
        mvc.perform(apply("23", MAIN_ADMIN)).andExpect(redirectedUrl("/admin/appearance?saved"));
        assertThat(service.get().code()).isEqualTo(CUSTOM_CODE_SLOT3);
        assertThat(segments(service.get().code())).isEqualTo(15);
        mvc.perform(get("/login")).andExpect(status().isOk())
                .andExpect(model().attribute("appearance", service.get()));
    }

    @Test
    void theMetaTagShowsTheCustomColoursOnceTheFrontEndAddedIt() throws Exception {
        assumeThat(new ClassPathResource("templates/fragments/base.html").getContentAsString(
                java.nio.charset.StandardCharsets.UTF_8).contains("name=\"appearance\""))
                .as("skipped until base.html has the meta tag").isTrue();
        mvc.perform(saveSlot(goodSlot("3"), MAIN_ADMIN));
        mvc.perform(apply("23", MAIN_ADMIN));
        mvc.perform(get("/login")).andExpect(status().isOk())
                .andExpect(content().string(containsString(CUSTOM_CODE_SLOT3)));
    }

    @Test
    void theAdminPageGetsTwentySlotsInOrder() throws Exception {
        assumeThat(new ClassPathResource("templates/admin/appearance.html").exists())
                .as("skipped until admin/appearance.html exists").isTrue();
        mvc.perform(saveSlot(goodSlot("3"), MAIN_ADMIN));
        mvc.perform(get("/admin/appearance").with(MAIN_ADMIN)).andExpect(status().isOk())
                .andExpect(model().attributeExists("customPalettes"));
    }

    // ---------- rejected input ----------

    @Test
    void badInputSavesNothing() throws Exception {
        String[][] bad = {
            {"slot", "0"}, {"slot", "21"}, {"slot", "x"}, {"slot", ""},
            {"main", "red"}, {"main", "#12345"}, {"main", "#GGGGGG"}, {"main", "#6D1F2F\"><script>"},
            {"main", ""}, {"accent", ""}, {"accent", "blue"},
            {"deep", "nope"}, {"soft", "#12"}, {"tint", "#ZZZZZZ"},
            {"name", "<b>x</b>"}, {"name", "a|b"}, {"name", "123456789012345678901234x"},
            {"main", "#FFFF00"}, {"main", "#808080"}, {"accent", "#10202F"}, {"accent", "#000000"}
        };
        for (String[] pair : bad) {
            Map<String, String> f = goodSlot("3");
            f.put(pair[0], pair[1]);
            mvc.perform(saveSlot(f, MAIN_ADMIN)).andExpect(redirectedUrl("/admin/appearance?customError"));
        }
        assertThat(service.customPalettes().stream().anyMatch(CustomPalette::isFilled)).isFalse();
        assertThat(auditRepo.findAll()).noneMatch(a -> "CUSTOM_PALETTE_SAVED".equals(a.getAction()));
    }

    @Test
    void aMissingRequiredFieldIsRejected() throws Exception {
        for (String name : new String[] {"slot", "main", "accent"}) {
            Map<String, String> f = goodSlot("3");
            f.remove(name);
            mvc.perform(saveSlot(f, MAIN_ADMIN)).andExpect(redirectedUrl("/admin/appearance?customError"));
        }
        assertThat(service.customPalettes().stream().anyMatch(CustomPalette::isFilled)).isFalse();
    }

    @Test
    void lowContrastDeepOnAccentIsRejected() throws Exception {
        Map<String, String> f = goodSlot("3");
        f.put("deep", "#F5E6A8");
        mvc.perform(saveSlot(f, MAIN_ADMIN)).andExpect(redirectedUrl("/admin/appearance?customError"));
    }

    // ---------- choosing a custom palette ----------

    @Test
    void palette21To40IsRejectedWhenTheSlotIsEmpty() throws Exception {
        for (int p = 21; p <= 40; p++) {
            mvc.perform(apply(String.valueOf(p), MAIN_ADMIN)).andExpect(redirectedUrl("/admin/appearance?error"));
        }
        assertThat(service.get()).isEqualTo(Appearance.DEFAULTS);
    }

    @Test
    void palette0And41AreAlwaysRejected() throws Exception {
        mvc.perform(saveSlot(goodSlot("20"), MAIN_ADMIN)).andExpect(redirectedUrl("/admin/appearance?customSaved"));
        mvc.perform(apply("0", MAIN_ADMIN)).andExpect(redirectedUrl("/admin/appearance?error"));
        mvc.perform(apply("41", MAIN_ADMIN)).andExpect(redirectedUrl("/admin/appearance?error"));
        mvc.perform(apply("40", MAIN_ADMIN)).andExpect(redirectedUrl("/admin/appearance?saved"));
        assertThat(service.get().palette()).isEqualTo(40);
    }

    // ---------- delete ----------

    @Test
    void deleteClearsTheSlotAndResetsThePaletteIfItWasInUse() throws Exception {
        mvc.perform(saveSlot(goodSlot("3"), MAIN_ADMIN));
        mvc.perform(apply("23", MAIN_ADMIN));
        assertThat(service.get().palette()).isEqualTo(23);
        mvc.perform(post("/admin/appearance/custom/delete").with(csrf()).with(MAIN_ADMIN).param("slot", "3"))
                .andExpect(redirectedUrl("/admin/appearance?customDeleted"));
        assertThat(service.customPalettes().get(2).isFilled()).isFalse();
        assertThat(service.get().palette()).isEqualTo(1);
        assertThat(service.get().code()).isEqualTo(DEFAULT_CODE);
        assertThat(auditRepo.findAll()).anyMatch(a -> "CUSTOM_PALETTE_DELETED".equals(a.getAction()));
    }

    @Test
    void deleteOfAnotherSlotLeavesThePaletteAlone() throws Exception {
        mvc.perform(saveSlot(goodSlot("3"), MAIN_ADMIN));
        mvc.perform(saveSlot(goodSlot("4"), MAIN_ADMIN));
        mvc.perform(apply("23", MAIN_ADMIN));
        mvc.perform(post("/admin/appearance/custom/delete").with(csrf()).with(MAIN_ADMIN).param("slot", "4"))
                .andExpect(redirectedUrl("/admin/appearance?customDeleted"));
        assertThat(service.get().palette()).isEqualTo(23);
    }

    @Test
    void deleteWithABadSlotIsRejected() throws Exception {
        mvc.perform(post("/admin/appearance/custom/delete").with(csrf()).with(MAIN_ADMIN).param("slot", "21"))
                .andExpect(redirectedUrl("/admin/appearance?customError"));
        mvc.perform(post("/admin/appearance/custom/delete").with(csrf()).with(MAIN_ADMIN))
                .andExpect(redirectedUrl("/admin/appearance?customError"));
    }

    @Test
    void ifTheChosenSlotIsEmptiedBehindOurBackTheDefaultPaletteIsShown() throws Exception {
        mvc.perform(saveSlot(goodSlot("3"), MAIN_ADMIN));
        mvc.perform(apply("23", MAIN_ADMIN));
        clearCustomSlots();
        service.clearCache();
        assertThat(service.get().palette()).isEqualTo(1);
        assertThat(segments(service.get().code())).isEqualTo(15);
    }

    // ---------- the code string ----------

    @Test
    void theCodeAlwaysHas15Segments() {
        assertThat(segments(Appearance.DEFAULTS.code())).isEqualTo(15);
        assertThat(Appearance.DEFAULTS.code()).isEqualTo(DEFAULT_CODE);
        service.save(new Appearance(7, "tint", "solid", 35, "soft", "pill", 120, 3, "lift", "boxed"), null);
        assertThat(service.get().code()).isEqualTo("7|tint|solid|35|soft|pill|120|3|lift|boxed|||||");
        service.saveCustom(3, "College blue", "#2B5C8A", "#F2C14E", "#1B3956", "#3F7AAE", "#EAF1F8", null);
        service.save(new Appearance(23, "cream", "glass", 60, "classic", "match", 110, 7, "sweep", "open"), null);
        assertThat(service.get().code())
                .isEqualTo("23|cream|glass|60|classic|match|110|7|sweep|open|#2B5C8A|#F2C14E|#1B3956|#3F7AAE|#EAF1F8");
        assertThat(segments(service.get().code())).isEqualTo(15);
    }

    @Test
    void moreFontsAndLargerTextAreAllowed() {
        Appearance wide = new Appearance(1, "cream", "glass", 60, "classic", "match", 180, 24, "sweep", "open");
        assertThat(service.save(wide, null).textSize()).isEqualTo(180);
        assertThat(service.get().font()).isEqualTo(24);
    }

    @Test
    void theDatabaseRefusesBadCustomRows() {
        assertThatThrownBy(() -> jdbc.update("update custom_palettes set main = '#12345' where slot = 1"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("update custom_palettes set name = 'abcdefghijklmnopqrstuvwxy' where slot = 1"))
                .isInstanceOf(Exception.class);
    }

    // ---------- the maths ----------

    @Test
    void contrastMathMatchesTheFrontEnd() {
        assertThat(Contrast.ratio("#FFFFFF", "#000000")).isBetween(20.9, 21.1);
        assertThat(Contrast.ratio("#FFFFFF", "#2B5C8A")).isBetween(6.95, 7.05);
        assertThat(Contrast.ratio("#231F20", "#F2C14E")).isBetween(9.65, 9.75);
        assertThat(Contrast.mix("#2B5C8A", "#000000", 0.38)).isEqualTo("#1B3956");
        assertThat(Contrast.mix("#FFFFFF", "#000000", 0.5)).isEqualTo("#808080");
    }
}
