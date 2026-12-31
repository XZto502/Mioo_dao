package com.mioo.dao.ui.screens.usersystem

import java.util.Locale

data class UserSystemWebPalette(
    val primaryContainerHex: String,
    val onPrimaryContainerHex: String,
    val borderHex: String,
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
    return """
:root {
  --mioo-primary-container: ${palette.primaryContainerHex};
  --mioo-on-primary-container: ${palette.onPrimaryContainerHex};
  --mioo-border: ${palette.borderHex};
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
  background-color: #334054;
}

/* Mioo injected components */
.mioo-qr-replaced-card {
  margin: 12px 0;
  padding: 14px 16px;
  border-radius: 12px;
  background: var(--mioo-primary-container);
  color: var(--mioo-on-primary-container);
  border: 1px solid var(--mioo-border);
  font-size: 14px;
  font-weight: 500;
  line-height: 1.5;
  text-align: center;
}

.mioo-imported-badge {
  display: inline-block;
  margin-left: 6px;
  padding: 1px 7px;
  border-radius: 999px;
  background: var(--mioo-primary-container);
  color: var(--mioo-on-primary-container);
  font-size: 11px;
  font-weight: 600;
  line-height: 1.4;
  vertical-align: middle;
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
