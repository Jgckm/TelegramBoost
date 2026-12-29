package dev.jgckm.telegramboost

import android.os.SystemClock
import de.robv.android.xposed.XSharedPreferences
import de.robv.android.xposed.XposedBridge

/**
 * Reads the tier selected in this module from inside the Telegram process.
 *
 * LSPosed treats modules with xposedminversion > 92 as "new modules" and
 * exposes their SharedPreferences through its prefs service, so
 * XSharedPreferences works without world-readable files and without relying
 * on Android 11+ package visibility for a ContentProvider.
 */
internal object RemoteSettings {
    private const val CACHE_MS = 400L
    private const val FAILURE_LOG_MS = 5_000L

    @Volatile private var lastReadAt = 0L
    @Volatile private var cachedTier = BoostTiers.DEFAULT_ID
    @Volatile private var lastFailureAt = 0L

    private val xPrefs: XSharedPreferences? by lazy {
        try {
            XSharedPreferences(BoostPrefs.MODULE_PACKAGE, BoostPrefs.PREFS_NAME)
        } catch (t: Throwable) {
            logFailure("construct XSharedPreferences", t)
            null
        }
    }

    fun tier(): Int {
        val now = SystemClock.elapsedRealtime()
        if (now - lastReadAt < CACHE_MS) return cachedTier
        synchronized(this) {
            if (now - lastReadAt < CACHE_MS) return cachedTier
            cachedTier = try {
                val prefs = xPrefs
                if (prefs == null) {
                    BoostTiers.DEFAULT_ID
                } else {
                    prefs.reload()
                    val value = prefs.getInt(BoostPrefs.KEY_TIER, -1)
                    if (value in 0..BoostTiers.lastIndex) value else BoostTiers.DEFAULT_ID
                }
            } catch (t: Throwable) {
                logFailure("read XSharedPreferences", t)
                cachedTier
            }
            lastReadAt = now
            return cachedTier
        }
    }

    private fun logFailure(what: String, t: Throwable) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastFailureAt >= FAILURE_LOG_MS) {
            lastFailureAt = now
            XposedBridge.log(
                "[TG Boost] cannot $what: ${t.javaClass.simpleName}: ${t.message}",
            )
        }
    }
}
