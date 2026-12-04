#!/usr/bin/env bash
# Records the S-11 work in the project documents. Safe to run twice (it checks a marker).
set -eu
cd "$(dirname "$0")/.."
MARK="s11-recorded"
if grep -q "$MARK" CHANGELOG.md 2>/dev/null; then echo "Docs already updated."; exit 0; fi

cat >> CHANGELOG.md <<'DOC'

## S-11 Backend complete (2026-11-26) — IMPLEMENTED — NOT VERIFIED <!-- s11-recorded -->
Added: main and limited admins, teacher edit, delete for students and teachers (main admin), "remember me" sign-in,
semester promotion and graduation batches, email notifications (optional), backup and restore, minimum five responses before
written answers show, edit session before it opens, extend closing time, closing-soon reminder, quick start for a new college,
subjects CSV import, getting-started checklist, local demo data, greyed-out close button for teachers.
DOC

cat >> DECISIONS.md <<'DOC'
| D-021 | Two admin levels. The first admin (created at /setup) is MAIN. A main admin creates LIMITED admins. Limited admins cannot manage admins, view the audit log or identity lookups, change the college name/logo, delete anyone, or use backup and restore | ACCEPTED (owner, 2026-11-26) | Enforced by the extra authority ROLE_MAIN_ADMIN in SecurityConfig |
| D-022 | Students and teachers cannot edit their own contact details; only an admin can (teachers via Edit teacher, students via Edit student) | ACCEPTED (owner) | |
| D-023 | Deleting a student removes the account and personal data; submitted feedback stays but is no longer linked to anyone. A teacher with sessions cannot be deleted (suspend instead). Main admin only, typed confirmation | ACCEPTED | |
| D-024 | "Remember me" is optional (checkbox, 30 days), stored as rotating tokens in the database, ended by password change, reset, suspension or deletion. A remembered student device still follows the one-active-device rule | ACCEPTED (owner: mandatory feature) | |
| D-025 | Email notifications use any SMTP service via environment variables; off until configured. Passwords are never emailed. Browser/phone push is deferred until the site is online (HTTPS) | ACCEPTED | S-14 |
| D-026 | Backup is a ZIP of CSV files (includes password hashes and the identity mapping, so main admin only). Restore works only on a fresh database and replaces all accounts | ACCEPTED | PostgreSQL path untested |
| D-027 | Written answers and word themes stay hidden until at least 5 students responded (setting classvoice.min-responses) | ACCEPTED (owner agreed 5) | Numbers still count every response |
| D-028 | Promotion: per department, each active student moves to the same-named section in the chosen next semester; no matching section means the student stays and is listed; before the promotion date only with "run early" (logged). Final semester: graduate (deactivate, history kept) | ACCEPTED | |
DOC

cat >> REQUIREMENTS.md <<'DOC'
| ADM-003 | Main and limited admin accounts, created by the main admin | 4 | CORE | 7 | IMPLEMENTED — NOT VERIFIED (S-11) |
| STM-003 | Delete student/teacher (main admin), edit teacher, fixed contact details | 7, 9 | CORE | 3-4 | IMPLEMENTED — NOT VERIFIED (S-11) |
| SAU-004 | Remember-me sign-in on a trusted device | 8 | CORE | 3 | IMPLEMENTED — NOT VERIFIED (S-11) |
| CAL-002 | Semester promotion and graduation batches | 6, 7 | CORE | 3 | IMPLEMENTED — NOT VERIFIED (S-11) |
| NTF-003 | Email notifications (optional), closing-soon reminder | 16 | CORE | 6 | IMPLEMENTED — NOT VERIFIED (S-11); push DEFERRED to S-14 |
| BKP-002 | Backup download and restore into a fresh database | 24 | CORE | 7 | IMPLEMENTED — NOT VERIFIED (S-11) |
| FCI-003 | Minimum five responses before written answers show | 14 | CORE | 5 | IMPLEMENTED — NOT VERIFIED (S-11) |
| FSC-003 | Edit a session before it opens, admin extension of closing time | 11, 15 | CORE | 5 | IMPLEMENTED — NOT VERIFIED (S-11) |
| ACA-003 | Quick start for a new college, subjects CSV import, getting-started checklist | 5 | CORE | 2 | IMPLEMENTED — NOT VERIFIED (S-11) |
DOC

cat >> KNOWN_ISSUES.md <<'DOC'
23. Email has not been tried against a real mail server; free providers have daily limits (check them before relying on email for a whole college).
24. Backup contains password hashes and the identity mapping. Anyone holding the file can see them; keep it private. Restore replaces every account and signs you out.
25. Restore and the new SQL have run on the local test database only, not on PostgreSQL yet.
26. A remembered device is trusted for 30 days; an admin ending it means changing, resetting or suspending the account.
27. Limited-admin rules are enforced on the server; the dashboard simply hides what a limited admin cannot use.
28. Phone/browser push notifications do not exist yet (S-14, after deployment).
DOC

cat >> SECURITY.md <<'DOC'

## Added in S-11
Main and limited admins (extra authority MAIN_ADMIN), delete with typed confirmation and no orphan identity links, rotating remember-me tokens
ended by any password or status change, backup only for the main admin, written answers hidden below five responses, emails never carry passwords.
DOC

cat >> SETUP.md <<'DOC'

## Demo data for local testing (S-11)
Sign in as the main admin and open "Demo data (local only)" on the dashboard. It creates a ready college with a demo teacher, two demo students and an open session.
It exists only in development mode and never online.
DOC

cat >> DEPLOY.md <<'DOC'

## Email (optional, S-11)
Email stays off until you set these environment variables on the host. Free email services have daily limits and change their terms: check the provider's current limits first.
| Variable | Meaning |
|---|---|
| `SPRING_MAIL_HOST`, `SPRING_MAIL_PORT` | your provider's SMTP server (port 587 is common) |
| `SPRING_MAIL_USERNAME`, `SPRING_MAIL_PASSWORD` | SMTP login (a provider "app password", never your normal password) |
| `SPRING_MAIL_PROPERTIES_MAIL_SMTP_AUTH` | `true` |
| `SPRING_MAIL_PROPERTIES_MAIL_SMTP_STARTTLS_ENABLE` | `true` |
| `CLASSVOICE_MAIL_FROM` | the sender address shown to students |
Students only get email if the admin has entered their address. Passwords are never sent by email.

## Backup before you go live
Use Admin > Backup and restore > Download backup ZIP regularly and keep the file private. To restore, deploy a fresh copy, create the first admin at /setup, then use Restore.
DOC

cat > CURRENT_STATUS.md <<'DOC'
# Current status — 2026-11-26

Session S-11 (backend complete). Automated checks: pending owner run. Earlier sessions: S-01 to S-10 verified (173 of 173 tests, owner-run 2026-11-25).
Written in S-11: main/limited admins, teacher edit, delete, remember me, promotion batches, email (optional), backup and restore,
minimum five responses, session edit/extend/reminder, quick start, subjects import, checklist, demo data.
NOT TESTED: PostgreSQL, real mail server, phone QR scan, free-host deployment.
Next: owner runs ./menu.sh option 2, pastes the result, agent repairs; then manual walkthrough; S-12 deployment; S-13 design; S-14 push notifications.
DOC

cat >> AI_AGENT_LOG.md <<'DOC'
- 2026-11-26 S-11: owner approved the backend completion proposal. Built admin levels, deletes, remember me, promotion, email, backup/restore, response minimum, session edit/extend/reminder, quick start, subjects import, checklist, demo data. About 85 new tests. Not built by agent (no Maven Central).
DOC
echo "Docs updated."
