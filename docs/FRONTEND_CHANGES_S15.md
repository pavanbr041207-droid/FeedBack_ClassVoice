# ClassVoice S-15 frontend patch (Demo Mode)

## Status: DRAFT, built on PROPOSED names. NOT TESTED.
- CONTRACT_S15.md had not arrived when this was built. Owner said to start. Every route, variable and field below is a PROPOSAL from BACKEND_REQUEST_S15.md. When the contract differs, only the names in the tables below need to change.
- Nothing was built, rendered or run. No Thymeleaf render, no browser, no phone.
- Checks I did run (static only): no `style=`, `<style>`, `th:style`, `on*=`, `javascript:`, alert/confirm, inline script or external host in the new/changed files; every POST form uses `th:action` (CSRF token is added by Spring Security as on existing pages); tags balance in every new/changed template; no hex or rgb colour in the new CSS layer; the CSS file is byte-identical up to its old end and only appended to.
- Visual checks NOT done: 360px phone, default palette, custom colour code, largest text size (180%), glass on and off. Checklist at the end.

## Files (under src/main/resources)
New templates: fragments/demo.html, demo/home.html, demo/teacher-create.html, demo/teacher-created.html, demo/student-enter.html, demo/feedback.html, demo/feedback-review.html, demo/report.html, demo/error-disabled.html, demo/error-429.html, demo/error-notfound.html, admin/demo-sessions.html, admin/demo-purge.html
Changed templates: login.html (Try demo, See live demo), fragments/base.html (admin nav link "Demo")
New JS: static/js/demo.js (copy and Share buttons). Existing JS untouched (theme.js, ui.js, shell.js, share.js, appearance.js).
CSS: static/css/classvoice.css, S-15 layer appended at the end.
NOT written: admin/demo.html. That file is the existing local "Demo data" page (/admin/dev/demo-data). The brief named the same path, so the new admin pages are admin/demo-sessions.html and admin/demo-purge.html. Backend must use these view names or tell me.

## Shared
- fragments/demo.html: `head(title)` = same shell as base head (theme.js, classvoice.css, ui.js, shell.js, appearance meta) plus `robots noindex, nofollow` and `referrer no-referrer`. `banner(size)` ('wide' or 'narrow') = thin demo bar. `top(title)` = demo header, no account links.
- Variables read on every demo page: `appearance` (.code), `collegeName`, `logoUrl`, optional `retentionDays` (falls back to 7).
- Appearance: only existing variables are used. theme.js applies the saved appearance, so the model must carry `appearance` on public /demo routes (backend said it checks this).
- Header and body tags: pages that use `fragments/demo` never show Sign out or notifications.

## Per page: routes, variables, form fields
| Page | Template | Reads | Form |
|---|---|---|---|
| GET /demo | demo/home | retentionDays (optional) | none. Links: /demo/teacher, /demo/student, /login |
| GET /demo/teacher | demo/teacher-create | `form` (object), `demoSubjects` [id, name], `demoSections` [id, name], field errors | POST /demo/teacher/sessions. Fields: `demoSubject`, `demoSection`, `sessionTitle` (maxlength 60, optional) |
| after create | demo/teacher-created | `feedbackCode`, `feedbackUrl`, `qrImage` (a URL or path to a PNG, used as `th:src="@{${qrImage}}"`), `reportUrl`, optional `sessionTitle`, optional `retentionDays` | none. Copy buttons use demo.js. Links: feedbackUrl, reportUrl (absolute) |
| GET /demo/student | demo/student-enter | optional `code`, optional `codeError` (String) | POST /demo/student/enter. Field: `code` (maxlength 20) |
| GET /demo/feedback/{code} | demo/feedback | `state` (OPEN, THANKS, ALREADY, NOT_FOUND, CLOSED; enum or String). OPEN: `s` (title, code, subject.name, section.name), `questions` (id, questionText, qtype, required, choices), optional `raw`, `errors`, `captchaQuestion`, `captchaError` | POST /demo/feedback/{code}/review. Fields: `q_{id}` per question, `captcha` (only if captchaQuestion is set) |
| review step | demo/feedback-review | `s` (title, code), `lines` (question, answer) | POST /demo/feedback/{code}/submit, no fields |
| GET /demo/report/{token} | demo/report | `feedbackCount`, `report` with: session.title, session.subject.name, session.section.name, overallAverage, textsHidden, minResponses, insights, categories (category, average, averagePercent), questions (question.questionText, question.category, question.qtype, responses, average, bars(label, percent, count), texts) | none |
| GET /admin/demo | admin/demo-sessions | `sessions` (title, code, createdAt, feedbackCount, reportUrl), `totalSessions`, `totalFeedback`, optional `retentionDays`, `deletedCount`, `param.deleted` | none. Link to /admin/demo/delete |
| GET /admin/demo/delete | admin/demo-purge | `totalSessions`, `totalFeedback` | POST /admin/demo/delete, no fields (a checkbox without a name blocks the button until ticked) |
| errors | demo/error-disabled (404 look, base head, no word "demo"), demo/error-429 (optional `retryAfterSeconds`), demo/error-notfound | collegeName, logoUrl, appearance | none |
| login | login.html | `demoSiteMode` (shows Try demo), `demoLiveUrl` (shows See live demo) | existing form unchanged |
| admin nav | fragments/base | `mainAdmin`, `demoSiteMode` (link to /admin/demo) | none |

## Things the backend must know
1. Feedback form action must contain `/review`, or ui.js shows no progress bar.
2. `@appTime.format(s.createdAt)` is used on the admin table, as on other admin pages. It must accept the type of `createdAt`.
3. The report reuses the real report markup. If the demo `report` object has other property names, the report page must be adjusted. I dropped: participation, eligible, previous average, back link to Reports, Export CSV.
4. The QR is not scanned in the browser (CSP and no libraries). The student page tells people to use the phone camera.
5. Errors: `/demo` disabled must render demo/error-disabled with status 404. The banner is shown on 429 and not-found only.
6. Response headers (X-Robots-Tag, Referrer-Policy, Cache-Control no-store on report) are backend work, as requested.

## Known weaknesses (honest)
- Pages with the split layout (errors) plus the banner can be a little taller than the screen, so a small scroll appears.
- `.code-big` shrinks with `clamp` and the text scale. A long code at 180% text on a phone may wrap onto two lines. Not verified.
- The demo header repeats the band from base but is a separate fragment. If base head changes, update fragments/demo.html too.
- `theme-color` meta keeps the same fixed value as base.html (not a page colour).

## Owner checklist (needs a browser; not done by me)
For each new page: /demo, /demo/teacher, created page, /demo/student, /demo/feedback/{code} in all 5 states + review, /demo/report/{token} with and without feedback, /admin/demo with and without rows, delete confirm, 429, not found, disabled, login.
1. Width 360px: no sideways scroll, buttons reachable, code box readable.
2. Appearance studio: default palette, one custom colour code, text size 180%, glass on, glass off. Banner and header must keep readable text.
3. Copy buttons: code, link, report link (HTTPS and plain), Share button visible only on phones.
4. Disable demo: every /demo URL shows the 404 page.
5. View source: robots and referrer meta present on each demo page.
6. Existing pages: login, admin nav, appearance studio still work.
