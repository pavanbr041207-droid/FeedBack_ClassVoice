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
class DashboardChecklistTest extends FlowTestBase {

    private RequestPostProcessor main() {
        return user("admin1").roles("COLLEGE_ADMIN", "MAIN_ADMIN");
    }

    @Test
    void checklistShowsWhatIsStillMissingAndDisappearsWhenEverythingIsDone() throws Exception {
        mvc.perform(get("/admin/home").with(main())).andExpect(status().isOk())
                .andExpect(content().string(containsString("Getting started")))
                .andExpect(content().string(containsString("Add students")));
        student("stu1", secA);
        mvc.perform(get("/admin/home").with(main())).andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Getting started"))));
    }

    @Test
    void anEmptyCollegeIsToldWhereToStart() throws Exception {
        db.clean();
        mvc.perform(get("/admin/home").with(main())).andExpect(status().isOk())
                .andExpect(content().string(containsString("Start here")))
                .andExpect(content().string(containsString("Getting started")));
    }

    @Test
    void theDemoPageDoesNotExistUnlessSwitchedOn() throws Exception {
        mvc.perform(get("/admin/dev/demo-data").with(main())).andExpect(status().isNotFound());
        mvc.perform(get("/admin/home").with(main())).andExpect(content().string(not(containsString("Demo data (local only)"))));
    }
}
