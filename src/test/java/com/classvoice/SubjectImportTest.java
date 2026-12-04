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
class SubjectImportTest extends FlowTestBase {

    @Autowired SubjectImportService importer;

    private static final String HEADER = "code,name,department_code,academic_year,semester_number\n";

    private RequestPostProcessor asAdmin() {
        return user("limited1").roles("COLLEGE_ADMIN");
    }

    private MvcResult upload(String csv) throws Exception {
        return mvc.perform(multipart("/admin/subjects/import")
                .file(new MockMultipartFile("file", "subjects.csv", "text/csv", csv.getBytes()))
                .with(csrf()).with(asAdmin())).andExpect(status().isOk()).andReturn();
    }

    @Test
    void everyRowIsCheckedAndReported() throws Exception {
        MvcResult res = upload(HEADER
                + "CS201,Algorithms,CSE,2026-27,1\n"
                + "CS202,Databases,ECE,2026-27,1\n"
                + "CS203,Operating Systems,CSE,2026-27,9\n"
                + "CS201,Duplicate,CSE,2026-27,1\n"
                + ",No code,CSE,2026-27,1\n");
        SubjectImportService.Result r = (SubjectImportService.Result) res.getModelAndView().getModel().get("result");
        assertThat(r.successes()).hasSize(1);
        assertThat(r.failures()).hasSize(4);
        assertThat(r.failures().get(0).row()).isEqualTo(3);
        assertThat(subjectRepo.findByDepartment_IdAndSemester_IdAndCodeIgnoreCase(dept.getId(), sem.getId(), "CS201")).isPresent();
        assertThat(subjectRepo.count()).isEqualTo(2);
    }

    @Test
    void quotedNamesAndWindowsLineEndingsWork() throws Exception {
        MvcResult res = upload(HEADER.replace("\n", "\r\n") + "CS210,\"Data, Files and Structures\",CSE,2026-27,1\r\n");
        SubjectImportService.Result r = (SubjectImportService.Result) res.getModelAndView().getModel().get("result");
        assertThat(r.successes()).hasSize(1);
        assertThat(subjectRepo.findByDepartment_IdAndSemester_IdAndCodeIgnoreCase(dept.getId(), sem.getId(), "CS210")
                .orElseThrow().getName()).isEqualTo("Data, Files and Structures");
    }

    @Test
    void missingColumnsEmptyFilesAndHugeFilesAreRejected() throws Exception {
        MvcResult r1 = upload("code,name\nCS1,X\n");
        assertThat(((SubjectImportService.Result) r1.getModelAndView().getModel().get("result")).failures().get(0).reason())
                .contains("department_code");
        mvc.perform(multipart("/admin/subjects/import").file(new MockMultipartFile("file", "e.csv", "text/csv", new byte[0]))
                .with(csrf()).with(asAdmin())).andExpect(status().isOk())
                .andExpect(content().string(containsString("Choose a CSV file")));
        StringBuilder big = new StringBuilder(HEADER);
        for (int i = 0; i < 2001; i++) {
            big.append("S").append(i).append("X,Name here,CSE,2026-27,1\n");
        }
        MvcResult r3 = upload(big.toString());
        assertThat(((SubjectImportService.Result) r3.getModelAndView().getModel().get("result")).failures().get(0).reason())
                .contains("Too many rows");
        assertThat(subjectRepo.count()).isEqualTo(1);
    }

    @Test
    void errorReportAndTemplateAreCsv() throws Exception {
        MvcResult res = upload(HEADER + "CS202,Databases,XXX,2026-27,1\n");
        MockHttpSession session = (MockHttpSession) res.getRequest().getSession(false);
        mvc.perform(get("/admin/subjects/import/errors.csv").session(session).with(asAdmin())).andExpect(status().isOk())
                .andExpect(content().string(containsString("Unknown department code")));
        mvc.perform(get("/admin/subjects/import/errors.csv").with(asAdmin())).andExpect(status().isNotFound());
        mvc.perform(get("/admin/subjects/import/template.csv").with(asAdmin())).andExpect(status().isOk())
                .andExpect(content().string(containsString("code,name,department_code")));
    }

    @Test
    void importIsForAdminsOnly() throws Exception {
        mvc.perform(get("/admin/subjects/import").with(user("t").roles("TEACHER"))).andExpect(status().isForbidden());
        mvc.perform(multipart("/admin/subjects/import").file(new MockMultipartFile("file", "s.csv", "text/csv", HEADER.getBytes()))
                .with(csrf()).with(user("s").roles("STUDENT"))).andExpect(status().isForbidden());
        mvc.perform(get("/admin/subjects").with(asAdmin())).andExpect(content().string(containsString("Import CSV")));
    }
}
