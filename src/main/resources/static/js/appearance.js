/* Admin Appearance page. (1) live preview of the chosen settings, (2) "My own colours" colour studio.
   Display only: nothing is saved until the admin submits a form. */
document.addEventListener('DOMContentLoaded', function () {
  var form = document.getElementById('apForm'), box = document.getElementById('apPreview');
  if (!form || !box) { return; }
  var T = window.CVTheme, byId = function (i) { return document.getElementById(i); };
  var map = { palette: 'pal', bg: 'bg', style: 'style', glass: 'glass', corners: 'corners', buttons: 'buttons', textSize: 'text', font: 'font', hover: 'hover', layout: 'layout' };
  var PROPS = ['--primary', '--primary-soft', '--primary-deep', '--primary-hover', '--primary-tint', '--link', '--accent', '--wash', '--tint'];

  function val(name) {
    var el = form.elements[name];
    if (!el) { return null; }
    if (el.length !== undefined && !el.options) {
      for (var i = 0; i < el.length; i++) { if (el[i].checked) { return el[i].value; } }
      return null;
    }
    return el.value;
  }
  function clearColours(el) { PROPS.forEach(function (p) { el.style.removeProperty(p); }); }
  function update() {
    Object.keys(map).forEach(function (n) { var v = val(n); if (v !== null) { box.setAttribute('data-' + map[n], v); } });
    var glass = form.elements.glass, solid = val('style') === 'solid';
    glass.disabled = solid;
    byId('apGlassOut').textContent = solid ? 'off' : glass.value + '%';
    byId('apTextOut').textContent = form.elements.textSize.value + '%';
    var chosen = form.querySelector('input[name="palette"]:checked');
    var names = byId('apPalName');
    if (names && chosen) { names.textContent = (chosen.getAttribute('data-name') ? chosen.value + '. ' + chosen.getAttribute('data-name') : chosen.value); }
    if (chosen && +chosen.value > 20 && T && !window.__ccEditing) {
      T.paint(box, { main: chosen.getAttribute('data-main'), accent: chosen.getAttribute('data-accent'), deep: chosen.getAttribute('data-deep') || '', soft: chosen.getAttribute('data-soft') || '', tint: chosen.getAttribute('data-tint') || '' });
    } else if (!window.__ccEditing && !(chosen && +chosen.value > 20)) { clearColours(box); }
  }
  form.addEventListener('input', update);
  form.addEventListener('change', update);
  update();

  // ---------- swatch dots (CSP blocks inline styles, so colours are set from data attributes) ----------
  function dots(el, c) {
    var i = el.querySelectorAll('i'), main = c.main, d = c.deep || (main && T.mix(main, '#000000', 0.38)), s = c.soft || (main && T.mix(main, '#FFFFFF', 0.14)),
        t = c.tint || (c.accent && T.mix(T.mix('#FAF7F2', c.accent, 0.2), '#FFFFFF', 0.25));
    [d, main, s, c.accent, t].forEach(function (col, k) { i[k].style.background = col || 'transparent'; });
  }
  document.querySelectorAll('[data-dots]').forEach(function (d) {
    var host = d.closest('[data-main], label') || d.parentNode, src = host.hasAttribute('data-main') ? host : host.querySelector('[data-main]');
    if (src && src.getAttribute('data-main')) {
      dots(d, { main: src.getAttribute('data-main'), accent: src.getAttribute('data-accent'), deep: src.getAttribute('data-deep'), soft: src.getAttribute('data-soft'), tint: src.getAttribute('data-tint') });
    }
  });

  // ---------- colour studio (lives inside the colour template list) ----------
  var wheel = byId('ccWheel'), panel = byId('ccPanel');
  if (!wheel || !panel || !T) { return; }
  var ROLES = [['main', 'Main'], ['accent', 'Accent'], ['deep', 'Deep'], ['soft', 'Soft'], ['tint', 'Page tint']];
  var C = { main: '', accent: '', deep: '', soft: '', tint: '' }, cur = 'main', H = 0, S = 1, V = 1, newBtn = byId('apNew');
  function lum(h) {
    var a = [1, 3, 5].map(function (i) { var v = parseInt(h.substr(i, 2), 16) / 255; return v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4); });
    return 0.2126 * a[0] + 0.7152 * a[1] + 0.0722 * a[2];
  }
  function cr(a, b) { var x = lum(a), y = lum(b); if (x < y) { var t = x; x = y; y = t; } return (x + 0.05) / (y + 0.05); }
  function toHex(a) { return '#' + a.map(function (v) { return ('0' + Math.max(0, Math.min(255, Math.round(v))).toString(16)).slice(-2); }).join('').toUpperCase(); }
  function hsv2hex(h, s, v) {
    var c = v * s, x = c * (1 - Math.abs((h / 60) % 2 - 1)), m = v - c, r, g, b;
    if (h < 60) { r = c; g = x; b = 0; } else if (h < 120) { r = x; g = c; b = 0; } else if (h < 180) { r = 0; g = c; b = x; }
    else if (h < 240) { r = 0; g = x; b = c; } else if (h < 300) { r = x; g = 0; b = c; } else { r = c; g = 0; b = x; }
    return toHex([(r + m) * 255, (g + m) * 255, (b + m) * 255]);
  }
  function hex2hsv(hh) {
    var a = [1, 3, 5].map(function (i) { return parseInt(hh.substr(i, 2), 16) / 255; }), mx = Math.max.apply(0, a), mn = Math.min.apply(0, a), d = mx - mn, h = 0;
    if (d) { if (mx === a[0]) { h = 60 * (((a[1] - a[2]) / d) % 6); } else if (mx === a[1]) { h = 60 * ((a[2] - a[0]) / d + 2); } else { h = 60 * ((a[0] - a[1]) / d + 4); } }
    if (h < 0) { h += 360; }
    return [h, mx ? d / mx : 0, mx];
  }
  function derive() {
    var m = C.main || '#6D1F2F';
    return { deep: C.deep || T.mix(m, '#000000', 0.38), soft: C.soft || T.mix(m, '#FFFFFF', 0.14) };
  }
  function boxes() {
    var el = byId('ccBoxes'); el.innerHTML = '';
    ROLES.forEach(function (r) {
      var b = document.createElement('button'); b.type = 'button'; b.className = 'cc-box' + (C[r[0]] ? ' set' : ''); b.setAttribute('aria-pressed', cur === r[0]);
      var auto = (r[0] === 'deep' || r[0] === 'soft' || r[0] === 'tint') && !C[r[0]] && C.main && C.accent;
      var shown = C[r[0]] || (auto ? (r[0] === 'tint' ? T.mix(T.mix('#FAF7F2', C.accent, 0.2), '#FFFFFF', 0.25) : derive()[r[0]]) : '');
      if (shown) { b.style.background = shown; b.style.color = lum(shown) > 0.4 ? '#111' : '#fff'; }
      b.innerHTML = '<b>' + r[1] + '</b><span>' + (C[r[0]] || (auto ? 'Auto' : 'Empty')) + '</span>';
      b.setAttribute('aria-label', r[1] + ' ' + (C[r[0]] || (auto ? 'automatic' : 'empty')));
      b.onclick = function () { pick(r[0]); };
      el.appendChild(b);
    });
  }
  function pick(r) {
    cur = r; var c = C[r];
    if (c) { var t = hex2hsv(c); H = t[0]; S = t[1]; V = t[2]; }
    byId('ccBr').value = Math.round(V * 100); byId('ccHex').value = c || '';
    thumb(); boxes();
  }
  function thumb() {
    var rad = wheel.clientWidth / 2, a = H * Math.PI / 180, th = byId('ccThumb');
    th.style.left = (rad + Math.cos(a - Math.PI / 2) * S * rad) + 'px'; th.style.top = (rad + Math.sin(a - Math.PI / 2) * S * rad) + 'px';
    wheel.style.setProperty('--dim', (1 - V).toFixed(2));
  }
  function check() {
    var el = byId('ccChk'); el.innerHTML = ''; var m = C.main, a = C.accent;
    if (!m || !a) { el.innerHTML = '<div class="cc-c"><span>Fill Main and Accent to check readability.</span></div>'; return ['empty']; }
    var d = derive().deep, L = [['White text on Main', cr('#FFFFFF', m), 4.5], ['Dark text on Accent', cr('#231F20', a), 4.5], ['Accent on Deep (small caps)', cr(a, d), 3]], bad = [];
    L.forEach(function (x) {
      var ok = x[1] >= x[2]; if (!ok) { bad.push(x[0]); }
      var c = document.createElement('div'); c.className = 'cc-c ' + (ok ? 'ok' : 'bad');
      c.innerHTML = '<span>' + x[0] + '</span><b>' + x[1].toFixed(1) + ':1 ' + (ok ? 'OK' : 'too low') + '</b>'; el.appendChild(c);
    });
    return bad;
  }
  function render() {
    if (C.main && C.accent) { window.__ccEditing = true; T.paint(box, { main: C.main, accent: C.accent, deep: C.deep, soft: C.soft, tint: C.tint }); }
    check(); boxes();
  }
  function fromWheel(e) {
    var r = wheel.getBoundingClientRect(), x = e.clientX - r.left - r.width / 2, y = e.clientY - r.top - r.height / 2, rad = r.width / 2, d = Math.min(Math.sqrt(x * x + y * y), rad);
    var ang = Math.atan2(y, x) * 180 / Math.PI + 90; if (ang < 0) { ang += 360; }
    H = ang; S = d / rad; C[cur] = hsv2hex(H, S, V); byId('ccHex').value = C[cur]; thumb(); render();
  }
  var drag = false;
  wheel.addEventListener('pointerdown', function (e) { drag = true; wheel.setPointerCapture(e.pointerId); fromWheel(e); });
  wheel.addEventListener('pointermove', function (e) { if (drag) { fromWheel(e); } });
  wheel.addEventListener('pointerup', function () { drag = false; });
  wheel.addEventListener('keydown', function (e) {
    var k = e.key;
    if (k === 'ArrowLeft') { H = (H + 354) % 360; } else if (k === 'ArrowRight') { H = (H + 6) % 360; } else if (k === 'ArrowUp') { S = Math.min(1, S + 0.05); } else if (k === 'ArrowDown') { S = Math.max(0, S - 0.05); } else { return; }
    e.preventDefault(); C[cur] = hsv2hex(H, S, V); byId('ccHex').value = C[cur]; thumb(); render();
  });
  byId('ccBr').addEventListener('input', function () { V = this.value / 100; C[cur] = hsv2hex(H, S, V); byId('ccHex').value = C[cur]; thumb(); render(); });
  byId('ccHex').addEventListener('input', function () {
    var v = this.value.trim(); if (v && v[0] !== '#') { v = '#' + v; }
    if (T.HEX.test(v)) { C[cur] = v.toUpperCase(); var t = hex2hsv(C[cur]); H = t[0]; S = t[1]; V = t[2]; byId('ccBr').value = Math.round(V * 100); thumb(); render(); }
  });
  byId('ccFix').addEventListener('click', function () {
    if (!C.main || !C.accent) { return; }
    var t = hex2hsv(C.main), n = 0; while (cr('#FFFFFF', hsv2hex(t[0], t[1], t[2])) < 4.5 && n++ < 80) { t[2] = Math.max(0.1, t[2] - 0.02); }
    C.main = hsv2hex(t[0], t[1], t[2]);
    var u = hex2hsv(C.accent), k = 0; while (cr('#231F20', hsv2hex(u[0], u[1], u[2])) < 4.5 && k++ < 80) { u[2] = Math.min(1, u[2] + 0.02); u[1] = Math.max(0, u[1] - 0.015); }
    C.accent = hsv2hex(u[0], u[1], u[2]);
    var dp = derive().deep, z = 0; while (cr(C.accent, dp) < 3 && z++ < 20) { dp = T.mix(dp, '#000000', 0.12); }
    if (dp !== derive().deep) { C.deep = dp; }
    pick(cur); render();
  });
  function openPanel(slot, c) {
    C = { main: c.main || '', accent: c.accent || '', deep: c.deep || '', soft: c.soft || '', tint: c.tint || '' };
    byId('ccSlot').value = slot; byId('ccName').value = c.name || ''; byId('ccMsg').textContent = '';
    panel.hidden = false; pick('main'); window.__ccEditing = false;
    if (C.main && C.accent) { render(); }
  }
  function closePanel() { panel.hidden = true; window.__ccEditing = false; if (newBtn) { newBtn.setAttribute('aria-pressed', 'false'); } }
  function fromRadio(r) {
    return { main: r.getAttribute('data-main'), accent: r.getAttribute('data-accent'), deep: r.getAttribute('data-deep'), soft: r.getAttribute('data-soft'), tint: r.getAttribute('data-tint'), name: r.getAttribute('data-cname') };
  }
  // choosing a tile: a built-in palette closes the studio, one of "my colours" opens it with its colours
  form.addEventListener('change', function (e) {
    if (!e.target || e.target.name !== 'palette') { return; }
    if (newBtn) { newBtn.setAttribute('aria-pressed', 'false'); }
    if (+e.target.value > 20) { openPanel(e.target.getAttribute('data-slot'), fromRadio(e.target)); } else { closePanel(); update(); }
  });
  if (newBtn) {
    newBtn.addEventListener('click', function () {
      var empty = document.querySelector('[data-empty-slot]');
      if (!empty) { alert('All 20 places are full. Delete one of your templates first.'); return; }
      form.querySelectorAll('input[name="palette"]').forEach(function (r) { r.checked = false; });
      newBtn.setAttribute('aria-pressed', 'true'); openPanel(empty.getAttribute('data-empty-slot'), {});
    });
  }
  byId('ccClear').addEventListener('click', function () { openPanel(byId('ccSlot').value, {}); clearColours(box); window.__ccEditing = false; });
  // delete (two taps: first shows "Delete?", second deletes)
  document.querySelectorAll('.ap-del').forEach(function (b) {
    var timer;
    b.addEventListener('click', function () {
      if (b.classList.contains('sure')) { byId('ccDelSlot').value = b.getAttribute('data-slot'); byId('ccDel').requestSubmit ? byId('ccDel').requestSubmit() : byId('ccDel').submit(); return; }
      b.classList.add('sure'); b.innerHTML = 'Delete?'; clearTimeout(timer);
      timer = setTimeout(function () { b.classList.remove('sure'); b.innerHTML = '&times;'; }, 3500);
    });
  });
  var cf = byId('ccForm');
  cf.addEventListener('submit', function (e) {
    var bad = check(), msg = byId('ccMsg');
    if (bad.length) { e.preventDefault(); msg.textContent = bad[0] === 'empty' ? 'Fill Main and Accent first.' : 'Some text would be hard to read. Press Make readable.'; return; }
    ['main', 'accent', 'deep', 'soft', 'tint'].forEach(function (k) { cf.elements[k].value = C[k] || ''; });
    try { sessionStorage.setItem('cvSlot', byId('ccSlot').value); } catch (x) { /* ignore */ }
    msg.textContent = '';
  });
  // the Enter key in the colour box must not apply the whole form
  byId('ccHex').addEventListener('keydown', function (e) { if (e.key === 'Enter') { e.preventDefault(); } });
  // after saving, the new template is already in the list: select it so the preview shows it
  try {
    var slot = sessionStorage.getItem('cvSlot');
    if (slot && /customSaved/.test(location.search)) {
      sessionStorage.removeItem('cvSlot');
      var r = form.querySelector('input[name="palette"][value="' + (20 + parseInt(slot, 10)) + '"]');
      if (r) { r.checked = true; r.dispatchEvent(new Event('change', { bubbles: true })); }
    }
  } catch (x) { /* ignore */ }
  var chosen0 = form.querySelector('input[name="palette"]:checked');
  if (chosen0 && +chosen0.value > 20) { openPanel(chosen0.getAttribute('data-slot'), fromRadio(chosen0)); }
});
