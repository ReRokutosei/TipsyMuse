package elfy.tipsy.muse.ui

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: AppSettings,
    logs: List<String>,
    busyText: String?,
    topPadding: PaddingValues,
    onScrolledChanged: (Boolean) -> Unit = {},
    onUpdateDefaults: ((AppSettings) -> AppSettings) -> Unit,
    onShowHelp: (String, String) -> Unit,
    onReprocessAll: () -> Unit,
    onClearLogs: () -> Unit,
) {
    val listState = rememberLazyListState()
    val isScrolled by remember(listState) { derivedStateOf { listState.canScrollBackward } }
    LaunchedEffect(isScrolled) { onScrolledChanged(isScrolled) }

    val showBackdropSettings = settings.defaultFitPolicy != ImportFitPolicy.FORCE_CROP

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp),
        contentPadding = PaddingValues(
            top = topPadding.calculateTopPadding() + 8.dp,
            bottom = topPadding.calculateBottomPadding() + 92.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { SmallTitle(stringResource(R.string.settings_section_defaults)) }
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LabelWithHelp(
                        title = stringResource(R.string.settings_picker_mode),
                        summary = stringResource(R.string.settings_picker_mode_help),
                        onShowHelp = onShowHelp,
                    )
                    SegmentedChoiceRow(
                        items = PickerMode.entries,
                        selected = settings.pickerMode,
                        label = { stringResource(it.labelRes) },
                        onSelect = { mode -> onUpdateDefaults { it.copy(pickerMode = mode) } },
                    )
                    LabelWithHelp(
                        title = stringResource(R.string.settings_fit_policy),
                        summary = stringResource(R.string.settings_fit_policy_help),
                        onShowHelp = onShowHelp,
                    )
                    SegmentedChoiceRow(
                        items = ImportFitPolicy.entries,
                        selected = settings.defaultFitPolicy,
                        label = { stringResource(it.labelRes) },
                        onSelect = { policy -> onUpdateDefaults { it.copy(defaultFitPolicy = policy) } },
                    )
                    AnimatedVisibility(
                        visible = showBackdropSettings,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            LabelWithHelp(
                                title = stringResource(R.string.settings_backdrop),
                                summary = stringResource(R.string.settings_backdrop_help),
                                onShowHelp = onShowHelp,
                            )
                            SegmentedChoiceRow(
                                items = BackdropStyle.entries,
                                selected = settings.defaultBackdropStyle,
                                label = { stringResource(it.labelRes) },
                                onSelect = { style -> onUpdateDefaults { it.copy(defaultBackdropStyle = style) } },
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                LabelWithHelp(
                                    title = stringResource(R.string.settings_desaturate),
                                    summary = stringResource(R.string.settings_desaturate_help),
                                    onShowHelp = onShowHelp,
                                )
                                Text(
                                    text = "${(settings.defaultDesaturate * 100).roundToInt()}%",
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                            Slider(
                                value = settings.defaultDesaturate,
                                valueRange = 0f..0.75f,
                                onValueChange = { v -> onUpdateDefaults { it.copy(defaultDesaturate = v) } },
                            )
                        }
                    }
                }
            }
        }
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column {
                    SwitchPreferenceWithHelp(
                        title = stringResource(R.string.settings_onnx),
                        summary = stringResource(R.string.settings_onnx_summary),
                        helpSummary = stringResource(R.string.settings_onnx_help),
                        checked = settings.useOnnxSubjectDetection,
                        onCheckedChange = { checked -> onUpdateDefaults { it.copy(useOnnxSubjectDetection = checked) } },
                        onShowHelp = onShowHelp,
                    )
                    AnimatedVisibility(
                        visible = showBackdropSettings,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        SwitchPreferenceWithHelp(
                            title = stringResource(R.string.settings_seam_soften),
                            summary = null,
                            helpSummary = stringResource(R.string.settings_seam_soften_help),
                            checked = settings.defaultSeamSoften,
                            onCheckedChange = { checked -> onUpdateDefaults { it.copy(defaultSeamSoften = checked) } },
                            onShowHelp = onShowHelp,
                        )
                    }
                }
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SmallTitle(
                    text = stringResource(R.string.settings_section_batch),
                    insideMargin = PaddingValues(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                )
                SettingsHelpButton(
                    title = stringResource(R.string.settings_reprocess),
                    summary = stringResource(R.string.settings_reprocess_help),
                    onShowHelp = onShowHelp,
                )
            }
        }
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextButton(
                        text = busyText ?: stringResource(R.string.settings_reprocess),
                        enabled = busyText == null,
                        cornerRadius = PillCornerRadius,
                        onClick = onReprocessAll,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        if (BuildConfig.DEBUG) {
            item { SmallTitle(stringResource(R.string.settings_section_logs)) }
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TextButton(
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
                                .clip(RoundedCornerShape(10.dp))
                                .background(MiuixTheme.colorScheme.surfaceContainerHigh)
                                .padding(10.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LabelWithHelp(
    title: String,
    summary: String,
    onShowHelp: (String, String) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = title,
            style = MiuixTheme.textStyles.body1,
            fontWeight = FontWeight.Medium,
        )
        Spacer(modifier = Modifier.width(2.dp))
        SettingsHelpButton(
            title = title,
            summary = summary,
            onShowHelp = onShowHelp,
        )
    }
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
