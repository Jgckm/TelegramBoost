package com.jgckm.telegramboost

import android.content.Context
import android.content.pm.PackageInfo
import android.os.Build
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URI

data class UpdateInfo(
    val versionName: String,
    val versionCode: Long,
    val apkUrl: String,
    val releaseNotes: String,
)

sealed interface UpdateResult {
    data class UpToDate(
        val currentVersionName: String,
        val currentVersionCode: Long,
    ) : UpdateResult

    data class Available(
        val info: UpdateInfo,
        val currentVersionName: String,
        val currentVersionCode: Long,
    ) : UpdateResult

    data class Failed(val message: String) : UpdateResult
}

object UpdateChecker {
    const val UPDATE_JSON_URL =
        "https://github.com/Jgckm/TelegramBoost/releases/latest/download/update.json"

    @Suppress("DEPRECATION")
    fun currentVersion(context: Context): Pair<String, Long> {
        val info: PackageInfo =
            context.packageManager.getPackageInfo(context.packageName, 0)
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            info.versionCode.toLong()
        }
        return (info.versionName ?: "?") to code
    }

    fun check(context: Context): UpdateResult {
        val (currentName, currentCode) = currentVersion(context)
        return try {
            val connection = (URI(UPDATE_JSON_URL).toURL().openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 10_000
                requestMethod = "GET"
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "TelegramBoost/$currentName")
            }
            try {
                val status = connection.responseCode
                if (status !in 200..299) {
                    return UpdateResult.Failed("HTTP $status")
                }
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                val latestName = json.optString("versionName")
                val latestCode = json.optLong("versionCode", 0L)
                val apkUrl = json.optString("apkUrl")
                val notes = json.optString("releaseNotes")
                if (latestName.isBlank() || latestCode <= 0L || !apkUrl.startsWith("https://")) {
                    return UpdateResult.Failed("invalid update manifest")
                }
                if (latestCode > currentCode) {
                    UpdateResult.Available(
                        UpdateInfo(latestName, latestCode, apkUrl, notes),
                        currentName,
                        currentCode,
                    )
                } else {
                    UpdateResult.UpToDate(currentName, currentCode)
                }
            } finally {
                connection.disconnect()
            }
        } catch (t: Throwable) {
            UpdateResult.Failed(t.message ?: t.javaClass.simpleName)
        }
    }

    fun loadPersistedUpdate(context: Context, currentVersionCode: Long): UpdateInfo? {
        val raw = BoostPrefs.getLastAvailableUpdate(context) ?: return null
        return try {
            val json = JSONObject(raw)
            val info = UpdateInfo(
                versionName = json.optString("versionName"),
                versionCode = json.optLong("versionCode", 0L),
                apkUrl = json.optString("apkUrl"),
                releaseNotes = json.optString("releaseNotes"),
            )
            if (
                info.versionName.isBlank() ||
                info.versionCode <= currentVersionCode ||
                !info.apkUrl.startsWith("https://")
            ) {
                clearPersistedUpdate(context)
                null
            } else {
                info
            }
        } catch (_: Throwable) {
            clearPersistedUpdate(context)
            null
        }
    }

    fun persistUpdate(context: Context, info: UpdateInfo?) {
        if (info == null) {
            clearPersistedUpdate(context)
            return
        }
        val json = JSONObject()
            .put("versionName", info.versionName)
            .put("versionCode", info.versionCode)
            .put("apkUrl", info.apkUrl)
            .put("releaseNotes", info.releaseNotes)
            .toString()
        BoostPrefs.setLastAvailableUpdate(context, json)
    }

    private fun clearPersistedUpdate(context: Context) {
        BoostPrefs.setLastAvailableUpdate(context, null)
    }
}
