# ClassVoice S-15b frontend patch (timed sessions, teacher code, Reports page)

Addendum to FRONTEND_CHANGES_S15.md of the first S-15 ZIP. Built against CONTRACT_S15.md v3 (section 7) and the four plain templates in ClassVoice_S15b_backend.zip.

## Which earlier ZIP is the base
Contract v3 uses the names of my FIRST S-15 draft (demoSubject, /demo/feedback/{code}/review, `state`, admin/demo-sessions). My SECOND ZIP (built for contract v1: /demo/f/{code}, admin/demo-activity, demo/thanks) does NOT match the backend any more. Do not apply it. Check: if `src/main/resources/templates/demo/thanks.html` or `admin/demo-activity.html` exists in your project, the second ZIP was applied; remove those files and restore the first draft plus the backend's three edits (contract section 5).

## Status
Static checks only. NOT rendered, NOT opened in a browser or on a phone.
Checked: no `style=`, `<style>`, `th:style`, `on*=`, `javascript:`, alert/confirm, inline script or external host; every POST form uses `th:action` (CSRF); tags balance; no hex or rgb colour in the new CSS; S-14 part of classvoice.css untouched; every field name, action and method of the contract is kept (listed below).

## Files (src/main/resources)
Replaced: templates/demo/teacher-create.html, teacher-created.html, teacher-reports.html (new page), report.html
CSS: static/css/classvoice.css = S-14 + S-15 layer + new S-15b layer at the end. Same content as separate block in S15b_css_append.css (use it instead if your classvoice.css has other edits).
The full file also holds one rule the first S-15 draft lacked: `[hidden] { display: none !important; }`, so the Share button stays hidden until demo.js shows it.
Not changed: fragments/demo.html, demo.js, all other demo templates.

## What changed per page
- teacher-create: "You get" list (student code and QR, teacher code), duration select `sessionDuration` placed before the title, Reports link at the top. Honeypot `website` kept.
- teacher-created: Open or Closed badge with closing time, "Student code" panel (copy, link, Share), QR panel, "Teacher code" panel (large code, warning, copy, 3 steps). The long report link is no longer shown. Buttons: Open feedback page, Go to Reports. Shows the delete date.
- teacher-reports (new): teacher code form (`teacherCode`, POST /demo/teacher/reports). When `openSession`: Open badge, closing time, title, response count, and an in-page confirmation (a `<details>` block, no JS dialog) with the button "Yes, end session and open report" (POST /demo/teacher/reports/end, hidden `teacherCode`). Link "Open report without closing".
- report: Open or Closed badge, closing time, student code while open, "End session now" in the same in-page confirmation (POST /demo/report/{token}/end), "Report kept until" and a Reports link. The rest of the report is unchanged.

## Variables and fields used
| Page | Reads | Form |
|---|---|---|
| demo/teacher-create | form (demoSubject, demoSection, sessionTitle, sessionDuration), demoSubjects, demoSections, demoDurations (id, name), global errors | POST /demo/teacher/sessions: demoSubject, demoSection, sessionDuration, sessionTitle, website |
| demo/teacher-created | sessionTitle, sessionOpen, closesAt, feedbackCode, feedbackUrl, qrImage, teacherCode, teacherCodeDisplay, keptUntil, retentionDays | none (copy and Share via demo.js) |
| demo/teacher-reports | teacherCode, teacherCodeError, openSession; when open: s (title, subject.name, section.name, reportToken), closesAt, responseCount | POST /demo/teacher/reports: teacherCode. POST /demo/teacher/reports/end: teacherCode (hidden) |
| demo/report | s.reportToken, report (as before), feedbackCount, sessionOpen, closesAt, keptUntil, retentionDays | POST /demo/report/{token}/end, no fields |

## Known weaknesses
- `.code-big.teacher` shrinks with the text scale. At 180% text on a 360px phone the 11-character teacher code may wrap onto two lines. Not verified.
- The teacher code box shows capitals through CSS; the server normalises the value (contract).
- The `<details>` confirmation needs no script, but its triangle marker depends on the browser.

## Owner checklist (browser needed; not done by me)
Pages: create (with a field error), created, Reports (wrong code, open session, closed session), report open, report closed, report empty.
1. 360px: no sideways scroll; teacher code readable; buttons reachable.
2. Appearance studio: default palette, a custom colour code, text size 180%, glass on, glass off.
3. Copy student code, link, teacher code. Share button visible only where the phone supports it.
4. "End session" blocks: button hidden until the block is opened; keyboard focus ring visible.
5. Honeypot invisible. Existing pages still fine.
