package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.export.DateUtils
import com.example.ui.state.MemberMonthStat
import com.example.ui.state.MemberSummaryRow
import com.example.ui.state.SummarySortMode
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalLedgerColors

@Composable
fun MemberTotalsGridCard(
    rows: List<MemberSummaryRow>,
    rangeLabel: String,
    sortMode: SummarySortMode,
    onSelectSortMode: (SummarySortMode) -> Unit,
    selectedMemberId: Int?,
    onMemberClick: (MemberSummaryRow) -> Unit,
    modifier: Modifier = Modifier
) {
    val maxTotal = rows.maxOfOrNull { it.total } ?: 0
    val hasUniqueLeader = maxTotal > 0 && rows.count { it.total == maxTotal } == 1
    val ledger = LocalLedgerColors.current
    var sortMenuExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("member_totals_grid_card"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Groups,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Kişi Toplamları",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "• $rangeLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box {
                    Surface(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(
                                onClickLabel = "Sıralama düzenini seç",
                                onClick = { sortMenuExpanded = true }
                            )
                            .testTag("totals_sort_button"),
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Sort,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = sortMode.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = sortMenuExpanded,
                        onDismissRequest = { sortMenuExpanded = false }
                    ) {
                        SummarySortMode.entries.forEach { mode ->
                            val isSelected = mode == sortMode
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = mode.label,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                },
                                trailingIcon = if (isSelected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Seçili",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                } else {
                                    null
                                },
                                onClick = {
                                    onSelectSortMode(mode)
                                    sortMenuExpanded = false
                                },
                                modifier = Modifier.testTag("totals_sort_option_${mode.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            if (rows.isEmpty()) {
                Text(
                    text = "Kadro bilgisi yükleniyor...",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                // 4x3 compact grid fits all 12 team members cleanly on a single screen
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val columns = if (maxWidth >= 300.dp) 4 else 3
                    val chunked = rows.chunked(columns)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        chunked.forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                rowItems.forEach { item ->
                                    val isSelected = item.member.id == selectedMemberId
                                    val isLeader = hasUniqueLeader && item.total == maxTotal
                                    val fraction = if (maxTotal > 0) {
                                        item.total.toFloat() / maxTotal.toFloat()
                                    } else {
                                        0f
                                    }
                                    val animatedFraction by animateFloatAsState(
                                        targetValue = fraction,
                                        animationSpec = tween(durationMillis = 320),
                                        label = "tileBar"
                                    )
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 52.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable(
                                                onClickLabel = "${item.member.name} performans istatistiklerini göster",
                                                onClick = { onMemberClick(item) }
                                            )
                                            .testTag("total_tile_${item.member.id}"),
                                        shape = RoundedCornerShape(12.dp),
                                        color = when {
                                            isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                            isLeader -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                                            item.total > 0 -> ledger.rowStripe
                                            else -> MaterialTheme.colorScheme.surfaceContainerLow
                                        },
                                        border = BorderStroke(
                                            width = if (isSelected || isLeader) 1.5.dp else 1.dp,
                                            color = when {
                                                isSelected -> MaterialTheme.colorScheme.primary
                                                isLeader -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)
                                                else -> MaterialTheme.colorScheme.outlineVariant
                                            }
                                        )
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 6.dp),
                                            verticalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = item.member.name,
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontWeight = FontWeight.SemiBold,
                                                        fontSize = 11.sp
                                                    ),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                if (isLeader) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.EmojiEvents,
                                                        contentDescription = "Lider",
                                                        tint = MaterialTheme.colorScheme.secondary,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                }
                                            }

                                            Text(
                                                text = item.total.toString(),
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontFamily = JetBrainsMono,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = when {
                                                    isLeader -> MaterialTheme.colorScheme.secondary
                                                    isSelected || item.total > 0 -> MaterialTheme.colorScheme.primary
                                                    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                                },
                                                maxLines = 1
                                            )

                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(3.dp)
                                                    .clip(RoundedCornerShape(2.dp))
                                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxHeight()
                                                        .fillMaxWidth(animatedFraction)
                                                        .clip(RoundedCornerShape(2.dp))
                                                        .background(
                                                            if (isLeader) {
                                                                MaterialTheme.colorScheme.secondary
                                                            } else {
                                                                MaterialTheme.colorScheme.primary
                                                            }
                                                        )
                                                )
                                            }
                                        }
                                    }
                                }
                                repeat(columns - rowItems.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Interactive person-based distribution card sized to fit the remaining screen height.
 * Swaps smoothly inline to show the selected person's Genel & Seçili Ay stats
 * without shifting the grid above or scrolling the page.
 */
@Composable
fun MemberDistributionChartCard(
    rows: List<MemberSummaryRow>,
    selectedRowAllTime: MemberSummaryRow?,
    selectedYear: Int,
    selectedMonth: Int,
    selectedMonthTitle: String,
    selectedMonthlyStats: List<MemberMonthStat>,
    allTimeRangeLabel: String,
    onMemberClick: (MemberSummaryRow) -> Unit,
    onClearSelection: () -> Unit,
    fillAvailableHeight: Boolean = true,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("member_distribution_chart_card"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (selectedRowAllTime != null) 1.5.dp else 1.dp,
            color = if (selectedRowAllTime != null) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        tonalElevation = 1.dp
    ) {
        AnimatedContent(
            targetState = selectedRowAllTime,
            transitionSpec = {
                fadeIn(animationSpec = tween(180)) togetherWith fadeOut(animationSpec = tween(140))
            },
            label = "distOrStats",
            modifier = if (fillAvailableHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth()
        ) { targetMember ->
            if (targetMember == null) {
                DistributionBarsContent(
                    rows = rows,
                    onMemberClick = onMemberClick,
                    fillAvailableHeight = fillAvailableHeight
                )
            } else {
                InlineMemberPerformanceContent(
                    row = targetMember,
                    selectedYear = selectedYear,
                    selectedMonth = selectedMonth,
                    selectedMonthTitle = selectedMonthTitle,
                    monthlyStats = selectedMonthlyStats,
                    rangeLabel = allTimeRangeLabel,
                    onClose = onClearSelection,
                    fillAvailableHeight = fillAvailableHeight
                )
            }
        }
    }
}

@Composable
private fun DistributionBarsContent(
    rows: List<MemberSummaryRow>,
    onMemberClick: (MemberSummaryRow) -> Unit,
    fillAvailableHeight: Boolean
) {
    val maxTotal = rows.maxOfOrNull { it.total } ?: 0
    val hasUniqueLeader = maxTotal > 0 && rows.count { it.total == maxTotal } == 1
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest

    Column(
        modifier = Modifier
            .then(if (fillAvailableHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.BarChart,
                    contentDescription = null,
                    tint = primaryColor,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Kişi Bazlı Dağılım",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = if (maxTotal == 0) "Henüz kayıt yok" else "Zirve: $maxTotal",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (rows.isEmpty()) {
            Text(
                text = "Kişi verisi bekleniyor...",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (fillAvailableHeight) Modifier.weight(1f) else Modifier.height(148.dp))
            ) {
                val fitsAll = maxWidth >= (46.dp * rows.size)
                val rowModifier = if (fitsAll) {
                    Modifier.fillMaxWidth().fillMaxHeight()
                } else {
                    Modifier.horizontalScroll(rememberScrollState()).fillMaxHeight()
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = rowModifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        rows.forEach { item ->
                            val isLeader = hasUniqueLeader && item.total == maxTotal
                            val barColor = when {
                                isLeader -> secondaryColor
                                item.total > 0 -> primaryColor
                                else -> trackColor.copy(alpha = 0.6f)
                            }
                            val targetRatio = if (maxTotal > 0 && item.total > 0) {
                                (item.total.toFloat() / maxTotal.toFloat()).coerceIn(0.08f, 1f)
                            } else {
                                0f
                            }
                            val animatedRatio by animateFloatAsState(
                                targetValue = targetRatio,
                                animationSpec = tween(durationMillis = 360),
                                label = "distBar_${item.member.id}"
                            )

                            val colModifier = (if (fitsAll) Modifier.weight(1f) else Modifier.width(44.dp))
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(
                                    onClickLabel = "${item.member.name} istatistiklerini göster",
                                    onClick = { onMemberClick(item) }
                                )
                                .padding(vertical = 2.dp, horizontal = 1.dp)
                                .testTag("dist_bar_${item.member.id}")

                            Column(
                                modifier = colModifier,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = item.total.toString(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMono,
                                        fontWeight = if (item.total > 0) FontWeight.Bold else FontWeight.Normal,
                                        fontSize = 10.sp
                                    ),
                                    color = when {
                                        isLeader -> secondaryColor
                                        item.total > 0 -> MaterialTheme.colorScheme.onSurface
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                    },
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .width(22.dp)
                                        .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
                                        .background(trackColor.copy(alpha = 0.35f)),
                                    contentAlignment = Alignment.BottomCenter
                                ) {
                                    if (item.total > 0) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .fillMaxHeight(animatedRatio)
                                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
                                                .background(barColor)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = item.member.name,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        fontWeight = if (isLeader) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (isLeader) {
                                        secondaryColor
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun InlineMemberPerformanceContent(
    row: MemberSummaryRow,
    selectedYear: Int,
    selectedMonth: Int,
    selectedMonthTitle: String,
    monthlyStats: List<MemberMonthStat>,
    rangeLabel: String,
    onClose: () -> Unit,
    fillAvailableHeight: Boolean
) {
    val selectedStat = monthlyStats.firstOrNull { it.year == selectedYear && it.month == selectedMonth }
    val maxMonthTotal = monthlyStats.maxOfOrNull { it.total } ?: 0
    val activeAvg = if (row.activeDays > 0) {
        row.total.toFloat() / row.activeDays.toFloat()
    } else {
        0f
    }

    Column(
        modifier = Modifier
            .then(if (fillAvailableHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("inline_member_stats"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Compact header with close button returning to bar chart
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(
                        if (row.total > 0) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = row.member.name.take(1).uppercase(DateUtils.turkishLocale),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (row.total > 0) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = row.member.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (row.lastRecordedDate != null) {
                        "Sıra #${row.rankByTotal} • Son: ${row.lastRecordedDate.formattedShort()}"
                    } else {
                        "Henüz kayıt girilmedi"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("inline_stats_close_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Kişi bazlı dağılıma dön",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Side-by-side compact stat cards: Genel vs Seçili Ay
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            InlineMetricBox(
                icon = Icons.Rounded.DateRange,
                title = "Genel",
                subtitle = rangeLabel,
                total = row.total,
                activeDays = row.activeDays,
                singleDays = row.singleCountDays,
                doubleDays = row.doubleCountDays,
                accentColor = MaterialTheme.colorScheme.primary,
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                modifier = Modifier.weight(1f)
            )

            InlineMetricBox(
                icon = Icons.Rounded.CalendarMonth,
                title = "Seçili Ay",
                subtitle = selectedMonthTitle,
                total = selectedStat?.total ?: 0,
                activeDays = selectedStat?.activeDays ?: 0,
                singleDays = selectedStat?.singleDays ?: 0,
                doubleDays = selectedStat?.doubleDays ?: 0,
                accentColor = MaterialTheme.colorScheme.secondary,
                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.42f),
                modifier = Modifier.weight(1f)
            )
        }

        if (row.activeDays > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                InlineMiniStat("Ort.", String.format(DateUtils.turkishLocale, "%.2f", activeAvg))
                InlineMiniStat("Tek (1)", "${row.singleCountDays}")
                InlineMiniStat("Çift (2)", "${row.doubleCountDays}")
                InlineMiniStat("Ay", "${monthlyStats.size}")
            }
        }

        // Compact Monthly Breakdown (scrolls internally only if many months exist)
        if (monthlyStats.isNotEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Insights,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Aylık Performans",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (fillAvailableHeight) {
                            Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState())
                        } else {
                            Modifier
                        }
                    ),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                monthlyStats.forEach { stat ->
                    val isSelectedMonth = stat.year == selectedYear && stat.month == selectedMonth
                    InlineMonthBreakdownRow(
                        stat = stat,
                        maxMonthTotal = maxMonthTotal,
                        isSelectedMonth = isSelectedMonth
                    )
                }
            }
        } else if (fillAvailableHeight) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun InlineMetricBox(
    icon: ImageVector,
    title: String,
    subtitle: String,
    total: Int,
    activeDays: Int,
    singleDays: Int,
    doubleDays: Int,
    accentColor: Color,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(13.dp),
        color = containerColor,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.28f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = accentColor,
                        maxLines = 1
                    )
                }
                Text(
                    text = total.toString(),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Text(
                text = if (activeDays > 0) {
                    "$activeDays gün • ${singleDays}×1, ${doubleDays}×2"
                } else {
                    "$subtitle • Kayıt yok"
                },
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun InlineMiniStat(label: String, value: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun InlineMonthBreakdownRow(
    stat: MemberMonthStat,
    maxMonthTotal: Int,
    isSelectedMonth: Boolean
) {
    val ledger = LocalLedgerColors.current
    val targetFraction = if (maxMonthTotal > 0) {
        (stat.total.toFloat() / maxMonthTotal.toFloat()).coerceIn(0.06f, 1f)
    } else {
        0f
    }
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 320),
        label = "inlineMonthBar"
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = if (isSelectedMonth) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.28f)
        } else {
            ledger.rowStripe
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (isSelectedMonth) {
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = DateUtils.monthYearTitle(stat.year, stat.month),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    Text(
                        text = "${stat.activeDays}g (${stat.singleDays}×1, ${stat.doubleDays}×2)",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(animatedFraction)
                            .clip(RoundedCornerShape(2.dp))
                            .background(
                                if (isSelectedMonth) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            )
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(7.dp),
                color = ledger.rowTotalBg
            ) {
                Box(
                    modifier = Modifier
                        .widthIn(min = 30.dp)
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stat.total.toString(),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold
                        ),
                        color = ledger.onRowTotal
                    )
                }
            }
        }
    }
}
