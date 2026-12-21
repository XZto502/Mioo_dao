package com.mioo.dao.ui.screens.usersystem

import android.webkit.JavascriptInterface
import androidx.annotation.Keep

@Keep
class UserSystemJsBridge(
    private val bridgeToken: String,
    private val isAllowedOrigin: () -> Boolean,
    private val onMain: (() -> Unit) -> Unit,
    private val callbacks: Callbacks
) {
    interface Callbacks {
        fun onExportQrFound(qrSrc: String)
        fun onCookieListScanned(exportUrlsJson: String)
        fun onBatchSyncProgress(completed: Int, total: Int)
        fun onBatchSyncFinished(qrSrcsJson: String, failedCount: Int)
        fun onSwitchCookieExportFetched(html: String, error: String)
        fun onAuthRedirectStarted()
    }

    @JavascriptInterface
    fun onExportQrFound(token: String, qrSrc: String) {
        if (token != bridgeToken) return
        onMain {
            if (isAllowedOrigin()) callbacks.onExportQrFound(qrSrc)
        }
    }

    @JavascriptInterface
    fun onCookieListScanned(token: String, exportUrlsJson: String) {
        if (token != bridgeToken) return
        onMain {
            if (isAllowedOrigin()) callbacks.onCookieListScanned(exportUrlsJson)
        }
    }

    @JavascriptInterface
    fun onBatchSyncProgress(token: String, completed: Int, total: Int) {
        if (token != bridgeToken) return
        onMain {
            if (isAllowedOrigin()) callbacks.onBatchSyncProgress(completed, total)
        }
    }

    @JavascriptInterface
    fun onBatchSyncFinished(token: String, qrSrcsJson: String, failedCount: Int) {
        if (token != bridgeToken) return
        onMain {
            if (isAllowedOrigin()) callbacks.onBatchSyncFinished(qrSrcsJson, failedCount)
        }
    }

    @JavascriptInterface
    fun onSwitchCookieExportFetched(token: String, html: String, error: String) {
        if (token != bridgeToken) return
        onMain {
            if (isAllowedOrigin()) callbacks.onSwitchCookieExportFetched(html, error)
        }
    }

    @JavascriptInterface
    fun onAuthRedirectStarted(token: String) {
        if (token != bridgeToken) return
        onMain {
            if (isAllowedOrigin()) callbacks.onAuthRedirectStarted()
        }
    }
}

fun buildPageInspectAndEnhanceScript(
    bridgeToken: String,
    importedNamesJson: String
): String {
    val tokenJs = escapeJsString(bridgeToken)
    val namesJs = escapeJsString(importedNamesJson)
    return """
(function() {
  var token = $tokenJs;
  var bridge = window.MiooUserSystem;
  var importedNames = [];
  try { importedNames = JSON.parse($namesJs); } catch (e) {}

  // 1. Detect unauthenticated ThinkPHP jump screen and redirect immediately
  var msgBox = document.querySelector('.system-message');
  if (msgBox) {
    var errEl = msgBox.querySelector('.error');
    var linkEl = msgBox.querySelector('#href');
    var errText = errEl ? (errEl.textContent || '') : '';
    var href = linkEl ? (linkEl.getAttribute('href') || '') : '';
    if (errText.indexOf('没有权限访问') >= 0 && href.toLowerCase().indexOf('/member/user/index/login') >= 0) {
      if (bridge && bridge.onAuthRedirectStarted) bridge.onAuthRedirectStarted(token);
      window.location.replace(href);
      return;
    }
  }

  var path = (window.location.pathname || '').toLowerCase();

  // 2. Cookie export page: extract qrcode.php src and replace broken http:// image
  if (path.indexOf('/member/user/cookie/export/') === 0) {
    var imgs = document.querySelectorAll('img[src*="qrcode.php"]');
    if (imgs && imgs.length > 0) {
      var img = imgs[0];
      var src = img.getAttribute('src') || img.src || '';
      if (src && bridge && bridge.onExportQrFound) {
        bridge.onExportQrFound(token, src);
      }
      img.style.display = 'none';
      var parent = img.parentElement;
      if (parent && !parent.querySelector('.mioo-qr-replaced-card')) {
        var card = document.createElement('div');
        card.className = 'mioo-qr-replaced-card';
        card.textContent = '喵岛已自动识别此饼干，点击底部按钮即可一键导入';
        parent.insertBefore(card, img.nextSibling);
      }
    }
  }

  // 3. Cookie list page: scan export links & decorate already-imported rows
  if (path.indexOf('/member/user/cookie/index') === 0) {
    var links = document.querySelectorAll('a[href*="/Member/User/Cookie/export/id/"], a[href*="/member/user/cookie/export/id/"]');
    var seen = {};
    var urls = [];
    for (var i = 0; i < links.length; i++) {
      var u = links[i].href;
      if (u && !seen[u]) {
        seen[u] = true;
        urls.push(u);
      }
    }
    if (bridge && bridge.onCookieListScanned) {
      bridge.onCookieListScanned(token, JSON.stringify(urls));
    }
    applyImportedBadges(importedNames);
  }

  function applyImportedBadges(names) {
    var nameSet = {};
    for (var i = 0; i < names.length; i++) {
      if (names[i]) nameSet[String(names[i]).trim()] = true;
    }
    var rows = document.querySelectorAll('table tr');
    for (var r = 0; r < rows.length; r++) {
      var tr = rows[r];
      if (!tr.querySelector('a[href*="/export/id/"], a[href*="/Cookie/export/id/"]')) continue;
      var old = tr.querySelectorAll('.mioo-imported-badge');
      for (var k = 0; k < old.length; k++) old[k].parentNode.removeChild(old[k]);
      var cells = tr.querySelectorAll('td');
      for (var c = 0; c < cells.length; c++) {
        var txt = (cells[c].textContent || '').trim();
        if (txt && nameSet[txt]) {
          var badge = document.createElement('span');
          badge.className = 'mioo-imported-badge';
          badge.textContent = '已导入';
          cells[c].appendChild(badge);
          break;
        }
      }
    }
  }
})();
    """.trimIndent()
}

fun buildUpdateImportedBadgesScript(importedNamesJson: String): String {
    val namesJs = escapeJsString(importedNamesJson)
    return """
(function() {
  var path = (window.location.pathname || '').toLowerCase();
  if (path.indexOf('/member/user/cookie/index') !== 0) return;
  var names = [];
  try { names = JSON.parse($namesJs); } catch (e) {}
  var nameSet = {};
  for (var i = 0; i < names.length; i++) {
    if (names[i]) nameSet[String(names[i]).trim()] = true;
  }
  var rows = document.querySelectorAll('table tr');
  for (var r = 0; r < rows.length; r++) {
    var tr = rows[r];
    if (!tr.querySelector('a[href*="/export/id/"], a[href*="/Cookie/export/id/"]')) continue;
    var old = tr.querySelectorAll('.mioo-imported-badge');
    for (var k = 0; k < old.length; k++) old[k].parentNode.removeChild(old[k]);
    var cells = tr.querySelectorAll('td');
    for (var c = 0; c < cells.length; c++) {
      var txt = (cells[c].textContent || '').trim();
      if (txt && nameSet[txt]) {
        var badge = document.createElement('span');
        badge.className = 'mioo-imported-badge';
        badge.textContent = '已导入';
        cells[c].appendChild(badge);
        break;
      }
    }
  }
})();
    """.trimIndent()
}

fun buildBatchSyncScript(
    bridgeToken: String,
    sessionId: Int,
    exportUrlsJson: String
): String {
    val tokenJs = escapeJsString(bridgeToken)
    val urlsJs = escapeJsString(exportUrlsJson)
    return """
(function() {
  var token = $tokenJs;
  var sessionId = $sessionId;
  window.__miooSyncSessionId = sessionId;
  var bridge = window.MiooUserSystem;
  var urls = [];
  try { urls = JSON.parse($urlsJs); } catch (e) {}
  if (!Array.isArray(urls)) urls = [];

  var total = urls.length;
  var qrSrcs = [];
  var failed = 0;
  var idx = 0;

  function extractQr(html) {
    try {
      var doc = new DOMParser().parseFromString(html, 'text/html');
      var img = doc.querySelector('img[src*="qrcode.php"]');
      if (img) {
        var s = img.getAttribute('src') || img.src || '';
        if (s) return s;
      }
    } catch (e) {}
    var m = html.match(/https?:\/\/[^"'<>\s]*qrcode\.php\?[^"'<>\s]+/i);
    return m ? m[0].replace(/&amp;/g, '&') : '';
  }

  function step() {
    if (window.__miooSyncSessionId !== sessionId) return;
    if (idx >= total) {
      if (bridge && bridge.onBatchSyncFinished) {
        bridge.onBatchSyncFinished(token, JSON.stringify(qrSrcs), failed);
      }
      return;
    }
    var url = urls[idx++];
    fetch(url, { credentials: 'same-origin', method: 'GET' })
      .then(function(res) {
        if (!res.ok) throw new Error('HTTP ' + res.status);
        return res.text();
      })
      .then(function(html) {
        var src = extractQr(html);
        if (src) qrSrcs.push(src);
        else failed++;
      })
      .catch(function() {
        failed++;
      })
      .then(function() {
        if (window.__miooSyncSessionId !== sessionId) return;
        if (bridge && bridge.onBatchSyncProgress) {
          bridge.onBatchSyncProgress(token, idx, total);
        }
        setTimeout(step, 120);
      });
  }

  step();
})();
    """.trimIndent()
}

fun buildFetchSingleExportScript(
    bridgeToken: String,
    exportUrl: String
): String {
    val tokenJs = escapeJsString(bridgeToken)
    val urlJs = escapeJsString(exportUrl)
    return """
(function() {
  var token = $tokenJs;
  var url = $urlJs;
  var bridge = window.MiooUserSystem;
  fetch(url, { credentials: 'same-origin', method: 'GET' })
    .then(function(res) {
      if (!res.ok) throw new Error('HTTP ' + res.status);
      return res.text();
    })
    .then(function(html) {
      if (bridge && bridge.onSwitchCookieExportFetched) {
        bridge.onSwitchCookieExportFetched(token, html, '');
      }
    })
    .catch(function(err) {
      if (bridge && bridge.onSwitchCookieExportFetched) {
        bridge.onSwitchCookieExportFetched(token, '', String(err || '网络错误'));
      }
    });
})();
    """.trimIndent()
}

fun buildToggleOriginalSidebarScript(): String = """
(function() {
  var nav = document.querySelector('.tpl-left-nav-hover');
  if (!nav) return;
  var cur = window.getComputedStyle(nav).display;
  var willShow = (cur === 'none');
  nav.style.display = willShow ? 'block' : 'none';
  if (willShow) {
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }
})();
""".trimIndent()
