/* ClassVoice theme: reads the saved admin choice from <meta name="appearance"> and sets data-* attributes
   on <html> before the first paint. External file because CSP forbids inline scripts. Safe values only. */
(function () {
  var keys = ['pal', 'bg', 'style', 'glass', 'corners', 'buttons', 'text', 'font', 'hover', 'layout'];
  var def = ['2', 'cream', 'glass', '60', 'classic', 'match', '110', '7', 'sweep', 'open'];
  var m = document.querySelector('meta[name="appearance"]');
  var v = ((m && m.getAttribute('content')) || '').split('|');
  var d = document.documentElement;
  keys.forEach(function (k, i) {
    var x = v.length === keys.length ? v[i] : def[i];
    d.setAttribute('data-' + k, /^[a-z0-9]{1,8}$/.test(x) ? x : def[i]);
  });
})();
