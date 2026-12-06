#!/usr/bin/env bash
# Records S-13C (custom colours backend, more fonts, larger text) in the project documents. Safe to run twice.
set -eu
cd "$(dirname "$0")/.."
MARK="s13c-recorded"
if grep -q "$MARK" CHANGELOG.md 2>/dev/null; then echo "Docs already updated."; exit 0; fi

cat >> CHANGELOG.md <<'DOC'

## S-13C Custom colours, more fonts, larger text (2026-12-06) — IMPLEMENTED — NOT VERIFIED <!-- s13c-recorded -->
Migration V11: table custom_palettes (20 slots, seeded empty), palette range widened to 1-40 (21-40 = custom slot), font range 1-24,
text size 90-180. Appearance code is now always 15 segments. New endpoints POST /admin/appearance/custom and /custom/delete
(main admin only), model attribute customPalettes on the Appearance page, readability rules (WCAG contrast, tolerance 0.05),
audit CUSTOM_PALETTE_SAVED and CUSTOM_PALETTE_DELETED. Run on PostgreSQL 16 with the front-end D3 and D4 pages: 37 HTTP checks passed.
DOC

cat >> DECISIONS.md <<'DOC'
| D-032 | Custom colour templates: 20 slots, main admin only, checked on the server (hex format, name list, WCAG contrast with 0.05 tolerance) and by database rules. Palette 21 to 40 means custom slot (palette minus 20); an emptied slot falls back to palette 1 and keeps the other settings. The Appearance code string always has 15 segments. Font range is 1 to 24 and text size 90 to 180 (steps of 5); the front end decides which of these it offers. Custom colours are not part of the backup ZIP | ACCEPTED (owner approved S-13C, 2026-12-06) | A restore leaves custom colours unchanged |
DOC

cat >> KNOWN_ISSUES.md <<'DOC'
28. Custom colours (S-13C) are not in the backup ZIP and are not touched by a restore (same as issue 26).
29. The server accepts font 1 to 24 and text size 90 to 180. A value the front end has no CSS for shows the base look; the Appearance page only offers what the front end built.
DOC

cat >> TESTING.md <<'DOC'

S-13C (2026-12-06): new CustomPaletteTest and an updated AppearanceTest (15-segment codes, wider ranges): NOT RUN by owner yet. Agent checks: javac (OK); migrations V10 and V11 on PostgreSQL 16.15 and on H2 (OK); 37 HTTP checks on a running app with the front-end D3 and D4 pages (save, 22 bad inputs, missing fields, CSRF, empty slot, palette 0/41, font and text limits, delete resets palette, private window sees the change, teacher/student 403, DB locks): all passed. NOT TESTED: Maven tests, sub-admin refusal (unit test only), how the page looks, Neon.
DOC

cat > CURRENT_STATUS.md <<'DOC'
# Current status — 2026-12-06

S-01 to S-12 built; deployed on Render + Neon. Online (owner-run): setup, sessions, phone QR, redeploys, sign-in survives a redeploy, Appearance page (S-13 D3) works.
S-13C (custom colours, more fonts, larger text): IMPLEMENTED — NOT VERIFIED until the owner runs ./scripts/check.sh; front-end D4 patch goes with it.
Next: owner applies S-13C patch and D4, runs check.sh, commits, merges into feature/s12-deploy and pushes (final deploy before 10 December). Freeze 8 December.
Not proven: backup/restore on the online database, real email, S-11 manual walkthrough. S-14 push notifications not started.
DOC

cat >> AI_AGENT_LOG.md <<'DOC'
- 2026-12-06 S-13C: owner approved custom colours backend (front-end request #2) and asked for more fonts and larger text. Added V11, Contrast, CustomPalette, extended Appearance and AppearanceService, new custom endpoints, tests. Updated my own AppearanceTest for the 15-segment code. Did not touch templates, CSS or JavaScript. Maven and the tests not run by the agent.
DOC
echo "Docs updated."
