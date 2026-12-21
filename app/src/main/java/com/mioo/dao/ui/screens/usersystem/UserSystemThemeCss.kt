package com.mioo.dao.ui.screens.usersystem

import java.util.Locale

data class UserSystemWebPalette(
    val pageBgHex: String,
    val cardBgHex: String,
    val inputBgHex: String,
    val stripeBgHex: String,
    val textPrimaryHex: String,
    val textSecondaryHex: String,
    val primaryHex: String,
    val primaryContainerHex: String,
    val onPrimaryContainerHex: String,
    val borderHex: String,
    val isDark: Boolean,
    val bottomSafePaddingDp: Int
)

fun colorToCssHex(argb: Int): String =
    String.format(Locale.US, "#%06X", argb and 0xFFFFFF)

fun colorToCssRgba(argb: Int, alpha: Float): String {
    val r = (argb ushr 16) and 0xFF
    val g = (argb ushr 8) and 0xFF
    val b = argb and 0xFF
    val clamped = alpha.coerceIn(0f, 1f)
    return String.format(Locale.US, "rgba(%d, %d, %d, %.3f)", r, g, b, clamped)
}

fun buildUserSystemInjectedCss(palette: UserSystemWebPalette): String {
    val safeBottom = palette.bottomSafePaddingDp.coerceAtLeast(16)
    val baseCss = """
:root {
  --mioo-primary: ${palette.primaryHex};
  --mioo-primary-container: ${palette.primaryContainerHex};
  --mioo-on-primary-container: ${palette.onPrimaryContainerHex};
  --mioo-border: ${palette.borderHex};
}

html, body {
  height: auto !important;
  min-height: 100% !important;
  overflow: visible !important;
}

body::after {
  content: "";
  display: block;
  width: 100%;
  height: ${safeBottom}px;
  clear: both;
  pointer-events: none;
}

body[data-type="login"],
body[data-type="sendRegister"] {
  background-color: #334054 !important;
  min-height: 100vh !important;
}

/* Hide redundant legacy fixed top header */
header.am-topbar,
.am-topbar.am-topbar-inverse.admin-header {
  display: none !important;
}

.tpl-page-header-fixed {
  margin-top: 0 !important;
  padding-top: 12px !important;
}

.admin-main {
  padding-top: 0 !important;
}

/* Mioo injected components */
.mioo-qr-replaced-card {
  margin: 12px 0 !important;
  padding: 14px 16px !important;
  border-radius: 12px !important;
  background: var(--mioo-primary-container) !important;
  color: var(--mioo-on-primary-container) !important;
  border: 1px solid var(--mioo-border) !important;
  font-size: 14px !important;
  font-weight: 500 !important;
  line-height: 1.5 !important;
  text-align: center !important;
}

.mioo-imported-badge {
  display: inline-block !important;
  margin-left: 6px !important;
  padding: 1px 7px !important;
  border-radius: 999px !important;
  background: var(--mioo-primary-container) !important;
  color: var(--mioo-on-primary-container) !important;
  font-size: 11px !important;
  font-weight: 600 !important;
  line-height: 1.4 !important;
  vertical-align: middle !important;
}
    """.trimIndent()

    if (!palette.isDark) {
        return baseCss
    }

    val darkCss = """
:root {
  color-scheme: dark;
  --mioo-bg: ${palette.pageBgHex};
  --mioo-card: ${palette.cardBgHex};
  --mioo-input: ${palette.inputBgHex};
  --mioo-stripe: ${palette.stripeBgHex};
  --mioo-text: ${palette.textPrimaryHex};
  --mioo-muted: ${palette.textSecondaryHex};
}

html, body {
  background-color: var(--mioo-bg) !important;
  color: var(--mioo-text) !important;
}

.tpl-portlet,
.tpl-portlet-components,
.tpl-left-nav,
.am-panel,
.note,
.note-info,
.am-modal-dialog,
.system-message {
  background-color: var(--mioo-card) !important;
  border-color: var(--mioo-border) !important;
  color: var(--mioo-text) !important;
}

.tpl-portlet-components .portlet-title,
.tpl-portlet-title,
.am-modal-footer {
  border-color: var(--mioo-border) !important;
}

.tpl-portlet-components .portlet-title .caption,
.am-panel-title,
.am-modal-hd,
.am-modal-bd,
.tpl-content-page-title,
.tpl-left-nav-item .nav-link,
.tpl-left-nav-item .nav-link span,
.tpl-left-nav-sub-menu a,
.tpl-left-nav-sub-menu a span,
.system-message .success,
.system-message .error {
  color: var(--mioo-text) !important;
}

.wrapper {
  background-color: transparent !important;
  height: auto !important;
  overflow: visible !important;
}

.am-table > tbody > tr > td,
.am-table > thead > tr > th,
.am-list > li {
  background-color: transparent !important;
  border-color: var(--mioo-border) !important;
  color: var(--mioo-text) !important;
}

.am-table > thead > tr > th {
  color: var(--mioo-muted) !important;
}

.am-table-striped > tbody > tr:nth-child(odd) > td {
  background-color: var(--mioo-stripe) !important;
}

.am-pagination > li > a,
.am-pagination > li > span {
  background-color: var(--mioo-card) !important;
  border-color: var(--mioo-border) !important;
  color: var(--mioo-text) !important;
}

input,
select,
textarea {
  background-color: var(--mioo-input) !important;
  border-color: var(--mioo-border) !important;
  color: var(--mioo-text) !important;
}

.am-btn-default {
  background-color: var(--mioo-input) !important;
  border-color: var(--mioo-border) !important;
  color: var(--mioo-text) !important;
}

img[src*="verify.html"] {
  background: #ffffff !important;
  border-radius: 6px;
  padding: 4px;
}
    """.trimIndent()

    return "$baseCss\n\n$darkCss"
}

fun buildInjectThemeStyleScript(css: String): String {
    val cssJs = escapeJsString(css)
    return """
(function() {
  var css = $cssJs;
  var styleId = 'mioo-usersystem-theme';
  var el = document.getElementById(styleId);
  if (!el) {
    el = document.createElement('style');
    el.id = styleId;
    el.type = 'text/css';
    (document.head || document.documentElement).appendChild(el);
  }
  if (el.textContent !== css) {
    el.textContent = css;
  }
})();
    """.trimIndent()
}
