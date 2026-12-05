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

  // 3. Copy-link tick (share.js does the copying)
  document.querySelectorAll('[data-copy]').forEach(function (b) {
    b.addEventListener('click', function () {
      b.classList.add('copied');
      setTimeout(function () { b.classList.remove('copied'); }, 2500);
    });
  });
});
