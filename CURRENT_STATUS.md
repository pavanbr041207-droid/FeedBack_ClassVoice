# Current status — 2026-12-04

Session S-12 (online deployment). S-01 to S-11: tests pass (owner-run, S-11 on 2026-12-01).
Written in S-12: database sessions (V9), temporary passwords and unconfirmed answers kept out of the database, pool settings for Neon,
Dockerfile and render.yaml tweaks, new DEPLOY.md. Checked by agent on real PostgreSQL 16.15 (migrations V1-V9 and main flows).
NOT TESTED: the new JUnit tests (owner to run ./scripts/check.sh), spring-session-jdbc itself, Docker build, Neon, Render, phone QR scan.
Next: owner runs check.sh, then follows DEPLOY.md steps 1 to 6 (GitHub, Neon, Render, setup, phone test). Then S-13 design, S-14 push notifications.
