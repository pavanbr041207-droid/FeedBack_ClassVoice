# Requirements register

Source: SRS (Part II of the docx). IDs are stable. Statuses are evidence-based. Nothing is VERIFIED until `scripts/check.sh` output is provided.

| ID | Requirement | SRS § | Class | Milestone | Status |
|---|---|---|---|---|---|
| OBJ-001 | Single-college, multi-department feedback system | 1 | CORE | all | IN PROGRESS |
| STK-001 | Java 21, Spring Boot, Thymeleaf, PostgreSQL, Maven, JPA, Security | 2 | CORE | 1 | VERIFIED (tests + local run, H2) |
| STK-002 | Majority of code in Java (owner directive) | 2, owner | CORE | all | IN PROGRESS |
| EDT-001 | Editable/renameable entities, stable internal IDs, historical protection, images | 3 | CORE | 1-2 | PARTIAL: stable IDs yes; edit UI PLANNED (S-02) |
| ROL-001 | Three roles with server-side permission enforcement | 4 | CORE | 1 | VERIFIED (tests + local run, H2) |
| ADM-001 | Admin capabilities (full list) | 4.1 | CORE | 1-7 | PLANNED (only landing page now) |
| TCH-001 | Teacher capabilities | 4.2 | CORE | 4-6 | PLANNED |
| STU-001 | Student capabilities | 4.3 | CORE | 3-6 | PLANNED |
| ACA-001 | Departments, years, semesters, sections, subjects, teaching assignments | 5 | CORE | 2 | PLANNED |
| CAL-001 | Academic calendar + approved semester promotion | 6 | CORE | 2-3 | PLANNED |
| STM-001 | Student records, operations, graduation, discontinuation, bulk upload validation | 7 | CORE | 3 | PLANNED |
| SAU-001 | Student auth: login, initial setup, remember login, single-device, recovery | 8.1-8.5 | CORE | 3 | PLANNED |
| SAU-002 | Password security: BCrypt, no plaintext | 8.6, 27.9 | CORE | 1 | VERIFIED (tests + local run, H2) |
| TRG-001 | Teacher registration + approval | 9 | CORE | 4 | PLANNED (status enum PENDING_APPROVAL exists) |
| FQB-001 | Feedback question bank | 10 | CORE | 5 | PLANNED |
| FSC-001 | Feedback session creation | 11 | CORE | 5 | PLANNED |
| QRC-001 | QR code + session sharing (ZXing) | 12 | CORE | 5 | PLANNED |
| FWF-001 | Student feedback workflow | 13 | CORE | 5 | PLANNED |
| FCI-001 | Confidentiality + identity protection | 14 | CORE | 5 | PLANNED |
| FVL-001 | Visibility + session lifecycle | 15 | CORE | 5 | PLANNED |
| NTF-001 | Student notifications | 16 | CORE | 6 | PLANNED |
| SPT-001 | Student portal | 17 | CORE | 3-5 | PLANNED |
| TDB-001 | Teacher dashboard | 18 | CORE | 4-6 | PLANNED |
| RPT-001 | Reports + analytics, historical reports, PDF/Excel export | 19 | CORE | 6 | PLANNED |
| ADB-001 | Admin dashboard | 20 | CORE | 1-7 | PLANNED |
| UXD-001 | Responsive, clean design | 21, 27.12 | CORE | all | IN PROGRESS (login/setup/home pages only) |
| SEC-001 | Spring Security, role-based authorization | 22 | CORE | 1 | VERIFIED (tests + local run, H2) |
| SEC-002 | CSRF, secure session cookies, session invalidation on logout | 22 | CORE | 1 | VERIFIED (tests + local run, H2) (secure cookie only effective over HTTPS) |
| SEC-003 | Login rate limiting | 22 | CORE | 1 | VERIFIED (tests + local run, H2) (in-memory, see KNOWN_ISSUES) |
| SEC-004 | Input validation, XSS escaping, SQL-injection safe ORM | 22 | CORE | 1+ | IN PROGRESS (setup/login only) |
| SEC-005 | Audit logging | 22, 24 | CORE | 1, 7 | PARTIAL: table + login/setup events only |
| SEC-006 | Secure file upload validation | 22 | CORE | 2 | PLANNED |
| SEC-007 | First-Admin onboarding, no hardcoded production password | 27.19 | CORE | 1 | VERIFIED (tests + local run, H2) |
| SEC-008 | No hidden developer access | 27.11 | CORE | all | IN PROGRESS (none exists) |
| DB-001 | Real persistence, constraints, migration scripts | 23, 27.7, 27.17 | CORE | 1 | VERIFIED (tests + local run, H2) |
| BKP-001 | Backup, restore, deployment, handover docs | 24 | CORE | 7 | PLANNED |
| TST-001 | JUnit 5 / Spring Boot Test, acceptance criteria | 25 | CORE | all | IN PROGRESS |
| DEP-001 | Free online hosting, minimal footprint (owner directive) | 24, owner | CORE | 7 | PARTIAL: env config, prod profile, Dockerfile (UNTESTED), /healthz. Provider NOT chosen. |
| AI-001 | AI-assisted feedback analytics: insights, charts, futuristic UI | 19, owner | FUTURE BACKLOG (pending approval) | 6 | FUTURE BACKLOG |
| ACA-002 | Sections and subjects per department and semester | 5 | CORE | 2 | IMPLEMENTED — tests pass (173 of 173), manual walkthrough pending (S-04) |
| STM-002 | Student records, bulk CSV import with per-row report, export, transfer, activate/deactivate, automatic graduation deactivation | 7 | CORE | 3 | IMPLEMENTED — tests pass (173 of 173), manual walkthrough pending (S-05..S-10) |
| SAU-003 | Student login by USN, one-time temporary password, forced first change, admin-assisted reset, one active device | 8 | CORE | 3 | IMPLEMENTED — tests pass (173 of 173), manual walkthrough pending; remember-login DEFERRED |
| TRG-002 | Teacher registration, admin approval/rejection/suspension, password reset, teaching assignments | 9 | CORE | 4 | IMPLEMENTED — tests pass (173 of 173), manual walkthrough pending |
| FQB-002 | Question bank with mandatory questions, types rating/choice/yes-no/text | 10 | CORE | 5 | IMPLEMENTED — tests pass (173 of 173), manual walkthrough pending |
| FSC-002 | Teacher session creation: validation, min 24h, custom questions, question snapshot | 11 | CORE | 5 | IMPLEMENTED — tests pass (173 of 173), manual walkthrough pending |
| QRC-002 | Permanent link, QR code (ZXing), share/copy/download | 12 | CORE | 5 | IMPLEMENTED — tests pass (173 of 173), manual walkthrough pending |
| FWF-002 | Student flow: eligibility, captcha, review, confirm, final one-time submission, ended message | 13 | CORE | 5 | IMPLEMENTED — tests pass (173 of 173), manual walkthrough pending |
| FCI-002 | Confidentiality: separated identity, audited admin lookup | 14 | CORE | 5 | IMPLEMENTED — tests pass (173 of 173), manual walkthrough pending |
| FVL-002 | Teacher cannot see responses while open; report after end; early close and cancel | 15 | CORE | 5 | IMPLEMENTED — tests pass (173 of 173), manual walkthrough pending |
| NTF-002 | In-app notifications (session open, teacher registration) | 16 | CORE | 6 | IMPLEMENTED — tests pass (173 of 173), manual walkthrough pending; email/push DEFERRED |
| RPT-002 | Session report, category and question charts, historical comparison, department view, CSV export | 19 | CORE | 6 | IMPLEMENTED — tests pass (173 of 173), manual walkthrough pending; PDF/Excel DEFERRED |
| AI-002 | Rule-based automated insights (no external AI) | 19, owner | CORE | 6 | IMPLEMENTED — tests pass (173 of 173), manual walkthrough pending; external AI FUTURE BACKLOG |
| ADB-002 | Admin dashboard with live counts, audit log viewer | 20 | CORE | 7 | IMPLEMENTED — tests pass (173 of 173), manual walkthrough pending |
| DEP-002 | Deploy guide, render.yaml, health check, prod profile | 24 | CORE | 7 | PARTIAL: written, NOT DEPLOYED |
| ADM-003 | Main and limited admin accounts, created by the main admin | 4 | CORE | 7 | IMPLEMENTED — NOT VERIFIED (S-11) |
| STM-003 | Delete student/teacher (main admin), edit teacher, fixed contact details | 7, 9 | CORE | 3-4 | IMPLEMENTED — NOT VERIFIED (S-11) |
| SAU-004 | Remember-me sign-in on a trusted device | 8 | CORE | 3 | IMPLEMENTED — NOT VERIFIED (S-11) |
| CAL-002 | Semester promotion and graduation batches | 6, 7 | CORE | 3 | IMPLEMENTED — NOT VERIFIED (S-11) |
| NTF-003 | Email notifications (optional), closing-soon reminder | 16 | CORE | 6 | IMPLEMENTED — NOT VERIFIED (S-11); push DEFERRED to S-14 |
| BKP-002 | Backup download and restore into a fresh database | 24 | CORE | 7 | IMPLEMENTED — NOT VERIFIED (S-11) |
| FCI-003 | Minimum five responses before written answers show | 14 | CORE | 5 | IMPLEMENTED — NOT VERIFIED (S-11) |
| FSC-003 | Edit a session before it opens, admin extension of closing time | 11, 15 | CORE | 5 | IMPLEMENTED — NOT VERIFIED (S-11) |
| ACA-003 | Quick start for a new college, subjects CSV import, getting-started checklist | 5 | CORE | 2 | IMPLEMENTED — NOT VERIFIED (S-11) |
| DEP-003 | Sign-in survives a restart or free-host spin-down (database sessions) | 22, 24, owner | CORE | 7 | IMPLEMENTED — NOT VERIFIED (S-12): new tests not yet run by owner; not yet run on the host |
