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

## Delivery 3 + Appearance front end — 2026-12-05 (cumulative; supersedes Delivery 2 and 2.1 patches)
Baseline: ClassVoice_handoff.zip (S-12 state). Backend NOT touched. The Appearance page needs the backend in BACKEND_REQUEST_APPEARANCE.md; everything else works without it (falls back to the default look).

BUG FIXES
- Link-styled buttons (Edit, header Notifications/Password) lost their hover fill because a rule that removed link underlines also removed the fill, so hover text vanished. All buttons now share one hover system (--sw fill colour, --hc text colour).
- Ghost and danger button fix from 2.1 kept; small buttons stay auto width.

DELIVERY 3
- 13 admin and account pages, register-teacher, setup and error now use the shared header (logo left, bigger college name, Home/Notifications/Password/Sign out) and the shared head fragment: academic years, departments (3), sections (2), semesters (2), subjects (2), settings, password, register-teacher. Their old logo/brand/title lines were replaced by the fragments; same data shown.
- Back links ("Go back" / "Back to sign in") on confirm-delete, credentials, confirm, ended, not-started, notfound, unavailable, error.
- Error page: calmer wording, Go back + Back to sign in.
- Tables become labelled cards on phones (ui.js adds data-label from the column headings; CSS stacks the rows). Desktop unchanged.

APPEARANCE (admin chooses the look for everyone)
- NEW templates/admin/appearance.html: studio with 20 palettes (5 colour chips each), page background, style, glass amount, corners, button shape, text size, fonts, hover animation, page layout; live preview; Apply and Reset. Form fields: palette, bg, style, glass, corners, buttons, textSize, font, hover, layout (POST /admin/appearance, POST /admin/appearance/reset).
- NEW static/js/theme.js: tiny blocking script, reads <meta name="appearance"> and sets data-* attributes on <html> before first paint (CSP forbids inline scripts). NEW static/js/appearance.js: live preview.
- classvoice.css: theme layer (20 palettes, glass steps, text sizes, 8 fonts, 6 hover animations, corners, pill buttons, open vs boxed layout, swatches). Open layout = whole page, no big white box; boxed = old card look.
- Inputs and text areas: white box, black text, grey placeholder.
- fragments/base.html: <meta name="appearance" content="${appearance?.code}"> and theme.js. admin/home.html: "Appearance" tile (links to /admin/appearance, which exists only after the backend is applied).
- Default look (no saved choice): palette 2 Burgundy + Pista, cream, liquid glass 60, Classic corners, buttons match, text 110%, font 7, sweep, open layout.

Changed files: see the patch list. New files: admin/appearance.html, js/theme.js, js/appearance.js. Backend files touched: none.

Checks run
- th: expressions: pages converted to the fragments show "removed 4, added 2" (css href, logo if, logo src, brand text replaced by head and top fragments); form name= attributes unchanged on every page (only meta names moved into the fragment); _csrf unchanged.
- 140 test-asserted strings: none lost. All changed templates balanced. Every class has CSS. No inline style, inline script or event-handler attributes in any changed template (CSP safe).
- All 20 palettes pass contrast: white on main 4.5+, dark text on accent 4.5+, accent on deep 3+ (palette_contrast.txt).
- Hover tested in a browser on header, link-button, table and form buttons for all 6 animations: text stays readable.
- Screenshots 390x844, 844x390, 768x1024, 1366x768: login, admin, teacher, departments list, appearance, error, feedback form. No sideways scroll. Rendered from static previews of the real templates (sample data); th:class and th:if are not evaluated there.
- NOT RUN: ./scripts/check.sh, real Apple fonts, print preview, the live admin page (needs backend).

Known gaps
- /admin/appearance returns 404 until the backend request is implemented; the dashboard tile links to it.
- Pages not converted: none left with the old header. Some list pages not checked in a browser one by one (same markup pattern).
- With no logo uploaded only the name shows.

## Delivery 3.1 — 2026-12-05 (one-line fix, requested by the backend agent)
- static/js/theme.js: fallback palette changed from '2' to '1' so it equals the backend default code `1|cream|glass|60|classic|match|110|7|sweep|open`. The fallback is used only if the appearance meta is missing or invalid.
- Note for the owner: the seeded default is palette 1 (Burgundy + Sky). The look approved in the previews was palette 2 (Burgundy + Pista). After deploy, the main admin can choose palette 2 once on the Appearance page, or the backend can seed 2.
Backend files touched: none. Only static/js/theme.js and FRONTEND_CHANGES.md changed.

## Delivery 4 — 2026-12-05: "My own colours" (20 custom templates)
Needs backend request #2 (BACKEND_REQUEST_CUSTOM_COLOURS.md). Safe to deploy BEFORE the backend: the new section is wrapped in th:if="${customPalettes != null}" and stays hidden; the 20 built-in palettes keep working.
Changed files
- templates/admin/appearance.html: custom-palette radios (palette values 21 to 40, shown only for filled slots) and a new "My own colours" section: 20 slots, five empty colour boxes, colour wheel, brightness, hex box, readability check, Make readable, name, Save to slot, Empty slot. Form fields: slot, name, main, accent, deep, soft, tint (POST /admin/appearance/custom and /custom/delete). Messages from ?customSaved, ?customDeleted, ?customError.
- static/js/theme.js: understands the 15-segment code (palette|bg|style|glass|corners|buttons|textSize|font|hover|layout|main|accent|deep|soft|tint). Palettes 21 to 40 are applied as CSS variables (allowed by CSP). Broken or missing custom colours fall back to palette 1. Fallback palette still 1. Exposes window.CVTheme for the admin page.
- static/js/appearance.js: live preview of custom colours, swatch dots from data attributes, the colour studio (wheel, boxes, readability check, Make readable).
- static/css/classvoice.css: studio styles.
New files: none. Backend files touched: none.
Checks: template balanced, no inline style or handlers (CSP), theme.js tested in a browser with 10-segment, 15-segment custom, broken colours, junk, slot 41 and built-in codes (all behave); studio tested: slot load, wheel, Make readable fixes all three contrast checks, empty save blocked, hidden fields filled on submit, preview recolours, choosing a built-in palette clears custom colours. NOT RUN: check.sh, the real page with backend data.

## Delivery 5 — 2026-12-06 (cumulative; replaces the Delivery 4 patch)
Owner requests: colour wheel and custom templates live INSIDE the template list (no separate section), custom templates can be deleted, saved ones appear in the list automatically, more fonts, larger text sizes. Backend S-13C confirmed: fonts 1 to 24, textSize 90 to 180, custom colours endpoints.
Changed files
- templates/admin/appearance.html: the 20 built-in palette tiles are followed by the owner's own template tiles in the SAME grid (palette values 21 to 40), each with a delete cross (two taps: "Delete?" then delete), and a "+ New colours" tile. The colour studio (five boxes, wheel, brightness, hex, readability check, Make readable, name, Save) opens in place under the list when a custom tile or "+ New colours" is chosen, and closes when a built-in palette is chosen. The old separate "My own colours" section is gone. Font list now has 24 options; text size slider goes to 180. Studio inputs use the form="ccForm" attribute so the big Apply form and the small save/delete forms stay separate.
- static/js/appearance.js: studio moved to the in-list panel; "+ New" picks the first empty slot (page marks empty slots with data-empty-slot); delete; Enter in the colour box cannot submit Apply; after a save the new tile is selected automatically (slot kept in sessionStorage); preview is not cleared while editing.
- static/css/classvoice.css: fonts 9 to 24 (system stacks; availability depends on the device), text sizes 140 to 180, tile/delete/panel styles; on wide screens the page scrolls normally and the preview stays in view.
- static/js/theme.js unchanged from Delivery 4 (15-segment code, palettes 21 to 40).
New files: none. Backend files touched: none.
Checks: 180% text on 390x844, 360x640, 844x390 and 768x1024, open and boxed layouts: the page never scrolls sideways; wide tables scroll inside their own box and become cards on phones. Studio tested in a browser (new, edit, delete, switch to built-in, Enter key, auto-select after save). NOT RUN: check.sh, live page with backend data, real device fonts.
Known gap: built-in palettes cannot be deleted (only the owner's own templates).

## Delivery 6 — 2026-12-07: styling for the backend S-13D files (CSS only)
Backend S-13D (ClassVoice_S13D_patch.zip) added bulk delete/reset pages, instant delete and the temporary-password fieldset. I changed NONE of their files (templates, instant-delete.js, Java). They already use the shared head and header, so the Appearance theme reaches them. Kept exactly: form class instant-delete, data-label, the script tag, field names tempMode, sharedPassword, sectionId, semesterId, departmentId, mode, and every th:action.
Changed file: static/css/classvoice.css only.
- Toast and Undo from instant-delete.js restyled (deep main colour, accent edge, theme font and text size, safe-area aware) with CSS overrides, so their script stays untouched.
- BUG FIX: a table row hidden by the script stayed visible as an empty card on phones, because "display: block" on rows overrode the hidden attribute. Added [hidden] { display: none !important }.
- Fieldset and legend styled (Temporary passwords box); radio and checkbox labels shown as normal readable lines; monospace code for temporary passwords that wraps; list indent.
Checks: browser test on the students list with the real instant-delete.js at 1366, 390 and 844x390: row slides out, toast shows, Undo restores, no sideways scroll, no overflow at 90% and 180% text on the list, bulk delete, bulk reset, result and import pages. Static preview with sample rows (th: attributes are not evaluated there). NOT RUN: check.sh, the real bulk flow with data.
Backend files touched: none.
