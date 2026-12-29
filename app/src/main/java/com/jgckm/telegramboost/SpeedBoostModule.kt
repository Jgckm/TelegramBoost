package com.jgckm.telegramboost

import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.callbacks.XC_LoadPackage

class SpeedBoostModule : IXposedHookLoadPackage {
    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName !in TelegramSupport.PACKAGES) return
        TelegramHook.install(lpparam.classLoader, lpparam.packageName)
    }
}
