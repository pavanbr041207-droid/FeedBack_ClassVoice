# Security

Implemented in S-01 (unverified until tests run): BCrypt hashing (strength 12), CSRF on all POSTs, HttpOnly + SameSite=Lax session cookie (Secure in prod),
session fixation migration, logout invalidates session, login lockout (5 failures -> 15 min, per ip+username), CSP header (same-origin only),
server-side role matchers, generic login error (no user enumeration), audit log without usernames or passwords, one-time setup token compared in constant time.
Secrets: environment variables only. `.env` git-ignored. `scripts/check.sh` runs a basic secret scan (not a replacement for a real scanner).
Report vulnerabilities to the project owner. No hidden accounts exist.

## Added in S-05 to S-10
Temporary passwords are shown once and stored only as hashes; forced change at first sign-in; one active session per student (database token);
feedback answers store no identity; identity lookups need an admin, a written reason, and are logged; submission time kept only as a day;
uploads and CSV: size caps, content checks, formula-injection neutralised in CSV exports; reports closed until a session ends; session links never expose answers.

## Added in S-11
Main and limited admins (extra authority MAIN_ADMIN), delete with typed confirmation and no orphan identity links, rotating remember-me tokens
ended by any password or status change, backup only for the main admin, written answers hidden below five responses, emails never carry passwords.

## Sessions in the database (S-12)
The sessions table holds the session id, the username and the serialized sign-in. It never holds temporary passwords or unconfirmed feedback answers (kept in memory only, D-029). Protect the database credentials as before.

## Shared temporary passwords and bulk tools (S-13D)
Bulk delete and bulk reset are main-admin only, need a CSRF token, and are audited (STUDENTS_BULK_DELETED, TEACHERS_BULK_DELETED, PASSWORDS_BULK_RESET plus one entry per account). A shared temporary password is stored per account as an ordinary BCrypt hash like any other and is shown once, on the result page only. The one-time CSV lives in memory, never in the sessions table.

## Public demo site (S-15)
Only on a separate demo deployment (classvoice.demo-site.enabled=true), with its own database. /demo pages are open to everyone but: no HTTP session is created,
CSRF uses its own cookie, answers are stored without any identity, a demo report opens only with a 256-bit random token (the short feedback code cannot open it),
responses carry X-Robots-Tag noindex and Referrer-Policy no-referrer, one address is rate limited (429), the number of sessions and responses is capped, data older than 7 days is
deleted, and a hidden honeypot field catches simple bots. The "already answered" cookie is signed (HMAC) with a key that exists only in memory. With the switch off (real site) every /demo address is 404.
