package com.jgckm.telegramboost.ui

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.jgckm.telegramboost.BoostPrefs
import com.jgckm.telegramboost.BoostTier
import com.jgckm.telegramboost.BoostTiers
import com.jgckm.telegramboost.R
import com.jgckm.telegramboost.TelegramSupport
import com.jgckm.telegramboost.UpdateChecker
import com.jgckm.telegramboost.UpdateInfo
import com.jgckm.telegramboost.UpdateResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme

private const val REPO_URL = "https://github.com/Jgckm/TelegramBoost"
private const val ISSUES_URL = "$REPO_URL/issues"
private const val RELEASES_URL = "$REPO_URL/releases/latest"

private data class TelegramStatus(
    val versionName: String?,
    val versionCode: Long?,
)

private sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data object UpToDate : UpdateUiState
    data class Available(val info: UpdateInfo) : UpdateUiState
    data class Failed(val message: String) : UpdateUiState
}

private enum class BoostPage(
    val titleRes: Int,
    val labelRes: Int,
    val iconRes: Int,
) {
    HOME(
        titleRes = R.string.app_name,
        labelRes = R.string.tab_home,
        iconRes = R.drawable.ic_home,
    ),
    MORE(
        titleRes = R.string.page_more,
        labelRes = R.string.tab_more,
        iconRes = R.drawable.ic_about,
    ),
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
    var autoCheck by remember { mutableStateOf(BoostPrefs.isAutoCheckUpdateEnabled(context)) }
    val (ownVersionName, ownVersionCode) = remember { UpdateChecker.currentVersion(context) }
    var updateState by remember {
        mutableStateOf<UpdateUiState>(
            UpdateChecker.loadPersistedUpdate(context, ownVersionCode)
                ?.let { UpdateUiState.Available(it) }
                ?: UpdateUiState.Idle,
        )
    }
    val selected = BoostTiers.byId(tier)
    var pageIndex by rememberSaveable { mutableIntStateOf(0) }
    val page = BoostPage.entries[pageIndex]

    val performCheck: (Boolean) -> Unit = { manual ->
        val previousState = updateState
        if (previousState !is UpdateUiState.Checking) {
            updateState = UpdateUiState.Checking
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    UpdateChecker.check(context)
                }
                when (result) {
                    is UpdateResult.UpToDate -> {
                        UpdateChecker.persistUpdate(context, null)
                        BoostPrefs.markUpdateChecked(context, ownVersionCode)
                        updateState = UpdateUiState.UpToDate
                    }
                    is UpdateResult.Available -> {
                        UpdateChecker.persistUpdate(context, result.info)
                        BoostPrefs.markUpdateChecked(context, ownVersionCode)
                        updateState = UpdateUiState.Available(result.info)
                    }
                    is UpdateResult.Failed -> {
                        BoostPrefs.markUpdateChecked(context, ownVersionCode)
                        updateState =
                            if (manual) {
                                UpdateUiState.Failed(result.message)
                            } else if (previousState is UpdateUiState.Available) {
                                previousState
                            } else {
                                UpdateUiState.Idle
                            }
                    }
                }
            }
        }
    }
    val autoCheckIfDue: () -> Unit = {
        if (autoCheck && BoostPrefs.shouldAutoCheckUpdate(context, ownVersionCode)) {
            performCheck(false)
        }
    }
    LaunchedEffect(autoCheck) {
        if (autoCheck) autoCheckIfDue()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        status = telegramStatus(context)
        if (autoCheck) autoCheckIfDue()
    }

    val pageBackground = if (isSystemInDarkTheme()) {
        MiuixTheme.colorScheme.background
    } else {
        Color(0xFFF7F7F7)
    }
    Scaffold(
        containerColor = pageBackground,
        topBar = {
            TopAppBar(
                title = stringResource(page.titleRes),
            )
        },
        bottomBar = {
            NavigationBar {
                BoostPage.entries.forEachIndexed { index, item ->
                    NavigationBarItem(
                        selected = pageIndex == index,
                        onClick = { pageIndex = index },
                        icon = ImageVector.vectorResource(item.iconRes),
                        label = stringResource(item.labelRes),
                    )
                }
            }
        },
    ) { padding ->
        when (page) {
            BoostPage.HOME -> HomePage(
                padding = padding,
                status = status,
                selected = selected,
                versionName = ownVersionName,
                versionCode = ownVersionCode,
                tier = tier,
                onTierChange = { id ->
                    tier = id
                    BoostPrefs.setTier(context, id)
                },
            )
            BoostPage.MORE -> MorePage(
                padding = padding,
                currentVersionName = ownVersionName,
                currentVersionCode = ownVersionCode,
                state = updateState,
                autoCheck = autoCheck,
                onAutoCheckChange = { enabled ->
                    autoCheck = enabled
                    BoostPrefs.setAutoCheckUpdateEnabled(context, enabled)
                },
                onCheck = { performCheck(true) },
                onDownload = { url -> openUrl(context, url) },
                onOpenUrl = { url -> openUrl(context, url) },
            )
        }
    }
}

@Composable
private fun ScrollablePage(
    padding: PaddingValues,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .verticalScroll(rememberScrollState())
            .padding(top = 8.dp, bottom = 28.dp),
        content = content,
    )
}

@Composable
private fun HomePage(
    padding: PaddingValues,
    status: TelegramStatus,
    selected: BoostTier,
    versionName: String,
    versionCode: Long,
    tier: Int,
    onTierChange: (Int) -> Unit,
) {
    ScrollablePage(padding) {
        SmallTitle(stringResource(R.string.section_current_config))
        HomeStats(selected)
        SmallTitle(stringResource(R.string.section_speed_tier))
        TierSelector(tier = tier, onTierChange = onTierChange)
        SmallTitle(stringResource(R.string.section_module_info))
        HomeInfoCard(
            status = status,
            selected = selected,
            versionName = versionName,
            versionCode = versionCode,
        )
        Text(
            text = stringResource(R.string.home_footnote),
            modifier = Modifier.padding(horizontal = 28.dp, vertical = 12.dp),
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
private fun TierSelector(
    tier: Int,
    onTierChange: (Int) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BoostTiers.all.forEach { spec ->
            val isSelected = tier == spec.id
            val shape = RoundedCornerShape(CardDefaults.CornerRadius)
            val borderModifier = if (isSelected) {
                Modifier.border(1.5.dp, MiuixTheme.colorScheme.primary, shape)
            } else {
                Modifier
            }
            Card(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 112.dp)
                    .then(borderModifier)
                    .selectable(
                        selected = isSelected,
                        onClick = { onTierChange(spec.id) },
                        role = Role.RadioButton,
                    ),
                insideMargin = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.tier_short, spec.id + 1),
                        style = MiuixTheme.textStyles.footnote1,
                        color = if (isSelected) {
                            MiuixTheme.colorScheme.primary
                        } else {
                            MiuixTheme.colorScheme.onSurfaceVariantSummary
                        },
                    )
                    Text(
                        text = stringResource(spec.titleRes),
                        style = MiuixTheme.textStyles.title3,
                        color = if (isSelected) {
                            MiuixTheme.colorScheme.primary
                        } else {
                            MiuixTheme.colorScheme.onSurface
                        },
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.tier_compact_requests, spec.maxRequests),
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        Text(
                            text = stringResource(R.string.value_window_mib, spec.windowMiB),
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MorePage(
    padding: PaddingValues,
    currentVersionName: String,
    currentVersionCode: Long,
    state: UpdateUiState,
    autoCheck: Boolean,
    onAutoCheckChange: (Boolean) -> Unit,
    onCheck: () -> Unit,
    onDownload: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    ScrollablePage(padding) {
        SmallTitle(stringResource(R.string.section_updates))
        UpdateCard(
            currentVersionName = currentVersionName,
            currentVersionCode = currentVersionCode,
            state = state,
            autoCheck = autoCheck,
            onAutoCheckChange = onAutoCheckChange,
            onCheck = onCheck,
            onDownload = onDownload,
        )
        UpdateDetailsCard(
            versionName = currentVersionName,
            versionCode = currentVersionCode,
            onOpenUrl = onOpenUrl,
        )
        SmallTitle(stringResource(R.string.section_about))
        AboutCard(
            versionName = currentVersionName,
            versionCode = currentVersionCode,
            onOpenUrl = onOpenUrl,
        )
        Text(
            text = stringResource(R.string.footnote_scope),
            modifier = Modifier.padding(horizontal = 28.dp, vertical = 12.dp),
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
private fun UpdateDetailsCard(
    versionName: String,
    versionCode: Long,
    onOpenUrl: (String) -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        insideMargin = PaddingValues(0.dp),
    ) {
        InfoRow(
            label = stringResource(R.string.update_info_version),
            value = stringResource(R.string.about_version_value, versionName, versionCode),
        )
        HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
        InfoRow(
            label = stringResource(R.string.update_info_source),
            value = stringResource(R.string.update_info_source_value),
            valueIsLink = true,
            onClick = { onOpenUrl(RELEASES_URL) },
        )
        HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
        InfoRow(
            label = stringResource(R.string.update_info_interval),
            value = stringResource(R.string.update_info_interval_value),
        )
    }
}

@Composable
private fun HomeStats(spec: BoostTier) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        StatCard(
            value = stringResource(R.string.value_request_count, spec.maxRequests),
            label = stringResource(R.string.home_stat_requests),
            modifier = Modifier.weight(1f),
        )
        StatCard(
            value = stringResource(R.string.value_window_mib, spec.windowMiB),
            label = stringResource(R.string.home_stat_window),
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun StatCard(value: String, label: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text(
            text = value,
            style = MiuixTheme.textStyles.title1.copy(
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
            ),
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
private fun HomeInfoCard(
    status: TelegramStatus,
    selected: BoostTier,
    versionName: String,
    versionCode: Long,
) {
    val telegramVersion = if (status.versionName == null) {
        stringResource(R.string.home_info_not_found)
    } else {
        stringResource(
            R.string.about_version_value,
            status.versionName,
            status.versionCode ?: 0L,
        )
    }
    val tierName = stringResource(selected.titleRes)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        insideMargin = PaddingValues(0.dp),
    ) {
        InfoRow(
            label = stringResource(R.string.home_info_module_version),
            value = stringResource(R.string.about_version_value, versionName, versionCode),
        )
        HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
        InfoRow(
            label = stringResource(R.string.home_info_telegram_version),
            value = telegramVersion,
        )
        HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
        InfoRow(
            label = stringResource(R.string.home_info_tier),
            value = stringResource(R.string.tier_title, selected.id + 1, tierName),
        )
        HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
        InfoRow(
            label = stringResource(R.string.param_chunk_size),
            value = stringResource(R.string.value_kb, selected.chunkKb),
        )
        HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
        InfoRow(
            label = stringResource(R.string.param_large_window),
            value = stringResource(R.string.value_window_mib, selected.windowMiB),
        )
    }
}

@Composable
private fun UpdateCard(
    currentVersionName: String,
    currentVersionCode: Long,
    state: UpdateUiState,
    autoCheck: Boolean,
    onAutoCheckChange: (Boolean) -> Unit,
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
        SwitchPreference(
            checked = autoCheck,
            onCheckedChange = onAutoCheckChange,
            title = stringResource(R.string.update_auto_check_title),
            summary = stringResource(R.string.update_auto_check_summary),
        )
        HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
        ) {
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
                color = when (state) {
                    is UpdateUiState.Failed -> MiuixTheme.colorScheme.error
                    is UpdateUiState.Available -> MiuixTheme.colorScheme.primary
                    else -> MiuixTheme.colorScheme.onSurfaceVariantSummary
                },
            )
            Spacer(Modifier.height(10.dp))
            TextButton(
                text = if (checking) {
                    stringResource(R.string.update_checking_button)
                } else {
                    stringResource(R.string.update_check_button)
                },
                onClick = onCheck,
                enabled = !checking,
                modifier = Modifier.fillMaxWidth(),
            )
            if (state is UpdateUiState.Available) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                if (state.info.releaseNotes.isNotBlank()) {
                    Text(
                        text = stringResource(R.string.update_notes, state.info.releaseNotes),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Spacer(Modifier.height(10.dp))
                }
                TextButton(
                    text = stringResource(R.string.update_download),
                    onClick = { onDownload(state.info.apkUrl) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun AboutCard(
    versionName: String,
    versionCode: Long,
    onOpenUrl: (String) -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        insideMargin = PaddingValues(0.dp),
    ) {
        InfoRow(
            label = stringResource(R.string.about_version),
            value = stringResource(
                R.string.about_version_value,
                versionName,
                versionCode,
            ),
        )
        HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
        InfoRow(
            label = stringResource(R.string.about_github),
            value = stringResource(R.string.about_github_value),
            valueIsLink = true,
            onClick = { onOpenUrl(REPO_URL) },
        )
        HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
        InfoRow(
            label = stringResource(R.string.about_issues),
            value = stringResource(R.string.about_issues_value),
            valueIsLink = true,
            onClick = { onOpenUrl(ISSUES_URL) },
        )
        HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
        InfoRow(
            label = stringResource(R.string.about_license),
            value = stringResource(R.string.about_license_value),
        )
    }
}

@Composable
private fun InfoRow(
    label: String,
    value: String,
    valueIsLink: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val rowModifier = if (onClick != null) {
        Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    } else {
        Modifier.fillMaxWidth()
    }
    Row(
        modifier = rowModifier
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
            color = MiuixTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = value,
            style = MiuixTheme.textStyles.body2.copy(
                fontSize = 13.sp,
            ),
            color = if (valueIsLink) {
                MiuixTheme.colorScheme.primary
            } else {
                MiuixTheme.colorScheme.onSurfaceVariantSummary
            },
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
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
            )
        } catch (_: PackageManager.NameNotFoundException) {
            // Try the next Telegram package.
        }
    }
    return TelegramStatus(null, null)
}

private fun openUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}
