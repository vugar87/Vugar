package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DragIndicator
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
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.data.local.CellTapMode
import com.example.data.local.TeamMemberEntity
import com.example.data.local.ThemeMode
import com.example.ui.components.CloudSyncCard
import com.example.ui.state.CloudSyncUiState
import com.example.ui.state.KadroUiState
import com.example.ui.theme.JetBrainsMono

@Composable
fun SettingsScreen(
    state: KadroUiState,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetCellTapMode: (CellTapMode) -> Unit,
    onUpdateMemberName: (TeamMemberEntity, String) -> Unit,
    onReorderMembers: (List<TeamMemberEntity>) -> Unit,
    onResetRosterToDefaults: () -> Unit,
    onExportJsonBackup: () -> Unit,
    onImportJsonBackup: () -> Unit,
    onClearSelectedMonth: () -> Unit,
    onClearAllEntries: () -> Unit,
    cloudState: CloudSyncUiState,
    onCloudSyncNow: () -> Unit,
    onCloudSetShareEnabled: (Boolean) -> Unit,
    onCloudRotateShareLink: () -> Unit,
    onCloudSaveViewerBaseUrl: (String) -> Unit,
    onCloudMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var editingMember by remember { mutableStateOf<TeamMemberEntity?>(null) }
    var showResetRosterDialog by remember { mutableStateOf(false) }
    var showClearMonthDialog by remember { mutableStateOf(false) }
    var showClearAllDialog by remember { mutableStateOf(false) }
    var showImportConfirmDialog by remember { mutableStateOf(false) }

    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val fallbackRowHeightPx = remember(density) { with(density) { 52.dp.toPx() } }
    val dividerHeightPx = remember(density) { with(density) { 0.75.dp.toPx() } }

    var localMembers by remember { mutableStateOf(state.members) }
    var draggedMemberId by remember { mutableStateOf<Int?>(null) }
    var dragCurrentY by remember { mutableFloatStateOf(0f) }
    var dragGrabOffsetInRow by remember { mutableFloatStateOf(0f) }
    val itemHeights = remember { mutableStateMapOf<Int, Int>() }

    LaunchedEffect(state.members, draggedMemberId) {
        if (draggedMemberId == null) {
            localMembers = state.members
        }
    }

    val currentMembersState = rememberUpdatedState(state.members)
    val currentLocalMembers = rememberUpdatedState(localMembers)
    val currentOnReorder = rememberUpdatedState(onReorderMembers)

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

            // Cloud Sync & Read-Only Safari Web Viewer Card
            item {
                CloudSyncCard(
                    cloudState = cloudState,
                    onSyncNow = onCloudSyncNow,
                    onSetShareEnabled = onCloudSetShareEnabled,
                    onRotateShareLink = onCloudRotateShareLink,
                    onSaveViewerBaseUrl = onCloudSaveViewerBaseUrl,
                    onMessage = onCloudMessage
                )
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
                        text = "İsim değişikliği ve sıralama geçmiş aylardaki sayıları korur. Yer değiştirmek için bir kişinin üzerine basılı tutup sürükleyin.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    val draggedIndex = localMembers.indexOfFirst { it.id == draggedMemberId }
                    // Precompute each row's top Y in the stationary Column coordinate space
                    val rowTops = remember(localMembers, itemHeights.toMap(), fallbackRowHeightPx, dividerHeightPx) {
                        val tops = FloatArray(localMembers.size)
                        var y = 0f
                        for (i in localMembers.indices) {
                            tops[i] = y
                            val h = (itemHeights[localMembers[i].id] ?: fallbackRowHeightPx.toInt()).toFloat()
                            y += h + if (i < localMembers.lastIndex) dividerHeightPx else 0f
                        }
                        tops
                    }
                    val totalColumnHeight = remember(localMembers, itemHeights.toMap(), fallbackRowHeightPx, dividerHeightPx) {
                        var y = 0f
                        for (i in localMembers.indices) {
                            val h = (itemHeights[localMembers[i].id] ?: fallbackRowHeightPx.toInt()).toFloat()
                            y += h + if (i < localMembers.lastIndex) dividerHeightPx else 0f
                        }
                        y
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(Unit) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { startOffset ->
                                        val list = currentLocalMembers.value
                                        var y = 0f
                                        for (i in list.indices) {
                                            val item = list[i]
                                            val h = (itemHeights[item.id] ?: fallbackRowHeightPx.toInt()).toFloat()
                                            val slotEnd = y + h + if (i < list.lastIndex) dividerHeightPx else 0f
                                            if (startOffset.y in y..slotEnd || i == list.lastIndex) {
                                                draggedMemberId = item.id
                                                dragCurrentY = startOffset.y
                                                dragGrabOffsetInRow = startOffset.y - y
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                break
                                            }
                                            y = slotEnd
                                        }
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        val activeId = draggedMemberId ?: return@detectDragGesturesAfterLongPress
                                        val list = currentLocalMembers.value
                                        if (list.isEmpty()) return@detectDragGesturesAfterLongPress

                                        // Compute total column height for clamping
                                        var colH = 0f
                                        for (i in list.indices) {
                                            colH += (itemHeights[list[i].id] ?: fallbackRowHeightPx.toInt()).toFloat()
                                            if (i < list.lastIndex) colH += dividerHeightPx
                                        }

                                        val nextPointerY = (dragCurrentY + dragAmount.y).coerceIn(0f, colH)
                                        dragCurrentY = nextPointerY

                                        val currentIdx = list.indexOfFirst { it.id == activeId }
                                        if (currentIdx == -1) return@detectDragGesturesAfterLongPress

                                        // Find which slot contains the pointer
                                        var y = 0f
                                        var targetIdx = currentIdx
                                        for (i in list.indices) {
                                            val h = (itemHeights[list[i].id] ?: fallbackRowHeightPx.toInt()).toFloat()
                                            val slotEnd = y + h + if (i < list.lastIndex) dividerHeightPx else 0f
                                            if (nextPointerY < slotEnd || i == list.lastIndex) {
                                                targetIdx = i
                                                break
                                            }
                                            y = slotEnd
                                        }

                                        if (targetIdx != currentIdx) {
                                            val mutable = list.toMutableList()
                                            val moved = mutable.removeAt(currentIdx)
                                            mutable.add(targetIdx, moved)
                                            localMembers = mutable
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    },
                                    onDragEnd = {
                                        if (draggedMemberId != null) {
                                            val reordered = currentLocalMembers.value
                                            val originalIds = currentMembersState.value.map { it.id }
                                            val updatedIds = reordered.map { it.id }
                                            draggedMemberId = null
                                            dragCurrentY = 0f
                                            dragGrabOffsetInRow = 0f
                                            if (originalIds != updatedIds) {
                                                currentOnReorder.value(reordered)
                                            }
                                        }
                                    },
                                    onDragCancel = {
                                        draggedMemberId = null
                                        dragCurrentY = 0f
                                        dragGrabOffsetInRow = 0f
                                        localMembers = currentMembersState.value
                                    }
                                )
                            }
                    ) {
                        localMembers.forEachIndexed { index, member ->
                            key(member.id) {
                                val isDragged = draggedMemberId == member.id
                                val elevation by animateDpAsState(
                                    targetValue = if (isDragged) 8.dp else 0.dp,
                                    label = "roster_row_elevation"
                                )
                                val scale by animateFloatAsState(
                                    targetValue = if (isDragged) 1.02f else 1f,
                                    label = "roster_row_scale"
                                )
                                val rowBackground = if (isDragged) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surface
                                }
                                val rowBorder = if (isDragged) {
                                    BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f))
                                } else {
                                    null
                                }
                                val rowHeightPx = (itemHeights[member.id] ?: fallbackRowHeightPx.toInt()).toFloat()
                                val desiredTop = (dragCurrentY - dragGrabOffsetInRow)
                                    .coerceIn(0f, (totalColumnHeight - rowHeightPx).coerceAtLeast(0f))
                                val rowTranslationY = if (isDragged && index < rowTops.size) {
                                    desiredTop - rowTops[index]
                                } else {
                                    0f
                                }

                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = rowBackground,
                                    border = rowBorder,
                                    shadowElevation = elevation,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .zIndex(if (isDragged) 1f else 0f)
                                        .onSizeChanged { size ->
                                            if (size.height > 0) {
                                                itemHeights[member.id] = size.height
                                            }
                                        }
                                        .graphicsLayer {
                                            translationY = rowTranslationY
                                            scaleX = scale
                                            scaleY = scale
                                        }
                                        .testTag("roster_row_${member.id}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 4.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DragIndicator,
                                            contentDescription = "Sıralamak için basılı tutup sürükleyin",
                                            tint = if (isDragged) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                            },
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (isDragged) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.primaryContainer
                                                    }
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "${index + 1}",
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontFamily = JetBrainsMono,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = if (isDragged) {
                                                    MaterialTheme.colorScheme.onPrimary
                                                } else {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                }
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            text = member.name,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = if (isDragged) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (isDragged) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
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
                                }
                                if (index < localMembers.lastIndex) {
                                    val hideDivider = isDragged || draggedIndex == index + 1
                                    HorizontalDivider(
                                        color = if (hideDivider) {
                                            MaterialTheme.colorScheme.surface.copy(alpha = 0f)
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        },
                                        thickness = 0.75.dp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Reset data danger zone (selected month & all records)
            item {
                SettingsSectionCard(
                    icon = Icons.Rounded.DeleteSweep,
                    title = "Verileri Sıfırla"
                ) {
                    Text(
                        text = "Yalnızca seçili ayın kayıtlarını silebilir veya tüm aylardaki sayıları tek seferde sıfırlayabilirsiniz. Ekip isimleri korunur.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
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
                        Text("${state.monthTitle} Ayını Sıfırla")
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { showClearAllDialog = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("clear_all_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteForever,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Tümünü Sıfırla")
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
                                text = "Veri Saklama ve Bulut Eşitleme",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Tüm veriler önce cihazınızda yerel SQLite (Room) veritabanında güvenle saklanır. Google ile giriş yaptığınızda buluta (Firebase) canlı eşitlenir ve web izleyici bağlantısıyla paylaşılabilir.",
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
                Text("Bu aydaki tüm günlük sayılar (Toplam: ${state.grandTotal}) silinecek. Diğer aylar ve ekip isimleri korunur.")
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
                    ),
                    modifier = Modifier.testTag("clear_month_confirm")
                ) {
                    Text("Sıfırla")
                }
            }
        )
    }

    if (showClearAllDialog) {
        val monthCount = state.allTimeMonthTotals.size
        val recordCount = state.totalNonZeroRecordsAllTime
        val detailText = if (recordCount > 0) {
            "Tüm aylardaki ($monthCount ay, $recordCount aktif kayıt) çalışma sayıları silinecek. 12 kişilik ekip isimleri korunur. Dilerseniz işlem sonrası Tablo sekmesinden Geri Al ile döndürebilirsiniz."
        } else {
            "Tüm aylardaki kayıtlı veriler temizlenecek. 12 kişilik ekip isimleri korunur."
        }
        AlertDialog(
            onDismissRequest = { showClearAllDialog = false },
            title = { Text("Tüm Kayıtlar Sıfırlansın mı?") },
            text = { Text(detailText) },
            dismissButton = {
                TextButton(onClick = { showClearAllDialog = false }) { Text("Vazgeç") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearAllDialog = false
                        onClearAllEntries()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("clear_all_confirm")
                ) {
                    Text("Tümünü Sıfırla")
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
