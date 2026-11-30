package com.example.ui.imagegen

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.FairwayEmerald
import com.example.ui.theme.LaserCyan
import com.example.ui.theme.PineBorder
import com.example.ui.theme.PineObsidian
import com.example.ui.theme.PineSurfaceElevated
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.TelemetryTextStyle
import com.example.ui.theme.TourGold

data class ImageStudioUiState(
    val isOpen: Boolean = false,
    val sourceBitmap: Bitmap? = null,
    val sourceLabel: String? = null,
    val resultBitmap: Bitmap? = null,
    val isGenerating: Boolean = false,
    val errorMessage: String? = null,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImageStudioBottomSheet(
    state: ImageStudioUiState,
    canCaptureCurrentFrame: Boolean,
    onPickPhoto: () -> Unit,
    onCaptureCurrentFrame: () -> Unit,
    onClearSourcePhoto: () -> Unit,
    onGenerateOrEdit: (String) -> Unit,
    onShareResult: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var prompt by remember { mutableStateOf("") }

    val quickPrompts = remember(state.sourceBitmap != null) {
        if (state.sourceBitmap != null) {
            listOf(
                "Enhance lighting, sharpen golfer silhouette, and keep the swing plane lines crisp",
                "Transform into a clean high-contrast golf biomechanics coaching poster",
                "Highlight ideal shallowing club shaft path in glowing emerald",
            )
        } else {
            listOf(
                "Clean technical biomechanics diagram of a down-the-line golf swing plane with glowing green shaft line",
                "Pro golfer at P6 impact delivery on an emerald night driving range, studio lighting",
                "Minimalist golf drill illustration showing hip rotation and spine tilt stability",
            )
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .navigationBarsPadding()
                .imePadding(),
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.secondaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoFixHigh,
                            contentDescription = null,
                            tint = TourGold,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.title_image_studio),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Generate drill visuals or edit swing photos (Nano Banana 2.1)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("image_studio_close_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close Image Studio",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Source image bar (for editing mode)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = PineSurfaceElevated,
                    border = BorderStroke(1.dp, PineBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (state.sourceBitmap != null) {
                                    "EDIT MODE · ${state.sourceLabel ?: "Attached Photo"}"
                                } else {
                                    "CREATE MODE · OPTIONAL SOURCE IMAGE"
                                },
                                style = TelemetryTextStyle,
                                color = if (state.sourceBitmap != null) TourGold else LaserCyan,
                            )
                            if (state.sourceBitmap != null) {
                                Surface(
                                    onClick = onClearSourcePhoto,
                                    shape = RoundedCornerShape(8.dp),
                                    color = PineObsidian,
                                ) {
                                    Text(
                                        text = "Remove",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SignalCrimson,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }

                        if (state.sourceBitmap != null) {
                            Image(
                                bitmap = state.sourceBitmap.asImageBitmap(),
                                contentDescription = "Source image to edit",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = onPickPhoto,
                                enabled = !state.isGenerating,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, PineBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("image_studio_pick_photo_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AddPhotoAlternate,
                                    contentDescription = null,
                                    tint = FairwayEmerald,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Pick Photo", maxLines = 1)
                            }
                            if (canCaptureCurrentFrame) {
                                OutlinedButton(
                                    onClick = onCaptureCurrentFrame,
                                    enabled = !state.isGenerating,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, TourGold.copy(alpha = 0.6f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("image_studio_use_frame_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PhotoCamera,
                                        contentDescription = null,
                                        tint = TourGold,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Use Frame", maxLines = 1)
                                }
                            }
                        }
                    }
                }

                // Output preview / loading / error
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = PineObsidian,
                    border = BorderStroke(1.dp, PineBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.15f),
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        when {
                            state.isGenerating -> {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(24.dp),
                                ) {
                                    CircularProgressIndicator(
                                        color = FairwayEmerald,
                                        strokeWidth = 3.dp,
                                    )
                                    Text(
                                        text = if (state.sourceBitmap != null) {
                                            "Editing swing image..."
                                        } else {
                                            "Generating golf visual..."
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "AI image generation can take 30–60 seconds.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            state.resultBitmap != null -> {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    Image(
                                        bitmap = state.resultBitmap.asImageBitmap(),
                                        contentDescription = "Generated golf visual",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    Surface(
                                        onClick = onShareResult,
                                        shape = RoundedCornerShape(12.dp),
                                        color = PineObsidian.copy(alpha = 0.85f),
                                        border = BorderStroke(1.dp, FairwayEmerald.copy(alpha = 0.7f)),
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(12.dp)
                                            .testTag("image_studio_share_button"),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Share,
                                                contentDescription = "Share generated image",
                                                tint = FairwayEmerald,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Text(
                                                text = "Share PNG",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = FairwayEmerald,
                                            )
                                        }
                                    }
                                }
                            }

                            else -> {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(24.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AutoFixHigh,
                                        contentDescription = null,
                                        tint = PineBorder,
                                        modifier = Modifier.size(44.dp),
                                    )
                                    Text(
                                        text = "Describe a swing visual or edit instruction below",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                if (!state.errorMessage.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        border = BorderStroke(1.dp, SignalCrimson.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = state.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                // Quick prompt suggestions
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    quickPrompts.forEach { suggestion ->
                        Surface(
                            onClick = { prompt = suggestion },
                            shape = RoundedCornerShape(18.dp),
                            color = PineSurfaceElevated,
                            border = BorderStroke(1.dp, PineBorder),
                        ) {
                            Text(
                                text = suggestion,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = {
                        Text(
                            if (state.sourceBitmap != null) "Edit instruction" else "Image prompt",
                        )
                    },
                    placeholder = {
                        Text("e.g. Clean golf swing plane coaching diagram...")
                    },
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = FairwayEmerald,
                        unfocusedBorderColor = PineBorder,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("image_studio_prompt_input"),
                )

                Button(
                    onClick = {
                        val trimmed = prompt.trim()
                        if (trimmed.isNotEmpty() && !state.isGenerating) {
                            onGenerateOrEdit(trimmed)
                        }
                    },
                    enabled = prompt.isNotBlank() && !state.isGenerating,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FairwayEmerald,
                        contentColor = PineObsidian,
                    ),
                    contentPadding = PaddingValues(vertical = 14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("image_studio_generate_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoFixHigh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (state.sourceBitmap != null) "Edit Swing Image" else "Generate Visual",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }
        }
    }
}
