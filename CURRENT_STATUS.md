# Current status — 2026-12-08

S-01 to S-12 built; deployed on Render + Neon. S-13 design and Appearance (colours, fonts, text size, custom colours) built and live up to S-13C.
S-13D (instant delete, whole-class delete, shared or individual temporary passwords for students and teachers): IMPLEMENTED — NOT VERIFIED until the owner runs ./scripts/check.sh.
Next: owner applies the S-13D patch, runs check.sh, commits, merges into feature/s12-deploy and pushes; set CLASSVOICE_BCRYPT_STRENGTH=10 in Render first; then delete the wrongly imported students, export/fix/re-import.
Not proven: backup/restore on the online database, real email, S-11 manual walkthrough, load of 50 students on the free instance (estimated only). Not built: teacher CSV import, student self-edit, S-14 push.
