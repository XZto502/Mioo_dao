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
    val onPrimaryHex: String,
    val primaryContainerHex: String,
    val onPrimaryContainerHex: String,
    val borderHex: String,
    val dangerHex: String,
    val onDangerHex: String,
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
    val scheme = if (palette.isDark) "dark" else "light"
    val safeBottom = palette.bottomSafePaddingDp.coerceAtLeast(16)
    val shadow = if (palette.isDark) {
        "0 8px 28px rgba(0, 0, 0, 0.36)"
    } else {
        "0 6px 24px rgba(15, 23, 42, 0.06)"
    }
    val subtleHover = if (palette.isDark) "rgba(255, 255, 255, 0.06)" else "rgba(15, 23, 42, 0.04)"

    return """
:root {
  color-scheme: $scheme;
  --mioo-bg: ${palette.pageBgHex};
  --mioo-card: ${palette.cardBgHex};
  --mioo-input: ${palette.inputBgHex};
  --mioo-stripe: ${palette.stripeBgHex};
  --mioo-text: ${palette.textPrimaryHex};
  --mioo-muted: ${palette.textSecondaryHex};
  --mioo-primary: ${palette.primaryHex};
  --mioo-on-primary: ${palette.onPrimaryHex};
  --mioo-primary-container: ${palette.primaryContainerHex};
  --mioo-on-primary-container: ${palette.onPrimaryContainerHex};
  --mioo-border: ${palette.borderHex};
  --mioo-danger: ${palette.dangerHex};
  --mioo-on-danger: ${palette.onDangerHex};
}

html {
  background: var(--mioo-bg) !important;
  background-color: var(--mioo-bg) !important;
  height: auto !important;
  min-height: 100% !important;
  overflow: visible !important;
  margin: 0 !important;
  padding: 0 !important;
}

body {
  background: var(--mioo-bg) !important;
  background-color: var(--mioo-bg) !important;
  color: var(--mioo-text) !important;
  font-family: -apple-system, BlinkMacSystemFont, "Noto Sans SC", "PingFang SC", "Roboto", sans-serif !important;
  height: auto !important;
  min-height: 100% !important;
  overflow: visible !important;
  margin: 0 !important;
  padding: 0 !important;
  -webkit-tap-highlight-color: transparent !important;
}

body::after {
  content: "";
  display: block;
  width: 100%;
  height: ${safeBottom}px;
  clear: both;
  pointer-events: none;
}

* {
  box-sizing: border-box;
}

/* Hide redundant legacy top header bar */
header.am-topbar,
.am-topbar.am-topbar-inverse.admin-header {
  display: none !important;
}

.tpl-page-header-fixed,
.tpl-page-container {
  width: 100% !important;
  max-width: 100% !important;
  margin-top: 0 !important;
  padding: 10px 12px 0 !important;
  background: transparent !important;
  box-sizing: border-box !important;
}

.admin-main {
  padding-top: 0 !important;
  background: transparent !important;
}

.tpl-content-wrapper {
  padding-left: 0 !important;
  padding-top: 4px !important;
}

.tpl-content-page-title {
  color: var(--mioo-text) !important;
  font-size: 20px !important;
  font-weight: 700 !important;
  margin-bottom: 10px !important;
}

/* Legacy sidebar (hidden by default on mobile; toggleable via menu) */
.tpl-left-nav,
.tpl-left-nav-hover {
  background: var(--mioo-card) !important;
  border: 1px solid var(--mioo-border) !important;
  border-radius: 18px !important;
  box-shadow: $shadow !important;
  margin-bottom: 12px !important;
}

.tpl-left-nav-title {
  color: var(--mioo-primary) !important;
}

.tpl-left-nav-item .nav-link,
.tpl-left-nav-item .nav-link span,
.tpl-left-nav-sub-menu a,
.tpl-left-nav-sub-menu a span {
  color: var(--mioo-text) !important;
}

.tpl-left-nav-item .nav-link:hover,
.tpl-left-nav-item .nav-link.active,
.tpl-left-nav-sub-menu a:hover,
.tpl-left-nav-sub-menu a.active {
  background: var(--mioo-primary-container) !important;
  color: var(--mioo-on-primary-container) !important;
  border-left-color: var(--mioo-primary) !important;
}

.tpl-left-nav-item .nav-link.active span,
.tpl-left-nav-item .nav-link.active i {
  color: var(--mioo-on-primary-container) !important;
}

/* Material 3 restyle for login / register / forgot-password pages */
.myapp-login {
  width: calc(100% - 28px) !important;
  max-width: 440px !important;
  min-height: auto !important;
  height: auto !important;
  margin: 20px auto 0 !important;
  background: var(--mioo-card) !important;
  border: 1px solid var(--mioo-border) !important;
  border-radius: 24px !important;
  padding: 24px 20px 26px !important;
  box-shadow: $shadow !important;
}

.myapp-login-logo-block,
.tpl-login-max {
  width: 100% !important;
  max-width: 100% !important;
  padding: 0 !important;
}

.myapp-login-logo-text {
  padding-top: 4px !important;
  font-size: 26px !important;
  line-height: 1.25 !important;
  color: var(--mioo-text) !important;
  text-align: center !important;
}

.myapp-login-logo-text span,
.myapp-login-logo-text i {
  color: var(--mioo-primary) !important;
}

.myapp-login-logo-text i {
  font-size: 26px !important;
}

.login-font {
  font-size: 13px !important;
  color: var(--mioo-muted) !important;
  padding: 10px 0 18px !important;
  line-height: 1.6 !important;
}

.login-font i {
  color: var(--mioo-primary) !important;
  font-weight: 600 !important;
}

.login-font span,
.login-font a,
.login-font a[style] {
  color: var(--mioo-primary) !important;
  text-decoration: none !important;
}

.login-am-center {
  width: 100% !important;
  padding: 0 !important;
  float: none !important;
}

.myapp-login .am-form-group {
  margin-bottom: 12px !important;
}

.myapp-login label,
.myapp-login label[style] {
  color: var(--mioo-muted) !important;
  font-size: 13px !important;
}

.myapp-login label a {
  color: var(--mioo-primary) !important;
}

/* Cards & Panels */
.tpl-portlet,
.tpl-portlet-components,
.am-panel {
  background: var(--mioo-card) !important;
  border: 1px solid var(--mioo-border) !important;
  border-radius: 18px !important;
  color: var(--mioo-text) !important;
  box-shadow: $shadow !important;
}

.tpl-block {
  background: transparent !important;
  border: none !important;
  border-radius: 0 !important;
  box-shadow: none !important;
  padding: 4px 0 !important;
}

.tpl-portlet-components .am-g,
.tpl-portlet .am-g {
  margin-left: 0 !important;
  margin-right: 0 !important;
}

.tpl-portlet-components .am-u-sm-12,
.tpl-portlet .am-u-sm-12 {
  padding-left: 0 !important;
  padding-right: 0 !important;
}

.note,
.note-info {
  background: var(--mioo-card) !important;
  border-left: 4px solid var(--mioo-primary) !important;
  border-radius: 14px !important;
  color: var(--mioo-text) !important;
}

.wrapper {
  background: transparent !important;
  height: auto !important;
  overflow: visible !important;
}

.am-pagination > li > a,
.am-pagination > li > span {
  background: var(--mioo-card) !important;
  border-color: var(--mioo-border) !important;
  color: var(--mioo-text) !important;
  border-radius: 10px !important;
}

.tpl-pagination .am-active a,
.am-pagination > .am-active > a {
  background: var(--mioo-primary) !important;
  border-color: var(--mioo-primary) !important;
  color: var(--mioo-on-primary) !important;
}

.am-list > li {
  background: transparent !important;
  border-color: var(--mioo-border) !important;
}

.tpl-portlet-components {
  padding: 14px 16px 16px !important;
  margin-bottom: 14px !important;
}

.tpl-portlet-components .portlet-title,
.tpl-portlet-title {
  border-bottom: 1px solid var(--mioo-border) !important;
  margin-bottom: 12px !important;
}

.tpl-portlet-components .portlet-title .caption,
.portlet-title .caption span,
.am-panel-title,
h1, h2, h3, h4, h5, h6 {
  color: var(--mioo-text) !important;
}

.am-breadcrumb,
.am-breadcrumb > li,
.am-breadcrumb > li + li:before {
  color: var(--mioo-muted) !important;
}

a {
  color: var(--mioo-primary) !important;
}

p, li, td, th, label, span, div {
  border-color: var(--mioo-border);
}

/* Inputs */
input[type="text"],
input[type="email"],
input[type="password"],
input[type="tel"],
input[type="number"],
textarea,
select,
.am-form input,
.am-form select,
.am-form textarea {
  width: 100%;
  min-height: 46px !important;
  border-radius: 14px !important;
  background: var(--mioo-input) !important;
  background-color: var(--mioo-input) !important;
  color: var(--mioo-text) !important;
  border: 1px solid var(--mioo-border) !important;
  padding: 10px 14px !important;
  text-indent: 0 !important;
  font-size: 15px !important;
  line-height: 1.4 !important;
  outline: none !important;
  box-shadow: none !important;
  transition: border-color 160ms ease !important;
}

.login-am-center .am-form .am-form-group:first-child input,
.login-am-center .am-form .last-input-box input {
  border-radius: 14px !important;
}

input:focus,
textarea:focus,
select:focus {
  border-color: var(--mioo-primary) !important;
}

input::placeholder,
textarea::placeholder {
  color: var(--mioo-muted) !important;
  opacity: 0.78 !important;
}

input[type="checkbox"],
input[type="radio"] {
  width: auto !important;
  min-height: auto !important;
  accent-color: var(--mioo-primary) !important;
}

/* Keep dark-ink CAPTCHA crisp in dark & AMOLED modes */
img[src*="verify.html"] {
  background: #ffffff !important;
  background-color: #ffffff !important;
  border-radius: 12px !important;
  padding: 6px 10px !important;
  border: 1px solid var(--mioo-border) !important;
  max-width: 100% !important;
  height: auto !important;
}

/* Buttons */
.am-btn,
button[type="submit"],
.am-btn-default,
.am-btn-primary {
  border-radius: 999px !important;
  min-height: 44px !important;
  font-size: 15px !important;
  font-weight: 600 !important;
  border: none !important;
  box-shadow: none !important;
  transition: opacity 150ms ease, transform 120ms ease !important;
}

.myapp-login .am-btn-default,
button[type="submit"],
.am-btn-primary {
  background: var(--mioo-primary) !important;
  color: var(--mioo-on-primary) !important;
}

.am-btn-success,
.myapp-login .am-btn-success {
  background: var(--mioo-primary-container) !important;
  color: var(--mioo-on-primary-container) !important;
}

.am-btn-danger {
  background: var(--mioo-danger) !important;
  color: var(--mioo-on-danger) !important;
}

.am-btn-xs,
.am-btn-sm,
table .am-btn {
  min-height: 30px !important;
  padding: 4px 12px !important;
  font-size: 12px !important;
  border-radius: 999px !important;
}

.am-btn:active {
  opacity: 0.84 !important;
  transform: scale(0.985) !important;
}

/* Tables */
.am-table,
.am-table-striped > tbody > tr:nth-child(odd) > td,
.am-table-striped > tbody > tr:nth-child(odd) > th {
  background: transparent !important;
  color: var(--mioo-text) !important;
}

.am-table-striped > tbody > tr:nth-child(odd) > td {
  background: var(--mioo-stripe) !important;
}

.am-table-hover > tbody > tr:hover > td,
.am-table-hover > tbody > tr:hover > th {
  background: $subtleHover !important;
}

.am-table > thead > tr > th,
.am-table > tbody > tr > td {
  border-color: var(--mioo-border) !important;
  color: var(--mioo-text) !important;
  vertical-align: middle !important;
  padding: 10px 8px !important;
}

.am-table > thead > tr > th {
  color: var(--mioo-muted) !important;
  font-weight: 600 !important;
  font-size: 12px !important;
}

.am-table-main {
  width: 100% !important;
}

/* Modals */
.am-modal-dialog {
  background: var(--mioo-card) !important;
  color: var(--mioo-text) !important;
  border: 1px solid var(--mioo-border) !important;
  border-radius: 22px !important;
  overflow: hidden !important;
}

.am-modal-hd,
.am-modal-bd {
  color: var(--mioo-text) !important;
}

.am-modal-footer {
  border-top: 1px solid var(--mioo-border) !important;
}

.am-modal-btn {
  color: var(--mioo-primary) !important;
  border-color: var(--mioo-border) !important;
  font-weight: 600 !important;
}

/* ThinkPHP jump notice card */
.system-message {
  margin: 28px 16px !important;
  padding: 24px 20px !important;
  background: var(--mioo-card) !important;
  border: 1px solid var(--mioo-border) !important;
  border-radius: 22px !important;
  color: var(--mioo-text) !important;
  box-shadow: $shadow !important;
}

.system-message h1 {
  font-size: 48px !important;
  color: var(--mioo-primary) !important;
}

.system-message .success,
.system-message .error {
  font-size: 18px !important;
  color: var(--mioo-text) !important;
}

.system-message .jump,
.system-message .jump a {
  color: var(--mioo-muted) !important;
}

/* Mioo injected components */
.mioo-qr-replaced-card {
  margin: 12px 0 !important;
  padding: 16px 14px !important;
  border-radius: 16px !important;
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
  padding: 2px 8px !important;
  border-radius: 999px !important;
  background: var(--mioo-primary-container) !important;
  color: var(--mioo-on-primary-container) !important;
  font-size: 11px !important;
  font-weight: 600 !important;
  line-height: 1.4 !important;
  vertical-align: middle !important;
}
    """.trimIndent()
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
