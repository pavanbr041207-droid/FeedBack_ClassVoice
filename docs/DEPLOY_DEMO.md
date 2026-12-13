# Deploying the public demo site (S-15, option B)

Same code and same GitHub repository, deployed a second time with its own database. The real college site is **not** changed and gets no demo pages.
Status: **NOT DEPLOYED.** Written from the S-12 deploy guide (`DEPLOY.md`). Hosting limits change: check Render and Neon pages when you sign up.

## What you get
| | Real site | Demo site |
|---|---|---|
| Render service | existing `classvoice` | **new** web service, e.g. `classvoice-demo` |
| Database | existing Neon project | **new** Neon project (separate password, separate data) |
| `CLASSVOICE_DEMO_SITE_ENABLED` | not set (off) | `true` |
| Link on GitHub | never | `https://<demo-address>/demo` |
| Admin sign-in | your real admin | a **different** admin you create on the demo site |

Teacher codes and student codes are different. The two sites are not connected. Nothing from the demo can reach real data.

## Render free hours are shared
Render gives 750 free instance hours per month for the whole workspace. A service that is awake all month uses about 720. Two free services kept awake would run out and Render would suspend **both**. Choose one:
1. **Demo on Starter (about $7/month), real site on free.** Recruiters always get a fast demo. Wake the real site before a class (open `/healthz` a few minutes early). Recommended.
2. Both free, keep only the demo awake with a ping: the real site then has only about 30 free hours. Risky.
3. Both free, no ping: a recruiter may wait 3 to 4 minutes on a cold start.

## Steps (you do these; I never see passwords)
1. **Apply the S-15 patch**, run `./scripts/check.sh`, paste me the last 30 lines. Do not deploy before it passes.
2. **Commit on a branch**: `git switch -c feature/s15-demo && git add -A && git commit -m "S-15 demo mode" && git push -u origin feature/s15-demo`.
3. **New Neon project** (a separate project, not a new database in the old one): same region as before, **Connection pooling OFF** (host without `-pooler`). Build the URL as in DEPLOY.md step 3.
4. **New Render web service**: Render dashboard > New > **Web Service** > same GitHub repository > branch `feature/s15-demo` > Runtime **Docker** > region Singapore > plan as chosen above. Health check path `/healthz`. (Do not use the Blueprint for this one: it would touch the real service.)
5. **Environment variables of the demo service**:
   | Variable | Value |
   |---|---|
   | `DB_URL`, `DB_USER`, `DB_PASSWORD` | the **new** Neon project |
   | `CLASSVOICE_DEMO_SITE_ENABLED` | `true` |
   | `CLASSVOICE_SETUP_TOKEN` | a long random value you make up |
   | `CLASSVOICE_PUBLIC_URL` | the demo address, e.g. `https://classvoice-demo.onrender.com` (QR codes and links use it; set it after the first deploy gives you the address, then let it redeploy) |
   | `CLASSVOICE_BCRYPT_STRENGTH` | `10` |
   | `COOKIE_SECURE` | not needed (production profile already sets secure cookies) |
   Optional: `CLASSVOICE_DEMO_RETENTION_DAYS` (7), `CLASSVOICE_DEMO_MAX_SESSIONS` (200), `CLASSVOICE_DEMO_MAX_FEEDBACK` (50 per session), `SPRING_DATASOURCE_HIKARI_MAXIMUM_POOL_SIZE` (3 by default; 5 is fine on Starter).
6. **First run**: watch the logs for Flyway applying migrations up to **version 12** and "Started ClassVoiceApplication". Open `/healthz`, then `/setup`, enter the token, create the demo admin (a password you use nowhere else).
7. **Check online**:
   - `https://<demo>/demo` opens without signing in. The page shows the demo notice.
   - Create a demo session as a teacher; open the feedback link on your phone with mobile data; scan the QR from the laptop screen; submit; reload the report.
   - Sign in as the demo admin: `/admin/demo` lists the session and the response; Appearance colour changes show on `/demo` too.
   - On the **real** site `/demo` must answer "not found".
8. **Real site link (optional)**: set `CLASSVOICE_DEMO_URL=https://<demo-address>/demo` on the real service. The sign-in page then shows a "See live demo" link. Leave it empty to hide it.
9. **GitHub**: put only the demo address in your profile or README. Never the real site.

## How a teacher uses the demo
1. Try as Teacher > pick subject, section and how long it stays open (10 minutes by default) > Create session.
2. The page shows the **student code** (and QR and link) for the class, and the **teacher code** to keep.
3. Later: Try as Teacher > **Reports** > type the teacher code. An open session can be ended there; the report opens.

## Limits and clean-up
- Demo data older than 7 days is deleted every 6 hours. The demo admin can delete everything at once (Demo > Delete all demo data).
- 200 demo sessions, 50 responses per session, 5 new sessions per hour per visitor address, 20 form posts and 120 requests per minute per address. Over the limit: HTTP 429.
- Demo data lives in three separate tables (`demo_sessions`, `demo_submissions`, `demo_answers`). Submissions store no name, no address and no time of day beyond the submit moment.

## If something fails
| Symptom | Likely cause |
|---|---|
| `/demo` says not found on the demo site | `CLASSVOICE_DEMO_SITE_ENABLED` is not exactly `true` |
| QR code opens the wrong address | `CLASSVOICE_PUBLIC_URL` not set to the demo address |
| 403 when creating a session | cookies blocked in the browser (the CSRF cookie) |
| 429 for you | you hit the per-address limits; wait a minute (or an hour for new sessions) |
| Flyway errors | pooled Neon host; use the direct host |
