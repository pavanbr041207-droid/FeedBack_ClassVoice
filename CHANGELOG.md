# Changelog
## 0.1.0-SNAPSHOT — S-01 Foundation (2026-11-21) — VERIFIED
Added: governance docs, Maven/Spring Boot project, Flyway V1 schema, Spring Security (3 roles), First-Admin setup, login + role landing pages, tests, scripts, Dockerfile.
Fixed: login lockout filter now matches /login via request URI (was servletPath, never matched in tests).

## S-04 Sections + subjects (2026-11-22)
Added: V4 migration, sections and subjects admin pages, department detail page, filters, audit entries, dashboard tiles and button styling (interim palette), tests.

## S-05 to S-10 combined (2026-11-23) — IMPLEMENTED — NOT VERIFIED <!-- s05-s10-recorded -->
Added: students (accounts, import/export, graduation), teachers (registration, approval, assignments), question bank,
feedback sessions (codes, links, QR, lifecycle), student submission flow, one-device rule, in-app notifications,
reports and rule-based insights, identity protection, audit log viewer, admin dashboard, deploy guide, menu script updates.

## S-11 Backend complete (2026-11-26) — IMPLEMENTED — NOT VERIFIED <!-- s11-recorded -->
Added: main and limited admins, teacher edit, delete for students and teachers (main admin), "remember me" sign-in,
semester promotion and graduation batches, email notifications (optional), backup and restore, minimum five responses before
written answers show, edit session before it opens, extend closing time, closing-soon reminder, quick start for a new college,
subjects CSV import, getting-started checklist, local demo data, greyed-out close button for teachers.

## S-12 Online deployment prep (2026-12-04) — IMPLEMENTED — NOT VERIFIED <!-- s12-recorded -->
Added: sign-in sessions stored in the database (spring-session-jdbc, Flyway V9), temporary passwords and half-filled answers kept
out of the database (in-memory flash manager and transient store), logout also removes the SESSION cookie, Neon-friendly connection
pool settings, Dockerfile out-of-memory exit flag, Render region in render.yaml, rewritten DEPLOY.md with limits re-checked on 2026-12-04.
Run on a real PostgreSQL 16 in the agent sandbox: migrations V1-V9, setup, logins, demo data, student submit, import, reset flow.
