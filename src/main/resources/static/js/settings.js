/* College settings (S-14): preview the chosen logo file before upload. Display only; the upload is the normal form post. */
(function () {
  'use strict';
  var input = document.getElementById('logo');
  if (!input || !window.FileReader) { return; }
  input.addEventListener('change', function () {
    var f = input.files && input.files[0];
    if (!f || !/^image\/(png|jpeg)$/.test(f.type)) { return; }
    var rd = new FileReader();
    rd.onload = function () {
      var img = document.getElementById('logoPreview');
      var empty = document.getElementById('logoEmpty');
      if (!img) {
        img = document.createElement('img');
        img.id = 'logoPreview';
        img.className = 'logo';
        img.alt = 'Selected logo preview';
        if (empty && empty.parentNode) { empty.parentNode.insertBefore(img, empty); }
      }
      if (empty) { empty.hidden = true; }
      img.src = String(rd.result);   // data: URL, allowed by the site's content security policy
    };
    rd.readAsDataURL(f);
  });
})();
