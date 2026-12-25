package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.export.DateUtils
import com.example.ui.components.MonthYearSelectorBar
import com.example.ui.state.KadroUiState
import com.example.ui.state.MemberSummaryRow
import com.example.ui.state.SummarySortMode
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalLedgerColors
import java.util.Locale

@Composable
fun SummaryScreen(
    state: KadroUiState,
    onStepMonth: (Int) -> Unit,
    onSelectMonthYear: (Int, Int) -> Unit,
    onSelectSortMode: (SummarySortMode) -> Unit,
    onExportExcel: () -> Unit,
    onShareExcel: () -> Unit,
    onExportPdf: () -> Unit,
    onSharePdf: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rows = state.summaryRows
    val maxMemberTotal = rows.maxOfOrNull { it.total } ?: 0
    val leader = rows.maxByOrNull { it.total }?.takeIf { it.total > 0 }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                MonthYearSelectorBar(
                    year = state.selectedYear,
                    month = state.selectedMonth,
                    daysInMonth = state.daysInMonth,
                    onStepMonth = onStepMonth,
                    onSelectMonthYear = onSelectMonthYear
                )
            }

            // Hero Grand Total Banner
            item {
                SummaryHeroCard(
                    monthTitle = state.monthTitle,
                    grandTotal = state.grandTotal,
                    activeDays = state.activeDayCount,
                    daysInMonth = state.daysInMonth,
                    averagePerMember = state.averagePerMember,
                    leaderName = leader?.member?.name,
                    leaderTotal = leader?.total ?: 0
                )
            }

            // Excel & PDF Export/Share Actions
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onExportExcel,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("summary_export_excel_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FileDownload,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Excel (.xlsx)",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = onShareExcel,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("summary_share_excel_button"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Excel paylaş",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Paylaş")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onSharePdf,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("summary_share_pdf_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PictureAsPdf,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "PDF Paylaş",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1
                            )
                        }

                        OutlinedButton(
                            onClick = onExportPdf,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("summary_export_pdf_button"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FileDownload,
                                contentDescription = "PDF kaydet",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Kaydet", color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                }
            }

            // Daily Output Chart
            item {
                DailyActivityChartCard(
                    daysInMonth = state.daysInMonth,
                    dayTotals = state.dayTotals,
                    todayDay = state.todayDayOfMonth
                )
            }

            // Sort Controls Header
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Sort,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Kişi Bazlı Sıralama",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SummarySortMode.entries.forEach { mode ->
                            val selected = mode == state.sortMode
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectSortMode(mode) },
                                label = { Text(mode.label, maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier.testTag("sort_chip_${mode.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            // Member Summary Cards
            items(rows, key = { it.member.id }) { row ->
                SummaryMemberCard(
                    row = row,
                    maxMemberTotal = maxMemberTotal,
                    grandTotal = state.grandTotal
                )
            }

            item {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun SummaryHeroCard(
    monthTitle: String,
    grandTotal: Int,
    activeDays: Int,
    daysInMonth: Int,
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
        shape = RoundedCornerShape(24.dp),
        color = Color.Transparent,
        tonalElevation = 2.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(primary, primaryDark)
                    )
                )
                .padding(20.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "AY SONU ÖZETİ",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                            color = onHero.copy(alpha = 0.78f)
                        )
                        Text(
                            text = monthTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = onHero
                        )
                    }

                    if (leaderName != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.16f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.EmojiEvents,
                                    contentDescription = null,
                                    tint = Color(0xFFFFD180),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "$leaderName ($leaderTotal)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = onHero,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = grandTotal.toString(),
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontFamily = JetBrainsMono,
                            fontSize = 44.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = onHero,
                        modifier = Modifier.testTag("summary_grand_total")
                    )
                    Text(
                        text = "Genel Toplam",
                        style = MaterialTheme.typography.titleMedium,
                        color = onHero.copy(alpha = 0.85f),
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HeroStatPill(
                        icon = Icons.Rounded.CalendarToday,
                        label = "Aktif Gün",
                        value = "$activeDays / $daysInMonth",
                        contentColor = onHero,
                        modifier = Modifier.weight(1f)
                    )
                    HeroStatPill(
                        icon = Icons.Rounded.Group,
                        label = "Kişi Ort.",
                        value = String.format(DateUtils.turkishLocale, "%.1f", averagePerMember),
                        contentColor = onHero,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroStatPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.14f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor.copy(alpha = 0.85f),
                modifier = Modifier.size(18.dp)
            )
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor.copy(alpha = 0.78f),
                    maxLines = 1
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                    color = contentColor,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun DailyActivityChartCard(
    daysInMonth: Int,
    dayTotals: Map<Int, Int>,
    todayDay: Int?
) {
    val maxDay = dayTotals.values.maxOrNull()?.coerceAtLeast(1) ?: 1
    val totalActive = dayTotals.values.count { it > 0 }
    val primaryColor = MaterialTheme.colorScheme.primary
    val todayColor = MaterialTheme.colorScheme.secondary
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TrendingUp,
                        contentDescription = null,
                        tint = primaryColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Günlük Dağılım (1–$daysInMonth)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = if (totalActive == 0) "Henüz kayıt yok" else "Zirve: $maxDay",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp)
            ) {
                val barCount = daysInMonth.coerceAtLeast(1)
                val gap = 2.dp.toPx()
                val totalGap = gap * (barCount - 1)
                val barWidth = ((size.width - totalGap) / barCount).coerceAtLeast(2f)
                val usableHeight = size.height - 6.dp.toPx()

                // Baseline
                drawLine(
                    color = gridColor,
                    start = Offset(0f, size.height),
                    end = Offset(size.width, size.height),
                    strokeWidth = 1.dp.toPx()
                )

                for (day in 1..daysInMonth) {
                    val v = dayTotals[day] ?: 0
                    val x = (day - 1) * (barWidth + gap)
                    // Subtle background rail
                    drawRoundRect(
                        color = trackColor.copy(alpha = 0.45f),
                        topLeft = Offset(x, 4.dp.toPx()),
                        size = Size(barWidth, usableHeight),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                    )
                    if (v > 0) {
                        val ratio = (v.toFloat() / maxDay.toFloat()).coerceIn(0.1f, 1f)
                        val barH = usableHeight * ratio
                        drawRoundRect(
                            color = if (day == todayDay) todayColor else primaryColor,
                            topLeft = Offset(x, size.height - barH),
                            size = Size(barWidth, barH),
                            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                listOf(1, daysInMonth / 3, (daysInMonth * 2) / 3, daysInMonth).forEach { labelDay ->
                    Text(
                        text = "$labelDay",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                        color = if (labelDay == todayDay) {
                            todayColor
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryMemberCard(
    row: MemberSummaryRow,
    maxMemberTotal: Int,
    grandTotal: Int
) {
    val ledger = LocalLedgerColors.current
    val targetFraction = if (maxMemberTotal > 0) {
        row.total.toFloat() / maxMemberTotal.toFloat()
    } else {
        0f
    }
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 360),
        label = "memberBar"
    )
    val sharePct = if (grandTotal > 0) {
        String.format(Locale.US, "%.0f%%", (row.total * 100f) / grandTotal.toFloat())
    } else {
        "0%"
    }

    val badgeColor = when {
        row.total == 0 -> MaterialTheme.colorScheme.surfaceContainerHigh
        row.rankByTotal == 1 -> MaterialTheme.colorScheme.secondary
        row.rankByTotal == 2 -> MaterialTheme.colorScheme.primary
        row.rankByTotal == 3 -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val badgeTextColor = when {
        row.total == 0 -> MaterialTheme.colorScheme.onSurfaceVariant
        row.rankByTotal <= 3 -> Color.White
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("summary_card_${row.member.id}"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(badgeColor),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (row.total > 0) "${row.rankByTotal}" else "–",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold
                    ),
                    color = badgeTextColor
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = row.member.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = sharePct,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(animatedFraction)
                            .clip(RoundedCornerShape(4.dp))
                            .background(
                                if (row.rankByTotal == 1 && row.total > 0) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            )
                    )
                }

                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = if (row.activeDays > 0) {
                        "${row.activeDays} aktif gün • En yüksek gün: ${row.maxSingleDay}"
                    } else {
                        "Bu ay kayıt girilmedi"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (row.total > 0) ledger.rowTotalBg else MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Box(
                    modifier = Modifier
                        .widthIn(min = 52.dp)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = row.total.toString(),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (row.total > 0) {
                            ledger.onRowTotal
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
        }
    }
}
