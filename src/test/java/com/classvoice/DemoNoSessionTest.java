package com.classvoice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * S-15: public demo pages must not create an HTTP session (bots would fill the sessions table).
 * Kept in its own class on purpose: the csrf() test helper swaps the CSRF store of a test context for a
 * session-based one, which would make this check depend on test order.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "classvoice.demo-site.enabled=true",
        "classvoice.demo-site.rate.general-per-minute=100000"})
class DemoNoSessionTest {

    @Autowired MockMvc mvc;

    @Test
    void publicDemoPagesCreateNoHttpSession() throws Exception {
        for (String path : new String[] {"/demo", "/demo/student", "/demo/teacher", "/demo/teacher/reports"}) {
            MvcResult r = mvc.perform(get(path)).andExpect(status().isOk()).andReturn();
            assertThat(r.getRequest().getSession(false)).as(path).isNull();
        }
    }
}
