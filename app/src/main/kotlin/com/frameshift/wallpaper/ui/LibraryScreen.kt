package com.frameshift.wallpaper.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.frameshift.wallpaper.R
import com.frameshift.wallpaper.model.FitMode
import com.frameshift.wallpaper.model.WallRecipe
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun LibraryScreen(
    walls: List<WallRecipe>,
    lastWallId: String?,
    selectedIds: Set<String>,
    selectionMode: Boolean,
    phoneAspect: Float,
    importingText: String?,
    topPadding: PaddingValues,
    onImportClick: () -> Unit,
    onOpenEditor: (WallRecipe) -> Unit,
    onToggleSelect: (String) -> Unit,
    onStartSelect: (String) -> Unit,
    onToggleEnabled: (WallRecipe) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp),
        contentPadding = PaddingValues(
            top = topPadding.calculateTopPadding() + 8.dp,
            bottom = topPadding.calculateBottomPadding() + 92.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (!selectionMode) {
            item(span = { GridItemSpan(2) }) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = importingText ?: stringResource(
                                R.string.library_count,
                                walls.count { it.enabled },
                                walls.size,
                            ),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        TextButton(
                            text = stringResource(R.string.library_import),
                            enabled = importingText == null,
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                            onClick = onImportClick,
                        )
                    }
                }
            }
        }

        if (walls.isEmpty()) {
            item(span = { GridItemSpan(2) }) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp, horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.library_empty_title),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = stringResource(R.string.library_empty_hint),
                            fontSize = 12.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
            }
        } else {
            items(walls, key = { it.id }) { wall ->
                val isSelected = wall.id in selectedIds
                WallGridTile(
                    wall = wall,
                    isCurrent = wall.id == lastWallId,
                    selectionMode = selectionMode,
                    isSelected = isSelected,
                    phoneAspect = phoneAspect,
                    onClick = {
                        if (selectionMode) onToggleSelect(wall.id) else onOpenEditor(wall)
                    },
                    onLongClick = { onStartSelect(wall.id) },
                    onToggleEnabled = { onToggleEnabled(wall) },
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WallGridTile(
    wall: WallRecipe,
    isCurrent: Boolean,
    selectionMode: Boolean,
    isSelected: Boolean,
    phoneAspect: Float,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleEnabled: () -> Unit,
) {
    val thumb = rememberFileBitmap(wall.renderedPath, wall.renderVersion, maxEdge = 540)
    val borderMod = if (isSelected) {
        Modifier.border(2.5.dp, MiuixTheme.colorScheme.primary, RoundedCornerShape(16.dp))
    } else {
        Modifier
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(borderMod)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            ),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(phoneAspect)
                    .background(Color(wall.solidColorArgb))
                    .alpha(if (wall.enabled || selectionMode) 1f else 0.45f),
            ) {
                if (thumb != null) {
                    Image(
                        bitmap = thumb,
                        contentDescription = wall.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.48f))
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = stringResource(
                            if (wall.fitMode == FitMode.PAD) R.string.badge_pad else R.string.badge_crop,
                        ),
                        fontSize = 11.sp,
                        color = Color.White,
                    )
                }

                if (selectionMode) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(
                                if (isSelected) MiuixTheme.colorScheme.primary
                                else Color.Black.copy(alpha = 0.40f),
                            )
                            .border(1.5.dp, Color.White, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isSelected) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.Ok),
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.45f))
                            .clickable { onToggleEnabled() }
                            .padding(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(
                                    if (wall.enabled) Color(0xFF34C759)
                                    else Color.White.copy(alpha = 0.45f),
                                ),
                        )
                    }
                }

                if (isCurrent && !selectionMode) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.90f))
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.badge_current),
                            fontSize = 10.sp,
                            color = MiuixTheme.colorScheme.onPrimary,
                        )
                    }
                }
            }

            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                Text(
                    text = wall.displayName,
                    fontSize = 12.sp,
                    maxLines = 1,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = "${wall.srcWidth}×${wall.srcHeight}",
                    fontSize = 11.sp,
                    maxLines = 1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}
