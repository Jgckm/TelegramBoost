package dev.jgckm.telegramboost

import android.content.pm.PackageInfo
import android.os.Build

object TelegramSupport {
    const val PACKAGE = "org.telegram.messenger"
    const val VERSION_NAME = "13.4.6"
    const val VERSION_CODE = 74211L

    @Suppress("DEPRECATION")
    fun versionCode(info: PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            info.versionCode.toLong()
        }

    fun isSupported(info: PackageInfo): Boolean =
        info.versionName == VERSION_NAME && versionCode(info) == VERSION_CODE
}
