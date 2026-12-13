# Known issues / limits
1. S-01 build and tests were NOT executed by the agent (Maven Central unreachable from sandbox). Compile errors are possible. Owner runs `scripts/check.sh`; agent repairs from pasted output.
2. Dev/test use H2, production PostgreSQL (D-001). First PostgreSQL run is untested.
3. Login/setup lockout is in memory: resets on restart, per instance. Lockout by ip+username can be used to annoy one user from one IP only.
4. Client IP behind a hosting proxy is NOT verified (`forward-headers-strategy: native`). Lockout/audit IPs may show proxy IP.
5. Dockerfile untested. No Maven wrapper (needs `brew install maven`).
6. No password-strength list/breach check beyond min length 10. No password change/reset yet.
7. Spring Boot 3.5.0 pinned; check for newer patch/advisories.
8. Placeholder role pages only; no feature beyond auth exists.
9. `ddl-auto=none`: mapping mistakes surface in tests/runtime, not at startup.
10. Setup race: two simultaneous setup submissions could both pass the "no admin yet" check. Needs token holder + exact timing; low risk, not fixed.
1a. RESOLVED 2026-11-21: build and tests now executed locally by owner, 19/19 pass. Issues 2-10 still open.
16. HTTP sessions live in memory. On a free host every spin-down or restart signs everyone out and forgets a half-filled feedback form. Submitted feedback is safe.
17. The captcha is a simple sum: it stops casual repeats, not determined bots. Students must sign in anyway.
18. Small classes can reveal a person through their written style. No minimum-response rule exists yet (open decision).
19. Anyone with direct database access can read the identity mapping table by design (needed for the audited lookup). Protect database credentials.
20. Insights are simple rules and a short word list; they do not understand sarcasm or other languages.
21. Not verified on PostgreSQL, a real phone camera scanning the QR, or the free host. Image dimension checks use the JDK image reader.
22. Report access for a session is blocked until it ends, for admins too; there is no live view for admins.
1b. RESOLVED 2026-11-25: S-05..S-10 built and tested locally by owner, 173/173 pass.
23. Email has not been tried against a real mail server; free providers have daily limits (check them before relying on email for a whole college).
24. Backup contains password hashes and the identity mapping. Anyone holding the file can see them; keep it private. Restore replaces every account and signs you out.
25. Restore and the new SQL have run on the local test database only, not on PostgreSQL yet.
26. A remembered device is trusted for 30 days; an admin ending it means changing, resetting or suspending the account.
27. Limited-admin rules are enforced on the server; the dashboard simply hides what a limited admin cannot use.
28. Phone/browser push notifications do not exist yet (S-14, after deployment).
16a. UPDATED 2026-12-04 (S-12): sign-in sessions are now stored in the database, so a restart no longer signs everyone out (NOT VERIFIED until JdbcSessionTest passes and a host restart is tried). A half-filled review step and student-import results are still forgotten on restart by design (D-029).
21a. UPDATED 2026-12-04: migrations V1-V9 and the main flows ran on PostgreSQL 16.15 in the agent sandbox (setup, logins, demo data, student submit, import, password reset). NOT tested: Neon itself, backup/restore on PostgreSQL, real mail, phone QR scan, Docker build, Render.
23. Spring Session writes to the database on requests, so Neon's compute stays awake while people use the site and for a few minutes after. Fine for a pilot (100 CU-hours per month on the free plan).
24. Flash messages, import results and pending answers live in memory of one instance: do not run two instances without changing this.
25. Client IP behind Render's proxy is still unverified (see issue 4); check the audit log after the first deploy.
26. Appearance settings (S-13B) are not included in the backup ZIP and are not touched by a restore. If the database is rebuilt, the look returns to the defaults until the admin chooses again.
27. The admin/appearance page and the meta tag are front-end work: until that template is delivered, GET /admin/appearance has no page to show (the backend and tests are ready).
16b. VERIFIED 2026-12-05: a redeploy on Render did not sign the owner out (database sessions work online). Cold start after 15 idle minutes takes 3 to 4 minutes.
28. Custom colours (S-13C) are not in the backup ZIP and are not touched by a restore (same as issue 26).
29. The server accepts font 1 to 24 and text size 90 to 180. A value the front end has no CSS for shows the base look; the Appearance page only offers what the front end built.
30. A shared temporary password lets anyone who knows it and a classmate's USN sign in as that classmate until that classmate changes it (they could lock them out or submit their feedback). Use it only for a group you trust; for the real rollout use different passwords.
31. Bulk delete cannot be undone. The 5-second Undo exists only for the single-row Delete. Export CSV first when in doubt.
32. On the free Render instance password hashing at strength 12 is slow (about 2.5 s each, estimated). Set CLASSVOICE_BCRYPT_STRENGTH=10 in Render before a big import or a class sign-in session. Existing passwords keep working.
33. Not built: teacher CSV import, student self-editing of their own data, accepting a universal password next to an individual one.

34. Demo rate limits are counted in memory per instance and per client address as seen by Tomcat behind Render's proxy. A restart resets them. The session and response caps and the 7-day clean-up still bound the damage.
35. A demo visitor can answer the same demo session again from another browser or after clearing cookies. This is allowed on purpose (it is a demo).
36. Anyone who has a demo report link can read that report until the data is deleted (at most 7 days). Demo data must never contain real names.
37. S-15 demo pages were built by the front end from a draft and adapted by the backend (docs/CONTRACT_S15.md). Nothing has been rendered in a browser or on a phone yet.
38. Demo teacher code has about 50 bits (32 characters, length 10). Rate limits make guessing impractical for a demo, but it is weaker than the 256-bit report token. Anyone who has the teacher code can read and end that demo session.
39. Demo sessions made before V13 (local test data only) have no teacher code and no closing time; delete them with "Delete all demo data".
