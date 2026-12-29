package com.jgckm.telegramboost

import android.annotation.SuppressLint
import android.app.Application
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers

internal object TelegramHook {
    private const val TAG = "[TG Boost]"
    private const val CONNECTIONS_MANAGER_CLASS = "org.telegram.tgnet.ConnectionsManager"

    // Telegram 13.4.6 builds rename FileLoadOperation differently:
    // Play build (74211) -> j74, website build (74219) -> l74.
    // Both classes keep the same field and method layout.
    private val FILE_LOAD_OPERATION_CANDIDATES = listOf("j74", "l74")

    private const val PREMIUM_CONNECTION_COUNT = 8
    private const val PREMIUM_BYTE_BUDGET = 16 * 1024 * 1024
    private const val BIG_CHUNK_THRESHOLD = 512 * 1024

    @Volatile private var nativePremiumLogged = false
    @Volatile private var heartbeatInstalled = false

    fun install(classLoader: ClassLoader, packageName: String) {
        installHookHeartbeat(classLoader)
        val hookedClass = hookFileLoadOperation(classLoader)
        if (hookedClass == null) {
            XposedBridge.log(
                "$TAG unsupported Telegram layout for $packageName; " +
                    "no known FileLoadOperation candidate matched",
            )
            return
        }
        val nativeScheduler = hookConnectionsManager(classLoader)
        XposedBridge.log(
            "$TAG installed for $packageName: fileLoadOperation=$hookedClass " +
                "nativeScheduler=$nativeScheduler",
        )
    }

    private fun installHookHeartbeat(classLoader: ClassLoader) {
        if (heartbeatInstalled) return
        heartbeatInstalled = true
        try {
            XposedHelpers.findAndHookMethod(
                "android.app.Application",
                classLoader,
                "onCreate",
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        val app = param.thisObject as? Application ?: return
                        registerHookPingReceiver(app)
                        sendHookLoaded(app)
                    }
                },
            )
        } catch (t: Throwable) {
            XposedBridge.log("$TAG failed to install hook heartbeat")
            XposedBridge.log(t)
        }
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    private fun registerHookPingReceiver(app: Application) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action == HookBridge.ACTION_HOOK_PING) {
                    sendHookLoaded(app)
                }
            }
        }
        try {
            val filter = IntentFilter(HookBridge.ACTION_HOOK_PING)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                app.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                app.registerReceiver(receiver, filter)
            }
        } catch (t: Throwable) {
            XposedBridge.log("$TAG failed to register hook ping receiver")
            XposedBridge.log(t)
        }
    }

    private fun sendHookLoaded(app: Application) {
        try {
            val intent = Intent(HookBridge.ACTION_HOOK_LOADED).setComponent(
                ComponentName(BoostPrefs.MODULE_PACKAGE, HookBridge.RECEIVER_CLASS),
            )
            app.sendBroadcast(intent)
        } catch (t: Throwable) {
            XposedBridge.log("$TAG failed to report hook heartbeat")
            XposedBridge.log(t)
        }
    }

    /**
     * Telegram passes the account's premium flag to the native tgnet scheduler.
     * In this build that flag only controls download budgets (16 MiB / 64
     * requests instead of 2 MiB / 32 requests), so mark the native scheduler as
     * premium while leaving Java-side account checks untouched.
     */
    private fun hookConnectionsManager(classLoader: ClassLoader): Boolean {
        return try {
            val clazz = XposedHelpers.findClassIfExists(CONNECTIONS_MANAGER_CLASS, classLoader)
                ?: return false
            val intType = Int::class.javaPrimitiveType!!
            val longType = Long::class.javaPrimitiveType!!
            val boolType = Boolean::class.javaPrimitiveType!!
            val method = XposedHelpers.findMethodExactIfExists(
                clazz,
                "init",
                intType, intType, intType,
                String::class.java, String::class.java, String::class.java, String::class.java,
                String::class.java, String::class.java, String::class.java, String::class.java,
                String::class.java,
                intType, longType, boolType, boolType,
            ) ?: return false
            XposedBridge.hookMethod(
                method,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        if (param.args.size > 14 && param.args[14] is Boolean) {
                            param.args[14] = true
                            if (!nativePremiumLogged) {
                                nativePremiumLogged = true
                                XposedBridge.log("$TAG native download scheduler marked as premium")
                            }
                        }
                    }
                },
            )
            true
        } catch (t: Throwable) {
            XposedBridge.log("$TAG failed to hook ConnectionsManager.init")
            XposedBridge.log(t)
            false
        }
    }

    /**
     * FileLoadOperation (j74 in the Play 13.4.6 build, l74 in the website build):
     *
     * r()  = updateParams(): picks chunk size and default request counts.
     * q()  = updateDownloadByteBudget(): sets f (use byte budget),
     *        g (connection pool width) and k0 (max in-flight requests)
     *        from UserConfig.isPremium().
     *
     * We hook both methods after they run so Telegram keeps doing its own
     * bookkeeping, while the scheduling parameters follow the selected tier.
     */
    private fun hookFileLoadOperation(classLoader: ClassLoader): String? {
        for (candidate in FILE_LOAD_OPERATION_CANDIDATES) {
            try {
                val clazz = XposedHelpers.findClassIfExists(candidate, classLoader) ?: continue
                // Verify the target layout before installing hooks.
                for (field in arrayOf("f", "g", "k0", "j0", "j", "r0", "e", "y", "n", "o", "p", "q", "J")) {
                    XposedHelpers.findField(clazz, field)
                }
                val updateParams = XposedHelpers.findMethodExactIfExists(clazz, "r") ?: continue
                val updateBudget = XposedHelpers.findMethodExactIfExists(clazz, "q") ?: continue

                XposedBridge.hookMethod(
                    updateParams,
                    object : XC_MethodHook() {
                        override fun afterHookedMethod(param: MethodHookParam) {
                            val operation = param.thisObject ?: return
                            if (isSpecialOperation(operation)) return
                            val spec = BoostTiers.byId(RemoteSettings.tier())
                            XposedHelpers.setIntField(operation, "n", spec.chunkBytes)
                            XposedHelpers.setIntField(
                                operation,
                                "q",
                                (2097152000L / spec.chunkBytes).toInt(),
                            )
                            XposedHelpers.setByteField(operation, "o", spec.maxRequests.toByte())
                            XposedHelpers.setByteField(operation, "p", spec.maxRequests.toByte())
                        }
                    },
                )

                XposedBridge.hookMethod(
                    updateBudget,
                    object : XC_MethodHook() {
                        override fun afterHookedMethod(param: MethodHookParam) {
                            val operation = param.thisObject ?: return
                            // q() is only called from the regular file-download
                            // path (including unknown-size and non-byte-budget
                            // files), so it is safe to widen the connection pool
                            // here before checking f.
                            if (isSpecialOperation(operation)) return
                            XposedHelpers.setByteField(
                                operation,
                                "g",
                                PREMIUM_CONNECTION_COUNT.toByte(),
                            )
                            // q() sets f=true only for regular file downloads that
                            // are eligible for Telegram's byte-budget scheduler.
                            // Streams, stories and preloads keep Telegram's path.
                            if (!XposedHelpers.getBooleanField(operation, "f")) return
                            val chunk = XposedHelpers.getIntField(operation, "j0")
                            if (chunk <= 0) return
                            val spec = BoostTiers.byId(RemoteSettings.tier())

                            if (chunk < BIG_CHUNK_THRESHOLD) {
                                // Small known-size files keep the byte-budget path
                                // but get the premium 16 MiB window instead of the
                                // 2 MiB free window. Unknown-size files never reach
                                // this branch because q() leaves f=false for them.
                                XposedHelpers.setBooleanField(operation, "f", true)
                                XposedHelpers.setIntField(
                                    operation,
                                    "k0",
                                    PREMIUM_BYTE_BUDGET / chunk,
                                )
                            } else {
                                // Large files use the count-based native scheduler
                                // so the 2 MiB free budget cannot cap the boosted
                                // request window.
                                XposedHelpers.setBooleanField(operation, "f", false)
                                XposedHelpers.setIntField(operation, "k0", spec.maxRequests)
                            }
                        }
                    },
                )
                return candidate
            } catch (t: Throwable) {
                XposedBridge.log("$TAG candidate $candidate did not match the expected layout")
            }
        }
        return null
    }

    private fun isSpecialOperation(operation: Any): Boolean {
        return try {
            XposedHelpers.getBooleanField(operation, "j") || // story
                XposedHelpers.getBooleanField(operation, "r0") || // stream
                XposedHelpers.getBooleanField(operation, "e") || // forced small chunk
                XposedHelpers.getBooleanField(operation, "y") || // preload video
                XposedHelpers.getIntField(operation, "J") > 0 // preload_prefix_size
        } catch (_: Throwable) {
            true
        }
    }
}
