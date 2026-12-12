/* ClassVoice shell helpers (S-14): mobile menu, active navigation link, password show/hide, live password hints.
   Display only. No form value, action, field name or CSRF token is changed. External file because CSP forbids inline scripts. */
(function () {
  'use strict';
  document.documentElement.classList.add('js');

  function ready(fn) {
    if (document.readyState === 'loading') { document.addEventListener('DOMContentLoaded', fn); } else { fn(); }
  }

  ready(function () {
    // 1. Mobile menu
    var toggle = document.querySelector('.menu-toggle'), nav = document.getElementById('site-nav');
    if (toggle && nav) {
      toggle.addEventListener('click', function () {
        var open = toggle.getAttribute('aria-expanded') !== 'true';
        toggle.setAttribute('aria-expanded', open ? 'true' : 'false');
        nav.classList.toggle('open', open);
      });
      document.addEventListener('keydown', function (e) {
        if (e.key === 'Escape' && nav.classList.contains('open')) {
          nav.classList.remove('open');
          toggle.setAttribute('aria-expanded', 'false');
          toggle.focus();
        }
      });
    }

    // 2. Active navigation link: longest matching path wins; links marked data-exact match only themselves
    if (nav) {
      var path = location.pathname.replace(/\/+$/, '') || '/', best = null, bestLen = -1;
      Array.prototype.forEach.call(nav.querySelectorAll('a.navlink'), function (a) {
        var p = (a.getAttribute('href') || '').split('?')[0].replace(/\/+$/, '');
        if (!p) { return; }
        var hit = a.hasAttribute('data-exact') ? path === p : (path === p || path.indexOf(p + '/') === 0);
        if (hit && p.length > bestLen) { best = a; bestLen = p.length; }
      });
      if (best) { best.setAttribute('aria-current', 'page'); }
    }

    // 3. Password show/hide on every password field
    Array.prototype.forEach.call(document.querySelectorAll('input[type="password"]'), function (input) {
      if (input.closest('.pw-field') || input.hasAttribute('data-no-toggle')) { return; }
      var wrap = document.createElement('span');
      wrap.className = 'pw-field';
      input.parentNode.insertBefore(wrap, input);
      wrap.appendChild(input);
      var b = document.createElement('button');
      b.type = 'button';
      b.className = 'pw-toggle';
      b.textContent = 'Show';
      b.setAttribute('aria-label', 'Show password');
      b.setAttribute('aria-pressed', 'false');
      b.addEventListener('click', function () {
        var show = input.type === 'password';
        input.type = show ? 'text' : 'password';
        b.textContent = show ? 'Hide' : 'Show';
        b.setAttribute('aria-label', show ? 'Hide password' : 'Show password');
        b.setAttribute('aria-pressed', show ? 'true' : 'false');
      });
      wrap.appendChild(b);
    });

    // 4. Live password hints (advice only; the server stays the judge)
    var rules = document.querySelector('[data-pw-rules]');
    if (rules) {
      var np = document.getElementById('newPassword'), cp = document.getElementById('confirmPassword'), cur = document.getElementById('currentPassword');
      var test = {
        len: function () { return np.value.length >= 10 && np.value.length <= 100; },
        diff: function () { return !cur || (np.value.length > 0 && np.value !== cur.value); },
        match: function () { return np.value.length > 0 && np.value === cp.value; }
      };
      var update = function () {
        Array.prototype.forEach.call(rules.querySelectorAll('[data-rule]'), function (li) {
          var ok = test[li.getAttribute('data-rule')]();
          li.classList.toggle('met', ok);
          li.querySelector('.rule-mark').textContent = ok ? '\u2713' : '\u25CB';
        });
      };
      if (np && cp) {
        [np, cp, cur].forEach(function (el) { if (el) { el.addEventListener('input', update); } });
        update();
      }
    }
  });
})();
