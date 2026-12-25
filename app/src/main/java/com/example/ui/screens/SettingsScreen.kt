package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.CellTapMode
import com.example.data.local.TeamMemberEntity
import com.example.data.local.ThemeMode
import com.example.ui.state.KadroUiState
import com.example.ui.theme.JetBrainsMono

@Composable
fun SettingsScreen(
    state: KadroUiState,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetCellTapMode: (CellTapMode) -> Unit,
    onUpdateMemberName: (TeamMemberEntity, String) -> Unit,
    onResetRosterToDefaults: () -> Unit,
    onExportJsonBackup: () -> Unit,
    onImportJsonBackup: () -> Unit,
    onClearSelectedMonth: () -> Unit,
    modifier: Modifier = Modifier
) {
    var editingMember by remember { mutableStateOf<TeamMemberEntity?>(null) }
    var showResetRosterDialog by remember { mutableStateOf(false) }
    var showClearMonthDialog by remember { mutableStateOf(false) }
    var showImportConfirmDialog by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "Ayarlar ve Veri",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Tema, ekip isimleri ve yedekleme yönetimi",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Theme Card
            item {
                SettingsSectionCard(
                    icon = Icons.Rounded.DarkMode,
                    title = "Görünüm (Tema)"
                ) {
                    val options = listOf(
                        Triple(ThemeMode.SYSTEM, "Sistem", Icons.Rounded.BrightnessAuto),
                        Triple(ThemeMode.LIGHT, "Açık", Icons.Rounded.LightMode),
                        Triple(ThemeMode.DARK, "Koyu", Icons.Rounded.DarkMode),
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        options.forEachIndexed { index, (mode, label, icon) ->
                            SegmentedButton(
                                selected = state.themeMode == mode,
                                onClick = { onSetThemeMode(mode) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = options.size
                                ),
                                icon = {
                                    SegmentedButtonDefaults.Icon(active = state.themeMode == mode) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                },
                                modifier = Modifier.testTag("theme_option_${mode.name.lowercase()}")
                            ) {
                                Text(label, maxLines = 1)
                            }
                        }
                    }
                }
            }

            // Tap behavior card
            item {
                SettingsSectionCard(
                    icon = Icons.Rounded.TouchApp,
                    title = "Matris Dokunuş Modu"
                ) {
                    val tapOptions = listOf(
                        CellTapMode.QUICK_INCREMENT to "1 → 2 → Boş",
                        CellTapMode.OPEN_EDITOR to "Seçim Penceresi"
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        tapOptions.forEachIndexed { index, (mode, label) ->
                            SegmentedButton(
                                selected = state.cellTapMode == mode,
                                onClick = { onSetCellTapMode(mode) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = tapOptions.size
                                ),
                                modifier = Modifier.testTag("tap_mode_setting_${mode.name.lowercase()}")
                            ) {
                                Text(label, maxLines = 1)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Hücreler yalnızca 1 veya 2 olarak işaretlenir. Dokunarak 1 → 2 → boş arasında geçiş yapabilir veya basılı tutarak seçim penceresini açabilirsiniz.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // JSON Backup & Restore Card
            item {
                SettingsSectionCard(
                    icon = Icons.Rounded.Storage,
                    title = "Yedekleme ve Geri Yükleme (JSON)"
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Cihazda kayıtlı aktif hücre",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = state.totalNonZeroRecordsAllTime.toString(),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onExportJsonBackup,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("backup_export_json_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SaveAlt,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Yedek Al", maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = { showImportConfirmDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("backup_import_json_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.UploadFile,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Geri Yükle", maxLines = 1)
                        }
                    }
                }
            }

            // Editable 12-person roster card
            item {
                SettingsSectionCard(
                    icon = Icons.Rounded.Group,
                    title = "Ekip Kadrosu (12 Kişi)",
                    trailing = {
                        TextButton(
                            onClick = { showResetRosterDialog = true },
                            modifier = Modifier.testTag("reset_roster_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Restore,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Varsayılan")
                        }
                    }
                ) {
                    Text(
                        text = "İsim değişikliği geçmiş aylardaki sayıları korur.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    state.members.forEachIndexed { index, member ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${index + 1}",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = JetBrainsMono,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = member.name,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { editingMember = member },
                                modifier = Modifier.testTag("edit_member_${member.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "${member.name} adını düzenle",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        if (index < state.members.lastIndex) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant,
                                thickness = 0.75.dp
                            )
                        }
                    }
                }
            }

            // Reset current month danger zone
            item {
                SettingsSectionCard(
                    icon = Icons.Rounded.DeleteSweep,
                    title = "Ayı Sıfırla"
                ) {
                    Text(
                        text = "${state.monthTitle} ayındaki tüm günlük çalışma sayıları silinir. Diğer aylar etkilenmez.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { showClearMonthDialog = true },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("clear_month_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("${state.monthTitle} Kayıtlarını Sıfırla")
                    }
                }
            }

            // Offline & Info Footer
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Çevrimdışı Yerel Saklama",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Tüm veriler cihazınızda yerel SQLite (Room) veritabanında güvenle saklanır. Excel (.xlsx) çıktıları UTF-8 formatındadır; Türkçe karakterler (ç, ğ, ı, İ, ö, ş, ü) bozulmadan açılır.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // Rename member dialog
    editingMember?.let { member ->
        var text by remember(member) { mutableStateOf(member.name) }
        AlertDialog(
            onDismissRequest = { editingMember = null },
            title = { Text("${member.displayOrder}. Kişi Adını Düzenle") },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { if (it.length <= 24) text = it },
                    singleLine = true,
                    label = { Text("İsim") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rename_member_input")
                )
            },
            dismissButton = {
                TextButton(onClick = { editingMember = null }) { Text("Vazgeç") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateMemberName(member, text)
                        editingMember = null
                    },
                    enabled = text.trim().isNotEmpty(),
                    modifier = Modifier.testTag("rename_member_confirm")
                ) {
                    Text("Kaydet")
                }
            }
        )
    }

    if (showResetRosterDialog) {
        AlertDialog(
            onDismissRequest = { showResetRosterDialog = false },
            title = { Text("Varsayılan İsimlere Dön") },
            text = {
                Text("12 kişilik kadro isimleri başlangıç listesine (Aslı, Ezgi, Bora, Vugar...) döndürülsün mü? Kayıtlı sayılar silinmez.")
            },
            dismissButton = {
                TextButton(onClick = { showResetRosterDialog = false }) { Text("Vazgeç") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetRosterDialog = false
                        onResetRosterToDefaults()
                    }
                ) {
                    Text("Geri Yükle")
                }
            }
        )
    }

    if (showClearMonthDialog) {
        AlertDialog(
            onDismissRequest = { showClearMonthDialog = false },
            title = { Text("${state.monthTitle} Sıfırlansın mı?") },
            text = {
                Text("Bu aydaki tüm günlük sayılar (Toplam: ${state.grandTotal}) kalıcı olarak silinecek.")
            },
            dismissButton = {
                TextButton(onClick = { showClearMonthDialog = false }) { Text("Vazgeç") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearMonthDialog = false
                        onClearSelectedMonth()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Sıfırla")
                }
            }
        )
    }

    if (showImportConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showImportConfirmDialog = false },
            title = { Text("Yedekten Geri Yükle") },
            text = {
                Text("Seçeceğiniz JSON yedek dosyasındaki ekip isimleri ve kayıtlar mevcut verilerin yerine yüklenecek. Devam edilsin mi?")
            },
            dismissButton = {
                TextButton(onClick = { showImportConfirmDialog = false }) { Text("Vazgeç") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showImportConfirmDialog = false
                        onImportJsonBackup()
                    }
                ) {
                    Text("Dosya Seç")
                }
            }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    icon: ImageVector,
    title: String,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (trailing != null) {
                    trailing()
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}
