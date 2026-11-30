package com.example.ui.studio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CameraAngle
import com.example.model.GeometryMath
import com.example.model.GolfClub
import com.example.model.SwingBookmark
import com.example.model.SwingPreset
import com.example.model.SwingSession
import com.example.ui.theme.FairwayEmerald
import com.example.ui.theme.PineBorder
import com.example.ui.theme.PineSurfaceElevated
import com.example.ui.theme.TelemetryTextStyle
import com.example.ui.theme.TourGold

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PresetsBottomSheet(
    onApplyPreset: (SwingPreset) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = TourGold,
                )
                Text(
                    text = "Pro Swing Guide Templates",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = "Drop editable reference geometry onto your swing, then switch to Select to drag any handle into exact alignment.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            SwingPreset.entries.forEach { preset ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("preset_${preset.name.lowercase()}")
                        .clickable {
                            onApplyPreset(preset)
                            onDismiss()
                        },
                    shape = RoundedCornerShape(16.dp),
                    color = PineSurfaceElevated,
                    border = BorderStroke(1.dp, PineBorder),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = preset.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = preset.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text(
                                text = preset.angle.badge,
                                style = TelemetryTextStyle,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SessionDetailsBottomSheet(
    session: SwingSession,
    onSaveDetails: (title: String, club: GolfClub, angle: CameraAngle, notes: String) -> Unit,
    onDeleteBookmark: (String) -> Unit,
    onJumpToBookmark: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    var title by remember(session.id) { mutableStateOf(session.title) }
    var club by remember(session.id) { mutableStateOf(session.club) }
    var angle by remember(session.id) { mutableStateOf(session.cameraAngle) }
    var notes by remember(session.id) { mutableStateOf(session.notes) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "Session Details & Coaching Notes",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(stringResource(R.string.label_session_title)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("session_title_input"),
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.label_view_angle),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CameraAngle.entries.forEach { option ->
                        FilterChip(
                            selected = angle == option,
                            onClick = { angle = option },
                            label = { Text(option.displayName) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.label_club),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    GolfClub.entries.forEach { c ->
                        FilterChip(
                            selected = club == c,
                            onClick = { club = c },
                            label = { Text(c.displayName) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            ),
                        )
                    }
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(stringResource(R.string.label_coaching_notes)) },
                placeholder = { Text("e.g., Shallow shaft in transition, keep trail heel down through P6...") },
                minLines = 3,
                maxLines = 5,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("session_notes_input"),
            )

            if (session.bookmarks.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Marked Swing Positions",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    session.bookmarks.sortedBy { it.positionMs }.forEach { bm ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = PineSurfaceElevated,
                            border = BorderStroke(1.dp, PineBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onJumpToBookmark(bm.positionMs)
                                    onDismiss()
                                },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column {
                                    Text(
                                        text = bm.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Color(bm.colorArgb),
                                    )
                                    Text(
                                        text = GeometryMath.formatTimecode(bm.positionMs),
                                        style = TelemetryTextStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(onClick = { onDeleteBookmark(bm.id) }) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Remove bookmark",
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel))
                }
                Spacer(modifier = Modifier.size(8.dp))
                Button(
                    onClick = {
                        onSaveDetails(title.trim().ifBlank { session.title }, club, angle, notes.trim())
                        onDismiss()
                    },
                    modifier = Modifier.testTag("save_session_details_button"),
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
        }
    }
}

private val QUICK_SWING_POSITIONS = listOf(
    "P1 Address" to 0xFF3BE882L,
    "P2 Takeaway" to 0xFF2EE6D6L,
    "P4 Top" to 0xFFF5B841L,
    "P6 Delivery" to 0xFFF472B6L,
    "P7 Impact" to 0xFFFF5A5FL,
    "P8 Release" to 0xFF3BE882L,
    "P10 Finish" to 0xFF2EE6D6L,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddBookmarkDialog(
    positionMs: Long,
    onAddBookmark: (SwingBookmark) -> Unit,
    onDismiss: () -> Unit,
) {
    var customLabel by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Mark Frame ${GeometryMath.formatTimecode(positionMs)}",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Tap a standard P-System swing checkpoint or enter a custom label:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    QUICK_SWING_POSITIONS.forEach { (label, colorArgb) ->
                        Surface(
                            onClick = {
                                onAddBookmark(
                                    SwingBookmark(
                                        label = label,
                                        positionMs = positionMs,
                                        colorArgb = colorArgb,
                                    ),
                                )
                                onDismiss()
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = PineSurfaceElevated,
                            border = BorderStroke(1.dp, Color(colorArgb).copy(alpha = 0.65f)),
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(colorArgb),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = customLabel,
                    onValueChange = { customLabel = it },
                    label = { Text("Custom position label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                enabled = customLabel.isNotBlank(),
                onClick = {
                    onAddBookmark(
                        SwingBookmark(
                            label = customLabel.trim(),
                            positionMs = positionMs,
                            colorArgb = 0xFF3BE882L,
                        ),
                    )
                    onDismiss()
                },
            ) {
                Text("Add Marker")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
