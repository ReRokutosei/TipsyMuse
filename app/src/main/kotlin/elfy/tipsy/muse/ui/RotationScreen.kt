package elfy.tipsy.muse.ui

import android.app.AlarmManager
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import elfy.tipsy.muse.R
import elfy.tipsy.muse.model.AppSettings
import elfy.tipsy.muse.model.RotationInterval
import elfy.tipsy.muse.model.RotationTarget
import elfy.tipsy.muse.model.WallRecipe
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
fun RotationScreen(
    settings: AppSettings,
    walls: List<WallRecipe>,
    topPadding: PaddingValues,
    onScrolledChanged: (Boolean) -> Unit = {},
    onToggleRotation: (Boolean) -> Unit,
    onToggleShuffle: (Boolean) -> Unit,
    onSelectTarget: (RotationTarget) -> Unit,
    onToggleSeparateTargets: (Boolean) -> Unit,
    onSelectInterval: (RotationInterval) -> Unit,
    onRotateNow: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    val isScrolled by remember(listState) { derivedStateOf { listState.canScrollBackward } }
    LaunchedEffect(isScrolled) { onScrolledChanged(isScrolled) }

    val am = remember { context.getSystemService(AlarmManager::class.java) }
    val pm = remember { context.getSystemService(PowerManager::class.java) }
    val enabledCount = walls.count { it.enabled }
    var exactAlarm by remember { mutableStateOf(am.canScheduleExactAlarms()) }
    var ignoreDoze by remember { mutableStateOf(pm.isIgnoringBatteryOptimizations(context.packageName)) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        exactAlarm = am.canScheduleExactAlarms()
        ignoreDoze = pm.isIgnoringBatteryOptimizations(context.packageName)
    }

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
        item { SmallTitle(stringResource(R.string.rotation_section_status)) }
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(if (settings.rotationEnabled) R.string.rotation_on else R.string.rotation_off),
                            style = MiuixTheme.textStyles.headline1,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = stringResource(R.string.rotation_queue, enabledCount),
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(
                                R.string.rotation_last,
                                formatTimeShort(context, settings.lastRotatedAt),
                            ),
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        if (settings.rotationEnabled && settings.interval.isTimed) {
                            Text(
                                text = stringResource(
                                    R.string.rotation_next,
                                    formatNextTime(context, settings.nextRotationAt),
                                ),
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.primary,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ActionTextButton(
                            text = stringResource(R.string.rotation_prev),
                            enabled = enabledCount > 0,
                            cornerRadius = PillCornerRadius,
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onRotateNow(false)
                            },
                            modifier = Modifier.weight(1f),
                        )
                        ActionTextButton(
                            text = stringResource(R.string.rotation_next_btn),
                            enabled = enabledCount > 0,
                            cornerRadius = PillCornerRadius,
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onRotateNow(true)
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        item { SmallTitle(stringResource(R.string.rotation_section_rules)) }
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column {
                    SwitchPreference(
                        checked = settings.rotationEnabled,
                        onCheckedChange = onToggleRotation,
                        title = stringResource(R.string.rotation_enable),
                    )
                    SwitchPreference(
                        checked = settings.shuffle,
                        onCheckedChange = onToggleShuffle,
                        title = stringResource(R.string.rotation_shuffle),
                    )
                }
            }
        }

        item { SmallTitle(stringResource(R.string.rotation_section_target)) }
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column {
                    SegmentedChoiceRow(
                        items = RotationTarget.entries,
                        selected = settings.target,
                        label = { stringResource(it.labelRes) },
                        onSelect = onSelectTarget,
                        modifier = Modifier.padding(
                            start = 12.dp,
                            end = 12.dp,
                            top = 12.dp,
                            bottom = if (settings.target == RotationTarget.BOTH) 4.dp else 12.dp,
                        ),
                    )
                    AnimatedVisibility(
                        visible = settings.target == RotationTarget.BOTH,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        SwitchPreference(
                            checked = settings.separateTargets,
                            onCheckedChange = onToggleSeparateTargets,
                            title = stringResource(R.string.rotation_separate_targets),
                        )
                    }
                }
            }
        }

        item { SmallTitle(stringResource(R.string.rotation_section_interval)) }
        item {
            val intervals = RotationInterval.entries
            val persistedIndex = intervals.indexOf(settings.interval).coerceAtLeast(0)
            var sliderIndex by remember(persistedIndex) { mutableIntStateOf(persistedIndex) }
            val keyPoints = remember(intervals.size) { intervals.indices.map { it.toFloat() } }
            val activeInterval = intervals[sliderIndex.coerceIn(0, intervals.lastIndex)]

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Slider(
                        value = sliderIndex.toFloat(),
                        valueRange = 0f..(intervals.lastIndex.toFloat()),
                        steps = (intervals.size - 2).coerceAtLeast(0),
                        showKeyPoints = true,
                        keyPoints = keyPoints,
                        onValueChange = { raw ->
                            sliderIndex = raw.roundToInt().coerceIn(0, intervals.lastIndex)
                        },
                        onValueChangeFinished = {
                            val chosen = intervals[sliderIndex.coerceIn(0, intervals.lastIndex)]
                            if (chosen != settings.interval) {
                                onSelectInterval(chosen)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = stringResource(intervalDescRes(activeInterval)),
                        style = MiuixTheme.textStyles.headline1,
                        fontWeight = FontWeight.SemiBold,
                        color = MiuixTheme.colorScheme.primary,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(intervals.first().labelRes),
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        Text(
                            text = stringResource(intervals.last().labelRes),
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
            }
        }

        item { SmallTitle(stringResource(R.string.rotation_section_system)) }
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.rotation_exact_alarm),
                            style = MiuixTheme.textStyles.body1,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = stringResource(if (exactAlarm) R.string.rotation_state_ok else R.string.rotation_state_off),
                            style = MiuixTheme.textStyles.footnote1,
                            color = if (exactAlarm) MiuixTheme.colorScheme.primary
                            else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.rotation_doze),
                            style = MiuixTheme.textStyles.body1,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = stringResource(if (ignoreDoze) R.string.rotation_state_ok else R.string.rotation_state_off),
                            style = MiuixTheme.textStyles.footnote1,
                            color = if (ignoreDoze) MiuixTheme.colorScheme.primary
                            else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    if (!exactAlarm || !ignoreDoze) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ActionTextButton(
                                text = stringResource(R.string.rotation_request_exact_alarm),
                                enabled = !exactAlarm,
                                cornerRadius = PillCornerRadius,
                                textStyle = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                                insideMargin = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                onClick = {
                                    try {
                                        context.startActivity(
                                            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                                data = Uri.parse("package:${context.packageName}")
                                            },
                                        )
                                    } catch (_: Throwable) {
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            )
                            ActionTextButton(
                                text = stringResource(R.string.rotation_request_doze),
                                enabled = !ignoreDoze,
                                cornerRadius = PillCornerRadius,
                                textStyle = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                                insideMargin = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                onClick = {
                                    try {
                                        context.startActivity(
                                            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                                data = Uri.parse("package:${context.packageName}")
                                            },
                                        )
                                    } catch (_: Throwable) {
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun intervalDescRes(interval: RotationInterval): Int = when (interval) {
    RotationInterval.MIN_5 -> R.string.interval_desc_5m
    RotationInterval.MIN_15 -> R.string.interval_desc_15m
    RotationInterval.MIN_30 -> R.string.interval_desc_30m
    RotationInterval.HOUR_1 -> R.string.interval_desc_1h
    RotationInterval.HOUR_3 -> R.string.interval_desc_3h
    RotationInterval.DAY_1 -> R.string.interval_desc_1d
    RotationInterval.SCREEN_OFF -> R.string.interval_desc_screen_off
    RotationInterval.UNLOCK -> R.string.interval_desc_unlock
}
