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
class QuickStartTest extends FlowTestBase {

    private RequestPostProcessor asAdmin() {
        return user("limited1").roles("COLLEGE_ADMIN");
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder form(String path, String label,
            String start, String end, String count, String first, String names, Long... depts) {
        var b = post(path).with(csrf()).with(asAdmin()).param("yearLabel", label).param("start", start).param("end", end)
                .param("semesterCount", count).param("firstNumber", first).param("sectionNames", names);
        for (Long d : depts) {
            b.param("departmentIds", String.valueOf(d));
        }
        return b;
    }

    @Test
    void previewShowsThePlanAndCreatesNothing() throws Exception {
        mvc.perform(form("/admin/quick-start/preview", "2027-28", "2027-06-01", "2028-05-31", "2", "3", "A, B", dept.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Semester 3")))
                .andExpect(content().string(containsString("Semester 4")))
                .andExpect(content().string(containsString("Create everything above")));
        assertThat(yearRepo.findByLabelIgnoreCase("2027-28")).isEmpty();
    }

    @Test
    void runCreatesTheYearTheSemestersAndTheSections() throws Exception {
        mvc.perform(form("/admin/quick-start/run", "2027-28", "2027-06-01", "2028-05-31", "2", "3", "A, B", dept.getId()))
                .andExpect(status().isOk()).andExpect(content().string(containsString("Years created")));
        AcademicYear y = yearRepo.findByLabelIgnoreCase("2027-28").orElseThrow();
        Semester s3 = semRepo.findByAcademicYear_IdAndSemesterNumber(y.getId(), 3).orElseThrow();
        Semester s4 = semRepo.findByAcademicYear_IdAndSemesterNumber(y.getId(), 4).orElseThrow();
        assertThat(s3.getStartDate()).isEqualTo(LocalDate.of(2027, 6, 1));
        assertThat(s4.getStartDate()).isEqualTo(s3.getEndDate().plusDays(1));
        assertThat(s4.getEndDate()).isEqualTo(LocalDate.of(2028, 5, 31));
        assertThat(s3.getPromotionDate()).isEqualTo(s3.getEndDate().plusDays(5));
        assertThat(sectionRepo.findByDepartment_IdAndSemester_IdAndNameIgnoreCase(dept.getId(), s3.getId(), "A")).isPresent();
        assertThat(sectionRepo.findByDepartment_IdAndSemester_IdAndNameIgnoreCase(dept.getId(), s4.getId(), "B")).isPresent();
        assertThat(auditRepo.countByAction("SEMESTER_CREATED")).isEqualTo(2);
    }

    @Test
    void runningTwiceSkipsEverythingThatExists() throws Exception {
        String[] args = {"2027-28", "2027-06-01", "2028-05-31", "2", "3", "A, B"};
        mvc.perform(form("/admin/quick-start/run", args[0], args[1], args[2], args[3], args[4], args[5], dept.getId()));
        long sections = sectionRepo.count();
        long semesters = semRepo.count();
        long years = yearRepo.count();
        mvc.perform(form("/admin/quick-start/run", args[0], args[1], args[2], args[3], args[4], args[5], dept.getId()))
                .andExpect(status().isOk());
        assertThat(sectionRepo.count()).isEqualTo(sections);
        assertThat(semRepo.count()).isEqualTo(semesters);
        assertThat(yearRepo.count()).isEqualTo(years);
    }

    @Test
    void anExistingYearIsReusedAndOnlyMissingSemestersAreAdded() throws Exception {
        long years = yearRepo.count();
        mvc.perform(form("/admin/quick-start/run", "2026-27", "2026-06-01", "2027-05-31", "2", "1", "", dept.getId()))
                .andExpect(status().isOk());
        assertThat(yearRepo.count()).isEqualTo(years);
        assertThat(semRepo.findByAcademicYear_IdAndSemesterNumber(year.getId(), 2)).isPresent();
        assertThat(semRepo.findByAcademicYear_IdAndSemesterNumber(year.getId(), 1).orElseThrow().getId()).isEqualTo(sem.getId());
    }

    @Test
    void conflictsWithAnExistingYearAreReportedNotCrashed() throws Exception {
        mvc.perform(form("/admin/quick-start/run", "2026-27", "2026-01-01", "2026-12-31", "1", "5", "", dept.getId()))
                .andExpect(status().isOk()).andExpect(content().string(containsString("Problems")));
        assertThat(semRepo.findByAcademicYear_IdAndSemesterNumber(year.getId(), 5)).isEmpty();
    }

    @Test
    void invalidInputIsExplainedAndNothingIsCreated() throws Exception {
        long years = yearRepo.count();
        String[][] bad = {
            {"2027-28", "2028-05-31", "2027-06-01", "2", "3", "A"},
            {"2027-28", "2027-06-01", "2028-05-31", "0", "3", "A"},
            {"2027-28", "2027-06-01", "2028-05-31", "5", "3", "A"},
            {"2027-28", "2027-06-01", "2028-05-31", "2", "12", "A"},
            {"2027-28", "2027-06-01", "2027-06-20", "2", "3", "A"},
            {"X", "2027-06-01", "2028-05-31", "2", "3", "A"},
            {"2027-28", "2027-06-01", "2028-05-31", "2", "3", "A,B,C,D,E,F,G,H,I,J,K"},
        };
        for (String[] b : bad) {
            mvc.perform(form("/admin/quick-start/run", b[0], b[1], b[2], b[3], b[4], b[5], dept.getId()))
                    .andExpect(status().isOk()).andExpect(content().string(containsString("Quick start")));
        }
        mvc.perform(form("/admin/quick-start/run", "2027-28", "2027-06-01", "2028-05-31", "2", "3", "A"))
                .andExpect(status().isOk());
        assertThat(yearRepo.count()).isEqualTo(years);
    }

    @Test
    void quickStartIsForAdminsOnly() throws Exception {
        mvc.perform(get("/admin/quick-start").with(asAdmin())).andExpect(status().isOk());
        mvc.perform(get("/admin/quick-start").with(user("t").roles("TEACHER"))).andExpect(status().isForbidden());
        mvc.perform(form("/admin/quick-start/run", "2027-28", "2027-06-01", "2028-05-31", "2", "3", "A", dept.getId())
                .with(user("s").roles("STUDENT"))).andExpect(status().isForbidden());
        mvc.perform(post("/admin/quick-start/run").with(asAdmin()).param("yearLabel", "2027-28")).andExpect(status().isForbidden());
    }
}
