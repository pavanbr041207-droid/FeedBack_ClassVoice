/* Copy link and native share buttons for the session share page. No data leaves the page. */
document.addEventListener('DOMContentLoaded', function () {
  document.querySelectorAll('[data-copy]').forEach(function (btn) {
    btn.addEventListener('click', function () {
      var text = btn.getAttribute('data-copy');
      var done = function () { btn.textContent = 'Copied'; };
      if (navigator.clipboard && navigator.clipboard.writeText) {
        navigator.clipboard.writeText(text).then(done);
      } else {
        var field = document.getElementById('shareUrl');
        if (field) { field.select(); document.execCommand('copy'); done(); }
      }
    });
  });
  document.querySelectorAll('[data-share-url]').forEach(function (btn) {
    if (!navigator.share) { return; }
    btn.hidden = false;
    btn.addEventListener('click', function () {
      navigator.share({ title: btn.getAttribute('data-share-title'), url: btn.getAttribute('data-share-url') });
    });
  });
});
