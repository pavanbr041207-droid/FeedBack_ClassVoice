#!/usr/bin/env bash
# Records S-13D (instant delete, whole-class tools, shared temporary password) in the project documents. Safe to run twice.
set -eu
cd "$(dirname "$0")/.."
MARK="s13d-recorded"
if grep -q "$MARK" CHANGELOG.md 2>/dev/null; then echo "Docs already updated."; exit 0; fi

cat >> CHANGELOG.md <<'DOC'

## S-13D Instant delete, whole-class tools, shared temporary password (2026-12-08) — IMPLEMENTED — NOT VERIFIED <!-- s13d-recorded -->
Student and teacher lists: Delete is one click (row slides out, 5-second Undo, no typing, no reload; static/js/instant-delete.js).
New /admin/bulk pages (main admin only): delete a whole class, a whole semester, or a department's teachers (teachers with feedback
sessions are skipped); new temporary passwords for a class, semester or department, either different for each (one-time CSV with
username, name, temporary password) or the same for everyone. Student import can use one shared temporary password.
Run on PostgreSQL 16 with real HTTP checks (44) and a simulated-browser check of the script (17): all passed.
DOC

cat >> DECISIONS.md <<'DOC'
| D-033 | Admin speed tools, main admin only: one-click delete without typing (Undo for 5 seconds, then the delete is sent; if the page is left first it is sent at once), delete a whole class/semester/department with one warning page showing the count, and new temporary passwords for a class/semester/department. A temporary password can be the same for everyone (admin types it, 10 to 100 characters) or different for each (one-time CSV, held in memory only). A shared password is used only as a normal temporary password: every account still must change it at first sign-in, and no second "universal" password exists. Teachers with feedback sessions are never deleted in bulk | ACCEPTED (owner approved S-13D, 2026-12-08) | The templates admin/students/list, admin/teachers/list, import and import-result were edited by the backend agent at the owner's request; the front end must keep the instant-delete forms and the script tag |
DOC

cat >> KNOWN_ISSUES.md <<'DOC'
30. A shared temporary password lets anyone who knows it and a classmate's USN sign in as that classmate until that classmate changes it (they could lock them out or submit their feedback). Use it only for a group you trust; for the real rollout use different passwords.
31. Bulk delete cannot be undone. The 5-second Undo exists only for the single-row Delete. Export CSV first when in doubt.
32. On the free Render instance password hashing at strength 12 is slow (about 2.5 s each, estimated). Set CLASSVOICE_BCRYPT_STRENGTH=10 in Render before a big import or a class sign-in session. Existing passwords keep working.
33. Not built: teacher CSV import, student self-editing of their own data, accepting a universal password next to an individual one.
DOC

cat >> SECURITY.md <<'DOC'

## Shared temporary passwords and bulk tools (S-13D)
Bulk delete and bulk reset are main-admin only, need a CSRF token, and are audited (STUDENTS_BULK_DELETED, TEACHERS_BULK_DELETED, PASSWORDS_BULK_RESET plus one entry per account). A shared temporary password is stored per account as an ordinary BCrypt hash like any other and is shown once, on the result page only. The one-time CSV lives in memory, never in the sessions table.
DOC

cat >> DEPLOY.md <<'DOC'

## Faster sign-in on the free instance
Password hashing is the slowest thing on the free Render instance. For a class of about 50 students signing in and choosing passwords, set this in Render, Environment, before the session: `CLASSVOICE_BCRYPT_STRENGTH` = `10` (default is 12). Existing passwords keep working. Ask students to start in two or three groups, and open the site 10 minutes early so it is awake.
DOC

cat >> TESTING.md <<'DOC'

S-13D (2026-12-08): new BulkToolsTest (19 tests): NOT RUN by owner yet. Agent checks: javac (OK, including a missing-import catch in the new test); 44 HTTP checks on a running app on PostgreSQL 16 (imports with same and different passwords, instant delete with and without JavaScript, delete by class and by semester, resets with one-time CSV, teachers with and without sessions, access control and CSRF); 17 checks of instant-delete.js in a simulated browser (jsdom: slide-out, Undo, refused, already gone, session expired, offline, leaving the page). NOT TESTED: the real browser look and animation, the sub-admin pages in a browser, load on Render.
DOC

cat > CURRENT_STATUS.md <<'DOC'
# Current status — 2026-12-08

S-01 to S-12 built; deployed on Render + Neon. S-13 design and Appearance (colours, fonts, text size, custom colours) built and live up to S-13C.
S-13D (instant delete, whole-class delete, shared or individual temporary passwords for students and teachers): IMPLEMENTED — NOT VERIFIED until the owner runs ./scripts/check.sh.
Next: owner applies the S-13D patch, runs check.sh, commits, merges into feature/s12-deploy and pushes; set CLASSVOICE_BCRYPT_STRENGTH=10 in Render first; then delete the wrongly imported students, export/fix/re-import.
Not proven: backup/restore on the online database, real email, S-11 manual walkthrough, load of 50 students on the free instance (estimated only). Not built: teacher CSV import, student self-edit, S-14 push.
DOC

cat >> AI_AGENT_LOG.md <<'DOC'
- 2026-12-08 S-13D: owner asked for one-click delete, bulk delete by class, and shared temporary passwords after a wrong USN import. Added BulkAccountService, AdminBulkController, delete-now endpoints, shared password at import, three new pages, instant-delete.js, edits to four front-end templates (owner allowed it), BulkToolsTest. Maven and the new tests not run by the agent.
DOC
echo "Docs updated."
