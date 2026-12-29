package com.jgckm.telegramboost

import android.content.Context

object BoostPrefs {
    const val MODULE_PACKAGE = "com.jgckm.telegramboost"
    const val PREFS_NAME = "boost_settings"
    const val KEY_TIER = "tier"
    const val UI_PREFS_NAME = "boost_ui"
    const val KEY_AUTO_CHECK_UPDATE = "auto_check_update"
    const val KEY_LAST_UPDATE_CHECK = "last_update_check_ms"
    const val KEY_LAST_UPDATE_CHECK_VERSION = "last_update_check_version_code"
    const val KEY_LAST_AVAILABLE_UPDATE = "last_available_update"
    const val KEY_HOOK_LAST_SEEN = "hook_last_seen_ms"
    const val AUTO_CHECK_INTERVAL_MS = 6 * 60 * 60 * 1000L

    fun getTier(context: Context): Int =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_TIER, BoostTiers.DEFAULT_ID)
            .coerceIn(0, BoostTiers.lastIndex)

    fun setTier(context: Context, tier: Int) {
        val value = tier.coerceIn(0, BoostTiers.lastIndex)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_TIER, value)
            .apply()
    }

    fun isAutoCheckUpdateEnabled(context: Context): Boolean =
        uiPrefs(context).getBoolean(KEY_AUTO_CHECK_UPDATE, true)

    fun setAutoCheckUpdateEnabled(context: Context, enabled: Boolean) {
        uiPrefs(context).edit()
            .putBoolean(KEY_AUTO_CHECK_UPDATE, enabled)
            .apply()
    }

    fun shouldAutoCheckUpdate(
        context: Context,
        currentVersionCode: Long,
        now: Long = System.currentTimeMillis(),
    ): Boolean {
        val prefs = uiPrefs(context)
        if (prefs.getLong(KEY_LAST_UPDATE_CHECK_VERSION, -1L) != currentVersionCode) {
            return true
        }
        val last = prefs.getLong(KEY_LAST_UPDATE_CHECK, 0L)
        return now - last >= AUTO_CHECK_INTERVAL_MS
    }

    fun markUpdateChecked(
        context: Context,
        currentVersionCode: Long,
        now: Long = System.currentTimeMillis(),
    ) {
        uiPrefs(context).edit()
            .putLong(KEY_LAST_UPDATE_CHECK, now)
            .putLong(KEY_LAST_UPDATE_CHECK_VERSION, currentVersionCode)
            .apply()
    }

    fun getLastAvailableUpdate(context: Context): String? =
        uiPrefs(context).getString(KEY_LAST_AVAILABLE_UPDATE, null)

    fun setLastAvailableUpdate(context: Context, value: String?) {
        val editor = uiPrefs(context).edit()
        if (value == null) {
            editor.remove(KEY_LAST_AVAILABLE_UPDATE)
        } else {
            editor.putString(KEY_LAST_AVAILABLE_UPDATE, value)
        }
        editor.apply()
    }

    fun markHookLoaded(context: Context, now: Long = System.currentTimeMillis()) {
        uiPrefs(context).edit()
            .putLong(KEY_HOOK_LAST_SEEN, now)
            .apply()
    }

    fun getHookLastSeen(context: Context): Long =
        uiPrefs(context).getLong(KEY_HOOK_LAST_SEEN, 0L)

    private fun uiPrefs(context: Context) =
        context.getSharedPreferences(UI_PREFS_NAME, Context.MODE_PRIVATE)
}
