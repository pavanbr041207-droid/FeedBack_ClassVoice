/* Instant delete for the Students and Teachers lists.
   Click Delete: the row slides out, a short Undo toast appears, then the delete is sent. No typing, no page reload.
   Everything is set through the style API (allowed by the site's content security policy), never as inline markup. */
(function () {
  'use strict';

  var DELAY = 5000;
  var pending = [];

  function css(el, props) {
    Object.keys(props).forEach(function (k) { el.style.setProperty(k, props[k]); });
  }

  function box() {
    var b = document.getElementById('cv-toasts');
    if (!b) {
      b = document.createElement('div');
      b.id = 'cv-toasts';
      css(b, { position: 'fixed', left: '50%', bottom: '24px', transform: 'translateX(-50%)', 'z-index': '9999',
        display: 'flex', 'flex-direction': 'column', gap: '8px', 'align-items': 'center', 'max-width': '92vw' });
      document.body.appendChild(b);
    }
    return b;
  }

  function toast(text, undoLabel, onUndo, ms) {
    var t = document.createElement('div');
    t.setAttribute('role', 'status');
    css(t, { background: '#231F20', color: '#FFFFFF', padding: '10px 14px', 'border-radius': '10px',
      'font-size': '0.95rem', 'box-shadow': '0 6px 20px rgba(0,0,0,.25)', display: 'flex', gap: '12px',
      'align-items': 'center', opacity: '0', transition: 'opacity .2s ease' });
    var span = document.createElement('span');
    span.textContent = text;
    t.appendChild(span);
    if (undoLabel) {
      var u = document.createElement('button');
      u.type = 'button';
      u.textContent = undoLabel;
      css(u, { background: 'transparent', color: '#FFD479', border: '0', 'text-decoration': 'underline',
        cursor: 'pointer', 'font-size': 'inherit', padding: '4px 6px' });
      u.addEventListener('click', function () { onUndo(); remove(); });
      t.appendChild(u);
    }
    box().appendChild(t);
    window.setTimeout(function () { t.style.setProperty('opacity', '1'); }, 10);
    var gone = false;
    function remove() {
      if (gone) { return; }
      gone = true;
      t.style.setProperty('opacity', '0');
      window.setTimeout(function () { if (t.parentNode) { t.parentNode.removeChild(t); } }, 250);
    }
    window.setTimeout(remove, ms || DELAY);
    return remove;
  }

  function slideOut(row) {
    css(row, { transition: 'opacity .35s ease, transform .35s ease', opacity: '0', transform: 'translateX(48px)' });
    row._cvHide = window.setTimeout(function () { row.hidden = true; }, 360);
  }

  function bringBack(row) {
    // An Undo (or an error) that arrives before the slide-out finished must cancel the pending hide.
    window.clearTimeout(row._cvHide);
    row.hidden = false;
    css(row, { opacity: '1', transform: 'translateX(0)' });
  }

  function body(form) {
    return new URLSearchParams(new FormData(form));
  }

  function send(item) {
    var idx = pending.indexOf(item);
    if (idx >= 0) { pending.splice(idx, 1); }
    fetch(item.form.action, {
      method: 'POST', body: body(item.form), credentials: 'same-origin',
      headers: { 'X-Requested-With': 'fetch' }
    }).then(function (res) {
      if (res.status === 204 || res.status === 404) {
        if (item.row.parentNode) { item.row.parentNode.removeChild(item.row); }
      } else if (res.status === 409) {
        res.text().then(function (msg) { bringBack(item.row); toast(msg || 'Could not delete.', null, null, 9000); });
      } else {
        bringBack(item.row);
        toast('Could not delete. Please sign in again and retry.', null, null, 9000);
      }
    }).catch(function () {
      bringBack(item.row);
      toast('Network problem: nothing was deleted.', null, null, 9000);
    });
  }

  document.addEventListener('submit', function (e) {
    var form = e.target;
    if (!form || !form.classList || !form.classList.contains('instant-delete')) { return; }
    e.preventDefault();
    var row = form.closest('tr');
    if (!row) { form.submit(); return; }
    var label = form.getAttribute('data-label') || 'item';
    var item = { form: form, row: row, timer: null };
    pending.push(item);
    slideOut(row);
    item.timer = window.setTimeout(function () { send(item); }, DELAY);
    toast('Deleted ' + label, 'Undo', function () {
      window.clearTimeout(item.timer);
      var i = pending.indexOf(item);
      if (i >= 0) { pending.splice(i, 1); }
      bringBack(row);
    }, DELAY);
  });

  // If the page is left before the timer ends, send the delete now so a closed tab never loses the click.
  window.addEventListener('pagehide', function () {
    pending.slice().forEach(function (item) {
      window.clearTimeout(item.timer);
      if (navigator.sendBeacon) { navigator.sendBeacon(item.form.action, body(item.form)); }
    });
    pending = [];
  });
})();
