# Deploying ClassVoice online for free

Status: **NOT DEPLOYED.** Written from the providers' own documentation, re-checked on 2026-12-04. Free tiers change: check the pages named below when you sign up.

## What you get
- **Web app:** Render free web service running the Docker image (Java 21).
  Render docs: spins down after 15 minutes without traffic, about one minute to wake up; 750 free instance hours per month; local files are wiped on restart or redeploy; Render may restart a free service at any time; traffic to an external database counts as service-initiated traffic (tiny for this app).
- **Database:** free **Neon** Postgres. Neon docs: 1 GB storage and 100 CU-hours of compute per project per month, compute scales to zero after 5 idle minutes and wakes in a fraction of a second.
  Do **not** use Render's free Postgres: it expires 30 days after creation.
- **Sign-in:** sessions are stored in the database (S-12), so a restart or spin-down does **not** sign people out. A half-filled review step and student-import results are forgotten on restart by design.
- **Pages:** the first visit after idle is slow (the app starts). Open the link a couple of minutes before a demo.

## Steps (you do these; I never see passwords)
1. **Check locally.** Apply the S-12 patch, run `./scripts/check.sh`, paste me the result. Do not deploy before it passes.
2. **GitHub.** Make sure S-11 and S-12 are committed on your branch, then `./menu.sh` option 4 (push). Render needs a GitHub repository (private is fine).
3. **Neon database.**
   - Sign up at https://neon.com, create a project. Choose the region closest to Bengaluru (AWS Singapore).
   - Open **Connect**. Turn **Connection pooling OFF** so the host has no `-pooler` in it. Flyway needs the direct host.
   - Note host, database name, user, password. Build the URL: `jdbc:postgresql://<host>/<database>?sslmode=require` (leave out any `channel_binding` part).
4. **Render.** Sign up at https://render.com, connect GitHub. New > **Blueprint** > pick the repository (it reads `render.yaml`). Fill in:
   - `DB_URL`, `DB_USER`, `DB_PASSWORD` from step 3
   - `CLASSVOICE_PUBLIC_URL`: put any placeholder now. After the service is created, copy its real address (for example `https://classvoice.onrender.com`), edit this variable, and let it redeploy. Share links and QR codes use it.
   - `CLASSVOICE_SETUP_TOKEN` is generated for you. Read it in the Render dashboard under Environment.
   - Leave the mail variables empty unless you set up email.
5. **First run.** Watch the Render logs: you should see Flyway apply migrations up to version 9 and "Started ClassVoiceApplication". Open `https://<your-address>/healthz` (should say ok), then `/setup`, enter the token, create the real admin with a strong password you use nowhere else. After that `/setup` is gone for good.
6. **Check online (T5).**
   - Sign in as admin, set up the college (Quick start), approve or create a teacher, import or add students.
   - Teacher creates a session. Open its link on your phone with mobile data (not your Wi-Fi) and **scan the QR code from a laptop screen with the phone camera**.
   - Submit as a test student, then check the teacher report once the session ends.
   - Restart test: in Render choose **Manual Deploy > Restart**, then reload the site. You should still be signed in.
   - In the Neon SQL editor run `select count(*) from spring_session;` to see stored sessions.

## If something fails
| Symptom | Likely cause |
|---|---|
| Logs: Flyway or "prepared statement" or lock errors | You used the pooled Neon host. Use the direct host (no `-pooler`). |
| Logs: SSL error | Missing `?sslmode=require` in `DB_URL`. |
| Logs: "Killed" or out of memory | Free instance is small. Tell me; we lower memory use. |
| Login page loops or says signed out at once | `CLASSVOICE_PUBLIC_URL` or the cookie setting; send me the log lines. |
| QR opens a wrong address | `CLASSVOICE_PUBLIC_URL` not set to the real address. |
| Audit log shows an odd IP | Client IP behind the proxy is unverified (KNOWN_ISSUES 4, 25). |

## Before real students use it
- Run the whole flow once on the deployed site. Nothing in this guide has been run there yet.
- Back up: Admin > Backup and restore > Download backup ZIP regularly and keep it private. Backup and restore on PostgreSQL is not yet tested.
- Free tier is fine for a pilot. For all-day reliability the paid Render instance (no spin-down) is the next step.

## Environment variables
| Variable | Meaning |
|---|---|
| `SPRING_PROFILES_ACTIVE` | `prod` (set by the Dockerfile) |
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | Neon database (direct host) |
| `CLASSVOICE_SETUP_TOKEN` | one-time first-admin token |
| `CLASSVOICE_PUBLIC_URL` | public address for share links and QR codes |
| `CLASSVOICE_ZONE` | time zone for session times (default `Asia/Kolkata`) |
| `JAVA_OPTS` | memory flags (default `-Xmx256m -XX:+UseSerialGC -XX:+ExitOnOutOfMemoryError`) |
| `SPRING_MAIL_HOST`, `SPRING_MAIL_PORT` | your provider's SMTP server (port 587 is common) |
| `SPRING_MAIL_USERNAME`, `SPRING_MAIL_PASSWORD` | SMTP login (a provider "app password", never your normal password) |
| `SPRING_MAIL_PROPERTIES_MAIL_SMTP_AUTH` | `true` |
| `SPRING_MAIL_PROPERTIES_MAIL_SMTP_STARTTLS_ENABLE` | `true` |
| `CLASSVOICE_MAIL_FROM` | the sender address shown to students |
Students only get email if the admin has entered their address. Passwords are never sent by email.

## Faster sign-in on the free instance
Password hashing is the slowest thing on the free Render instance. For a class of about 50 students signing in and choosing passwords, set this in Render, Environment, before the session: `CLASSVOICE_BCRYPT_STRENGTH` = `10` (default is 12). Existing passwords keep working. Ask students to start in two or three groups, and open the site 10 minutes early so it is awake.
