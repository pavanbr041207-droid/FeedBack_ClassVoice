# Current status — 2026-12-05

S-01 to S-11 built, tests pass (owner-run). S-12 deployed: the app is live on Render (free) with a Neon database since 2026-12-04.
Owner has NOT yet confirmed online: admin created and sign-in, phone QR scan, restart keeps sign-in, backup/restore on PostgreSQL.
S-13 (design) is in progress by the front-end agent (templates and static files only).
S-13B (appearance backend) written by the backend agent: IMPLEMENTED — NOT VERIFIED until the owner runs ./scripts/check.sh.
Next: owner applies the S-13B patch and runs check.sh; front end delivers admin/appearance.html; one deploy to Render and an online test.
