package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.export.DateUtils
import com.example.ui.state.EditingCell
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalLedgerColors

@Composable
fun CellEditorDialog(
    cell: EditingCell,
    year: Int,
    month: Int,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val ledger = LocalLedgerColors.current
    val dayShort = DateUtils.shortDayLabel(year, month, cell.day)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = cell.member.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${cell.day} ${DateUtils.monthName(month)} $year ($dayShort)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Değer seçin (yalnızca 1 veya 2)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val options = listOf(
                        Triple(0, "Boş", "·"),
                        Triple(1, "Tek", "1"),
                        Triple(2, "Çift", "2")
                    )

                    options.forEach { (optionValue, caption, display) ->
                        val selected = cell.currentCount == optionValue
                        val bgColor = when {
                            selected && optionValue == 2 -> ledger.cellLevel3
                            selected && optionValue == 1 -> ledger.cellLevel1
                            selected -> MaterialTheme.colorScheme.surfaceContainerHighest
                            else -> MaterialTheme.colorScheme.surfaceContainerLow
                        }
                        val fgColor = when {
                            selected && optionValue == 2 -> ledger.onCellLevel3
                            selected && optionValue == 1 -> ledger.onCellLevel1
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                        val borderColor = when {
                            selected && optionValue == 2 -> ledger.cellLevel3
                            selected && optionValue == 1 -> MaterialTheme.colorScheme.primary
                            selected -> MaterialTheme.colorScheme.outline
                            else -> MaterialTheme.colorScheme.outlineVariant
                        }

                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(86.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSave(optionValue)
                                }
                                .testTag("cell_option_$optionValue"),
                            shape = RoundedCornerShape(16.dp),
                            color = bgColor,
                            border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor)
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = display,
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontFamily = JetBrainsMono,
                                        fontSize = 30.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = fgColor
                                )
                                Text(
                                    text = caption,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = fgColor.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Kapat")
            }
        }
    )
}
