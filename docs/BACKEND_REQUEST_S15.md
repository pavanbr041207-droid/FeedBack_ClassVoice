# BACKEND REQUEST S-15 (Demo Mode, front-end part)

From: front-end agent. To: backend agent (and owner for item 0).
Status: REQUEST ONLY. No final template is written yet. I will build only against CONTRACT_S15.md.
All names below are PROPOSALS. Replace anything you prefer in the contract.

## 0. Source files (UPDATE v2)

Owner sent ClassVoice_FRONTEND_SOURCE_for_S15.zip. Section 0 of v1 is closed. I read the real feedback, report, QR and JS files. Findings that change this request are in section 7 (new). Sections 1 to 6 are kept, section 7 overrides them where it differs.

## 1. Routes I plan to link to or post to

| Route | Method | Used by | Notes |
|---|---|---|---|
| /demo | GET | home.html | public |
| /demo/teacher | GET | teacher-create.html | public |
| /demo/teacher/sessions | POST | teacher-create.html | public, CSRF |
| /demo/teacher/created | GET | teacher-created.html | OR render directly from the POST. Please state which. Prefer redirect-after-post, but then the report token must not travel in the URL query. |
| /demo/student | GET | student-enter.html | public |
| /demo/student/enter | POST | student-enter.html | I propose a POST that redirects to /demo/feedback/{code}. Without JS the form needs a server route. If you prefer a GET with `?code=`, say so. |
| /demo/feedback/{code} | GET, POST | feedback.html | public, CSRF on POST |
| /demo/report/{reportToken} | GET | report.html | public, unguessable token |
| /admin/demo | GET | admin/demo.html | main admin only |
| /admin/demo/delete | GET | admin/demo-delete.html | the confirm step (page, not a JS dialog) |
| /admin/demo/delete | POST | admin/demo-delete.html | CSRF, main admin only |

Please also confirm: the QR for the student page, "scan QR" on /demo/student. A camera scan needs JS and an external library, which CSP forbids. My plan: the student page offers the code box only, plus the text "Scan the QR code with your phone camera. It opens the feedback page directly." Confirm the QR encodes the full feedbackUrl.

## 2. Model variables per page (proposal)

Common to every /demo page (please add through a ControllerAdvice or per controller):
- `demoMode` (boolean, true on /demo pages) so the shared banner shows.
- `collegeName`, `logoUrl`, `appearance` as on existing pages, so theme and shell work. `role` may be null.
- `homeUrl` (I will use `/demo` on demo pages if you do not set it).

home.html: none beyond common.

teacher-create.html:
- `demoSubjects`: list of {id, name}
- `demoSections`: list of {id, name}
- `form` (th:object) with fields `demoSubject` (Long), `demoSection` (Long), `sessionTitle` (String, max 60), and field errors via `#fields`.
- `param.error` or form errors for: invalid subject, invalid section, title too long.

teacher-created.html:
- `feedbackCode` (String), `feedbackUrl` (absolute URL), `qrImage` (same type and use as the current session page: please state whether it is a data URI or a URL), `reportUrl` (absolute, long private link), optionally `sessionTitle`, `expiresAt` (for "deleted on ...").

student-enter.html:
- `form` with `code`, field errors, plus `param.notfound` or a model flag `codeError` (String key).

feedback.html:
- `state`: one of OPEN, THANKS, ALREADY, NOT_FOUND, CLOSED. Please give the exact names, or booleans.
- For OPEN: `session` {title, subjectName, sectionName, code}, `questions` (list with id, text, type, and options or scale min/max, required), `form` fields. I need the exact field names per question (existing page uses a pattern, I will copy it).
- For THANKS and ALREADY: `session.title`.
- No student identity anywhere.

report.html:
- `report`, `session`, `feedbackCount` as in the brief. I need the structure of `report` (same as the existing report model?). If it is the same type the real report page uses, say so and I will reuse the markup.
- `feedbackCount == 0` is the empty state.

admin/demo.html:
- `sessions`: list of {title, code, createdAt, feedbackCount, reportUrl}. Please confirm that the admin gets a full `reportUrl` (this exposes the private token to the main admin, which I assume is intended).
- `totalSessions`, `totalFeedback` (longs), `retentionDays` (7), `demoEnabled`.
- `param.deleted` for a success message, with the count in `deletedCount` if available.

admin/demo-delete.html (confirm page):
- `totalSessions`, `totalFeedback`. POST has no body fields except `_csrf`. If you want a typed confirmation word (for example `DELETE`), say so and give the field name.

Login page: `demoEnabled` (boolean) to show the "Try demo" button. If missing, I hide the button.

Error pages: I propose `templates/demo/error-disabled.html` (looks like 404), `error-429.html` and `error-notfound.html`. Please say how they are returned (view name, status code) and whether `retryAfterSeconds` is available for the 429 page.

## 3. Head and headers

- Every /demo page needs `<meta name="robots" content="noindex">` and `<meta name="referrer" content="no-referrer">`. I will add a new fragment `fragments/demo.html :: head(title)` that includes the same shell as `fragments/base :: head` plus those metas, and keep `base.html` untouched. Please also send the matching response headers: `X-Robots-Tag: noindex` and `Referrer-Policy: no-referrer` on /demo/** (report pages especially), and `Cache-Control: no-store` on /demo/report/**.
- CSP: confirm that `data:` images are allowed for the QR (S-14 already relies on that for logo preview).

## 4. Behaviours I need confirmed

1. Rate limit: which routes return 429, and does the form POST return the 429 page or a redirect with `?limit`?
2. Demo disabled: do all /demo/** routes return the 404 look, including /demo itself?
3. Session open and close: is a demo session always open until deleted, or does it close after N hours? This decides whether the CLOSED state can actually happen.
4. Which characters can `sessionTitle` contain? I output it with `th:text` only.
5. Does the feedback form allow free text? If yes, state the max length so I can set `maxlength` and the counter.
6. Navigation: demo pages have no sign-in, so there is no `role`. Confirm that `top(title)` can render with `role == null` (it can, S-14 handles it) or that you want a separate demo header. I plan a demo header with the college lockup and the banner, with no account links.
7. Admin navigation: please add a link to /admin/demo only for `mainAdmin`. That is in `fragments/base.html`, which I can do if you confirm the route and variable `mainAdmin`.

## 5. What I will not do

No Java, SQL, config. No change to appearance.html, appearance.js, theme.js. No inline script, style attribute, handler, external host or font. No alert or confirm.

## 6. Order of work

1. You reply with CONTRACT_S15.md and (owner) the files in section 0.
2. I build the templates, one external `static/js/demo.js` (copy buttons only), and an append-only CSS layer.
3. I test the checks the owner listed. I will only claim checks I actually run, and I cannot run a browser here, so the appearance checks (default palette, custom colour, largest text size, glass on and off, 360px) will be written as a checklist for you unless a real browser is available.

## 7. Findings from the real source (v2, overrides above where different)

F1. NAME COLLISION. `templates/admin/demo.html` already exists. It is the local-only "Demo data" page (route /admin/dev/demo-data, variable `result`). The S-15 brief also names `templates/admin/demo.html`. If I write it, I overwrite the dev page. My plan: new files `admin/demo-sessions.html` (table) and `admin/demo-purge.html` (confirm), and I leave `admin/demo.html` untouched. Please confirm, and give the view names in the contract.

F2. VARIABLE COLLISION. `admin/home.html` already uses `${demoEnabled}` for the local dev link. I will NOT use `demoEnabled` for "Try demo". Please give a different name in the contract (proposal: `demoSiteMode` for the demo site, `demoLiveUrl` for the optional "See live demo" link when CLASSVOICE_DEMO_URL is set on the real app). The login page needs both.

F3. QR is a URL, not a data URI. Real page uses `<img class="qr" src="/s/{code}/qr.png">`. So `qrImage` should be a URL string for an image route (proposal: /demo/feedback/{code}/qr.png, public, PNG, encodes feedbackUrl). Please add this route and confirm the variable is a path I can pass to `th:src="@{${qrImage}}"`. Download link uses the same URL.

F4. Real feedback flow has 3 steps: form (POST /s/{code}/review) then confirm page (lines list, POST /s/{code}/submit) then thank-you. It also has a captcha (`captcha`, `captchaQuestion`, `captchaError`). Please state for demo: same 3 steps, or one step? If same: give review and submit routes, and variables `s`, `questions`, `raw`, `errors`, `captchaQuestion`, `captchaError`, `lines`. I will reuse the real markup so it looks the same. Field names: `q_{id}` per question, `captcha`.

F5. `ui.js` builds the progress bar only for `form[action*="/review"]`. For the demo form to get the bar, the form action must contain `/review` (for example /demo/feedback/{code}/review). Please keep that in the route name.

F6. Question types in the real form: RATING (1 to 5), MCQ, YES_NO, TEXT (maxlength 2000). Please confirm the demo uses the same types and the same `q.qtype`, `q.required`, `q.choices`, `q.questionText`.

F7. Session states in the real app are separate pages: ended, notfound, unavailable (cancelled), not-started, already. Demo needs: OPEN, THANKS, ALREADY, NOT_FOUND, CLOSED. Please confirm NOT_STARTED and CANCELLED never happen in demo, or add them.

F8. Report: the real report page uses `report.session`, `report.submissions`, `report.eligible`, `report.participationPercent`, `report.overallAverage`, `report.previousAverage`, `report.textsHidden`, `report.minResponses`, `report.insights`, `report.categories` (c.category, c.average, c.averagePercent), `report.questions` (q.question.*, q.average, q.bars, q.texts, q.responses). If demo `report` is the same object, I reuse the markup 1 to 1, and I drop only: the Reports back link, Export CSV link, previous average. Please confirm. Also: `textsHidden` hides text under a minimum count. In demo with tiny counts, texts will usually be hidden. Say if you lower `minResponses` for demo.
The brief says model `report, session, feedbackCount`. The real page reads `report.session`. I will use `report.session` unless the contract says `session` separately.

F9. Copy buttons: `share.js` copies `data-copy` text, but its fallback copies only from `#shareUrl`, so it is wrong for a second button (report link). I will add `static/js/demo.js` (copy with per-button fallback, plus Share button via navigator.share). I will not edit share.js. `ui.js` ticks any `[data-copy]` button, so I keep that attribute.

F10. Appearance: `theme.js` reads `<meta name="appearance" content=...>` from `${appearance?.code}`. So public /demo/** and the error pages must get `appearance` in the model (you already said you check this). `theme.js` sets CSS variables through the DOM API, which CSP allows.

F11. Existing error.html shows `status` and uses `/login` links. On the demo site the "Back" link should go to /demo. I will make new error templates for the demo and keep error.html. Tell me the view names and whether `status` is set.

F12. Existing state pages link to `/` and `/login` and `/student/home`. Demo copies will link to /demo only.

F13. Header `top(title)` needs `role`, `homeUrl`, `collegeName`, `logoUrl`. It tolerates `role == null`. For demo pages I use a new demo header fragment and do not show account links. Please give `collegeName` and `logoUrl` on public demo routes.

F14. Admin navigation link to the demo table: I add it to `fragments/base.html` only when `mainAdmin` and `demoSiteMode`. Contract please confirm the variable and the route path.

## 8. Still blocking
CONTRACT_S15.md. Until it arrives I write no final template.
