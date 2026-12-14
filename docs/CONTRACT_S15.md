# S-15 Demo Mode: contract between backend and front end (v3: timed sessions and teacher code)

v1 was written before the front-end draft arrived. v2 follows the front-end names (BACKEND_REQUEST_S15.md, FRONTEND_CHANGES_S15.md), so their templates work with the backend unchanged except for the small edits listed in section 6.

## 1. Rules for every demo page
- `fragments/demo :: head/banner/top` (front-end). The model of every page has `appearance`, `collegeName`, `logoUrl`, `retentionDays` (int), `demoSiteMode` (boolean) and `demoLiveUrl` (string or null).
- The server sends `X-Robots-Tag: noindex, nofollow` and `Referrer-Policy: no-referrer` on every /demo response, and `Cache-Control: no-store` on the report and the "session created" page.
- Public /demo pages create no HTTP session. CSRF uses its own cookie; `th:action` forms get the hidden `_csrf` field as usual.
- Tests check status codes, view names, model attributes and the database, not wording. What must stay: form field names, form actions and methods, the hidden honeypot field `website`, and the `/review` part of the feedback form action (ui.js progress bar).

## 2. Pages
| Route | Method | View | Model |
|---|---|---|---|
| `/demo` | GET | `demo/home` | global values |
| `/demo/teacher` | GET | `demo/teacher-create` | `form` (fields `demoSubject`, `demoSection`, `sessionTitle`), `demoSubjects`, `demoSections` (each: `id`, `name`; ids are short text such as `ds`) |
| `/demo/teacher/sessions` | POST | redirect, or `demo/teacher-create` with field errors on `demoSubject`, `demoSection`, `sessionTitle` and global errors (demo full) | fields `demoSubject`, `demoSection`, `sessionTitle` (max 60, optional), `website` (honeypot) |
| `/demo/teacher/created/{reportToken}` | GET | `demo/teacher-created` | `s`, `sessionTitle`, `feedbackCode`, `feedbackUrl` (full), `feedbackPath`, `qrImage` (`/demo/feedback/CODE/qr.png`, a PNG), `reportUrl` (full), `reportPath` |
| `/demo/student` | GET | `demo/student-enter` | `code`, `codeError` (null at first). `?code=` is also accepted |
| `/demo/student/enter` | POST | redirect to `/demo/feedback/CODE`, or `demo/student-enter` with `codeError` | field `code` |
| `/demo/feedback/{code}` | GET | `demo/feedback` | `state` (OPEN, THANKS, ALREADY, NOT_FOUND (HTTP 404), CLOSED), `s` (not for NOT_FOUND), for OPEN also `questions` (`id`, `category`, `questionText`, `required`, `qtype` (RATING, MCQ, YES_NO, TEXT), `choices`), `raw` (map id to typed text), `errors` (map id to message) |
| `/demo/feedback/{code}/review` | POST | `demo/feedback` (OPEN, with `errors`), `demo/feedback-review`, or a state page | fields `q_<id>`, `website`. Review page model: `s`, `lines` (`question`, `answer`, `field`, `value`; `field` is null for unanswered questions) |
| `/demo/feedback/{code}/submit` | POST | redirect to thanks, `demo/feedback` (OPEN with errors, ALREADY, CLOSED = session full) | fields `q_<id>`: the review page sends them again as hidden inputs (the demo has no server-side session) |
| `/demo/feedback/{code}/thanks` | GET | `demo/feedback` with `state` THANKS | `s` |
| `/demo/feedback/{code}/qr.png` | GET | PNG | none |
| `/demo/report/{reportToken}` | GET | `demo/report` | `s`, `report`, `feedbackCount`, `feedbackUrl`, `feedbackPath`, `qrImage`. `report`: `session` (`title`, `code`, `subjectName`, `sectionName`, and `subject.name`, `section.name`), `eligible` (30), `submissions`, `participationPercent`, `overallAverage`, `insights`, `categories`, `questions` (`question`, `responses`, `average`, `averagePercent`, `bars` (`label`, `count`, `percent`), `texts`), `textsHidden`, `minResponses` |
| unknown report or created token | GET | `demo/error-notfound`, HTTP 404 | none |
| rate limit hit | any | `demo/error-429`, HTTP 429, header `Retry-After: 60` | `retryAfterSeconds` (60) |
| demo switched off (real site) | any /demo and /admin/demo address | `demo/error-disabled`, HTTP 404 | none |
| `/admin/demo` | GET | `admin/demo-sessions` (main admin only) | `sessions` (`title`, `code`, `createdAt`, `feedbackCount`, `reportUrl` full), `totalSessions`, `totalFeedback`, `maxSessions`, `maxFeedbackPerSession`, `retentionDays`, `deletedCount` (from `?deleted=N`) |
| `/admin/demo/delete` | GET | `admin/demo-purge` | `totalSessions`, `totalFeedback` |
| `/admin/demo/delete` | POST | redirect to `/admin/demo?deleted=N` | none (CSRF only) |

Sign-in page and admin navigation: `demoSiteMode` (demo site) and `demoLiveUrl` (real site, from `CLASSVOICE_DEMO_URL`; null when not set). `demoEnabled` is the old local test helper and is not used.

## 3. Answers to the front-end questions
1. Created page: redirect after POST to `/demo/teacher/created/{reportToken}` (the token is a path segment, not a query).
2. QR: a PNG at `/demo/feedback/{code}/qr.png`; it encodes the full `feedbackUrl`. `qrImage` is that path.
3. Feedback: same 2 steps as the real app (form, review, submit). No captcha (hidden honeypot field, rate limits and caps instead): `captchaQuestion` is never set.
4. Question types and field names are the same as the real form: `q_<id>`; RATING 1 to 5, MCQ, YES_NO, TEXT. Written answers: up to 500 characters (the template says 500).
5. A demo session never closes by time. CLOSED means "this session reached its response limit (50)". NOT_STARTED and CANCELLED do not exist.
6. Report: its own object with the same property names as the real one. `previousAverage` does not exist. Written answers show from 1 response in the demo (`minResponses` = 1).
7. Session title: any text up to 60 characters; control characters are removed; shown with `th:text` only.
8. 429 is returned by any /demo address for one visitor address: 120 requests per minute, 20 POSTs per minute, 5 new sessions per hour. The visitor sees `demo/error-429`.
9. CSP allows `data:` images; the QR is a normal image URL.
10. `top(title)` is not used on demo pages; the demo header is front-end's.
11. Admin link: `fragments/base` shows "Demo" only when `mainAdmin` and `demoSiteMode`.

## 4. Limits (settings)
7 days retention, 200 sessions, 50 responses per session, per-visitor limits above. All set in application.yml or the environment (see DEPLOY_DEMO.md).

## 5. Changes made by the backend to the front-end files
The backend agent edited the front-end templates in three places, because the demo has no server-side session and the form needs bot protection:
- `demo/teacher-create.html` and `demo/feedback.html`: a hidden honeypot field `website`.
- `demo/feedback.html`: written-answer limit `maxlength` 2000 changed to 500.
- `demo/feedback-review.html`: hidden inputs that send the answers back on submit.
Keep these in later front-end versions.

## 6. Not done / open
- Nothing in these pages was rendered or run by the backend agent (no Maven, no browser).

## 7. S-15b additions (v3): timed sessions, teacher code, Reports page
Owner request after the local click-through: a session closes by time, the teacher can end it, and the teacher opens the report with a separate teacher code on a Reports page. The long report link is no longer shown to the teacher (the report address still exists; it is reached through the teacher code, or from the created page by code only).

Codes: **student code** 7 characters (opens the feedback form only), **teacher code** 10 characters (opens the report). Typed with spaces, hyphens or small letters is fine. Shown as `ABCDE-FGHJK`.

| Route | Method | View | Model / fields |
|---|---|---|---|
| `/demo/teacher` (changed) | GET | `demo/teacher-create` | adds `demoDurations` (`id` = minutes as text: 10, 30, 60, 1440; `name`). Form gets field `sessionDuration` (default 10) with a field error when invalid |
| `/demo/teacher/created/{token}` (changed) | GET | `demo/teacher-created` | adds `teacherCode` (10 characters), `teacherCodeDisplay` (`ABCDE-FGHJK`), `closesAt`, `sessionOpen`, `keptUntil`. `reportUrl` and `reportPath` still exist but the page no longer shows the long link |
| `/demo/teacher/reports` | GET | `demo/teacher-reports` | `teacherCode` (empty), `teacherCodeError` (null), `openSession` (false) |
| `/demo/teacher/reports` | POST | closed session: redirect to the report. Open session: `demo/teacher-reports` with `openSession` true. Wrong code: same view with `teacherCodeError` | field `teacherCode`. When open: `s`, `closesAt`, `responseCount`, `teacherCode` |
| `/demo/teacher/reports/end` | POST | redirect to the report (or the Reports view with `teacherCodeError`) | field `teacherCode` |
| `/demo/report/{token}` (changed) | GET | `demo/report` | adds `sessionOpen` (boolean), `closesAt` (may be null for old rows), `keptUntil` |
| `/demo/report/{token}/end` | POST | redirect to the report | none (CSRF only). "End session now" button, shown while open |
| `/demo/feedback/{code}` (changed) | GET, review, submit | `demo/feedback` with `state` CLOSED after the closing time or when the session is full | `s` |

Behaviour: a session stays open for the chosen time (10 minutes by default, 30 minutes, 1 hour, 24 hours). After that, or after "End session", feedback pages show CLOSED. The report stays readable until the 7-day clean-up. Sessions made before V13 have no closing time and stay open until cleaned up.
Templates the backend changed in this step (plain markup; the front end may restyle, keeping names and fields): `demo/teacher-create`, `demo/teacher-created`, `demo/teacher-reports` (new), `demo/report`.

## 8. Answers to BACKEND_REQUEST_S15b (backend agent, 2026-12-13)
1. `s` on /demo/teacher/reports (when `openSession` is true) is the demo session: `s.subject.name`, `s.section.name`, `s.title`, `s.reportToken`, `s.code` all exist.
2. `keptUntil` is never null: it is the creation time plus the retention days, and the creation time is a required column (also for sessions made before V13).
3. `sessionOpen` is in the created-page model (and the report model). `closesAt` can be null only for sessions made before V13: both pages already guard it.
4. The server removes spaces and hyphens and changes small letters to capitals before it looks the teacher code up.
5. The three edits of section 5 are kept (feedback.html and feedback-review.html were not changed by the front end).

## 9. S-15c: share details on the report page (backend agent wrote both parts, 2026-12-14)
While a demo session is open, `demo/report` shows the student code, the student link (copy and Share buttons) and the QR code, so the teacher can show them again at any time. After the session is closed they are not shown. No new routes or model names: the page uses `report.session.code`, `feedbackUrl`, `qrImage` and `sessionOpen`. The page loads `/js/demo.js` for the copy and Share buttons. Keep this when restyling.
