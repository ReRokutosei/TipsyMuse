package elfy.tipsy.muse.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import elfy.tipsy.muse.BuildConfig
import elfy.tipsy.muse.R
import elfy.tipsy.muse.model.AppSettings
import elfy.tipsy.muse.model.BackdropStyle
import elfy.tipsy.muse.model.ImportFitPolicy
import elfy.tipsy.muse.model.PickerMode
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: AppSettings,
    logs: List<String>,
    busyText: String?,
    onBack: () -> Unit,
    onUpdateDefaults: ((AppSettings) -> AppSettings) -> Unit,
    onReprocessAll: () -> Unit,
    onStopReprocess: () -> Unit,
    onClearLogs: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val backdrop = rememberLayerBackdrop()
    val listState = rememberLazyListState()
    val isScrolled by remember(listState) { derivedStateOf { listState.canScrollBackward } }

    var activeHelpDialog by remember { mutableStateOf<Pair<String, String>?>(null) }
    val helpDialogCache = remember { object { var last: Pair<String, String>? = null } }
    if (activeHelpDialog != null) {
        helpDialogCache.last = activeHelpDialog
    }
    val displayHelpDialog = activeHelpDialog ?: helpDialogCache.last
    var showReprocessConfirm by remember { mutableStateOf(false) }
    var showLogsSheet by remember { mutableStateOf(false) }

    val showBackdropSettings = settings.defaultFitPolicy != ImportFitPolicy.FORCE_CROP
    val pickerItems = PickerMode.entries.map { stringResource(it.labelRes) }
    val fitPolicyItems = ImportFitPolicy.entries.map { stringResource(it.labelRes) }
    val backdropItems = BackdropStyle.entries.map { stringResource(it.labelRes) }

    Scaffold(
        topBar = {
            GlassTopAppBar(
                title = stringResource(R.string.tab_settings),
                expandable = false,
                progressiveBlur = true,
                backdrop = backdrop,
                isContentScrolled = isScrolled,
                navigationIcon = {
                    GlassIconButton(onClick = onBack) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Back),
                            contentDescription = stringResource(R.string.action_back),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                },
            )
        },
    ) { padding ->
        InfoOverlayDialog(
            show = activeHelpDialog != null,
            title = displayHelpDialog?.first.orEmpty(),
            summary = displayHelpDialog?.second.orEmpty(),
            backdrop = backdrop,
            onDismiss = { activeHelpDialog = null },
            onDismissFinished = { helpDialogCache.last = null },
        )
        ConfirmOverlayDialog(
            show = showReprocessConfirm,
            title = stringResource(R.string.settings_reprocess_confirm_title),
            summary = stringResource(R.string.settings_reprocess_help),
            confirmText = stringResource(R.string.settings_reprocess_confirm_action),
            backdrop = backdrop,
            onConfirm = {
                showReprocessConfirm = false
                onReprocessAll()
            },
            onDismiss = { showReprocessConfirm = false },
        )
        if (BuildConfig.DEBUG) {
            GlassBottomSheet(
                show = showLogsSheet,
                backdrop = backdrop,
                title = stringResource(R.string.settings_section_logs),
                onDismissRequest = { showLogsSheet = false },
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(innerPadding)
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .padding(bottom = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ActionTextButton(
                        text = stringResource(R.string.settings_clear_logs),
                        cornerRadius = PillCornerRadius,
                        onClick = onClearLogs,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = if (logs.isEmpty()) stringResource(R.string.settings_logs_empty)
                        else logs.asReversed().joinToString("\n"),
                        style = MiuixTheme.textStyles.footnote2,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MiuixTheme.colorScheme.surfaceContainerHigh)
                            .verticalScroll(rememberScrollState())
                            .padding(10.dp),
                    )
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop)
                .background(MiuixTheme.colorScheme.surface)
                .padding(horizontal = 12.dp),
            contentPadding = PaddingValues(
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { SmallTitle(stringResource(R.string.settings_section_import)) }
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    WeightedGlassDropdownPreference(
                        title = stringResource(R.string.settings_picker_mode),
                        items = pickerItems,
                        selectedIndex = settings.pickerMode.ordinal,
                        backdrop = backdrop,
                        onSelectedIndexChange = { idx ->
                            val mode = PickerMode.entries[idx]
                            onUpdateDefaults { it.copy(pickerMode = mode) }
                        },
                    )
                }
            }

            item { SmallTitle(stringResource(R.string.settings_section_framing)) }
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column {
                        WeightedGlassDropdownPreference(
                            title = "",
                            startAction = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = stringResource(R.string.settings_fit_policy),
                                        style = MiuixTheme.textStyles.headline1,
                                        fontWeight = FontWeight.Medium,
                                        color = MiuixTheme.colorScheme.onSurface,
                                    )
                                    Spacer(modifier = Modifier.width(2.dp))
                                    SettingsHelpButton(
                                        title = stringResource(R.string.settings_fit_policy),
                                        summary = stringResource(R.string.settings_fit_policy_help),
                                        onShowHelp = { title, summary -> activeHelpDialog = title to summary },
                                    )
                                }
                            },
                            items = fitPolicyItems,
                            selectedIndex = settings.defaultFitPolicy.ordinal,
                            backdrop = backdrop,
                            onSelectedIndexChange = { idx ->
                                val policy = ImportFitPolicy.entries[idx]
                                onUpdateDefaults { it.copy(defaultFitPolicy = policy) }
                            },
                        )
                        AnimatedVisibility(
                            visible = showBackdropSettings,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut(),
                        ) {
                            Column {
                                WeightedGlassDropdownPreference(
                                    title = stringResource(R.string.settings_backdrop),
                                    items = backdropItems,
                                    selectedIndex = settings.defaultBackdropStyle.ordinal,
                                    backdrop = backdrop,
                                    onSelectedIndexChange = { idx ->
                                        val style = BackdropStyle.entries[idx]
                                        onUpdateDefaults { it.copy(defaultBackdropStyle = style) }
                                    },
                                )
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = stringResource(R.string.settings_desaturate),
                                            style = MiuixTheme.textStyles.headline1,
                                            fontWeight = FontWeight.Medium,
                                            color = MiuixTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "${(settings.defaultDesaturate * 100).roundToInt()}%",
                                            style = MiuixTheme.textStyles.body2,
                                            color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                        )
                                    }
                                    ValueSliderWithSteps(
                                        value = settings.defaultDesaturate,
                                        valueRange = 0f..0.75f,
                                        onValueChange = { v -> onUpdateDefaults { it.copy(defaultDesaturate = v) } },
                                    )
                                }
                                SwitchPreference(
                                    checked = settings.defaultSeamSoften,
                                    onCheckedChange = { checked -> onUpdateDefaults { it.copy(defaultSeamSoften = checked) } },
                                    title = stringResource(R.string.settings_seam_soften),
                                    summary = stringResource(R.string.settings_seam_soften_summary),
                                )
                                SwitchPreference(
                                    checked = settings.defaultRoundedCorners,
                                    onCheckedChange = { checked -> onUpdateDefaults { it.copy(defaultRoundedCorners = checked) } },
                                    title = stringResource(R.string.settings_rounded_corners),
                                )
                                AnimatedVisibility(
                                    visible = settings.defaultRoundedCorners,
                                    enter = expandVertically() + fadeIn(),
                                    exit = shrinkVertically() + fadeOut(),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = stringResource(R.string.settings_corner_radius),
                                                style = MiuixTheme.textStyles.headline1,
                                                fontWeight = FontWeight.Medium,
                                                color = MiuixTheme.colorScheme.onSurface,
                                            )
                                            Text(
                                                text = "${(settings.defaultCornerRadius * 100).roundToInt()}%",
                                                style = MiuixTheme.textStyles.body2,
                                                color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                            )
                                        }
                                        ValueSliderWithSteps(
                                            value = settings.defaultCornerRadius,
                                            valueRange = 0.02f..0.20f,
                                            onValueChange = { v -> onUpdateDefaults { it.copy(defaultCornerRadius = v) } },
                                        )
                                    }
                                }
                            }
                        }
                        SwitchPreference(
                            checked = settings.autoRotateLandscape,
                            onCheckedChange = { checked -> onUpdateDefaults { it.copy(autoRotateLandscape = checked) } },
                            title = stringResource(R.string.settings_auto_rotate_landscape),
                            summary = stringResource(R.string.settings_auto_rotate_landscape_summary),
                        )
                    }
                }
            }

            item { SmallTitle(stringResource(R.string.settings_section_engine)) }
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    SwitchPreferenceWithHelp(
                        title = stringResource(R.string.settings_face_detect),
                        summary = stringResource(R.string.settings_face_detect_summary),
                        helpSummary = stringResource(R.string.settings_face_detect_help),
                        checked = settings.useAnimeFaceDetection,
                        onCheckedChange = { checked -> onUpdateDefaults { it.copy(useAnimeFaceDetection = checked) } },
                        onShowHelp = { title, summary -> activeHelpDialog = title to summary },
                    )
                }
            }

            item { SmallTitle(stringResource(R.string.settings_section_maintenance)) }
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = stringResource(
                            if (busyText != null) R.string.settings_stop_reprocess else R.string.settings_reprocess,
                        ),
                        summary = busyText ?: stringResource(R.string.settings_reprocess_summary),
                        onClick = {
                            if (busyText != null) onStopReprocess() else showReprocessConfirm = true
                        },
                    )
                }
            }

            if (BuildConfig.DEBUG) {
                item { SmallTitle(stringResource(R.string.settings_section_logs)) }
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        ArrowPreference(
                            title = stringResource(R.string.settings_section_logs),
                            endActions = {
                                TrailingValueText(
                                    if (logs.isEmpty()) stringResource(R.string.settings_logs_empty)
                                    else stringResource(R.string.settings_logs_count, logs.size),
                                )
                            },
                            onClick = { showLogsSheet = true },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TrailingValueText(text: String) {
    Text(
        text = text,
        style = MiuixTheme.textStyles.body2,
        color = MiuixTheme.colorScheme.onSurfaceVariantActions,
        maxLines = 1,
        softWrap = false,
    )
}

@Composable
private fun SwitchPreferenceWithHelp(
    title: String,
    summary: String?,
    helpSummary: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onShowHelp: (String, String) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Switch) { onCheckedChange(!checked) }
            .padding(BasicComponentDefaults.InsideMargin),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MiuixTheme.textStyles.headline1,
                    fontWeight = FontWeight.Medium,
                    color = MiuixTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.width(2.dp))
                SettingsHelpButton(
                    title = title,
                    summary = helpSummary,
                    onShowHelp = onShowHelp,
                )
            }
            if (!summary.isNullOrEmpty()) {
                Text(
                    text = summary,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}
