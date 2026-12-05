#!/usr/bin/env bash
# Records S-13B (appearance backend) in the project documents. Safe to run twice. Run after update-docs-s12.sh.
set -eu
cd "$(dirname "$0")/.."
MARK="s13b-recorded"
if grep -q "$MARK" CHANGELOG.md 2>/dev/null; then echo "Docs already updated."; exit 0; fi

cat >> CHANGELOG.md <<'DOC'

## S-13B Appearance backend (2026-12-05) — IMPLEMENTED — NOT VERIFIED <!-- s13b-recorded -->
Added for the front-end design pass: migration V10 (table appearance_settings, one row, defaults seeded, CHECK rules), Appearance and
AppearanceService (strict allow-list, cached, never throws), AdminAppearanceController at /admin/appearance (main admin only: save, reset,
audit APPEARANCE_CHANGED and APPEARANCE_RESET), global model attribute "appearance" on every page including login, public pages and the error page.
No template, CSS or JavaScript touched (front-end owns those). Run on PostgreSQL 16 here: save, 17 bad values and 10 missing fields rejected,
no-CSRF 403, reset, teacher and student 403, anonymous to login.
DOC

cat >> DECISIONS.md <<'DOC'
| D-031 | Site appearance is chosen by the MAIN ADMIN only and stored on the server (table appearance_settings, one row). Every value is checked against fixed lists in Java and again by database CHECK rules, because the values reach HTML. Templates read the model attribute "appearance"; rendering is front-end work. Appearance is not part of backup and restore: a restore leaves it unchanged | ACCEPTED (owner approved S-13B, 2026-12-05) | The front-end request said COLLEGE_ADMIN, but /admin/settings is MAIN_ADMIN in SecurityConfig, so the same rule is used |
DOC

cat >> KNOWN_ISSUES.md <<'DOC'
26. Appearance settings (S-13B) are not included in the backup ZIP and are not touched by a restore. If the database is rebuilt, the look returns to the defaults until the admin chooses again.
27. The admin/appearance page and the meta tag are front-end work: until that template is delivered, GET /admin/appearance has no page to show (the backend and tests are ready).
DOC

cat >> TESTING.md <<'DOC'

S-13B (2026-12-05): new AppearanceTest (13 tests; two skip until the front end delivers admin/appearance.html and the meta tag in base.html): NOT RUN by owner yet. Agent checks: javac of all main code (OK); migration V10 on PostgreSQL 16.15 (OK); HTTP checks against a running app on PostgreSQL (save, 17 rejected values, 10 missing fields, no CSRF, reset, audit rows, teacher/student/anonymous refused, error page and 404 carry the appearance attribute): all passed with a temporary stub page. NOT TESTED: sub-admin refusal (covered by the new unit test only), the real front-end page, Neon, phone.
DOC

cat > CURRENT_STATUS.md <<'DOC'
# Current status — 2026-12-05

S-01 to S-11 built, tests pass (owner-run). S-12 deployed: the app is live on Render (free) with a Neon database since 2026-12-04.
Owner has NOT yet confirmed online: admin created and sign-in, phone QR scan, restart keeps sign-in, backup/restore on PostgreSQL.
S-13 (design) is in progress by the front-end agent (templates and static files only).
S-13B (appearance backend) written by the backend agent: IMPLEMENTED — NOT VERIFIED until the owner runs ./scripts/check.sh.
Next: owner applies the S-13B patch and runs check.sh; front end delivers admin/appearance.html; one deploy to Render and an online test.
DOC

cat >> AI_AGENT_LOG.md <<'DOC'
- 2026-12-05 S-13B: owner approved the appearance backend requested by the front-end agent. Added V10, Appearance, AppearanceService, AdminAppearanceController, global model attribute, MAIN_ADMIN rule, AppearanceTest. Corrected the request (settings are MAIN_ADMIN, not COLLEGE_ADMIN). Did not touch templates, CSS or JavaScript. Maven and the new tests not run by the agent.
DOC
echo "Docs updated."
