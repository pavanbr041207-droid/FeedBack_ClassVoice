# Testing

Command: `./scripts/check.sh` (tool check, `mvn verify`, secret scan). Log in `logs/` (git-ignored).

| Class | Covers |
|---|---|
| AuthSecurityTest | anonymous redirect, 3-role login routing, case-insensitive username, wrong password, unknown user, disabled user, CSRF, BCrypt storage, role guards (403), DB-backed college name, lockout after 5 failures, audit rows, /healthz |
| SetupFlowTest | setup open, valid setup creates one admin then closes (404), wrong token, mismatch, short password, token-guess lockout |
| SetupDisabledTest | setup 404 without token |

Status S-01: 19 tests run, 19 PASS (2026-11-21, local macOS, Java 21.0.13, Spring Boot 3.5.0). NOT TESTED: real browsers, mobile, PostgreSQL, Docker, HTTPS, hosting.
NOT TESTED at all: real browsers, mobile, PostgreSQL, Docker image, HTTPS cookie behaviour, hosting.
S-05..S-10: 173 tests run, 173 PASS (2026-11-25, local macOS). NOT TESTED: PostgreSQL, real phone QR scan, free-host deployment, manual browser walkthrough.
S-11: all tests pass (owner-run, 2026-12-01).

S-12 (2026-12-04): new tests JdbcSessionTest (4), TransientStoreTest (4), FlashStorageTest (1): NOT RUN by owner yet. Agent checks done: javac of all main code against the S-11 dependency jars (OK); migration V9 on PostgreSQL 16.15 and on H2 (OK); S-11 build and S-12 code run on PostgreSQL 16.15 with real HTTP checks (S-11 build: 38 checks; S-12 code: 11 checks; setup, three roles, demo data, student submit, CSV import, password reset): all passed. NOT TESTED: spring-session-jdbc itself (library not available to the agent), Neon, Docker, Render, phone QR.
S-11: all tests pass (owner-run, 2026-12-01).
S-12: all checks pass incl. 9 new tests (owner-run, 2026-12-04). Deployment not done yet.

S-13B (2026-12-05): new AppearanceTest (13 tests; two skip until the front end delivers admin/appearance.html and the meta tag in base.html): NOT RUN by owner yet. Agent checks: javac of all main code (OK); migration V10 on PostgreSQL 16.15 (OK); HTTP checks against a running app on PostgreSQL (save, 17 rejected values, 10 missing fields, no CSRF, reset, audit rows, teacher/student/anonymous refused, error page and 404 carry the appearance attribute): all passed with a temporary stub page. NOT TESTED: sub-admin refusal (covered by the new unit test only), the real front-end page, Neon, phone.
S-12 online (owner-run 2026-12-05): deployed on Render + Neon; admin, feedback session, phone QR scan and submit worked; redeploy of bd0cae3 worked.
S-12 online (owner-run 2026-12-05): Render + Neon live; admin, session, phone QR scan, submit OK; redeploy of bd0cae3 OK; sign-in survived the redeploy (database sessions verified).
S-13 D3 applied; check.sh passed (owner-run, 2026-12-05); backend verified on PostgreSQL with Appearance page.
S-13 D3 applied; check.sh passed (owner-run, 2026-12-05); backend verified on PostgreSQL with Appearance page.

S-13C (2026-12-06): new CustomPaletteTest and an updated AppearanceTest (15-segment codes, wider ranges): NOT RUN by owner yet. Agent checks: javac (OK); migrations V10 and V11 on PostgreSQL 16.15 and on H2 (OK); 37 HTTP checks on a running app with the front-end D3 and D4 pages (save, 22 bad inputs, missing fields, CSRF, empty slot, palette 0/41, font and text limits, delete resets palette, private window sees the change, teacher/student 403, DB locks): all passed. NOT TESTED: Maven tests, sub-admin refusal (unit test only), how the page looks, Neon.

S-13D (2026-12-08): new BulkToolsTest (19 tests): NOT RUN by owner yet. Agent checks: javac (OK, including a missing-import catch in the new test); 44 HTTP checks on a running app on PostgreSQL 16 (imports with same and different passwords, instant delete with and without JavaScript, delete by class and by semester, resets with one-time CSV, teachers with and without sessions, access control and CSRF); 17 checks of instant-delete.js in a simulated browser (jsdom: slide-out, Undo, refused, already gone, session expired, offline, leaving the page). NOT TESTED: the real browser look and animation, the sub-admin pages in a browser, load on Render.

S-15 (2026-12-12): new DemoSiteTest (29 tests), DemoSiteDisabledTest (3), DemoRateLimitTest (2), DemoRateLimiterTest (3): NOT RUN by owner yet. Agent checks: javac syntax pass of all new code (no parse errors; Spring jars not available in the agent sandbox, so symbols were checked by an import script); migration V12 and every demo SQL statement run on PostgreSQL 16.16 (insert, unique token, group-by listing, cascade delete, retention delete); the rate-limiter logic compiled with stub annotations and run with a fake clock (15 checks). NOT TESTED: Maven build and tests, the CSRF cookie flow in a real browser, QR scan on a phone, Render and Neon, how the pages look.
S-15b (2026-12-13): DemoSiteTest now 36 tests (timing, closed sessions, teacher code, Reports page, end session), new DemoNoSessionTest (1). Owner-run check.sh before S-15b: ALL CHECKS PASSED with 355 tests. S-15b NOT RUN by owner yet. Agent checks: V12 then V13 applied on PostgreSQL 16.16 with legacy rows kept; unique teacher code, end-now update and lookup SQL tested; javac syntax and import check of the new code. NOT TESTED: Maven build and tests, the pages in a browser.
S-15b front-end merge (2026-12-13): owner-run check.sh before the merge ALL CHECKS PASSED. Agent static checks of the merged templates (CSP patterns, tag balance, form actions). NOT RUN: Maven after the merge, any browser or phone.
S-15c (2026-12-14): one test added to DemoSiteTest (report keeps the QR image address while open, not after closing). NOT RUN by owner yet. Agent static check only (tag balance, CSP patterns).
