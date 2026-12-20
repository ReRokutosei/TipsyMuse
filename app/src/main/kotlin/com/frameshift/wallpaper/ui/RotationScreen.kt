package com.frameshift.wallpaper.ui

import android.app.AlarmManager
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.frameshift.wallpaper.model.AppSettings
import com.frameshift.wallpaper.model.RotationInterval
import com.frameshift.wallpaper.model.RotationTarget
import com.frameshift.wallpaper.model.WallRecipe
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun RotationScreen(
    settings: AppSettings,
    walls: List<WallRecipe>,
    screenW: Int,
    screenH: Int,
    topPadding: PaddingValues,
    onToggleRotation: (Boolean) -> Unit,
    onToggleShuffle: (Boolean) -> Unit,
    onSelectTarget: (RotationTarget) -> Unit,
    onSelectInterval: (RotationInterval) -> Unit,
    onRotateNow: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val am = remember { context.getSystemService(AlarmManager::class.java) }
    val pm = remember { context.getSystemService(PowerManager::class.java) }
    val enabledCount = walls.count { it.enabled }
    val currentWall = walls.firstOrNull { it.id == settings.lastWallId }
    val exactAlarm = am.canScheduleExactAlarms()
    val ignoreDoze = pm.isIgnoringBatteryOptimizations(context.packageName)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp),
        contentPadding = PaddingValues(
            top = topPadding.calculateTopPadding() + 8.dp,
            bottom = topPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { SmallTitle("轮换状态") }
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = if (settings.rotationEnabled) "自动轮换已开启 · ${settings.interval.label}" else "自动轮换已暂停",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "队列 ${enabledCount} 张 | 目标分辨率 ${screenW}×${screenH}",
                        fontSize = 13.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Text(
                        text = "当前: ${currentWall?.displayName ?: "尚未切换"} · 上次: ${formatTimeShort(settings.lastRotatedAt)}" +
                            if (settings.rotationEnabled && settings.interval.isTimed) {
                                " · 下次约 ${formatCountdown(settings.nextRotationAt)}"
                            } else "",
                        fontSize = 12.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Row(
                        modifier = Modifier.padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TextButton(
                            text = "上一张",
                            enabled = enabledCount > 0,
                            onClick = { onRotateNow(false) },
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            text = "立即换下一张",
                            enabled = enabledCount > 0,
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                            onClick = { onRotateNow(true) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        item { SmallTitle("轮换规则") }
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column {
                    SwitchPreference(
                        checked = settings.rotationEnabled,
                        onCheckedChange = onToggleRotation,
                        title = "启用自动轮换",
                        summary = "按当前频率直接将全尺寸成品设为壁纸",
                    )
                    SwitchPreference(
                        checked = settings.shuffle,
                        onCheckedChange = onToggleShuffle,
                        title = "随机顺序",
                        summary = "自动避免连续两轮出现同一张",
                    )
                }
            }
        }

        item { SmallTitle("作用目标") }
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    SegmentedChoiceRow(
                        items = RotationTarget.entries,
                        selected = settings.target,
                        label = { it.label },
                        onSelect = onSelectTarget,
                    )
                }
            }
        }

        item { SmallTitle("切换频率") }
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val rows = RotationInterval.entries.chunked(4)
                    rows.forEach { rowItems ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            rowItems.forEach { item ->
                                TextButton(
                                    text = item.label,
                                    colors = if (settings.interval == item) {
                                        ButtonDefaults.textButtonColorsPrimary()
                                    } else {
                                        ButtonDefaults.textButtonColors()
                                    },
                                    onClick = { onSelectInterval(item) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }

        item { SmallTitle("HyperOS 后台保活检查") }
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "精确闹钟: ${if (exactAlarm) "已允许" else "未允许"} | 忽略电池优化: ${if (ignoreDoze) "已开启" else "建议开启"}",
                        fontSize = 13.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Text(
                        text = "提示：长期 15 分钟轮换建议在系统应用信息里开启「自启动」并将省电策略改为「无限制」。",
                        fontSize = 12.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    if (!ignoreDoze) {
                        TextButton(
                            text = "一键申请忽略电池优化",
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                            data = Uri.parse("package:${context.packageName}")
                                        },
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}
