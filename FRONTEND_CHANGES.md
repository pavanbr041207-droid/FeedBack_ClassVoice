# FRONTEND_CHANGES.md
Owned by the S-13 design agent. Append only. Backend, tests and status docs are never touched here.

## Delivery 1 — 2026-12-04
Baseline: the uploaded FeedBack_ClassVoice.zip working tree (S-11, uncommitted). Owner to confirm baseline tag.

Changed files
- src/main/resources/static/css/classvoice.css: full rewrite. Tokens, mobile-first layout, masthead header, buttons, forms, tiles, tables, motion, landscape and touch rules. Every existing class kept (checked: 0 classes lost).
- src/main/resources/templates/fragments/base.html: "Dashboard" button is now "Home" with house icon (same th:href ${homeUrl}); viewport-fit=cover and theme-color meta added; nav gets aria-label.
- src/main/resources/templates/login.html: class "auth" on main; one new confidentiality line.
- src/main/resources/templates/admin/home.html: one new intro line.
- src/main/resources/templates/teacher/home.html: one new intro line.
- src/main/resources/templates/student/home.html: one new intro line.

New files: none. Deleted files: none.
Backend files touched: none.

Tokens (changed from interim palette)
- accent text #8C5A3C -> #7A5A2B (6.26:1 on surface). Brass #B08D57 added for hairlines only (fails AA as text).
- danger #A23B2A -> #7A2E2E. New: --field-border #8F8676 (3.57:1), --primary-tint, --danger-tint, --brass-light.

Checks run
- th: expressions, name= attributes, _csrf count identical in all 5 edited templates. base.html shows one extra name= only because of <meta name="theme-color">, not a form field.
- All 5 templates balanced (no unclosed tags).
- 140 test-asserted strings: none lost. One gained ("feedback sessions" in the admin intro); no test asserts its absence.
- Screenshots at 390x844, 844x390, 768x1024, 1366x768 of login, admin, teacher, student: no sideways scroll. Rendered from a static preview of the template prototypes (sample text, no live data), not from the running app.
- ./scripts/check.sh: NOT RUN (no Maven here). Owner runs it.

Known gaps
- Student feedback form, report pages, remaining admin pages: only inherit the new CSS. Full pass in Delivery 2 and 3.
- Owner to confirm the wording "Teachers do not see names alongside answers" (login). Source: REQUIREMENTS FCI-002 and the existing notice "confidential, not anonymous". If wrong, tell me and I change the sentence.
- Tables scroll inside their own box on phones; card-stacking comes with Delivery 2.
- No Back links yet (home pages have none). Added with inner pages in Delivery 2-3.

Look at on screen: Home button on each role; header on a phone (wraps to two rows); tiles lift on hover; page fades in on navigation; Notifications badge.

## Delivery 1.1 — 2026-12-04 (owner asked for livelier, more stylish, more interactive)
Changed files
- src/main/resources/static/css/classvoice.css: richer emerald-and-gold palette; masthead gets a deep-forest gradient with a fine engraved-line texture and a gold rule; "interaction layer" added.
  Hover and motion: buttons sweep to gold on hover; secondary buttons sweep to forest; tiles flip to a forest gradient with ivory text, gold edge and a sliding arrow; stat cards lift and their gold rule grows; links get an animated underline; list rows slide; table rows tint green; rating choices turn gold on hover and solid forest when chosen; tiles, stats and notes fade up in sequence on load; login card gets a forest-to-gold top edge and a forest-gradient college name.
- No template changes in this step. No JavaScript. Backend files touched: none.

Token changes: --primary #2F4A3C -> #1E4D3B, hover #143A2B, new --primary-deep #102B22, --primary-soft #2A6149; new --gold #D1A94E, --gold-deep #E8C879; --brass #C09A52; --accent text #8A6420.
Still honoured: no neon, blobs, glass or glow. Gradients are linear and subtle. Everything off under prefers-reduced-motion.
Checks: no sideways scroll at 1366 and 390 wide (login, admin). Screenshots from static preview; hover shown on a tile. check.sh NOT RUN.
Known gap: hover effects need a mouse; on phones the press state (button dips, tiles on tap) is the equivalent.

## Delivery 2 — 2026-12-04 (cumulative; supersedes Delivery 1 and 1.1 patches)
Baseline: ClassVoice_handoff.zip (S-12 state). Its templates/ and static/ were identical to the S-11 ZIP, so D1 changes carried over unchanged.
Owner decisions applied: palette H "Burgundy + Sky Blue"; fonts pairing 7 (Didot headings, Avenir Next body, system fallbacks); Classic corners; buttons match corners; liquid glass amount 58, on form cards only (login, setup, password, register, session result pages); logo on the LEFT, circular, edges cropped, college name bigger on login (88px logo) and dashboards (76px logo, large name). NOTE: this overrides the original prompt's "no glassmorphism" rule, on the owner's explicit request.

Changed files
- static/css/classvoice.css: full rewrite. Tokens (palette, fonts, radii, glass amount in 5 variables), shared masthead lockup, glass cards, buttons with sky sweep, big feedback-form rating buttons (radio inputs visually hidden, still keyboard and screen-reader usable), report bars that grow on load, print style, reduced-motion and reduced-transparency support.
- static/js/ui.js (NEW): feedback-form progress bar ("3 of 4 answered"), count-up on dashboard numbers, "copied" tick. Display only; changes no form value and sends nothing.
- templates/fragments/base.html: header restructured to logo (left) + "ClassVoice" eyebrow + larger college name, page title and nav below; Home button kept (${homeUrl}); theme-color; loads ui.js (plain src /js/ui.js, no new th: expression).
- templates/login.html: same lockup, logo left, bigger name.
- templates/admin/home.html, teacher/home.html, student/home.html: class "home" for the bigger logo and name (+ intro lines from D1).
- templates/session/form.html: one helper line. templates/session/success.html: one helper line.
New files: static/js/ui.js. Deleted files: none. Backend files touched: none.

Extras included: print style for reports, auto-fading success messages (not the big confirmations), count-up, progress bar, copy tick. Dark mode NOT included (not recommended before the demo).

Checks run
- th: expressions, name= attributes and _csrf count identical in all 7 edited templates (base.html shows one extra name= for <meta name="theme-color">, not a field).
- 140 test-asserted strings: none lost. All 7 templates balanced. Every class used in templates has CSS.
- Contrast: all text pairs 5.1:1 or higher; inputs 3.5:1 (see contrast2.txt).
- Screenshots 390x844, 844x390, 768x1024, 1366x768: login, admin, teacher, student, feedback form, report, success. No sideways scroll. Rendered from static previews of the real templates with sample data, NOT from the running app. Print style NOT VIEWED. Real Apple fonts NOT VIEWED (preview machine has fallbacks).
- ./scripts/check.sh NOT RUN.

Known gaps (Delivery 3)
- 17 pages with their own header (register-teacher, setup, password, settings, error and the admin lists/forms for sections, semesters, years, departments, subjects) do not yet use the new lockup or load ui.js; they get the new colours and fonts only.
- Back links missing on: confirm-delete, credentials, notifications, setup (Home button covers signed-in pages).
- Tables scroll sideways inside their box on phones; card-stacking not done.
- If no logo is uploaded, only the name shows (a monogram would need a backend value).
- Login line "Teachers do not see names alongside answers": owner to confirm wording.

Look at on screen: login on phone and laptop (glass card over the colour field); each dashboard (big logo and name, tile flip on hover); open a feedback session on a phone (progress bar, big rating buttons); a closed session report (bars grow, numbers count up); Print preview of a report.

## Delivery 2.1 — 2026-12-04 (cumulative with Delivery 2; CSS only, no template changes)
Owner feedback applied. Only static/css/classvoice.css changed.
- BUG FIX: ghost and danger buttons (Students page: Reset password, Suspend, Delete) turned white on hover with no fill behind them, so the text vanished. Same bug on header buttons (Notifications, Password, Sign out), where text went dark on dark. Cause: the base button rule reset the hover fill size. Fixed; hover now fills maroon (grey buttons), red (Delete), pista (header, primary).
- Small buttons no longer stretch to full width inside table rows.
- Dashboard tiles: dark maroon flip removed. Tiles now behave like the number boxes: white stays, border and left edge turn maroon, lift, arrow in maroon. Pale pista tint on hover.
- Page background is now cream #FAF7F2; borders and notice boxes use warm neutrals (#E4DDD2, #EFE9DE).
- Pistachio #93C572 added: accents (heading underline, masthead rule, tile left edge, number-box bar, table header rule, notice edge) and hovers (button fill, row tint, rating hover, tiles, notification badge). Success messages are pale pista.
- All text below the header is 10% bigger (one variable, --t: 1.1, in :root). Header sizes unchanged. Tile titles and descriptions, table, labels, notices, buttons all scale.
Backend files touched: none. New/deleted files: none beyond Delivery 2.
Checks: th:/name=/csrf unchanged (templates identical to Delivery 2); hover states tested in a browser on the real CSS; contrast table in contrast3.txt (lowest 4.6:1). check.sh NOT RUN on this change.
Known gaps: unchanged from Delivery 2 (17 old-header pages, some back links, phone table cards).
