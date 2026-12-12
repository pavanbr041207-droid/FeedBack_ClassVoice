/* ClassVoice student directory (S-14): client-side search, filters, sorting, pagination and "Show all".
   The server already sends every matching student on this page, so nothing here calls the backend.
   Rows stay in the page; this script only reorders them and shows or hides them. No form, action or CSRF field is touched. */
(function () {
  'use strict';
  var table = document.getElementById('dirTable');
  if (!table) { return; }
  var body = table.tBodies[0];
  var root = document.getElementById('directory');
  var $ = function (id) { return document.getElementById(id); };

  var state = { sort: 'usn', dir: 'asc', size: 25, page: 1 };
  var selected = {};          // id -> true, survives paging and filtering
  var matchedNow = [];        // rows matching the filters (sorted), for "Export matching"
  var busy = false, queued = false;
  var NUMERIC = { sem: true };

  // ---- remember page size (optional, never required) ----
  try {
    var saved = window.localStorage.getItem('cv.dir.size');
    if (saved && /^(10|25|50|100|all)$/.test(saved)) { state.size = saved === 'all' ? 'all' : parseInt(saved, 10); }
  } catch (e) { /* storage blocked: default size */ }

  Array.prototype.forEach.call(body.rows, function (r, i) { r._i = i; });

  // ---- build Year / Semester / Section options from the rows ----
  function natural(a, b) { return String(a).localeCompare(String(b), undefined, { numeric: true, sensitivity: 'base' }); }
  function fillOptions(sel, key) {
    var seen = {}, vals = [];
    Array.prototype.forEach.call(body.rows, function (r) {
      var v = r.dataset[key];
      if (v !== undefined && v !== '' && !seen[v]) { seen[v] = true; vals.push(v); }
    });
    vals.sort(natural).forEach(function (v) {
      var o = document.createElement('option');
      o.value = v;
      o.textContent = key === 'sem' ? 'Semester ' + v : v;
      sel.appendChild(o);
    });
  }
  Array.prototype.forEach.call(document.querySelectorAll('select[data-filter]'), function (s) {
    var k = s.getAttribute('data-filter');
    if (k !== 'status') { fillOptions(s, k); }
  });

  // ---- reading the controls ----
  function filters() {
    return {
      q: ($('q').value || '').trim().toLowerCase(),
      dept: $('departmentId').value,
      year: $('fYear').value, sem: $('fSem').value, section: $('fSection').value, status: $('fStatus').value
    };
  }
  function matches(r, f) {
    if (r.hidden) { return false; }           // a row the admin just deleted (Undo still possible)
    var d = r.dataset;
    if (f.q && (d.usn + ' ' + d.name).toLowerCase().indexOf(f.q) < 0) { return false; }
    if (f.dept && d.deptid !== f.dept) { return false; }
    if (f.year && d.year !== f.year) { return false; }
    if (f.sem && d.sem !== f.sem) { return false; }
    if (f.section && d.section !== f.section) { return false; }
    if (f.status && d.status !== f.status) { return false; }
    return true;
  }
  function compare(a, b) {
    var k = state.sort, x = a.dataset[k], y = b.dataset[k], c;
    if (NUMERIC[k]) { c = (parseFloat(x) || 0) - (parseFloat(y) || 0); } else { c = natural(x, y); }
    if (c === 0) { c = a._i - b._i; return c; }      // stable: server order breaks ties
    return state.dir === 'asc' ? c : -c;
  }

  // ---- render ----
  function render() {
    busy = true;
    var f = filters(), rows = Array.prototype.slice.call(body.rows);
    var matched = [], rest = [];
    rows.forEach(function (r) { (matches(r, f) ? matched : rest).push(r); });
    matched.sort(compare);
    matchedNow = matched;

    // forget selections of rows that no longer exist
    var present = {};
    rows.forEach(function (r) { present[r.dataset.id] = true; });
    Object.keys(selected).forEach(function (id) { if (!present[id]) { delete selected[id]; } });

    var total = matched.length, all = state.size === 'all';
    var pages = all ? 1 : Math.max(1, Math.ceil(total / state.size));
    state.page = Math.min(Math.max(1, state.page), pages);
    var start = all ? 0 : (state.page - 1) * state.size;
    var end = all ? total : Math.min(total, start + state.size);

    var frag = document.createDocumentFragment();
    matched.forEach(function (r, i) {
      r.classList.remove('f-off');
      r.classList.toggle('pg-off', i < start || i >= end);
      var cb = r.querySelector('.row-check');
      if (cb) { cb.checked = !!selected[r.dataset.id]; }
      frag.appendChild(r);
    });
    rest.forEach(function (r) { r.classList.add('f-off'); frag.appendChild(r); });
    body.appendChild(frag);

    root.classList.toggle('all-mode', all);
    $('noMatch').hidden = total !== 0;
    document.querySelector('.dir-scroll').hidden = total === 0;
    $('exportMatching').hidden = total === 0;
    if ($('statShown')) { $('statShown').textContent = String(total); }

    var count = $('dirCount');
    if (total === 0) { count.textContent = '0 students match'; }
    else if (all) { count.textContent = 'Showing all ' + total + ' matching student' + (total === 1 ? '' : 's'); }
    else { count.textContent = 'Showing ' + (start + 1) + '\u2013' + end + ' of ' + total + ' student' + (total === 1 ? '' : 's'); }

    buildPager(pages, all, total);
    syncSortUi();
    syncSelection();
    busy = false;
    if (observer) { observer.takeRecords(); }
  }
  function schedule() {
    if (queued) { return; }
    queued = true;
    window.requestAnimationFrame(function () { queued = false; render(); });
  }

  // ---- pager (hidden in Show all) ----
  function pageBtn(label, page, opts) {
    var b = document.createElement('button');
    b.type = 'button';
    b.className = 'ghost small pg' + (opts && opts.current ? ' current' : '');
    b.textContent = label;
    if (opts && opts.aria) { b.setAttribute('aria-label', opts.aria); }
    if (opts && opts.current) { b.setAttribute('aria-current', 'page'); }
    if (opts && opts.disabled) { b.disabled = true; }
    b.addEventListener('click', function () { state.page = page; render(); });
    return b;
  }
  function buildPager(pages, all, total) {
    var p = $('pager');
    p.textContent = '';
    if (all || pages <= 1) { p.hidden = true; return; }
    p.hidden = false;
    p.appendChild(pageBtn('\u2039 Previous', state.page - 1, { disabled: state.page === 1, aria: 'Previous page' }));
    var show = {}, i;
    [1, pages, state.page - 1, state.page, state.page + 1].forEach(function (n) { if (n >= 1 && n <= pages) { show[n] = true; } });
    var last = 0;
    for (i = 1; i <= pages; i++) {
      if (!show[i]) { continue; }
      if (last && i - last > 1) {
        var gap = document.createElement('span'); gap.className = 'pg-gap'; gap.textContent = '\u2026'; p.appendChild(gap);
      }
      p.appendChild(pageBtn(String(i), i, { current: i === state.page, aria: 'Page ' + i }));
      last = i;
    }
    p.appendChild(pageBtn('Next \u203A', state.page + 1, { disabled: state.page === pages, aria: 'Next page' }));
    var info = document.createElement('span'); info.className = 'pg-info'; info.textContent = 'Page ' + state.page + ' of ' + pages + ' \u00B7 ' + total + ' students';
    p.appendChild(info);
  }

  // ---- sorting ----
  function syncSortUi() {
    Array.prototype.forEach.call(table.querySelectorAll('th[data-sort]'), function (th) {
      var on = th.getAttribute('data-sort') === state.sort;
      th.setAttribute('aria-sort', on ? (state.dir === 'asc' ? 'ascending' : 'descending') : 'none');
    });
    $('sortBy').value = state.sort;
    var d = $('sortDir');
    d.innerHTML = state.dir === 'asc' ? 'A &rarr; Z' : 'Z &rarr; A';
    d.setAttribute('aria-label', state.dir === 'asc' ? 'Sorted ascending. Switch to descending' : 'Sorted descending. Switch to ascending');
  }
  table.querySelectorAll('th[data-sort]').forEach(function (th) {
    th.querySelector('.th-sort').addEventListener('click', function () {
      var k = th.getAttribute('data-sort');
      if (state.sort === k) { state.dir = state.dir === 'asc' ? 'desc' : 'asc'; } else { state.sort = k; state.dir = 'asc'; }
      state.page = 1; render();
    });
  });
  $('sortBy').addEventListener('change', function () { state.sort = this.value; state.page = 1; render(); });
  $('sortDir').addEventListener('click', function () { state.dir = state.dir === 'asc' ? 'desc' : 'asc'; state.page = 1; render(); });

  // ---- page size ----
  $('pageSize').value = String(state.size);
  $('pageSize').addEventListener('change', function () {
    state.size = this.value === 'all' ? 'all' : parseInt(this.value, 10);
    state.page = 1;
    try { window.localStorage.setItem('cv.dir.size', String(this.value)); } catch (e) { /* ignore */ }
    render();
  });

  // ---- filters ----
  var timer = null;
  $('q').addEventListener('input', function () { window.clearTimeout(timer); timer = window.setTimeout(function () { state.page = 1; render(); }, 120); });
  ['departmentId', 'fYear', 'fSem', 'fSection', 'fStatus'].forEach(function (id) {
    $(id).addEventListener('change', function () { state.page = 1; render(); });
  });
  $('dirFilters').addEventListener('submit', function (e) { e.preventDefault(); state.page = 1; render(); });
  function clearFilters() {
    $('q').value = ''; $('departmentId').value = '';
    ['fYear', 'fSem', 'fSection', 'fStatus'].forEach(function (id) { $(id).value = ''; });
    state.page = 1; render();
  }
  $('clearFilters').addEventListener('click', clearFilters);
  $('clearFilters2').addEventListener('click', clearFilters);

  // ---- selection ----
  function pageRows() {
    return Array.prototype.filter.call(body.rows, function (r) {
      return !r.hidden && !r.classList.contains('pg-off') && !r.classList.contains('f-off');
    });
  }
  function syncSelection() {
    var n = Object.keys(selected).length, rows = pageRows();
    var on = rows.filter(function (r) { return selected[r.dataset.id]; }).length;
    var all = $('selAll');
    all.checked = rows.length > 0 && on === rows.length;
    all.indeterminate = on > 0 && on < rows.length;
    $('selBar').hidden = n === 0;
    $('selCount').textContent = n + ' selected';
  }
  body.addEventListener('change', function (e) {
    var cb = e.target;
    if (!cb.classList || !cb.classList.contains('row-check')) { return; }
    var id = cb.closest('tr').dataset.id;
    if (cb.checked) { selected[id] = true; } else { delete selected[id]; }
    syncSelection();
  });
  $('selAll').addEventListener('change', function () {
    var on = this.checked;
    pageRows().forEach(function (r) {
      var cb = r.querySelector('.row-check');
      cb.checked = on;
      if (on) { selected[r.dataset.id] = true; } else { delete selected[r.dataset.id]; }
    });
    syncSelection();
  });
  $('clearSel').addEventListener('click', function () {
    selected = {};
    Array.prototype.forEach.call(body.querySelectorAll('.row-check'), function (cb) { cb.checked = false; });
    syncSelection();
  });

  // ---- CSV of what is on screen (same columns as the server export, minus contact details) ----
  function cell(v) {
    var s = String(v == null ? '' : v);
    if (/^[=+\-@\t\r]/.test(s)) { s = "'" + s; }     // keep spreadsheets from running a cell as a formula
    return '"' + s.replace(/"/g, '""') + '"';
  }
  function download(rows, name) {
    var lines = ['usn,full_name,department_code,academic_year,semester_number,section_name,status'];
    rows.forEach(function (r) {
      var d = r.dataset;
      lines.push([d.usn, d.name, d.dept, d.year, d.sem, d.section, d.status.toUpperCase()].map(cell).join(','));
    });
    var blob = new Blob([lines.join('\r\n') + '\r\n'], { type: 'text/csv;charset=utf-8' });
    var url = URL.createObjectURL(blob), a = document.createElement('a');
    a.href = url; a.download = name;
    document.body.appendChild(a); a.click(); document.body.removeChild(a);
    window.setTimeout(function () { URL.revokeObjectURL(url); }, 1500);
  }
  $('exportMatching').addEventListener('click', function () { download(matchedNow, 'students-matching.csv'); });
  $('exportSelected').addEventListener('click', function () {
    download(Array.prototype.filter.call(body.rows, function (r) { return selected[r.dataset.id]; }), 'students-selected.csv');
  });

  // ---- keep in step when instant-delete hides, restores or removes a row ----
  var observer = null;
  if (window.MutationObserver) {
    observer = new MutationObserver(function () { if (!busy) { schedule(); } });
    observer.observe(body, { childList: true, attributes: true, attributeFilter: ['hidden'], subtree: true });
  }

  render();
})();
