package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.export.DateUtils
import com.example.data.local.CellTapMode
import com.example.data.local.TeamMemberEntity
import com.example.ui.components.ExportFormatDialog
import com.example.ui.components.MonthYearSelectorBar
import com.example.ui.state.KadroUiState
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalLedgerColors
import kotlinx.coroutines.launch

private val NameColumnWidth: Dp = 112.dp
private val DayCellSize: Dp = 48.dp
private val TotalColumnWidth: Dp = 56.dp
private val HeaderHeight: Dp = 48.dp

@Composable
fun MatrixScreen(
    state: KadroUiState,
    onStepMonth: (Int) -> Unit,
    onSelectMonthYear: (Int, Int) -> Unit,
    onJumpToToday: () -> Unit,
    onCellTap: (TeamMemberEntity, Int) -> Unit,
    onCellLongPress: (TeamMemberEntity, Int) -> Unit,
    onToggleTapMode: (CellTapMode) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSavePendingEdits: () -> Unit,
    onExportExcel: () -> Unit,
    onExportPdf: () -> Unit,
    onSharePdf: () -> Unit,
    onShareExcel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hScrollState = rememberScrollState()
    val vScrollState = rememberScrollState()
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val ledger = LocalLedgerColors.current
    val haptics = LocalHapticFeedback.current
    var showExportDialog by rememberSaveable { mutableStateOf(false) }
    val matrixTotals = state.matrixMemberTotals

    // Gently scroll to today when opening the current month
    LaunchedEffect(state.selectedYear, state.selectedMonth) {
        val today = state.todayDayOfMonth
        if (today != null && today > 3) {
            val targetPx = with(density) { ((today - 3) * DayCellSize.value).dp.toPx().toInt() }
            hScrollState.animateScrollTo(targetPx)
        } else {
            hScrollState.scrollTo(0)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp)
    ) {
        Spacer(modifier = Modifier.height(6.dp))

        MonthYearSelectorBar(
            year = state.selectedYear,
            month = state.selectedMonth,
            daysInMonth = state.daysInMonth,
            onStepMonth = onStepMonth,
            onSelectMonthYear = onSelectMonthYear
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Compact utility strip: Tap mode switch, Today jump, Save / Undo / Redo
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = state.cellTapMode == CellTapMode.QUICK_INCREMENT,
                onClick = {
                    val next = if (state.cellTapMode == CellTapMode.QUICK_INCREMENT) {
                        CellTapMode.OPEN_EDITOR
                    } else {
                        CellTapMode.QUICK_INCREMENT
                    }
                    onToggleTapMode(next)
                },
                label = {
                    Text(
                        text = if (state.cellTapMode == CellTapMode.QUICK_INCREMENT) "1/2" else "Seçim",
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = if (state.cellTapMode == CellTapMode.QUICK_INCREMENT) {
                            Icons.Rounded.TouchApp
                        } else {
                            Icons.Rounded.Edit
                        },
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedLeadingIconColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier.testTag("tap_mode_chip")
            )

            FilterChip(
                selected = state.isCurrentMonth,
                onClick = {
                    onJumpToToday()
                    val today = DateUtils.currentYearMonthDay().third
                    if (today > 3) {
                        scope.launch {
                            val targetPx = with(density) { ((today - 3) * DayCellSize.value).dp.toPx().toInt() }
                            hScrollState.animateScrollTo(targetPx)
                        }
                    }
                },
                label = {
                    Text(
                        text = "Bugün",
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Today,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    selectedLeadingIconColor = MaterialTheme.colorScheme.secondary
                ),
                modifier = Modifier.testTag("jump_today_chip")
            )

            Spacer(modifier = Modifier.weight(1f))

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (state.hasUnsavedChanges) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    }
                )
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onSavePendingEdits()
                        },
                        enabled = state.hasUnsavedChanges,
                        modifier = Modifier
                            .clip(RoundedCornerShape(topStart = 14.dp, bottomStart = 14.dp))
                            .background(
                                if (state.hasUnsavedChanges) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                } else {
                                    Color.Transparent
                                }
                            )
                            .testTag("matrix_save_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Save,
                                contentDescription = if (state.hasUnsavedChanges) {
                                    "Değişiklikleri kaydet (${state.unsavedChangeCount})"
                                } else {
                                    "Kaydedilecek değişiklik yok"
                                },
                                tint = if (state.hasUnsavedChanges) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                }
                            )
                            if (state.hasUnsavedChanges) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.secondary)
                                )
                            }
                        }
                    }

                    VerticalDivider(
                        modifier = Modifier.height(22.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )

                    IconButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onUndo()
                        },
                        enabled = state.canUndo,
                        modifier = Modifier.testTag("undo_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Undo,
                            contentDescription = "Geri al",
                            tint = if (state.canUndo) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                            }
                        )
                    }

                    VerticalDivider(
                        modifier = Modifier.height(22.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )

                    IconButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onRedo()
                        },
                        enabled = state.canRedo,
                        modifier = Modifier.testTag("redo_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Redo,
                            contentDescription = "İleri al",
                            tint = if (state.canRedo) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                            }
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Main Interactive Matrix Card
        Surface(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            tonalElevation = 1.dp
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header Row (pinned top)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(HeaderHeight)
                        .background(MaterialTheme.colorScheme.primary)
                ) {
                    // Pinned top-left corner
                    Box(
                        modifier = Modifier
                            .width(NameColumnWidth)
                            .height(HeaderHeight)
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = "Kadro (12)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimary,
                            maxLines = 1
                        )
                    }

                    VerticalDivider(color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f))

                    // Horizontally scrollable days header
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(hScrollState)
                    ) {
                        for (day in 1..state.daysInMonth) {
                            val isToday = state.todayDayOfMonth == day
                            val isWeekend = DateUtils.isWeekend(state.selectedYear, state.selectedMonth, day)
                            val shortLabel = DateUtils.shortDayLabel(state.selectedYear, state.selectedMonth, day)
                            Box(
                                modifier = Modifier
                                    .width(DayCellSize)
                                    .height(HeaderHeight)
                                    .background(
                                        when {
                                            isToday -> ledger.todayHeaderBg
                                            isWeekend -> Color.Black.copy(alpha = 0.14f)
                                            else -> Color.Transparent
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = day.toString(),
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontFamily = JetBrainsMono,
                                            fontSize = 13.sp
                                        ),
                                        color = if (isToday) ledger.onTodayHeader else MaterialTheme.colorScheme.onPrimary
                                    )
                                    Text(
                                        text = shortLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                        color = if (isToday) {
                                            ledger.onTodayHeader.copy(alpha = 0.9f)
                                        } else {
                                            MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.72f)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    VerticalDivider(color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f))

                    // Pinned top-right Total header
                    Box(
                        modifier = Modifier
                            .width(TotalColumnWidth)
                            .height(HeaderHeight)
                            .background(Color.Black.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Total",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary,
                            maxLines = 1
                        )
                    }
                }

                // Scrollable Body Rows (12 members)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(vScrollState)
                    ) {
                        // Pinned Left Name Column
                        Column(modifier = Modifier.width(NameColumnWidth)) {
                            state.members.forEachIndexed { index, member ->
                                val rowBg = if (index % 2 == 0) {
                                    MaterialTheme.colorScheme.surface
                                } else {
                                    ledger.rowStripe
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(DayCellSize)
                                        .background(rowBg)
                                        .padding(horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${index + 1}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMono
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.width(18.dp),
                                        textAlign = TextAlign.End
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = member.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                HorizontalDivider(color = ledger.gridLine, thickness = 0.75.dp)
                            }
                        }

                        VerticalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

                        // Scrollable Center Day Cells
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(hScrollState)
                        ) {
                            state.members.forEachIndexed { index, member ->
                                val baseRowBg = if (index % 2 == 0) {
                                    MaterialTheme.colorScheme.surface
                                } else {
                                    ledger.rowStripe
                                }
                                Row {
                                    for (day in 1..state.daysInMonth) {
                                        val count = state.displayedCount(member.id, day)
                                        val isUnsaved = state.isCellUnsaved(member.id, day)
                                        val isToday = state.todayDayOfMonth == day
                                        val isWeekend = DateUtils.isWeekend(
                                            state.selectedYear,
                                            state.selectedMonth,
                                            day
                                        )
                                        MatrixCountCell(
                                            memberName = member.name,
                                            day = day,
                                            count = count,
                                            isUnsaved = isUnsaved,
                                            isToday = isToday,
                                            isWeekend = isWeekend,
                                            baseRowBg = baseRowBg,
                                            onClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onCellTap(member, day)
                                            },
                                            onLongClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                onCellLongPress(member, day)
                                            },
                                            testTag = "cell_${member.id}_$day"
                                        )
                                    }
                                }
                                HorizontalDivider(color = ledger.gridLine, thickness = 0.75.dp)
                            }
                        }

                        VerticalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

                        // Pinned Right Row Total Column
                        Column(modifier = Modifier.width(TotalColumnWidth)) {
                            state.members.forEach { member ->
                                val rowTotal = matrixTotals[member.id] ?: 0
                                Box(
                                    modifier = Modifier
                                        .width(TotalColumnWidth)
                                        .height(DayCellSize)
                                        .background(
                                            if (rowTotal > 0) ledger.rowTotalBg else MaterialTheme.colorScheme.surfaceContainerLow
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = rowTotal.toString(),
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = JetBrainsMono,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (rowTotal > 0) {
                                            ledger.onRowTotal
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                        },
                                        modifier = Modifier.testTag("row_total_${member.id}")
                                    )
                                }
                                HorizontalDivider(color = ledger.gridLine, thickness = 0.75.dp)
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Permanent bottom action bar with Export button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (state.cellTapMode == CellTapMode.QUICK_INCREMENT) {
                    "Dokun: 1 → 2 → boş"
                } else {
                    "Dokun: 1 / 2 seç"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            FilledTonalButton(
                onClick = { showExportDialog = true },
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("matrix_export_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.FileDownload,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Dışa Aktar",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }

    if (showExportDialog) {
        ExportFormatDialog(
            title = "Tabloyu Dışa Aktar",
            subtitle = "${state.monthTitle} aylık çizelge",
            onDismiss = { showExportDialog = false },
            onExportPdf = onExportPdf,
            onSharePdf = onSharePdf,
            onExportExcel = onExportExcel,
            onShareExcel = onShareExcel
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MatrixCountCell(
    memberName: String,
    day: Int,
    count: Int,
    isUnsaved: Boolean,
    isToday: Boolean,
    isWeekend: Boolean,
    baseRowBg: Color,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    testTag: String
) {
    val ledger = LocalLedgerColors.current

    val cellBg by animateColorAsState(
        targetValue = when {
            count >= 2 -> ledger.cellLevel3
            count == 1 -> ledger.cellLevel1
            isToday -> ledger.todayColumnTint
            isWeekend -> ledger.weekendColumnTint
            else -> baseRowBg
        },
        animationSpec = tween(durationMillis = 160),
        label = "cellBg"
    )

    val textColor = when {
        count >= 2 -> ledger.onCellLevel3
        count == 1 -> ledger.onCellLevel1
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
    }

    val unsavedBorderModifier = if (isUnsaved) {
        Modifier.border(
            width = 1.5.dp,
            color = MaterialTheme.colorScheme.secondary,
            shape = RoundedCornerShape(6.dp)
        )
    } else {
        Modifier
    }

    Box(
        modifier = Modifier
            .size(DayCellSize)
            .background(cellBg)
            .then(unsavedBorderModifier)
            .clip(RoundedCornerShape(4.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
                onClickLabel = "$memberName, $day. gün sayısını değiştir"
            )
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (count > 0) count.toString() else "·",
            style = MaterialTheme.typography.titleSmall.copy(
                fontFamily = JetBrainsMono,
                fontSize = if (count >= 100) 11.sp else 14.sp,
                fontWeight = if (count > 0) FontWeight.Bold else FontWeight.Normal
            ),
            color = textColor,
            maxLines = 1
        )
        if (isUnsaved) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondary)
            )
        }
    }
}
