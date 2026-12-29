package dev.jgckm.telegramboost

import android.content.Context

object BoostPrefs {
    const val MODULE_PACKAGE = "dev.jgckm.telegramboost"
    const val PREFS_NAME = "boost_settings"
    const val KEY_TIER = "tier"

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
}
