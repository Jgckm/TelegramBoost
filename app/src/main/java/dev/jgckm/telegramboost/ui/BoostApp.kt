package dev.jgckm.telegramboost.ui

import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import dev.jgckm.telegramboost.BoostPrefs
import dev.jgckm.telegramboost.BoostTier
import dev.jgckm.telegramboost.BoostTiers
import dev.jgckm.telegramboost.TelegramSupport
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.preference.RadioButtonPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme

private data class TelegramStatus(
    val versionName: String?,
    val versionCode: Long?,
    val supported: Boolean,
)

@Composable
fun BoostApp() {
    val dark = isSystemInDarkTheme()
    MiuixTheme(colors = if (dark) darkColorScheme() else lightColorScheme()) {
        BoostScreen()
    }
}

@Composable
private fun BoostScreen() {
    val context = LocalContext.current
    var tier by remember { mutableIntStateOf(BoostPrefs.getTier(context)) }
    var status by remember { mutableStateOf(telegramStatus(context)) }
    val selected = BoostTiers.byId(tier)

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        status = telegramStatus(context)
    }

    Scaffold(
        containerColor = MiuixTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = "下载加速",
                subtitle = "Telegram 客户端限速解除",
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 28.dp),
        ) {
            StatusCard(status)

            SmallTitle("限速挡位")
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                insideMargin = PaddingValues(0.dp),
            ) {
                BoostTiers.all.forEach { spec ->
                    RadioButtonPreference(
                        title = "第 ${spec.id + 1} 挡 · ${spec.title}",
                        summary = spec.summary,
                        selected = tier == spec.id,
                        onClick = {
                            tier = spec.id
                            BoostPrefs.setTier(context, spec.id)
                        },
                    )
                }
            }

            SmallTitle("当前参数")
            ParameterCard(selected)

            Text(
                text = "切换后对新的下载任务立即生效；正在进行的下载可能暂停后继续才会采用新参数。" +
                    "小文件自动套用会员级 16 MiB 字节预算，大文件按所选挡位使用计数调度。",
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 12.dp),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Text(
                text = "本模块只解除 Telegram 客户端自身的并发与预算限制，不改变服务端对账号的限速策略。" +
                    "使用前请在 LSPosed 中启用模块，并把作用域勾选为 Telegram。",
                modifier = Modifier.padding(horizontal = 28.dp),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

@Composable
private fun StatusCard(status: TelegramStatus) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        insideMargin = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Text(
            text = if (status.versionName == null) {
                "未检测到 Telegram"
            } else {
                "Telegram v${status.versionName} (${status.versionCode})"
            },
            style = MiuixTheme.textStyles.title3,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = when {
                status.versionName == null ->
                    "请先安装 Telegram Android v${TelegramSupport.VERSION_NAME} " +
                        "(${TelegramSupport.VERSION_CODE})"
                status.supported -> "版本匹配 · 模块可生效"
                else ->
                    "仅支持 v${TelegramSupport.VERSION_NAME} " +
                        "(${TelegramSupport.VERSION_CODE})，当前版本不会启用 Hook"
            },
            style = MiuixTheme.textStyles.body2,
            color = if (status.supported) {
                MiuixTheme.colorScheme.primary
            } else {
                MiuixTheme.colorScheme.onSurfaceVariantSummary
            },
        )
    }
}

@Composable
private fun ParameterCard(spec: BoostTier) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        insideMargin = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    ) {
        ParameterRow("分片大小", "${spec.chunkKb} KB")
        ParameterRow("并发请求上限", spec.maxRequests.toString())
        ParameterRow("下载连接池", "8")
        ParameterRow("大文件并发窗口", "${spec.windowMiB} MiB")
        ParameterRow("小文件字节预算", "16 MiB（会员级）")
        ParameterRow("大文件调度", "计数调度")
    }
}

@Composable
private fun ParameterRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Text(
            text = value,
            style = MiuixTheme.textStyles.body1,
        )
    }
}

private fun telegramStatus(context: Context): TelegramStatus {
    return try {
        val info = context.packageManager.getPackageInfo(TelegramSupport.PACKAGE, 0)
        TelegramStatus(
            versionName = info.versionName,
            versionCode = TelegramSupport.versionCode(info),
            supported = TelegramSupport.isSupported(info),
        )
    } catch (_: PackageManager.NameNotFoundException) {
        TelegramStatus(null, null, false)
    }
}
