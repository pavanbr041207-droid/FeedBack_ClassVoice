/* Live preview on the admin Appearance page. Display only: it changes the preview box,
   nothing is saved until the admin presses "Apply to all pages". */
document.addEventListener('DOMContentLoaded', function () {
  var form = document.getElementById('apForm'), box = document.getElementById('apPreview');
  if (!form || !box) { return; }
  var map = { palette: 'pal', bg: 'bg', style: 'style', glass: 'glass', corners: 'corners', buttons: 'buttons', textSize: 'text', font: 'font', hover: 'hover', layout: 'layout' };
  function val(name) {
    var el = form.elements[name];
    if (!el) { return null; }
    if (el.length !== undefined && !el.options) {  // radio group
      for (var i = 0; i < el.length; i++) { if (el[i].checked) { return el[i].value; } }
      return null;
    }
    return el.value;
  }
  function update() {
    Object.keys(map).forEach(function (n) { var v = val(n); if (v !== null) { box.setAttribute('data-' + map[n], v); } });
    var glass = form.elements.glass, solid = val('style') === 'solid';
    glass.disabled = solid;
    document.getElementById('apGlassOut').textContent = solid ? 'off' : glass.value + '%';
    document.getElementById('apTextOut').textContent = form.elements.textSize.value + '%';
    var pal = val('palette'), names = document.getElementById('apPalName');
    var chosen = form.querySelector('input[name="palette"]:checked');
    if (names && chosen) { names.textContent = pal + '. ' + chosen.getAttribute('data-name'); }
  }
  form.addEventListener('input', update);
  form.addEventListener('change', update);
  update();
});
