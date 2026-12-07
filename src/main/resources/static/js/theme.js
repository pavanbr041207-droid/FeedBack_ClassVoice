/* ClassVoice theme: reads the saved admin choice from <meta name="appearance"> and sets data-* attributes
   on <html> before the first paint. External file because CSP forbids inline scripts. Safe values only.
   Code format: palette|bg|style|glass|corners|buttons|textSize|font|hover|layout[|main|accent|deep|soft|tint]
   Palettes 1-20 are built in (CSS). Palettes 21-40 are the admin's own colours, applied here as CSS variables. */
(function () {
  var keys = ['pal', 'bg', 'style', 'glass', 'corners', 'buttons', 'text', 'font', 'hover', 'layout'];
  var def = ['1', 'cream', 'glass', '60', 'classic', 'match', '110', '7', 'sweep', 'open'];
  var HEX = /^#[0-9A-Fa-f]{6}$/;
  function rgb(h) { return [1, 3, 5].map(function (i) { return parseInt(h.substr(i, 2), 16); }); }
  function mix(a, b, k) {
    var x = rgb(a), y = rgb(b);
    return '#' + x.map(function (v, i) { return ('0' + Math.round(v + (y[i] - v) * k).toString(16)).slice(-2); }).join('').toUpperCase();
  }
  function paint(el, c) {  // c = {main, accent, deep, soft, tint}; empty deep/soft/tint are derived
    var s = el.style, m = c.main, a = c.accent;
    s.setProperty('--primary', m);
    s.setProperty('--primary-soft', c.soft || mix(m, '#FFFFFF', 0.14));
    s.setProperty('--primary-deep', c.deep || mix(m, '#000000', 0.38));
    s.setProperty('--primary-hover', mix(m, '#000000', 0.25));
    s.setProperty('--primary-tint', mix(m, '#FFFFFF', 0.92));
    s.setProperty('--link', mix(m, '#FFFFFF', 0.12));
    s.setProperty('--accent', a);
    s.setProperty('--wash', mix(a, '#FFFFFF', 0.78));
    s.setProperty('--tint', c.tint || mix(mix('#FAF7F2', a, 0.2), '#FFFFFF', 0.25));
  }
  window.CVTheme = { mix: mix, paint: paint, HEX: HEX };

  var m = document.querySelector('meta[name="appearance"]');
  var v = ((m && m.getAttribute('content')) || '').split('|');
  var d = document.documentElement;
  var good = v.length === 10 || v.length === 15;
  keys.forEach(function (k, i) {
    var x = good ? v[i] : def[i];
    d.setAttribute('data-' + k, /^[a-z0-9]{1,8}$/.test(x) ? x : def[i]);
  });
  var pal = parseInt(d.getAttribute('data-pal'), 10);
  if (pal > 20) {
    var c = { main: v[10], accent: v[11], deep: v[12] || '', soft: v[13] || '', tint: v[14] || '' };
    if (v.length === 15 && pal <= 40 && HEX.test(c.main) && HEX.test(c.accent)
        && (!c.deep || HEX.test(c.deep)) && (!c.soft || HEX.test(c.soft)) && (!c.tint || HEX.test(c.tint))) {
      paint(d, c);
    } else {
      d.setAttribute('data-pal', def[0]);  // broken custom colours: show the default palette
    }
  }
})();
