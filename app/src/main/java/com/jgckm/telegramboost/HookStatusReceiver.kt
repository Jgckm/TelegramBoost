package com.jgckm.telegramboost

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class HookStatusReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != HookBridge.ACTION_HOOK_LOADED) return
        BoostPrefs.markHookLoaded(context)
    }
}
