#!/usr/bin/env bash
# Records the S-12 work in the project documents. Safe to run twice (it checks a marker). Run AFTER update-docs-s11.sh.
set -eu
cd "$(dirname "$0")/.."
MARK="s12-recorded"
if grep -q "$MARK" CHANGELOG.md 2>/dev/null; then echo "Docs already updated."; exit 0; fi

cat >> CHANGELOG.md <<'DOC'

## S-12 Online deployment prep (2026-12-04) — IMPLEMENTED — NOT VERIFIED <!-- s12-recorded -->
Added: sign-in sessions stored in the database (spring-session-jdbc, Flyway V9), temporary passwords and half-filled answers kept
out of the database (in-memory flash manager and transient store), logout also removes the SESSION cookie, Neon-friendly connection
pool settings, Dockerfile out-of-memory exit flag, Render region in render.yaml, rewritten DEPLOY.md with limits re-checked on 2026-12-04.
Run on a real PostgreSQL 16 in the agent sandbox: migrations V1-V9, setup, logins, demo data, student submit, import, reset flow.
DOC

cat >> DECISIONS.md <<'DOC'
| D-029 | HTTP sessions are stored in the database (spring-session-jdbc, table from Flyway V9, `initialize-schema: never`). To keep one-time temporary passwords and unconfirmed feedback answers out of that table, flash messages use an in-memory manager (`MemoryFlashMapManager`) and student-import results and pending answers use `TransientStore` (30 minutes, per instance). A restart forgets those values only | ACCEPTED (owner approved S-12, 2026-12-04) | Single instance only. Confidentiality D-016 is kept: answers are never stored next to the student's username |
| D-030 | Hosting limits re-checked on 2026-12-04 from Render and Neon docs: Render free web service spins down after 15 minutes idle (about 1 minute to wake), 750 free hours per month, free Render Postgres expires after 30 days (not used); Neon free: 1 GB storage and 100 CU-hours per project, compute scales to zero after 5 minutes. Use Neon's direct (not pooler) host so Flyway can run | ACCEPTED | D-020 stays OPEN until first deploy |
DOC

cat >> REQUIREMENTS.md <<'DOC'
| DEP-003 | Sign-in survives a restart or free-host spin-down (database sessions) | 22, 24, owner | CORE | 7 | IMPLEMENTED — NOT VERIFIED (S-12): new tests not yet run by owner; not yet run on the host |
DOC

cat >> KNOWN_ISSUES.md <<'DOC'
16a. UPDATED 2026-12-04 (S-12): sign-in sessions are now stored in the database, so a restart no longer signs everyone out (NOT VERIFIED until JdbcSessionTest passes and a host restart is tried). A half-filled review step and student-import results are still forgotten on restart by design (D-029).
21a. UPDATED 2026-12-04: migrations V1-V9 and the main flows ran on PostgreSQL 16.15 in the agent sandbox (setup, logins, demo data, student submit, import, password reset). NOT tested: Neon itself, backup/restore on PostgreSQL, real mail, phone QR scan, Docker build, Render.
23. Spring Session writes to the database on requests, so Neon's compute stays awake while people use the site and for a few minutes after. Fine for a pilot (100 CU-hours per month on the free plan).
24. Flash messages, import results and pending answers live in memory of one instance: do not run two instances without changing this.
25. Client IP behind Render's proxy is still unverified (see issue 4); check the audit log after the first deploy.
DOC

cat >> SECURITY.md <<'DOC'

## Sessions in the database (S-12)
The sessions table holds the session id, the username and the serialized sign-in. It never holds temporary passwords or unconfirmed feedback answers (kept in memory only, D-029). Protect the database credentials as before.
DOC

cat >> TESTING.md <<'DOC'

S-12 (2026-12-04): new tests JdbcSessionTest (4), TransientStoreTest (4), FlashStorageTest (1): NOT RUN by owner yet. Agent checks done: javac of all main code against the S-11 dependency jars (OK); migration V9 on PostgreSQL 16.15 and on H2 (OK); S-11 build and S-12 code run on PostgreSQL 16.15 with real HTTP checks (S-11 build: 38 checks; S-12 code: 11 checks; setup, three roles, demo data, student submit, CSV import, password reset): all passed. NOT TESTED: spring-session-jdbc itself (library not available to the agent), Neon, Docker, Render, phone QR.
DOC

cat > CURRENT_STATUS.md <<'DOC'
# Current status — 2026-12-04

Session S-12 (online deployment). S-01 to S-11: tests pass (owner-run, S-11 on 2026-12-01).
Written in S-12: database sessions (V9), temporary passwords and unconfirmed answers kept out of the database, pool settings for Neon,
Dockerfile and render.yaml tweaks, new DEPLOY.md. Checked by agent on real PostgreSQL 16.15 (migrations V1-V9 and main flows).
NOT TESTED: the new JUnit tests (owner to run ./scripts/check.sh), spring-session-jdbc itself, Docker build, Neon, Render, phone QR scan.
Next: owner runs check.sh, then follows DEPLOY.md steps 1 to 6 (GitHub, Neon, Render, setup, phone test). Then S-13 design, S-14 push notifications.
DOC

cat >> AI_AGENT_LOG.md <<'DOC'
- 2026-12-04 S-12: owner approved the deployment proposal. Added database sessions, in-memory flash and transient store, V9, pool settings, docs. Ran the S-11 jar and the new code on PostgreSQL 16.15 in the agent sandbox. Did not run Maven or the new tests (Maven Central blocked); did not touch templates or static files.
DOC
echo "Docs updated."
