package com.classvoice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.classvoice.domain.Department;
import com.classvoice.repo.AuditLogRepository;
import com.classvoice.repo.DepartmentRepository;
import com.classvoice.service.DepartmentService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DepartmentPresetTest {

    @Autowired MockMvc mvc;
    @Autowired TestDb db;
    @Autowired DepartmentRepository deptRepo;
    @Autowired AuditLogRepository auditRepo;

    @BeforeEach
    void setUp() {
        db.clean();
    }

    @AfterEach
    void tearDown() {
        db.clean();
    }

    private int presetSize() {
        return DepartmentService.COMMON_BRANCHES.size();
    }

    @Test
    void oneClickAddsTheCommonBranchesAndASecondClickAddsNothing() throws Exception {
        mvc.perform(post("/admin/departments/add-common").with(csrf()).with(user("a").roles("COLLEGE_ADMIN")))
                .andExpect(redirectedUrl("/admin/departments?added=" + presetSize()));
        assertThat(deptRepo.count()).isEqualTo(presetSize());
        assertThat(deptRepo.findByCodeIgnoreCase("CSE").orElseThrow().getName())
                .isEqualTo("Computer Science and Engineering");
        assertThat(deptRepo.findByCodeIgnoreCase("ECE")).isPresent();
        assertThat(deptRepo.findByCodeIgnoreCase("ME")).isPresent();
        mvc.perform(post("/admin/departments/add-common").with(csrf()).with(user("a").roles("COLLEGE_ADMIN")))
                .andExpect(redirectedUrl("/admin/departments?added=0"));
        assertThat(deptRepo.count()).isEqualTo(presetSize());
        assertThat(auditRepo.countByAction("DEPARTMENT_PRESET_ADDED")).isEqualTo(2);
    }

    @Test
    void existingDepartmentsAreKeptAndNotDuplicated() throws Exception {
        deptRepo.save(new Department("CSE", "My Own CSE Name"));
        mvc.perform(post("/admin/departments/add-common").with(csrf()).with(user("a").roles("COLLEGE_ADMIN")))
                .andExpect(redirectedUrl("/admin/departments?added=" + (presetSize() - 1)));
        assertThat(deptRepo.count()).isEqualTo(presetSize());
        assertThat(deptRepo.findByCodeIgnoreCase("CSE").orElseThrow().getName()).isEqualTo("My Own CSE Name");
    }

    @Test
    void onlyAdminsCanUseThePreset() throws Exception {
        mvc.perform(post("/admin/departments/add-common").with(csrf()).with(user("t").roles("TEACHER")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/admin/departments/add-common").with(csrf()).with(user("s").roles("STUDENT")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/admin/departments/add-common").with(user("a").roles("COLLEGE_ADMIN")))
                .andExpect(status().isForbidden());
        assertThat(deptRepo.count()).isZero();
    }

    @Test
    void registrationPageExplainsWhenThereAreNoDepartmentsThenListsTheBranches() throws Exception {
        mvc.perform(get("/register/teacher")).andExpect(status().isOk())
                .andExpect(content().string(containsString("No departments have been set up yet")));
        mvc.perform(post("/admin/departments/add-common").with(csrf()).with(user("a").roles("COLLEGE_ADMIN")));
        mvc.perform(get("/register/teacher")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Computer Science and Engineering")))
                .andExpect(content().string(containsString("Mechanical Engineering")));
    }

    @Test
    void dashboardPointsANewAdminToDepartmentSetup() throws Exception {
        mvc.perform(get("/admin/home").with(user("a").roles("COLLEGE_ADMIN")))
                .andExpect(content().string(containsString("Start here")));
        deptRepo.save(new Department("XYZ", "Something"));
        mvc.perform(get("/admin/home").with(user("a").roles("COLLEGE_ADMIN")))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("Start here"))));
    }

    @Test
    void departmentListShowsTheButtonAndTheResultMessage() throws Exception {
        mvc.perform(get("/admin/departments").with(user("a").roles("COLLEGE_ADMIN"))).andExpect(status().isOk())
                .andExpect(content().string(containsString("Add common engineering branches")));
        mvc.perform(get("/admin/departments").param("added", "4").with(user("a").roles("COLLEGE_ADMIN")))
                .andExpect(content().string(containsString("Added 4 department(s)")));
    }
}
