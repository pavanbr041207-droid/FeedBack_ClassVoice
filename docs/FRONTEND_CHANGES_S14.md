# ClassVoice S-14 frontend patch (Delivery 1)

Status: IMPLEMENTED. NOT TESTED. No Java, SQL, config or test file is touched. Nothing was built or run.
Built on the backend handoff ZIP (S-13D + fix1 + D6 stylesheet).

## Files (all under src/main/resources)
Templates: fragments/base.html, login.html, setup.html, error.html, account/password.html,
admin/home.html, admin/settings.html, admin/students/list.html, teacher/home.html, student/home.html
JS (new): static/js/shell.js, static/js/students.js, static/js/settings.js
CSS: static/css/classvoice.css (S-14 layer appended at the end; nothing above it was removed)

## What changed
- Shared header (every page that uses top(title)): college logo and name, role-aware navigation
  (admin: Dashboard, Students, Teachers, Sessions, Reports, Settings for main admin; teacher: My dashboard, New session, Reports;
  student: My feedback), Notifications with badge, Password, Sign out. Active link is set by shell.js. Mobile menu button under 820px.
- Login: two columns (about 55/45). Large serif college name from collegeName, logo from logoUrl (shown only if uploaded),
  Welcome back form, password Show/Hide. Form action, field names, remember-me, CSRF and every message are unchanged.
  Phone: brand block stacks above the form. No password recovery was added (none exists).
- Setup and error pages reuse the login layout. Error page shows the status code only (never path or message).
- Admin dashboard: "Institutional Overview", 4 real counts, six management modules (all earlier links kept), pending actions,
  quick actions, getting-started checklist.
- Student directory: stats from the rows sent (total, active, inactive, matching now); one panel with search, department, year,
  semester, section and status filters; sort by USN, name, department, year, semester, section, status (header click or Sort by
  list, ascending and descending, active column marked); page size 10, 25, 50, 100, Show all; page numbers with Previous and Next;
  Show all hides page numbers and scrolls inside the panel (max about 640px) with a sticky header; row selection with
  "Export selected (CSV)" and "Export matching (CSV)" made in the browser from the rows on screen. Existing Edit, Deactivate,
  Reset password, instant Delete (with Undo), Import CSV, Export all CSV, Delete a class and New passwords for a class are kept.
  Works with no JavaScript as before (server search by department and text).
- Teacher dashboard: counts, My classes, Active, Upcoming, Completed with Report links.
- Student dashboard: feedback open now is the main block; coming up; submitted history; My details beside it.
- College settings: identity tabs, name, logo upload with live preview, appearance summary and a button to the existing
  Appearance studio (admin/appearance.html is untouched, so palettes, custom colours, fonts, text size and glass all still work).
- Change password: same fields and rules. Added Show/Hide and live hints (10 to 100 characters, differs, matches). The server still decides.

## Theme
Everything uses the existing variables (--primary, --accent, --paper, --t, --radius, --glass-*). Liquid glass is applied to the new
panels only when the admin's style is glass.

## Known limits (honest)
- Sorting, filtering and paging run in the browser. The server sends every matching student (limit in practice about 2000), as before.
- Export selected/matching is made in the browser and has these columns: usn, full_name, department_code, academic_year,
  semester_number, section_name, status (no mobile, email, admission year). Use "Export all CSV" for the full file.
- Admin dashboard cannot show total students, total teachers, completed sessions or recent activity (backend gives only active counts).
- Bulk activate/deactivate and an import preview step need backend work: see BACKEND_REQUEST_S14.md.
- Other list and form pages (teachers, sessions, questions, reports, session pages and so on) pick up the new header and existing
  styles but are not individually redesigned yet.
- The download for the browser-made CSV uses a blob link. Please confirm it works in your browser.

## Check by hand (you said testing is yours)
1. Login on laptop and phone: names, logo, error message after a wrong password, remember-me tick.
2. /admin/students: sort each column both ways; filter department + semester; page sizes; Show all scroll with sticky header;
   delete a TEST student and Undo; select rows and export.
3. Header menu on a phone for admin, teacher, student.
4. Settings: choose a logo (preview), save name; Appearance studio still opens and saves.
5. Change password: Show/Hide and hints.
