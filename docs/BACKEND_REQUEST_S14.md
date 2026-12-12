# CLASSVOICE BACKEND CHANGE REQUEST (S-14, optional items, needs owner approval before the backend agent starts)

Core directory features (sort, filters, pagination, Show all) need NO backend change: the list already sends every row.
The items below are the only master-plan features the current backend cannot support.

## Item A. Admin dashboard counts (small)
Feature: more real numbers on /admin/home.
Current behaviour: RoleHomeController.admin adds activeStudents, activeTeachers, pendingTeachers, activeSessions, departmentCount.
Required: add model attributes totalStudents (long, all statuses), totalTeachers (long, all non-rejected teacher accounts),
completedSessions (long, sessions with status ENDED), and recentActivity (List of up to 5 items from the audit log with text and time,
main admin only, empty list for limited admins).
Security: unchanged (COLLEGE_ADMIN). recentActivity must not contain any student identity or feedback content.
Performance: count queries only; recent list limited to 5.
Compatibility: keep every existing attribute name.
Acceptance: attributes present on GET /admin/home; existing tests pass.

## Item B. Bulk activate / deactivate students
Feature: act on the rows selected in the directory.
Current: only POST /admin/students/{id}/status (one student, field active).
Required: POST /admin/students/bulk-status, fields ids (list of Long, at most 500) and active (boolean), _csrf. Role COLLEGE_ADMIN.
Response: redirect to /admin/students?updated (no JS) and 200 JSON {"changed": n} when header X-Requested-With: fetch.
Rules: skip unknown ids, same rules as the single endpoint, write one audit entry per call. 400 for empty or oversized list.
Acceptance: unit and web tests for success, empty list, non-admin 403, CSRF.

## Item C. CSV import preview (dry run)
Feature: show valid, duplicate and invalid rows before saving.
Current: POST /admin/students/import imports valid rows at once and reports failures afterwards.
Required: POST /admin/students/import/preview (multipart file, tempMode, sharedPassword not needed) returning the same row results
without saving anything, and a confirm POST that imports the previewed file (keep the 2000-row limit and temporary-password rules).
Security: COLLEGE_ADMIN; file held only for the session and discarded after confirm or timeout; never store passwords in the preview.
Acceptance: preview saves nothing (row counts unchanged); confirm gives the same result page as today.

## Not requested now
Server-side paging and sorting (only if the college grows far beyond about 2000 students), notification types, student account page.
