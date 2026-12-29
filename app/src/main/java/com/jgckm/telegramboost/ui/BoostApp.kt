package com.jgckm.telegramboost.ui

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.jgckm.telegramboost.BoostPrefs
import com.jgckm.telegramboost.BoostTier
import com.jgckm.telegramboost.BoostTiers
import com.jgckm.telegramboost.HookBridge
import com.jgckm.telegramboost.R
import com.jgckm.telegramboost.TelegramSupport
import com.jgckm.telegramboost.UpdateChecker
import com.jgckm.telegramboost.UpdateInfo
import com.jgckm.telegramboost.UpdateResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
    PARAMETERS(
        titleRes = R.string.page_parameters,
        labelRes = R.string.tab_parameters,
        iconRes = R.drawable.ic_tier,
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
    var hookActive by remember { mutableStateOf<Boolean?>(null) }
    var hookCheckJob by remember { mutableStateOf<Job?>(null) }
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
    val checkHookScope: () -> Unit = {
        hookCheckJob?.cancel()
        hookCheckJob = null
        if (status.versionName == null || !status.verified) {
            hookActive = null
        } else {
            hookActive = null
            val startedAt = System.currentTimeMillis()
            TelegramSupport.PACKAGES.forEach { packageName ->
                context.sendBroadcast(
                    Intent(HookBridge.ACTION_HOOK_PING).setPackage(packageName),
                )
            }
            hookCheckJob = scope.launch {
                delay(1_200)
                hookActive = BoostPrefs.getHookLastSeen(context) >= startedAt
            }
        }
    }

    LaunchedEffect(autoCheck) {
        if (autoCheck) autoCheckIfDue()
    }
    LaunchedEffect(status.versionName) {
        checkHookScope()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        status = telegramStatus(context)
        if (autoCheck) autoCheckIfDue()
        checkHookScope()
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
                hookActive = hookActive,
                selected = selected,
                versionName = ownVersionName,
                versionCode = ownVersionCode,
                tier = tier,
                onTierChange = { id ->
                    tier = id
                    BoostPrefs.setTier(context, id)
                },
            )
            BoostPage.PARAMETERS -> ParametersPage(
                padding = padding,
                selected = selected,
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
    hookActive: Boolean?,
    selected: BoostTier,
    versionName: String,
    versionCode: Long,
    tier: Int,
    onTierChange: (Int) -> Unit,
) {
    ScrollablePage(padding) {
        HeroCard(status, hookActive)
        HomeStats(selected)
        SmallTitle(stringResource(R.string.section_speed_tier))
        TierSelector(tier = tier, onTierChange = onTierChange)
        HomeInfoCard(
            status = status,
            selected = selected,
            versionName = versionName,
            versionCode = versionCode,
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
            val shape = RoundedCornerShape(18.dp)
            val background = if (isSelected) {
                MiuixTheme.colorScheme.primary.copy(alpha = 0.12f)
            } else {
                MiuixTheme.colorScheme.surface
            }
            val borderModifier = if (isSelected) {
                Modifier.border(1.5.dp, MiuixTheme.colorScheme.primary, shape)
            } else {
                Modifier
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .then(borderModifier)
                    .clip(shape)
                    .background(background)
                    .selectable(
                        selected = isSelected,
                        onClick = { onTierChange(spec.id) },
                        role = Role.RadioButton,
                    )
                    .padding(horizontal = 10.dp, vertical = 12.dp),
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
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(spec.titleRes),
                    style = MiuixTheme.textStyles.title3,
                    color = if (isSelected) {
                        MiuixTheme.colorScheme.primary
                    } else {
                        MiuixTheme.colorScheme.onSurface
                    },
                )
                Spacer(Modifier.height(6.dp))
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

@Composable
private fun ParametersPage(
    padding: PaddingValues,
    selected: BoostTier,
) {
    ScrollablePage(padding) {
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

private data class HeroPalette(
    val background: Color,
    val content: Color,
    val secondary: Color,
    val accent: Color,
    val badge: Color,
    val iconRes: Int,
)

private enum class HeroState {
    NOT_FOUND,
    UNTESTED,
    CHECKING,
    NOT_AUTHORIZED,
    READY,
}

private fun heroState(status: TelegramStatus, hookActive: Boolean?): HeroState = when {
    status.versionName == null -> HeroState.NOT_FOUND
    !status.verified -> HeroState.UNTESTED
    hookActive == true -> HeroState.READY
    hookActive == null -> HeroState.CHECKING
    else -> HeroState.NOT_AUTHORIZED
}

private fun heroPalette(state: HeroState, dark: Boolean): HeroPalette = when (state) {
    HeroState.NOT_FOUND -> if (dark) {
        HeroPalette(
            background = Color(0xFF3A1D20),
            content = Color(0xFFFF8A8A),
            secondary = Color(0xFFD9A0A0),
            accent = Color(0xFFF0646A),
            badge = Color(0xFFD64545),
            iconRes = R.drawable.ic_error_circle,
        )
    } else {
        HeroPalette(
            background = Color(0xFFFFE4E4),
            content = Color(0xFFB42318),
            secondary = Color(0xFF8F5B5B),
            accent = Color(0xFFE5484D),
            badge = Color(0xFFD93C3C),
            iconRes = R.drawable.ic_error_circle,
        )
    }
    HeroState.READY -> if (dark) {
        HeroPalette(
            background = Color(0xFF1E3A29),
            content = Color(0xFFEAF7ED),
            secondary = Color(0xFFB8D6C0),
            accent = Color(0xFF36C65A),
            badge = Color(0xFF36B95A),
            iconRes = R.drawable.ic_check_circle,
        )
    } else {
        HeroPalette(
            background = Color(0xFFDFF6E4),
            content = Color(0xFF101511),
            secondary = Color(0xFF5D6B61),
            accent = Color(0xFF36C65A),
            badge = Color(0xFF36B95A),
            iconRes = R.drawable.ic_check_circle,
        )
    }
    HeroState.CHECKING -> if (dark) {
        HeroPalette(
            background = Color(0xFF26303B),
            content = Color(0xFFE2E8F0),
            secondary = Color(0xFF94A3B8),
            accent = Color(0xFF94A3B8),
            badge = Color(0xFF64748B),
            iconRes = R.drawable.ic_update,
        )
    } else {
        HeroPalette(
            background = Color(0xFFEEF2F6),
            content = Color(0xFF334155),
            secondary = Color(0xFF64748B),
            accent = Color(0xFF6B7A90),
            badge = Color(0xFF64748B),
            iconRes = R.drawable.ic_update,
        )
    }
    HeroState.UNTESTED,
    HeroState.NOT_AUTHORIZED,
    -> if (dark) {
        HeroPalette(
            background = Color(0xFF3A2D18),
            content = Color(0xFFFFD08A),
            secondary = Color(0xFFD3B88A),
            accent = Color(0xFFF0A830),
            badge = Color(0xFFD9820B),
            iconRes = R.drawable.ic_warning_circle,
        )
    } else {
        HeroPalette(
            background = Color(0xFFFFF0D6),
            content = Color(0xFF7A4B00),
            secondary = Color(0xFF8B6B3F),
            accent = Color(0xFFE59A1B),
            badge = Color(0xFFD9820B),
            iconRes = R.drawable.ic_warning_circle,
        )
    }
}

@Composable
private fun HeroCard(status: TelegramStatus, hookActive: Boolean?) {
    val state = heroState(status, hookActive)
    val palette = heroPalette(state, isSystemInDarkTheme())
    val statusTitle: String
    val statusSubtitle: String
    when (state) {
        HeroState.NOT_FOUND -> {
            statusTitle = stringResource(R.string.hero_status_not_found)
            statusSubtitle = stringResource(
                R.string.hero_subtitle_install,
                TelegramSupport.VERSION_NAME,
            )
        }
        HeroState.UNTESTED -> {
            statusTitle = stringResource(R.string.hero_status_untested)
            statusSubtitle = stringResource(
                R.string.hero_subtitle_telegram,
                status.versionName.orEmpty(),
                status.versionCode ?: 0L,
            )
        }
        HeroState.CHECKING -> {
            statusTitle = stringResource(R.string.hero_status_checking)
            statusSubtitle = stringResource(R.string.hero_subtitle_checking)
        }
        HeroState.NOT_AUTHORIZED -> {
            statusTitle = stringResource(R.string.hero_status_not_authorized)
            statusSubtitle = stringResource(R.string.hero_subtitle_not_authorized)
        }
        HeroState.READY -> {
            statusTitle = stringResource(R.string.hero_status_ready)
            statusSubtitle = stringResource(
                R.string.hero_subtitle_telegram,
                status.versionName.orEmpty(),
                status.versionCode ?: 0L,
            )
        }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(palette.background)
            .height(188.dp),
    ) {
        Icon(
            ImageVector.vectorResource(palette.iconRes),
            null,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 28.dp, y = 28.dp)
                .size(150.dp),
            tint = palette.accent,
        )
        Text(
            text = stringResource(R.string.hero_badge),
            style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(18.dp)
                .background(palette.badge, RoundedCornerShape(8.dp))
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
                color = palette.content,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = statusSubtitle,
                style = MiuixTheme.textStyles.body2,
                color = palette.secondary,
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
