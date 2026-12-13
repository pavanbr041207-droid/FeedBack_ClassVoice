package com.classvoice;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.classvoice.demo.DemoRateLimiter;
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

/** S-15: one address that sends too many demo requests gets 429. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "classvoice.demo-site.enabled=true",
        "classvoice.demo-site.rate.general-per-minute=100000",
        "classvoice.demo-site.rate.post-per-minute=100000",
        "classvoice.demo-site.rate.sessions-per-hour=2"})
class DemoRateLimitTest {

    @Autowired MockMvc mvc;
    @Autowired DemoRateLimiter limiter;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    void setUp() {
        jdbc.update("delete from demo_sessions");
        limiter.reset();
    }

    @AfterEach
    void tearDown() {
        jdbc.update("delete from demo_sessions");
        limiter.reset();
    }

    @Test
    void theThirdNewSessionInAnHourIsRefused() throws Exception {
        for (int i = 0; i < 2; i++) {
            mvc.perform(post("/demo/teacher/sessions").with(csrf()).param("demoSubject", "ds").param("demoSection", "cse-a"))
                    .andExpect(status().is3xxRedirection());
        }
        mvc.perform(post("/demo/teacher/sessions").with(csrf()).param("demoSubject", "ds").param("demoSection", "cse-a"))
                .andExpect(status().isTooManyRequests()).andExpect(header().string("Retry-After", "60"))
                .andExpect(forwardedUrl("/demo/error/429"));
        Integer n = jdbc.queryForObject("select count(*) from demo_sessions", Integer.class);
        org.assertj.core.api.Assertions.assertThat(n).isEqualTo(2);
    }

    @Test
    void readingPagesIsNotLimitedByTheSessionRule() throws Exception {
        for (int i = 0; i < 5; i++) {
            mvc.perform(get("/demo")).andExpect(status().isOk());
        }
    }
}
