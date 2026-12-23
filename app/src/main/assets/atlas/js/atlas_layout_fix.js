/* 议题 #2 布局补丁：给 #atlas-shell 一个真实像素高度，杜绝视口单位塌陷白屏。
   全部为本地计算，不发任何网络请求；老 WebView 用 ES5 写法。 */
(function () {
  function shell() { return document.getElementById('atlas-shell'); }
  function apply() {
    var h = window.innerHeight || document.documentElement.clientHeight || 0;
    if (h > 0) {
      document.documentElement.style.setProperty('--atlas-vh', h + 'px');
      var s = shell();
      if (s) {
        var r = s.getBoundingClientRect();
        if (!r.height || r.height < 100) {
          s.style.height = h + 'px';
          s.style.minHeight = h + 'px';
        }
      }
    }
    var svg = document.getElementById('atlas-svg');
    if (svg && !svg.getBoundingClientRect().height) { svg.style.minHeight = '200px'; }
    var b = document.body;
    if (b && b.className.indexOf('is-awaiting-snapshot') >= 0) {
      b.className = b.className.replace(/is-awaiting-snapshot/g, '').trim();
    }
    window.__ATLAS_LAYOUT_FIX__ = h;
  }
  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', apply);
  } else { apply(); }
  window.addEventListener('load', apply);
  window.addEventListener('resize', apply);
  window.addEventListener('orientationchange', apply);
  setTimeout(apply, 300);
  setTimeout(apply, 1500);
  setTimeout(apply, 4000);
})();
