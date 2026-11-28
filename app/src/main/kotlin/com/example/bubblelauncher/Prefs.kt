package com.example.bubblelauncher

import android.content.Context

object Prefs {
    private const val NAME = "bubble_launcher"
    private const val KEY_BUBBLE_ENABLED = "bubble_enabled"
    private const val KEY_BUBBLE_APPS = "bubble_apps"

    fun isBubbleEnabled(context: Context): Boolean =
        context.getSharedPreferences(NAME, Context.MODE_PRIVATE).getBoolean(KEY_BUBBLE_ENABLED, false)

    fun setBubbleEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_BUBBLE_ENABLED, enabled).apply()
    }

    fun getBubbleApps(context: Context): Set<String> =
        context.getSharedPreferences(NAME, Context.MODE_PRIVATE)
            .getStringSet(KEY_BUBBLE_APPS, emptySet())?.toSet() ?: emptySet()

    fun setBubbleApps(context: Context, apps: Set<String>) {
        context.getSharedPreferences(NAME, Context.MODE_PRIVATE).edit()
            .putStringSet(KEY_BUBBLE_APPS, apps.toSet()).apply()
    }
}
