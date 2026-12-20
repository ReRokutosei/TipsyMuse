package com.frameshift.wallpaper.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.frameshift.wallpaper.BuildConfig
import com.frameshift.wallpaper.R
import com.frameshift.wallpaper.model.AppSettings
import com.frameshift.wallpaper.model.BackdropStyle
import com.frameshift.wallpaper.model.ImportFitPolicy
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: AppSettings,
    logs: List<String>,
    busyText: String?,
    topPadding: PaddingValues,
    onUpdateDefaults: ((AppSettings) -> AppSettings) -> Unit,
    onReprocessAll: () -> Unit,
    onExportAll: () -> Unit,
    onClearLogs: () -> Unit,
) {
    LazyColumn(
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
                    Text(stringResource(R.string.settings_fit_policy), fontSize = 13.sp)
                    SegmentedChoiceRow(
                        items = ImportFitPolicy.entries,
                        selected = settings.defaultFitPolicy,
                        label = { stringResource(it.labelRes) },
                        onSelect = { policy -> onUpdateDefaults { it.copy(defaultFitPolicy = policy) } },
                    )
                    Text(stringResource(R.string.settings_backdrop), fontSize = 13.sp)
                    SegmentedChoiceRow(
                        items = BackdropStyle.entries,
                        selected = settings.defaultBackdropStyle,
                        label = { stringResource(it.labelRes) },
                        onSelect = { style -> onUpdateDefaults { it.copy(defaultBackdropStyle = style) } },
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(stringResource(R.string.settings_desaturate), fontSize = 13.sp)
                        Text(
                            text = "${(settings.defaultDesaturate * 100).roundToInt()}%",
                            fontSize = 12.sp,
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
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column {
                    SwitchPreference(
                        checked = settings.useOnnxSubjectDetection,
                        onCheckedChange = { checked -> onUpdateDefaults { it.copy(useOnnxSubjectDetection = checked) } },
                        title = stringResource(R.string.settings_onnx),
                        summary = stringResource(R.string.settings_onnx_summary),
                    )
                    SwitchPreference(
                        checked = settings.defaultSeamSoften,
                        onCheckedChange = { checked -> onUpdateDefaults { it.copy(defaultSeamSoften = checked) } },
                        title = stringResource(R.string.settings_seam_soften),
                    )
                }
            }
        }

        item { SmallTitle(stringResource(R.string.settings_section_batch)) }
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextButton(
                        text = busyText ?: stringResource(R.string.settings_reprocess),
                        enabled = busyText == null,
                        onClick = onReprocessAll,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextButton(
                        text = stringResource(R.string.settings_export_all),
                        enabled = busyText == null,
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                        onClick = onExportAll,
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
                            onClick = onClearLogs,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = if (logs.isEmpty()) stringResource(R.string.settings_logs_empty)
                            else logs.asReversed().joinToString("\n"),
                            fontSize = 11.sp,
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
