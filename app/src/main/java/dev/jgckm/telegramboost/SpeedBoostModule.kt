package dev.jgckm.telegramboost

import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.callbacks.XC_LoadPackage

class SpeedBoostModule : IXposedHookLoadPackage {
    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName != TelegramHook.TARGET_PACKAGE) return
        TelegramHook.install(lpparam.classLoader)
    }
}
