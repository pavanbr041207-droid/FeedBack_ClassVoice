# AI agent log
## 2026-11-21 — S-01 Foundation — Claude
- Read docx (Parts I-III). Proposal approved by owner with directives (free online hosting, Java-majority, AI analytics later, ZIP workflow).
- Created project from empty baseline. Wrote code, tests, docs, scripts.
- Could not build: no Maven Central access in sandbox, no Maven installed. Nothing executed. Status = IMPLEMENTED — NOT VERIFIED.
- Added beyond approved list: Dockerfile, `/healthz`, `scripts/run-dev.sh`, H2 dev/test profiles (D-001). Flagged for review.
- Not done: any deployment, AI analytics, branding editing.
- Self-review found 1 bug before delivery: SetupService audit row (separate transaction) would reference an uncommitted admin -> FK failure. Fixed by removing the outer transaction. Not proven by test run.
- 2026-11-21: Owner ran check.sh. First run: 18/19 pass; loginIsLockedAfterFiveFailures failed (filter path check). Fixed LoginRateLimitFilter. Second run: all PASS. S-01 marked VERIFIED.
- 2026-11-22 S-04: owner approved. Built sections/subjects, department page, filters, tiles/buttons. Delivered as patch zip; menu option 1 applies it.
- 2026-11-23 S-05..S-10 combined: owner asked to finish the whole project in one patch. Built people, feedback, reports, notifications, deploy guide. Not built by agent (no Maven Central). Hosting limits checked on Render and Neon docs; Render free Postgres expires after 30 days so Neon is used instead.
- 2026-11-26 S-11: owner approved the backend completion proposal. Built admin levels, deletes, remember me, promotion, email, backup/restore, response minimum, session edit/extend/reminder, quick start, subjects import, checklist, demo data. About 85 new tests. Not built by agent (no Maven Central).
- 2026-12-04 S-12: owner approved the deployment proposal. Added database sessions, in-memory flash and transient store, V9, pool settings, docs. Ran the S-11 jar and the new code on PostgreSQL 16.15 in the agent sandbox. Did not run Maven or the new tests (Maven Central blocked); did not touch templates or static files.
- 2026-12-05 S-13B: owner approved the appearance backend requested by the front-end agent. Added V10, Appearance, AppearanceService, AdminAppearanceController, global model attribute, MAIN_ADMIN rule, AppearanceTest. Corrected the request (settings are MAIN_ADMIN, not COLLEGE_ADMIN). Did not touch templates, CSS or JavaScript. Maven and the new tests not run by the agent.
- 2026-12-06 S-13C: owner approved custom colours backend (front-end request #2) and asked for more fonts and larger text. Added V11, Contrast, CustomPalette, extended Appearance and AppearanceService, new custom endpoints, tests. Updated my own AppearanceTest for the 15-segment code. Did not touch templates, CSS or JavaScript. Maven and the tests not run by the agent.
- 2026-12-08 S-13D: owner asked for one-click delete, bulk delete by class, and shared temporary passwords after a wrong USN import. Added BulkAccountService, AdminBulkController, delete-now endpoints, shared password at import, three new pages, instant-delete.js, edits to four front-end templates (owner allowed it), BulkToolsTest. Maven and the new tests not run by the agent.
