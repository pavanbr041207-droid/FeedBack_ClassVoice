# BACKEND REQUEST S-15b
No new routes or variables requested. Please confirm:
1. teacher-reports reads `s.subject.name` and `s.section.name` (as your plain page did). The contract lists these only for `report.session`. Confirm `s` has them on /demo/teacher/reports.
2. `keptUntil` is used without a null check on the created page and the report. It must never be null, also for sessions made before V13.
3. `sessionOpen` is read on the created page (badge). It must be in that model (contract says yes).
4. The teacher code field accepts spaces, hyphens and small letters; the server normalises (contract says yes). The page only shows capitals through CSS.
5. Keep the three edits listed in contract section 5 (honeypot, 500 limit, hidden inputs on the review page). I did not touch feedback.html or feedback-review.html.
