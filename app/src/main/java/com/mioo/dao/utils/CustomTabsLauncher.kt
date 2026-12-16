package com.mioo.dao.utils

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent

internal fun normalizeLaunchUrl(rawUrl: String): String? {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty()) return null
    return if (trimmed.startsWith("//")) "https:$trimmed" else trimmed
}

internal fun openUrlWithCustomTabs(
    context: Context,
    rawUrl: String,
    toolbarColorArgb: Int,
    isDarkTheme: Boolean
) {
    val normalized = normalizeLaunchUrl(rawUrl) ?: return
    val uri = runCatching { Uri.parse(normalized) }.getOrNull() ?: return
    val scheme = uri.scheme?.lowercase()
    if (scheme == "http" || scheme == "https") {
        val opened = runCatching {
            val colorScheme = if (isDarkTheme) {
                CustomTabsIntent.COLOR_SCHEME_DARK
            } else {
                CustomTabsIntent.COLOR_SCHEME_LIGHT
            }
            val colorParams = CustomTabColorSchemeParams.Builder()
                .setToolbarColor(toolbarColorArgb)
                .setNavigationBarColor(toolbarColorArgb)
                .build()
            val customTabsIntent = CustomTabsIntent.Builder()
                .setDefaultColorSchemeParams(colorParams)
                .setColorScheme(colorScheme)
                .setShowTitle(true)
                .setUrlBarHidingEnabled(true)
                .setShareState(CustomTabsIntent.SHARE_STATE_ON)
                .build()
            if (context !is Activity) {
                customTabsIntent.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            customTabsIntent.launchUrl(context, uri)
            true
        }.getOrDefault(false)
        if (opened) return
    }
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
