package com.classvoice;

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** S-15: on the real site (demo switch off, the default) the demo does not exist. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DemoSiteDisabledTest {

    @Autowired MockMvc mvc;

    @Test
    void demoAddressesAreNotFound() throws Exception {
        mvc.perform(get("/demo")).andExpect(status().isNotFound()).andExpect(view().name("demo/error-disabled"));
        mvc.perform(get("/demo/teacher")).andExpect(status().isNotFound());
        mvc.perform(get("/demo/feedback/ABCDEFG")).andExpect(status().isNotFound());
        mvc.perform(get("/demo/report/" + "A".repeat(43))).andExpect(status().isNotFound());
        mvc.perform(post("/demo/teacher/sessions").with(csrf()).param("demoSubject", "ds").param("demoSection", "cse-a"))
                .andExpect(status().isNotFound());
    }

    @Test
    void theAdminDemoPageIsNotFoundEvenForTheMainAdmin() throws Exception {
        mvc.perform(get("/admin/demo").with(user("a").roles("COLLEGE_ADMIN", "MAIN_ADMIN")))
                .andExpect(status().isNotFound());
    }

    @Test
    void theSignInPageStillWorksAndOffersNoDemoLink() throws Exception {
        mvc.perform(get("/login")).andExpect(status().isOk())
                .andExpect(model().attribute("demoSiteMode", false))
                .andExpect(model().attribute("demoLiveUrl", nullValue()));
    }
}
