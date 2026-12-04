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
class BackupRestoreTest extends FlowTestBase {

    @Autowired BackupService backup;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;
    @Autowired SubmissionService submissions;
    @Autowired CollegeLogoRepository logoRepo;
    @Autowired CollegeSettingsService settings;
    @Autowired FeedbackSubmissionRepository submissionRepo;
    @Autowired FeedbackAnswerRepository answerRepo;
    @Autowired IdentityMappingRepository mappingRepo;

    private static final byte[] LOGO = {1, 2, 3, 4, 5, (byte) 250, (byte) 251};

    private RequestPostProcessor main() {
        return user("admin1").roles("COLLEGE_ADMIN", "MAIN_ADMIN");
    }

    @org.junit.jupiter.api.AfterEach
    void cleanUpExtras() {
        logoRepo.deleteAll();
        settings.updateDisplayName(null, "Your College");
    }

    private void populate() {
        Student st = student("stu1", secA);
        student("stu2", secA);
        FeedbackSession s = activeSession("BACKUP0001");
        List<SessionQuestion> qs = questionsOf(s);
        Map<Long, String> answers = new LinkedHashMap<>();
        answers.put(qs.get(0).getId(), "5");
        answers.put(qs.get(1).getId(), "Yes");
        answers.put(qs.get(3).getId(), "Great, \"quoted\" and \\ backslash text\nwith a second line");
        submissions.submit(s.getCode(), st, answers);
        logoRepo.save(new CollegeLogo("image/png", LOGO));
        settings.updateDisplayName(admin.getId(), "Backup College, \"Test\"");
    }

    private Map<String, Long> counts() {
        Map<String, Long> out = new LinkedHashMap<>();
        for (String t : BackupService.TABLES) {
            out.put(t, jdbc.queryForObject("select count(*) from " + t, Long.class));
        }
        return out;
    }

    private byte[] rebuild(byte[] zip, String replaceName, java.util.function.UnaryOperator<String> change) throws Exception {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        try (java.util.zip.ZipInputStream in = new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(zip));
             java.util.zip.ZipOutputStream zo = new java.util.zip.ZipOutputStream(out)) {
            java.util.zip.ZipEntry e;
            while ((e = in.getNextEntry()) != null) {
                byte[] data = in.readAllBytes();
                if (e.getName().equals(replaceName)) {
                    data = change.apply(new String(data, java.nio.charset.StandardCharsets.UTF_8))
                            .getBytes(java.nio.charset.StandardCharsets.UTF_8);
                }
                zo.putNextEntry(new java.util.zip.ZipEntry(e.getName()));
                zo.write(data);
                zo.closeEntry();
            }
        }
        return out.toByteArray();
    }

    @Test
    void backupHoldsEveryTable() throws Exception {
        populate();
        byte[] zip = backup.createBackup(admin.getId());
        java.util.Set<String> names = new java.util.HashSet<>();
        try (java.util.zip.ZipInputStream in = new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(zip))) {
            java.util.zip.ZipEntry e;
            while ((e = in.getNextEntry()) != null) {
                names.add(e.getName());
            }
        }
        assertThat(names).contains("manifest.txt");
        for (String t : BackupService.TABLES) {
            assertThat(names).contains(t + ".csv");
        }
        assertThat(auditRepo.countByAction("BACKUP_DOWNLOADED")).isEqualTo(1);
    }

    @Test
    void aBackupCanBeRestoredIntoAFreshDatabaseWithEverythingIntact() throws Exception {
        populate();
        Map<String, Long> before = counts();
        long maxDeptId = deptRepo.findAll().stream().mapToLong(Department::getId).max().orElse(0);
        byte[] zip = backup.createBackup(admin.getId());

        db.clean();
        assertThat(userRepo.count()).isZero();
        backup.restore(null, zip);

        Map<String, Long> after = counts();
        for (String t : BackupService.TABLES) {
            if (!t.equals("audit_logs")) {
                assertThat(after.get(t)).as(t).isEqualTo(before.get(t));
            }
        }
        assertThat(sessionRepo.findByCode("BACKUP0001")).isPresent();
        assertThat(answerRepo.findBySession(sessionRepo.findByCode("BACKUP0001").orElseThrow().getId())).hasSize(3);
        assertThat(mappingRepo.count()).isEqualTo(1);
        assertThat(logoRepo.findFirstByOrderByIdDesc().orElseThrow().getData()).isEqualTo(LOGO);
        assertThat(settings.displayName()).isEqualTo("Backup College, \"Test\"");
        String written = answerRepo.findBySession(sessionRepo.findByCode("BACKUP0001").orElseThrow().getId()).stream()
                .map(FeedbackAnswer::getTextValue).filter(java.util.Objects::nonNull).findFirst().orElseThrow();
        assertThat(written).isEqualTo("Great, \"quoted\" and \\ backslash text\nwith a second line");

        // passwords survive: the restored teacher can sign in
        mvc.perform(post("/login").with(csrf()).param("username", "teacher1").param("password", PW))
                .andExpect(redirectedUrl("/teacher/home"));
        // identity counters continue after the highest restored id
        Department created = deptRepo.save(new Department("NEW1", "Brand new department"));
        assertThat(created.getId()).isGreaterThan(maxDeptId);
        assertThat(userService.createUser("newuser1", PW, "New User", RoleName.STUDENT).getId()).isNotNull();
    }

    @Test
    void restoreRefusesADatabaseThatAlreadyHasCollegeData() throws Exception {
        populate();
        byte[] zip = backup.createBackup(admin.getId());
        long departments = deptRepo.count();
        assertThatThrownBy(() -> backup.restore(null, zip)).isInstanceOf(FieldValidationException.class)
                .hasMessageContaining("fresh database");
        assertThat(deptRepo.count()).isEqualTo(departments);
        assertThat(studentRepo.count()).isEqualTo(2);
    }

    @Test
    void damagedOrForeignFilesAreRefusedWithoutTouchingTheDatabase() throws Exception {
        populate();
        byte[] zip = backup.createBackup(admin.getId());
        db.clean();
        assertThatThrownBy(() -> backup.restore(null, "not a zip at all".getBytes()))
                .isInstanceOf(FieldValidationException.class);
        assertThatThrownBy(() -> backup.restore(null, rebuild(zip, "manifest.txt", s -> s.replace("migrations=", "migrations=1")
                .replace("app=ClassVoice", "app=ClassVoice"))))
                .isInstanceOf(FieldValidationException.class);
        assertThatThrownBy(() -> backup.restore(null, rebuild(zip, "manifest.txt", s -> "nothing useful")))
                .isInstanceOf(FieldValidationException.class);
        assertThatThrownBy(() -> backup.restore(null, rebuild(zip, "departments.csv", s -> s.replaceFirst("code", "codex"))))
                .isInstanceOf(FieldValidationException.class).hasMessageContaining("does not match");
        assertThatThrownBy(() -> backup.restore(null, rebuild(zip, "students.csv", s -> s.substring(0, s.indexOf('\n') + 1) + "1,2\n")))
                .isInstanceOf(FieldValidationException.class);
        assertThat(userRepo.count()).isZero();
        assertThat(deptRepo.count()).isZero();
    }

    @Test
    void downloadIsAZipForTheMainAdminOnly() throws Exception {
        populate();
        byte[] body = mvc.perform(post("/admin/backup/download").with(csrf()).with(main())).andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("application/zip")).andReturn().getResponse().getContentAsByteArray();
        assertThat(body[0]).isEqualTo((byte) 'P');
        assertThat(body[1]).isEqualTo((byte) 'K');
        mvc.perform(post("/admin/backup/download").with(csrf()).with(user("limited1").roles("COLLEGE_ADMIN")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/admin/backup/download").with(main())).andExpect(status().isForbidden());
        mvc.perform(post("/admin/backup/download").with(csrf()).with(user("t").roles("TEACHER"))).andExpect(status().isForbidden());
    }

    @Test
    void restoreScreenNeedsTheWordRestoreAndEndsTheSession() throws Exception {
        populate();
        byte[] zip = backup.createBackup(admin.getId());
        db.clean();
        mvc.perform(multipart("/admin/backup/restore").file(new MockMultipartFile("file", "b.zip", "application/zip", zip))
                .param("confirm", "restore").with(csrf()).with(main())).andExpect(status().isOk())
                .andExpect(content().string(containsString("Type RESTORE")));
        assertThat(deptRepo.count()).isZero();
        mvc.perform(multipart("/admin/backup/restore").file(new MockMultipartFile("file", "b.zip", "application/zip", zip))
                .param("confirm", "RESTORE").with(csrf()).with(main())).andExpect(redirectedUrl("/login?restored"));
        assertThat(sessionRepo.findByCode("BACKUP0001")).isPresent();
        mvc.perform(multipart("/admin/backup/restore").file(new MockMultipartFile("file", "b.zip", "application/zip", zip))
                .param("confirm", "RESTORE").with(csrf()).with(main())).andExpect(status().isOk())
                .andExpect(content().string(containsString("fresh database")));
    }

    @Test
    void backupPageIsForTheMainAdminOnly() throws Exception {
        mvc.perform(get("/admin/backup").with(main())).andExpect(status().isOk())
                .andExpect(content().string(containsString("Download backup ZIP")));
        mvc.perform(get("/admin/backup").with(user("limited1").roles("COLLEGE_ADMIN"))).andExpect(status().isForbidden());
    }
}
