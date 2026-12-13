/* ClassVoice demo pages (S-15): copy buttons and native Share on the "session created" page.
   Display only. Nothing is sent anywhere. External file because CSP forbids inline scripts.
   Buttons: [data-copy="text"] copies that text; optional data-copy-from="inputId" is the fallback field.
            [data-share-url] is shown only when the browser supports navigator.share. */
(function () {
  'use strict';

  function ready(fn) {
    if (document.readyState === 'loading') { document.addEventListener('DOMContentLoaded', fn); } else { fn(); }
  }

  function legacyCopy(text, fromId) {
    var field = fromId ? document.getElementById(fromId) : null, temp = null;
    if (!field) {
      temp = document.createElement('textarea');
      temp.className = 'copy-ghost';
      temp.setAttribute('readonly', '');
      temp.value = text;
      document.body.appendChild(temp);
      field = temp;
    }
    field.focus();
    field.select();
    var ok = false;
    try { ok = document.execCommand('copy'); } catch (e) { ok = false; }
    if (temp) { document.body.removeChild(temp); }
    return ok;
  }

  ready(function () {
    // Click in a read-only field selects all, so the link can also be copied by hand
    Array.prototype.forEach.call(document.querySelectorAll('input[readonly]'), function (input) {
      input.addEventListener('focus', function () { input.select(); });
    });

    Array.prototype.forEach.call(document.querySelectorAll('[data-copy]'), function (btn) {
      var label = btn.textContent, timer = null;
      btn.addEventListener('click', function () {
        var text = btn.getAttribute('data-copy') || '', from = btn.getAttribute('data-copy-from');
        var done = function (ok) {
          btn.textContent = ok ? 'Copied' : 'Press and hold to copy';
          clearTimeout(timer);
          timer = setTimeout(function () { btn.textContent = label; }, 2500);
        };
        if (navigator.clipboard && navigator.clipboard.writeText) {
          navigator.clipboard.writeText(text).then(function () { done(true); }, function () { done(legacyCopy(text, from)); });
        } else {
          done(legacyCopy(text, from));
        }
      });
    });

    Array.prototype.forEach.call(document.querySelectorAll('[data-share-url]'), function (btn) {
      if (!navigator.share) { return; }
      btn.hidden = false;
      btn.addEventListener('click', function () {
        navigator.share({ title: btn.getAttribute('data-share-title') || 'ClassVoice', url: btn.getAttribute('data-share-url') })
          .catch(function () { /* the person closed the share sheet */ });
      });
    });
  });
})();
