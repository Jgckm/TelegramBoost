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
                title = "TelegramBoost",
                subtitle = "Telegram client download acceleration",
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

            SmallTitle("Speed tier")
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                insideMargin = PaddingValues(0.dp),
            ) {
                BoostTiers.all.forEach { spec ->
                    RadioButtonPreference(
                        title = "Tier ${spec.id + 1} · ${spec.title}",
                        summary = spec.summary,
                        selected = tier == spec.id,
                        onClick = {
                            tier = spec.id
                            BoostPrefs.setTier(context, spec.id)
                        },
                    )
                }
            }

            SmallTitle("Current settings")
            ParameterCard(selected)

            Text(
                text = "Changes apply to new download tasks immediately; active downloads may need " +
                    "to be paused and resumed to pick up the new parameters. Small known-size " +
                    "files use the Premium 16 MiB byte budget, while large files use count-based " +
                    "scheduling for the selected tier.",
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 12.dp),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Text(
                text = "This module only removes Telegram's client-side concurrency and budget " +
                    "limits; it does not change server-side account throttling. Enable the module " +
                    "in LSPosed and scope it to Telegram before use.",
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
                "Telegram not found"
            } else {
                "Telegram v${status.versionName} (${status.versionCode})"
            },
            style = MiuixTheme.textStyles.title3,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = when {
                status.versionName == null ->
                    "Install Telegram Android v${TelegramSupport.VERSION_NAME} " +
                        "(${TelegramSupport.VERSION_CODE}) first"
                status.supported -> "Version matched · module active"
                else ->
                    "Supports v${TelegramSupport.VERSION_NAME} " +
                        "(${TelegramSupport.VERSION_CODE}) only; hooks are disabled on this version"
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
        ParameterRow("Chunk size", "${spec.chunkKb} KB")
        ParameterRow("Max concurrent requests", spec.maxRequests.toString())
        ParameterRow("Download connection pool", "8")
        ParameterRow("Large-file window", "${spec.windowMiB} MiB")
        ParameterRow("Small-file byte budget", "16 MiB (Premium)")
        ParameterRow("Large-file scheduler", "Count-based")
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
