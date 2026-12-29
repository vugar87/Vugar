package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.export.DateUtils
import com.example.ui.components.ExportFormatDialog
import com.example.ui.components.MemberDistributionChartCard
import com.example.ui.components.MemberTotalsGridCard
import com.example.ui.components.MonthYearSelectorBar
import com.example.ui.state.KadroUiState
import com.example.ui.state.MemberSummaryRow
import com.example.ui.state.SummaryScope
import com.example.ui.state.SummarySortMode
import com.example.ui.theme.JetBrainsMono

@Composable
fun SummaryScreen(
    state: KadroUiState,
    onSelectScope: (SummaryScope) -> Unit,
    onStepMonth: (Int) -> Unit,
    onSelectMonthYear: (Int, Int) -> Unit,
    onSelectSortMode: (SummarySortMode) -> Unit,
    onExportExcel: () -> Unit,
    onShareExcel: () -> Unit,
    onExportPdf: () -> Unit,
    onSharePdf: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isAllTime = state.summaryScope == SummaryScope.ALL_TIME
    val rows = if (isAllTime) state.summaryRows else state.selectedMonthSummaryRows
    val maxMemberTotal = rows.maxOfOrNull { it.total } ?: 0
    val hasUniqueLeader = maxMemberTotal > 0 && rows.count { it.total == maxMemberTotal } == 1
    val leader = if (hasUniqueLeader) rows.firstOrNull { it.total == maxMemberTotal } else null

    val heroRangeTitle = if (isAllTime) state.allTimeRangeLabel else state.monthTitle
    val heroActiveDays = if (isAllTime) {
        "${state.allTimeActiveDayCount}g"
    } else {
        "${state.activeDayCount}/${state.daysInMonth}g"
    }
    val heroAverage = if (isAllTime) state.allTimeAveragePerMember else state.averagePerMember
    val shortRangeBadge = when {
        !isAllTime -> state.monthTitle
        state.allTimeLastDate == null -> "Kayıt yok"
        state.allTimeMonthTotals.size > 1 -> "${state.allTimeMonthTotals.size} ay"
        else -> "Son: ${state.allTimeLastDate.formattedShort()}"
    }

    var selectedMemberId by rememberSaveable { mutableStateOf<Int?>(null) }
    var showExportDialog by rememberSaveable { mutableStateOf(false) }

    val selectedRowAllTime = selectedMemberId?.let { id ->
        state.summaryRows.firstOrNull { it.member.id == id }
    }

    val toggleMemberInline: (MemberSummaryRow) -> Unit = { clickedRow ->
        selectedMemberId = if (selectedMemberId == clickedRow.member.id) {
            null
        } else {
            clickedRow.member.id
        }
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val compactSingleScreen = maxHeight >= 560.dp

        Column(
            modifier = Modifier
                .then(
                    if (compactSingleScreen) {
                        Modifier.fillMaxSize()
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                    }
                )
                .widthIn(max = 720.dp)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Row 1: Compact Scope Switcher + Export button side-by-side
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SummaryScopeSwitcher(
                    selectedScope = state.summaryScope,
                    onSelectScope = onSelectScope,
                    modifier = Modifier.weight(1f)
                )

                Button(
                    onClick = { showExportDialog = true },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("summary_export_button"),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FileDownload,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Dışa Aktar",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            // Month selector (only visible when Seçili Ay is active)
            AnimatedVisibility(
                visible = !isAllTime,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                MonthYearSelectorBar(
                    year = state.selectedYear,
                    month = state.selectedMonth,
                    daysInMonth = state.daysInMonth,
                    onStepMonth = onStepMonth,
                    onSelectMonthYear = onSelectMonthYear
                )
            }

            // Row 2: Ultra-compact gradient summary strip (no combined Genel Toplam)
            CompactSummaryStrip(
                rangeTitle = heroRangeTitle,
                activeDaysLabel = heroActiveDays,
                averagePerMember = heroAverage,
                leaderName = leader?.member?.name,
                leaderTotal = leader?.total ?: 0
            )

            // Row 3: Compact 4x3 grid showing all 12 members' totals simultaneously
            MemberTotalsGridCard(
                rows = rows,
                rangeLabel = shortRangeBadge,
                sortMode = state.sortMode,
                onSelectSortMode = onSelectSortMode,
                selectedMemberId = selectedMemberId,
                onMemberClick = toggleMemberInline
            )

            // Row 4: Interactive person-based distribution / inline stats card filling remaining height
            MemberDistributionChartCard(
                rows = rows,
                selectedRowAllTime = selectedRowAllTime,
                selectedYear = state.selectedYear,
                selectedMonth = state.selectedMonth,
                selectedMonthTitle = state.monthTitle,
                selectedMonthlyStats = selectedRowAllTime?.let {
                    state.allTimeMemberMonthlyStats[it.member.id].orEmpty()
                }.orEmpty(),
                allTimeRangeLabel = state.allTimeRangeLabel,
                onMemberClick = toggleMemberInline,
                onClearSelection = { selectedMemberId = null },
                fillAvailableHeight = compactSingleScreen,
                modifier = if (compactSingleScreen) {
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .heightIn(min = 180.dp)
                } else {
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 240.dp)
                }
            )
        }
    }

    if (showExportDialog) {
        ExportFormatDialog(
            title = if (isAllTime) "Toplamları Dışa Aktar" else "${state.monthTitle} Özeti",
            subtitle = if (isAllTime) {
                "Genel kişi toplamları • $shortRangeBadge"
            } else {
                "${state.monthTitle} kişi toplamları"
            },
            onDismiss = { showExportDialog = false },
            onExportPdf = onExportPdf,
            onSharePdf = onSharePdf,
            onExportExcel = onExportExcel,
            onShareExcel = onShareExcel
        )
    }
}

@Composable
private fun SummaryScopeSwitcher(
    selectedScope: SummaryScope,
    onSelectScope: (SummaryScope) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(48.dp)
            .testTag("summary_scope_switcher"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SummaryScope.entries.forEach { scope ->
                val selected = scope == selectedScope
                val bgColor by animateColorAsState(
                    targetValue = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        Color.Transparent
                    },
                    animationSpec = tween(durationMillis = 180),
                    label = "scopeBg"
                )
                val textColor by animateColorAsState(
                    targetValue = if (selected) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    animationSpec = tween(durationMillis = 180),
                    label = "scopeText"
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(11.dp))
                        .background(bgColor)
                        .clickable { onSelectScope(scope) }
                        .testTag("summary_scope_${scope.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = scope.label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = textColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactSummaryStrip(
    rangeTitle: String,
    activeDaysLabel: String,
    averagePerMember: Float,
    leaderName: String?,
    leaderTotal: Int
) {
    val primary = MaterialTheme.colorScheme.primary
    val primaryDark = Color(
        red = (primary.red * 0.68f).coerceIn(0f, 1f),
        green = (primary.green * 0.72f).coerceIn(0f, 1f),
        blue = (primary.blue * 0.75f).coerceIn(0f, 1f),
        alpha = 1f
    )
    val onHero = MaterialTheme.colorScheme.onPrimary

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = Color.Transparent,
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(colors = listOf(primary, primaryDark))
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = rangeTitle,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = onHero,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Spacer(modifier = Modifier.width(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StripMiniChip(
                    icon = Icons.Rounded.CalendarToday,
                    text = activeDaysLabel,
                    contentColor = onHero
                )
                StripMiniChip(
                    icon = Icons.Rounded.Group,
                    text = String.format(DateUtils.turkishLocale, "%.1f", averagePerMember),
                    contentColor = onHero
                )
                if (leaderName != null) {
                    StripMiniChip(
                        icon = Icons.Rounded.EmojiEvents,
                        text = "$leaderName $leaderTotal",
                        iconTint = Color(0xFFFFD180),
                        contentColor = onHero
                    )
                }
            }
        }
    }
}

@Composable
private fun StripMiniChip(
    icon: ImageVector,
    text: String,
    contentColor: Color,
    iconTint: Color = contentColor.copy(alpha = 0.85f)
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = Color.White.copy(alpha = 0.16f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp
                ),
                color = contentColor,
                maxLines = 1
            )
        }
    }
}
