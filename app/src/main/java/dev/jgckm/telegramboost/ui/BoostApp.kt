package dev.jgckm.telegramboost.ui

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import dev.jgckm.telegramboost.BoostPrefs
import dev.jgckm.telegramboost.BoostTier
import dev.jgckm.telegramboost.BoostTiers
import dev.jgckm.telegramboost.R
import dev.jgckm.telegramboost.TelegramSupport
import dev.jgckm.telegramboost.UpdateChecker
import dev.jgckm.telegramboost.UpdateInfo
import dev.jgckm.telegramboost.UpdateResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
    val verified: Boolean,
)

private sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data object UpToDate : UpdateUiState
    data class Available(val info: UpdateInfo) : UpdateUiState
    data class Failed(val message: String) : UpdateUiState
}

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
    val scope = rememberCoroutineScope()
    var tier by remember { mutableIntStateOf(BoostPrefs.getTier(context)) }
    var status by remember { mutableStateOf(telegramStatus(context)) }
    val (ownVersionName, ownVersionCode) = remember { UpdateChecker.currentVersion(context) }
    var updateState by remember { mutableStateOf<UpdateUiState>(UpdateUiState.Idle) }
    val selected = BoostTiers.byId(tier)

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        status = telegramStatus(context)
    }

    Scaffold(
        containerColor = MiuixTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = stringResource(R.string.app_name),
                subtitle = stringResource(R.string.ui_subtitle),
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

            SmallTitle(stringResource(R.string.section_speed_tier))
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                insideMargin = PaddingValues(0.dp),
            ) {
                BoostTiers.all.forEach { spec ->
                    val tierName = stringResource(spec.titleRes)
                    RadioButtonPreference(
                        title = stringResource(R.string.tier_title, spec.id + 1, tierName),
                        summary = stringResource(spec.summaryRes),
                        selected = tier == spec.id,
                        onClick = {
                            tier = spec.id
                            BoostPrefs.setTier(context, spec.id)
                        },
                    )
                }
            }

            SmallTitle(stringResource(R.string.section_current_settings))
            ParameterCard(selected)

            SmallTitle(stringResource(R.string.section_updates))
            UpdateCard(
                currentVersionName = ownVersionName,
                currentVersionCode = ownVersionCode,
                state = updateState,
                onCheck = {
                    if (updateState != UpdateUiState.Checking) {
                        updateState = UpdateUiState.Checking
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                UpdateChecker.check(context)
                            }
                            updateState = when (result) {
                                is UpdateResult.UpToDate -> UpdateUiState.UpToDate
                                is UpdateResult.Available -> UpdateUiState.Available(result.info)
                                is UpdateResult.Failed -> UpdateUiState.Failed(result.message)
                            }
                        }
                    }
                },
                onDownload = { url -> openUrl(context, url) },
            )

            Text(
                text = stringResource(R.string.footnote_changes),
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 12.dp),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Text(
                text = stringResource(R.string.footnote_scope),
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
                stringResource(R.string.status_not_found)
            } else {
                stringResource(
                    R.string.status_telegram_version,
                    status.versionName,
                    status.versionCode ?: 0L,
                )
            },
            style = MiuixTheme.textStyles.title3,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = when {
                status.versionName == null ->
                    stringResource(
                        R.string.status_install_first,
                        TelegramSupport.VERSION_NAME,
                    )
                status.verified ->
                    stringResource(
                        R.string.status_version_matched,
                        TelegramSupport.VERIFIED_VERSION_NAME,
                    )
                else -> stringResource(R.string.status_version_unsupported)
            },
            style = MiuixTheme.textStyles.body2,
            color = if (status.verified) {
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
        ParameterRow(
            stringResource(R.string.param_chunk_size),
            stringResource(R.string.value_kb, spec.chunkKb),
        )
        ParameterRow(
            stringResource(R.string.param_max_requests),
            stringResource(R.string.value_request_count, spec.maxRequests),
        )
        ParameterRow(
            stringResource(R.string.param_connection_pool),
            stringResource(R.string.value_connection_count),
        )
        ParameterRow(
            stringResource(R.string.param_large_window),
            stringResource(R.string.value_window_mib, spec.windowMiB),
        )
        ParameterRow(
            stringResource(R.string.param_small_budget),
            stringResource(R.string.value_small_budget),
        )
        ParameterRow(
            stringResource(R.string.param_large_scheduler),
            stringResource(R.string.value_count_scheduler),
        )
    }
}

@Composable
private fun UpdateCard(
    currentVersionName: String,
    currentVersionCode: Long,
    state: UpdateUiState,
    onCheck: () -> Unit,
    onDownload: (String) -> Unit,
) {
    val checking = state is UpdateUiState.Checking
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        insideMargin = PaddingValues(0.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = !checking) { onCheck() }
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.update_check_title),
                    style = MiuixTheme.textStyles.title3,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = when (state) {
                        UpdateUiState.Idle -> stringResource(
                            R.string.update_current_version,
                            currentVersionName,
                            currentVersionCode,
                        )
                        UpdateUiState.Checking -> stringResource(R.string.update_checking)
                        UpdateUiState.UpToDate -> stringResource(R.string.update_up_to_date)
                        is UpdateUiState.Available -> stringResource(
                            R.string.update_available,
                            state.info.versionName,
                            state.info.versionCode,
                        )
                        is UpdateUiState.Failed -> stringResource(
                            R.string.update_failed,
                            state.message,
                        )
                    },
                    style = MiuixTheme.textStyles.body2,
                    color = if (state is UpdateUiState.Failed) {
                        MiuixTheme.colorScheme.error
                    } else {
                        MiuixTheme.colorScheme.onSurfaceVariantSummary
                    },
                )
            }
            Text(
                text = "›",
                style = MiuixTheme.textStyles.title2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        if (state is UpdateUiState.Available) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onDownload(state.info.apkUrl) }
                    .padding(horizontal = 20.dp, vertical = 14.dp),
            ) {
                Text(
                    text = stringResource(R.string.update_download),
                    style = MiuixTheme.textStyles.title3,
                    color = MiuixTheme.colorScheme.primary,
                )
                if (state.info.releaseNotes.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.update_notes, state.info.releaseNotes),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }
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
    for (pkg in TelegramSupport.PACKAGES) {
        try {
            val info = context.packageManager.getPackageInfo(pkg, 0)
            return TelegramStatus(
                versionName = info.versionName,
                versionCode = TelegramSupport.versionCode(info),
                verified = TelegramSupport.isVerifiedVersion(info),
            )
        } catch (_: PackageManager.NameNotFoundException) {
            // Try the next Telegram package.
        }
    }
    return TelegramStatus(null, null, false)
}

private fun openUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}
