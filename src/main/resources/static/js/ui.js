/* ClassVoice UI helpers: answer progress on the feedback form, count-up on dashboard numbers, copy-link tick.
   Display only. Nothing is sent anywhere and no form value is changed. */
document.addEventListener('DOMContentLoaded', function () {
  var calm = window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;

  // 1. Progress bar on the student feedback form
  var form = document.querySelector('form[action*="/review"]');
  if (form) {
    var items = Array.prototype.filter.call(form.querySelectorAll('.q'), function (q) {
      return q.querySelector('input[type=radio], textarea');
    });
    if (items.length) {
      var bar = document.createElement('div');
      bar.className = 'progress';
      bar.setAttribute('role', 'status');
      bar.innerHTML = '<span class="progress-text"></span><span class="progress-track"><span class="progress-fill"></span></span>';
      form.insertBefore(bar, form.firstChild);
      var text = bar.querySelector('.progress-text'), fill = bar.querySelector('.progress-fill');
      var update = function () {
        var done = items.filter(function (q) {
          var r = q.querySelectorAll('input[type=radio]');
          if (r.length) { return Array.prototype.some.call(r, function (i) { return i.checked; }); }
          var t = q.querySelector('textarea');
          return t && t.value.trim().length > 0;
        }).length;
        text.textContent = done + ' of ' + items.length + ' answered';
        fill.style.width = Math.round(done * 100 / items.length) + '%';
      };
      form.addEventListener('change', update);
      form.addEventListener('input', update);
      update();
    }
  }

  // 2. Count-up on dashboard and report numbers
  if (!calm) {
    document.querySelectorAll('.stat-n').forEach(function (el) {
      var m = /^(\d+(?:\.\d+)?)(%?)$/.exec(el.textContent.trim());
      if (!m || parseFloat(m[1]) === 0) { return; }
      var end = parseFloat(m[1]), dec = (m[1].split('.')[1] || '').length, suffix = m[2], start = null;
      var step = function (t) {
        if (start === null) { start = t; }
        var p = Math.min((t - start) / 700, 1), eased = 1 - Math.pow(1 - p, 3);
        el.textContent = (end * eased).toFixed(dec) + suffix;
        if (p < 1) { requestAnimationFrame(step); } else { el.textContent = m[1] + suffix; }
      };
      requestAnimationFrame(step);
    });
  }

  // 4. Tables become cards on phones: label each cell with its column heading (CSS does the rest)
  document.querySelectorAll('.table-wrap').forEach(function (w) {
    var t = w.querySelector('table'), hs = t && t.querySelectorAll('thead th');
    if (!t || !hs || !hs.length) { return; }
    var names = Array.prototype.map.call(hs, function (h) { return h.textContent.trim(); });
    t.querySelectorAll('tbody tr').forEach(function (tr) {
      var i = 0;
      Array.prototype.forEach.call(tr.children, function (td) {
        td.setAttribute('data-label', td.colSpan > 1 ? '' : (names[i] || ''));
        i += td.colSpan || 1;
      });
    });
    w.classList.add('stack');
  });

  // 5. "Go back" links: return to the previous page of this site
  document.querySelectorAll('a[data-back]').forEach(function (a) {
    var ref = document.referrer, same = ref && ref.indexOf(location.origin) === 0;
    a.setAttribute('href', same ? ref : '/');
    a.addEventListener('click', function (e) { if (same && history.length > 1) { e.preventDefault(); history.back(); } });
  });

  // 3. Copy-link tick (share.js does the copying)
  document.querySelectorAll('[data-copy]').forEach(function (b) {
    b.addEventListener('click', function () {
      b.classList.add('copied');
      setTimeout(function () { b.classList.remove('copied'); }, 2500);
    });
  });
});
