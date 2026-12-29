package com.jgckm.telegramboost

import android.content.pm.PackageInfo
import android.os.Build

object TelegramSupport {
    const val PLAY_PACKAGE = "org.telegram.messenger"
    const val WEBSITE_PACKAGE = "org.telegram.messenger.web"
    val PACKAGES: List<String> = listOf(PLAY_PACKAGE, WEBSITE_PACKAGE)

    const val VERIFIED_VERSION_NAME = "13.4.6"
    const val VERSION_NAME = VERIFIED_VERSION_NAME

    @Suppress("DEPRECATION")
    fun versionCode(info: PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            info.versionCode.toLong()
        }

    fun isVerifiedVersion(info: PackageInfo): Boolean =
        info.versionName == VERIFIED_VERSION_NAME
}
