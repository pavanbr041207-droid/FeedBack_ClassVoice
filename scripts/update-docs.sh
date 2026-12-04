#!/usr/bin/env bash
# Records the S-05 to S-10 work in the project documents. Safe to run twice (it checks a marker).
set -eu
cd "$(dirname "$0")/.."
MARK="s05-s10-recorded"
if grep -q "$MARK" CHANGELOG.md 2>/dev/null; then echo "Docs already updated."; exit 0; fi

cat >> CHANGELOG.md <<'DOC'

## S-05 to S-10 combined (2026-11-23) — IMPLEMENTED — NOT VERIFIED <!-- s05-s10-recorded -->
Added: students (accounts, import/export, graduation), teachers (registration, approval, assignments), question bank,
feedback sessions (codes, links, QR, lifecycle), student submission flow, one-device rule, in-app notifications,
reports and rule-based insights, identity protection, audit log viewer, admin dashboard, deploy guide, menu script updates.
DOC

cat >> DECISIONS.md <<'DOC'
| D-013 | Analytics are computed locally in Java with simple rules (averages, distributions, participation, trend, keyword counts). No external AI service; no student data leaves the system. External AI stays an optional future step needing owner approval and an anonymisation review | ACCEPTED (S-05..S-10), D-005 narrowed | The owner wants AI analytics; this is the free, private first version |
| D-014 | Exports are CSV (opens in Excel). PDF and native Excel files are deferred to avoid extra libraries | ACCEPTED | |
| D-015 | Students have no self-registration. Admin creates accounts (USN is the username) or imports a CSV; a one-time temporary password is shown once and must be changed at first sign-in | ACCEPTED | |
| D-016 | Confidentiality: answers carry no student id; "who submitted" and the identity mapping are separate tables; submission time is kept only as a day; written answers are listed alphabetically; only admins can look up an identity, with a written reason, logged | ACCEPTED | Matches SRS 14 |
| D-017 | One active session per student, enforced with a token in the database. Teachers and admins may use several devices | ACCEPTED | |
| D-018 | Sessions: open at least 24 hours (max 30 days); mandatory questions always included; each session keeps its own copy of its questions; teacher may close early only after 24 hours; admin may close or cancel any time with an audited reason | ACCEPTED | |
| D-019 | Deferred: persistent "remember me" login, semester promotion batches, PDF/Excel export, push/email notifications, backup/restore tooling | DEFERRED | In-app notifications only |
| D-020 | Hosting: Render free Docker web service plus a free Neon Postgres. Not deployed yet; limits taken from vendor docs on 2026-11-23 | OPEN until first deploy | See DEPLOY.md |
DOC

cat >> REQUIREMENTS.md <<'DOC'
| STM-002 | Student records, bulk CSV import with per-row report, export, transfer, activate/deactivate, automatic graduation deactivation | 7 | CORE | 3 | IMPLEMENTED — NOT VERIFIED (S-05..S-10) |
| SAU-003 | Student login by USN, one-time temporary password, forced first change, admin-assisted reset, one active device | 8 | CORE | 3 | IMPLEMENTED — NOT VERIFIED; remember-login DEFERRED |
| TRG-002 | Teacher registration, admin approval/rejection/suspension, password reset, teaching assignments | 9 | CORE | 4 | IMPLEMENTED — NOT VERIFIED |
| FQB-002 | Question bank with mandatory questions, types rating/choice/yes-no/text | 10 | CORE | 5 | IMPLEMENTED — NOT VERIFIED |
| FSC-002 | Teacher session creation: validation, min 24h, custom questions, question snapshot | 11 | CORE | 5 | IMPLEMENTED — NOT VERIFIED |
| QRC-002 | Permanent link, QR code (ZXing), share/copy/download | 12 | CORE | 5 | IMPLEMENTED — NOT VERIFIED |
| FWF-002 | Student flow: eligibility, captcha, review, confirm, final one-time submission, ended message | 13 | CORE | 5 | IMPLEMENTED — NOT VERIFIED |
| FCI-002 | Confidentiality: separated identity, audited admin lookup | 14 | CORE | 5 | IMPLEMENTED — NOT VERIFIED |
| FVL-002 | Teacher cannot see responses while open; report after end; early close and cancel | 15 | CORE | 5 | IMPLEMENTED — NOT VERIFIED |
| NTF-002 | In-app notifications (session open, teacher registration) | 16 | CORE | 6 | IMPLEMENTED — NOT VERIFIED; email/push DEFERRED |
| RPT-002 | Session report, category and question charts, historical comparison, department view, CSV export | 19 | CORE | 6 | IMPLEMENTED — NOT VERIFIED; PDF/Excel DEFERRED |
| AI-002 | Rule-based automated insights (no external AI) | 19, owner | CORE | 6 | IMPLEMENTED — NOT VERIFIED; external AI FUTURE BACKLOG |
| ADB-002 | Admin dashboard with live counts, audit log viewer | 20 | CORE | 7 | IMPLEMENTED — NOT VERIFIED |
| DEP-002 | Deploy guide, render.yaml, health check, prod profile | 24 | CORE | 7 | PARTIAL: written, NOT DEPLOYED |
DOC

cat >> KNOWN_ISSUES.md <<'DOC'
16. HTTP sessions live in memory. On a free host every spin-down or restart signs everyone out and forgets a half-filled feedback form. Submitted feedback is safe.
17. The captcha is a simple sum: it stops casual repeats, not determined bots. Students must sign in anyway.
18. Small classes can reveal a person through their written style. No minimum-response rule exists yet (open decision).
19. Anyone with direct database access can read the identity mapping table by design (needed for the audited lookup). Protect database credentials.
20. Insights are simple rules and a short word list; they do not understand sarcasm or other languages.
21. Not verified on PostgreSQL, a real phone camera scanning the QR, or the free host. Image dimension checks use the JDK image reader.
22. Report access for a session is blocked until it ends, for admins too; there is no live view for admins.
DOC

cat >> SECURITY.md <<'DOC'

## Added in S-05 to S-10
Temporary passwords are shown once and stored only as hashes; forced change at first sign-in; one active session per student (database token);
feedback answers store no identity; identity lookups need an admin, a written reason, and are logged; submission time kept only as a day;
uploads and CSV: size caps, content checks, formula-injection neutralised in CSV exports; reports closed until a session ends; session links never expose answers.
DOC

cat >> SETUP.md <<'DOC'

## Menu (recommended)
    ./menu.sh
Options: apply a patch ZIP, run all checks, start the app, push the branch, make a ZIP and Git bundle, reset the local database, show status.
Deployment steps are in DEPLOY.md.
DOC

cat > CURRENT_STATUS.md <<'DOC'
# Current status — 2026-11-23

Combined session S-05 to S-10. Automated checks: pending owner run. Earlier sessions S-01 to S-04: verified.
Written: students, teachers, assignments, question bank, feedback sessions, QR/share, student flow, confidentiality, reports and insights, notifications, audit viewer, deploy guide.
NOT TESTED: the new code has not been built or run by the agent; PostgreSQL; real phone scan of the QR; free-host deployment.
Deferred (D-019): remember-me login, promotion batches, PDF/Excel, email/push, backup tooling.
Next: owner runs ./menu.sh option 2, pastes the result, agent repairs, then manual walkthrough and first deploy (DEPLOY.md).
DOC

cat >> AI_AGENT_LOG.md <<'DOC'
- 2026-11-23 S-05..S-10 combined: owner asked to finish the whole project in one patch. Built people, feedback, reports, notifications, deploy guide. Not built by agent (no Maven Central). Hosting limits checked on Render and Neon docs; Render free Postgres expires after 30 days so Neon is used instead.
DOC
echo "Docs updated."
