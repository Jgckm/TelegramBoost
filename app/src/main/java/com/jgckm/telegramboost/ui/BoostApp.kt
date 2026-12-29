package com.jgckm.telegramboost.ui

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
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
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.preference.RadioButtonPreference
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
    val verified: Boolean,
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
    TIERS(
        titleRes = R.string.page_tiers,
        labelRes = R.string.tab_tiers,
        iconRes = R.drawable.ic_tier,
    ),
    UPDATES(
        titleRes = R.string.section_updates,
        labelRes = R.string.tab_updates,
        iconRes = R.drawable.ic_update,
    ),
    ABOUT(
        titleRes = R.string.section_about,
        labelRes = R.string.tab_about,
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
            )
            BoostPage.TIERS -> TiersPage(
                padding = padding,
                tier = tier,
                selected = selected,
                onTierChange = { id ->
                    tier = id
                    BoostPrefs.setTier(context, id)
                },
            )
            BoostPage.UPDATES -> UpdatesPage(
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
            BoostPage.ABOUT -> AboutPage(
                padding = padding,
                versionName = ownVersionName,
                versionCode = ownVersionCode,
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
) {
    ScrollablePage(padding) {
        HeroCard(status)
        HomeStats(selected)
        HomeInfoCard(
            status = status,
            selected = selected,
            versionName = versionName,
            versionCode = versionCode,
        )
    }
}

@Composable
private fun TiersPage(
    padding: PaddingValues,
    tier: Int,
    selected: BoostTier,
    onTierChange: (Int) -> Unit,
) {
    ScrollablePage(padding) {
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
                    onClick = { onTierChange(spec.id) },
                )
            }
        }

        SmallTitle(stringResource(R.string.section_current_settings))
        ParameterCard(selected)

        Text(
            text = stringResource(R.string.footnote_changes),
            modifier = Modifier.padding(horizontal = 28.dp, vertical = 12.dp),
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
private fun UpdatesPage(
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
private fun AboutPage(
    padding: PaddingValues,
    versionName: String,
    versionCode: Long,
    onOpenUrl: (String) -> Unit,
) {
    ScrollablePage(padding) {
        AboutCard(
            versionName = versionName,
            versionCode = versionCode,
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
private fun HeroCard(status: TelegramStatus) {
    val dark = isSystemInDarkTheme()
    val heroBg = if (dark) Color(0xFF1E3A29) else Color(0xFFDFF6E4)
    val heroText = if (dark) Color(0xFFEAF7ED) else Color(0xFF101511)
    val heroSub = if (dark) Color(0xFFB8D6C0) else Color(0xFF5D6B61)
    val checkColor = Color(0xFF36C65A)
    val badgeColor = Color(0xFF36B95A)
    val statusTitle: String
    val statusSubtitle: String
    when {
        status.versionName == null -> {
            statusTitle = stringResource(R.string.hero_status_not_found)
            statusSubtitle = stringResource(
                R.string.hero_subtitle_install,
                TelegramSupport.VERSION_NAME,
            )
        }
        status.verified -> {
            statusTitle = stringResource(R.string.hero_status_ready)
            statusSubtitle = stringResource(
                R.string.hero_subtitle_telegram,
                status.versionName,
                status.versionCode ?: 0L,
            )
        }
        else -> {
            statusTitle = stringResource(R.string.hero_status_untested)
            statusSubtitle = stringResource(
                R.string.hero_subtitle_telegram,
                status.versionName,
                status.versionCode ?: 0L,
            )
        }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(heroBg)
            .height(188.dp),
    ) {
        Icon(
            ImageVector.vectorResource(R.drawable.ic_check_circle),
            null,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 28.dp, y = 28.dp)
                .size(150.dp),
            tint = if (status.verified) checkColor else checkColor.copy(alpha = 0.45f),
        )
        Text(
            text = stringResource(R.string.hero_badge),
            style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(18.dp)
                .background(badgeColor, RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp, vertical = 4.dp),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(20.dp),
        ) {
            Text(
                text = statusTitle,
                style = MiuixTheme.textStyles.title1,
                color = heroText,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = statusSubtitle,
                style = MiuixTheme.textStyles.body2,
                color = heroSub,
            )
        }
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
        insideMargin = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
    ) {
        Text(
            text = value,
            style = MiuixTheme.textStyles.title1,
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
private fun ParameterCard(spec: BoostTier) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        insideMargin = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MetricCell(
                label = stringResource(R.string.param_chunk_size),
                value = stringResource(R.string.value_kb, spec.chunkKb),
                modifier = Modifier.weight(1f),
            )
            MetricCell(
                label = stringResource(R.string.param_max_requests),
                value = stringResource(R.string.value_request_count, spec.maxRequests),
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MetricCell(
                label = stringResource(R.string.param_connection_pool),
                value = stringResource(R.string.value_connection_count),
                modifier = Modifier.weight(1f),
            )
            MetricCell(
                label = stringResource(R.string.param_large_window),
                value = stringResource(R.string.value_window_mib, spec.windowMiB),
                modifier = Modifier.weight(1f),
            )
        }
        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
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
private fun MetricCell(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = MiuixTheme.textStyles.title3,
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
        modifier = rowModifier.padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.SemiBold),
            color = MiuixTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = value,
            style = MiuixTheme.textStyles.body2,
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
