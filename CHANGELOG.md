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

## S-13B Appearance backend (2026-12-05) — IMPLEMENTED — NOT VERIFIED <!-- s13b-recorded -->
Added for the front-end design pass: migration V10 (table appearance_settings, one row, defaults seeded, CHECK rules), Appearance and
AppearanceService (strict allow-list, cached, never throws), AdminAppearanceController at /admin/appearance (main admin only: save, reset,
audit APPEARANCE_CHANGED and APPEARANCE_RESET), global model attribute "appearance" on every page including login, public pages and the error page.
No template, CSS or JavaScript touched (front-end owns those). Run on PostgreSQL 16 here: save, 17 bad values and 10 missing fields rejected,
no-CSRF 403, reset, teacher and student 403, anonymous to login.

## S-13C Custom colours, more fonts, larger text (2026-12-06) — IMPLEMENTED — NOT VERIFIED <!-- s13c-recorded -->
Migration V11: table custom_palettes (20 slots, seeded empty), palette range widened to 1-40 (21-40 = custom slot), font range 1-24,
text size 90-180. Appearance code is now always 15 segments. New endpoints POST /admin/appearance/custom and /custom/delete
(main admin only), model attribute customPalettes on the Appearance page, readability rules (WCAG contrast, tolerance 0.05),
audit CUSTOM_PALETTE_SAVED and CUSTOM_PALETTE_DELETED. Run on PostgreSQL 16 with the front-end D3 and D4 pages: 37 HTTP checks passed.

## S-13D Instant delete, whole-class tools, shared temporary password (2026-12-08) — IMPLEMENTED — NOT VERIFIED <!-- s13d-recorded -->
Student and teacher lists: Delete is one click (row slides out, 5-second Undo, no typing, no reload; static/js/instant-delete.js).
New /admin/bulk pages (main admin only): delete a whole class, a whole semester, or a department's teachers (teachers with feedback
sessions are skipped); new temporary passwords for a class, semester or department, either different for each (one-time CSV with
username, name, temporary password) or the same for everyone. Student import can use one shared temporary password.
Run on PostgreSQL 16 with real HTTP checks (44) and a simulated-browser check of the script (17): all passed.

## S-15 Public demo mode (2026-12-12) - IMPLEMENTED - NOT VERIFIED <!-- s15-recorded -->
Added: a public demo that runs only when classvoice.demo-site.enabled=true (a second deployment with its own database): landing page,
teacher creates a demo session (code, QR, private long report link), student gives feedback without sign-in, live report, main-admin page
"Demo" with purge, Flyway V12 (three demo_* tables), own security chain for /demo (no HTTP session, own CSRF cookie, noindex,
no-referrer, per-address rate limit), caps, daily clean-up of data older than 7 days, signed one-answer-per-browser cookie, honeypot field,
model attributes demoSiteMode/demoLiveUrl for the sign-in page, front-end templates (shared demo fragments, review step, error pages, CSS layer, demo.js), tests, DEPLOY_DEMO.md, CONTRACT_S15.md.
Real site: unchanged; /demo and /admin/demo answer 404.

## S-15b Timed demo sessions and teacher code (2026-12-13) - IMPLEMENTED - NOT VERIFIED <!-- s15b-recorded -->
Added: a demo session closes after a chosen time (10 minutes, 30 minutes, 1 hour, 24 hours; default 10); the teacher can end it from the Reports page or the report page; a separate 10-character teacher code opens the report on a new Reports page (the long report link is no longer shown); Flyway V13 (closes_at, teacher_code); report page shows open or closed and how long the data is kept. Tests added to DemoSiteTest, new DemoNoSessionTest (moved out after the csrf() helper changed a test context).

## S-15b front end (2026-12-13) - MERGED - NOT VERIFIED <!-- s15b-fe -->
Front-end pages for timed sessions, teacher code and Reports (teacher-create, teacher-created, teacher-reports, report, S-15b CSS layer, [hidden] rule) merged. The front end had dropped the rule ".login-page .demo-bar" from the CSS by mistake; the backend agent kept it.

## S-15c Share details on the demo report page (2026-12-14) - IMPLEMENTED - NOT VERIFIED <!-- s15c-recorded -->
The demo report page keeps the student code, student link (copy, Share) and QR code (download) visible while the session is open; they disappear when it is closed. Owner request: there was no other way to share the QR or link after leaving the created page. Templates and CSS only, plus one test. Written by the backend agent on the owner's instruction (no separate front-end round).

## S-15d "My details" table overflow (2026-12-14) - IMPLEMENTED - NOT VERIFIED <!-- s15d-recorded -->
The key/value table in the side card of the student home page was wider than its column (name, USN and department stuck out of the card). CSS only: fixed table layout, 40% label column, long words wrap. Reported by the owner with a screenshot of the real student page.
