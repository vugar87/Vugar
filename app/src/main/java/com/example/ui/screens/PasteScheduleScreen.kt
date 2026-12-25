package com.example.ui.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAddCheck
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.export.DateUtils
import com.example.data.export.ParsedDaySchedule
import com.example.data.export.WhatsAppParser
import com.example.data.local.TeamMemberEntity
import com.example.ui.state.KadroUiState
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalLedgerColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PasteScheduleScreen(
    state: KadroUiState,
    onApplySchedule: (List<ParsedDaySchedule>, Int?, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val membersById = remember(state.members) { state.members.associateBy { it.id } }

    var inputText by remember { mutableStateOf("") }
    var parsedDays by remember { mutableStateOf<List<ParsedDaySchedule>>(emptyList()) }
    var detectedMonth by remember { mutableStateOf<Int?>(null) }
    var warningMessage by remember { mutableStateOf<String?>(null) }
    var clearEmptyDays by remember { mutableStateOf(true) }

    fun runParse(text: String) {
        val result = WhatsAppParser.parse(
            rawText = text,
            members = state.members,
            defaultMonth = state.selectedMonth,
            year = state.selectedYear
        )
        parsedDays = result.days
        detectedMonth = result.detectedMonth
        warningMessage = result.warningMessage
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
        ) {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Column {
                        Text(
                            text = "WhatsApp Aktar",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Haftalık programı yapıştırın; günler ve 1/2 sayıları otomatik ayrıştırılsın.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Paste Input Card
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        tonalElevation = 1.dp
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            OutlinedTextField(
                                value = inputText,
                                onValueChange = { newText ->
                                    val delta = kotlin.math.abs(newText.length - inputText.length)
                                    inputText = newText
                                    if (newText.isBlank()) {
                                        parsedDays = emptyList()
                                        detectedMonth = null
                                        warningMessage = null
                                    } else if (delta >= 4 || newText.contains("herkes", ignoreCase = true)) {
                                        runParse(newText)
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(148.dp)
                                    .testTag("whatsapp_input_field"),
                                placeholder = {
                                    Text(
                                        text = "Örn: 22 Aralık Salı saat 20:00 Bora Yaren Vugar Deniz...",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                },
                                textStyle = MaterialTheme.typography.bodyMedium,
                                shape = RoundedCornerShape(14.dp)
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        val clipText = clipboard?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                                        if (clipText.isNotBlank()) {
                                            inputText = clipText
                                            runParse(clipText)
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        } else {
                                            warningMessage = "Panoda yapıştırılacak metin bulunamadı."
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("paste_from_clipboard_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentPaste,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Yapıştır", maxLines = 1)
                                }

                                Button(
                                    onClick = {
                                        runParse(inputText)
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    },
                                    enabled = inputText.isNotBlank(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("parse_schedule_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Ayrıştır", maxLines = 1)
                                }

                                if (inputText.isNotEmpty()) {
                                    IconButton(
                                        onClick = {
                                            inputText = ""
                                            parsedDays = emptyList()
                                            detectedMonth = null
                                            warningMessage = null
                                        },
                                        modifier = Modifier.testTag("clear_paste_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Clear,
                                            contentDescription = "Metni temizle"
                                        )
                                    }
                                }
                            }

                            if (warningMessage != null) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = warningMessage!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }

                // Preview Header
                if (parsedDays.isNotEmpty()) {
                    item {
                        val monthLabel = detectedMonth?.let { DateUtils.monthName(it) } ?: DateUtils.monthName(state.selectedMonth)
                        val totalMarks = parsedDays.sumOf { it.countsByMemberId.values.sum() }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "${parsedDays.size} gün • $monthLabel (${state.selectedYear}) • Toplam $totalMarks işaretleme",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        maxLines = 2
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Kişi etiketine dokunarak 1 → 2 → sil düzenleyin",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    FilterChip(
                                        selected = clearEmptyDays,
                                        onClick = { clearEmptyDays = !clearEmptyDays },
                                        label = { Text("Boşları sıfırla", maxLines = 1) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                        )
                                    )
                                }
                            }
                        }
                    }

                    // Parsed Day Cards
                    items(parsedDays, key = { "${it.month}_${it.day}" }) { daySchedule ->
                        ParsedDayPreviewCard(
                            schedule = daySchedule,
                            year = state.selectedYear,
                            membersById = membersById,
                            onCycleMember = { memberId ->
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                parsedDays = parsedDays.map { item ->
                                    if (item.day == daySchedule.day && item.month == daySchedule.month) {
                                        val updated = item.countsByMemberId.toMutableMap()
                                        when (updated[memberId]) {
                                            1 -> updated[memberId] = 2
                                            2 -> updated.remove(memberId)
                                            else -> updated[memberId] = 1
                                        }
                                        item.copy(
                                            countsByMemberId = updated,
                                            isEmptyDay = updated.isEmpty()
                                        )
                                    } else {
                                        item
                                    }
                                }
                            },
                            onAddEveryoneOne = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                parsedDays = parsedDays.map { item ->
                                    if (item.day == daySchedule.day && item.month == daySchedule.month) {
                                        val updated = linkedMapOf<Int, Int>()
                                        state.members.sortedBy { it.displayOrder }.forEach { member ->
                                            val current = item.countsByMemberId[member.id] ?: 0
                                            updated[member.id] = (current + 1).coerceIn(1, 2)
                                        }
                                        item.copy(
                                            countsByMemberId = updated,
                                            isEmptyDay = false,
                                            eventCount = item.eventCount + 1,
                                            hasEveryoneKeyword = true
                                        )
                                    } else {
                                        item
                                    }
                                }
                            }
                        )
                    }
                } else {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Neler otomatik tanınır?",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "• Satırları bitişik yapışmış metinler (ör. YarenVugar, ainuraAlihan, FaustAinura)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "• Küçük/büyük harf ve yazım farkları (ör. ainura → Aynura, idil → İdil, ulas → Ulaş)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "• Aynı günde 2 farklı saat (11:00 + 20:00) varsa o kişi otomatik 2 olarak işaretlenir",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "• \"Herkes\" yazan etkinliklerde 12 kişinin tamamına +1 eklenir",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "• \"Boş\" yazan günler 0 olarak algılanır",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(8.dp)) }
            }

            // Bottom Apply Bar when parsed preview exists
            if (parsedDays.isNotEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 3.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                        Button(
                            onClick = {
                                onApplySchedule(parsedDays, detectedMonth, clearEmptyDays)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("apply_parsed_schedule_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.PlaylistAddCheck,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Tabloya Aktar (${parsedDays.size} Gün)",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ParsedDayPreviewCard(
    schedule: ParsedDaySchedule,
    year: Int,
    membersById: Map<Int, TeamMemberEntity>,
    onCycleMember: (Int) -> Unit,
    onAddEveryoneOne: () -> Unit
) {
    val ledger = LocalLedgerColors.current
    val dayShort = DateUtils.shortDayLabel(year, schedule.month, schedule.day)
    val dateLabel = "${schedule.day} ${DateUtils.monthName(schedule.month)} ($dayShort)"

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("preview_day_${schedule.day}"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = dateLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (schedule.hasEveryoneKeyword) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = "Herkes",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onAddEveryoneOne() }
                            .testTag("preview_everyone_btn_${schedule.day}"),
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = "Herkes +1",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (schedule.isEmptyDay) {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        }
                    ) {
                        Text(
                            text = if (schedule.isEmptyDay) {
                                "Boş"
                            } else {
                                "${schedule.countsByMemberId.size} kişi"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (schedule.isEmptyDay) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (schedule.countsByMemberId.isEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EventBusy,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Bu gün için etkinlik yok (boş bırakılacak / sıfırlanacak)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    schedule.countsByMemberId.forEach { (memberId, count) ->
                        val name = membersById[memberId]?.name ?: "#$memberId"
                        val isTwo = count >= 2
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onCycleMember(memberId) }
                                .testTag("preview_chip_${schedule.day}_$memberId"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (isTwo) ledger.cellLevel3 else ledger.cellLevel1,
                            border = BorderStroke(
                                1.dp,
                                if (isTwo) ledger.cellLevel3 else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = name,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isTwo) ledger.onCellLevel3 else ledger.onCellLevel1,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (isTwo) {
                                        ledger.onCellLevel3.copy(alpha = 0.2f)
                                    } else {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                    }
                                ) {
                                    Text(
                                        text = count.toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMono,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (isTwo) ledger.onCellLevel3 else ledger.onCellLevel1,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
