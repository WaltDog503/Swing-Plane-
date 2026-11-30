package com.example.ui.tips

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.GolfCorrectionTip
import com.example.ai.GolfTipsUiState
import com.example.ai.SwingMistakeCategory
import com.example.ui.theme.FairwayEmerald
import com.example.ui.theme.LaserCyan
import com.example.ui.theme.PineBorder
import com.example.ui.theme.PineObsidian
import com.example.ui.theme.PineSurfaceElevated
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.TelemetryTextStyle
import com.example.ui.theme.TourGold

@Composable
fun GolfTipsScreen(
    uiState: GolfTipsUiState,
    onGenerateTips: (SwingMistakeCategory?, String) -> Unit,
    onAskCoachAboutTip: (GolfCorrectionTip) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }

    val activeMistake = when (uiState) {
        GolfTipsUiState.Idle -> null
        is GolfTipsUiState.Loading -> uiState.selectedMistake
        is GolfTipsUiState.Success -> uiState.selectedMistake
        is GolfTipsUiState.Error -> uiState.selectedMistake
    }
    val activeFocus = when (uiState) {
        GolfTipsUiState.Idle -> ""
        is GolfTipsUiState.Loading -> uiState.customFocus
        is GolfTipsUiState.Success -> uiState.customFocus
        is GolfTipsUiState.Error -> uiState.customFocus
    }

    var selectedMistake by remember(activeMistake) { mutableStateOf(activeMistake) }
    var customFocusInput by remember { mutableStateOf(activeFocus) }

    LaunchedEffect(uiState is GolfTipsUiState.Idle) {
        if (uiState is GolfTipsUiState.Idle) {
            onGenerateTips(null, "")
        }
    }

    val isLoading = uiState is GolfTipsUiState.Loading

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PineObsidian)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("golf_tips_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Column {
                    Text(
                        text = stringResource(R.string.title_golf_tips),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Gemini fixes for common amateur swing mistakes",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            IconButton(
                onClick = {
                    if (!isLoading) {
                        onGenerateTips(selectedMistake, customFocusInput)
                    }
                },
                enabled = !isLoading,
                modifier = Modifier.testTag("golf_tips_refresh_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = "Generate fresh swing tips",
                    tint = FairwayEmerald,
                )
            }
        }

        // Common amateur mistake filter chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = selectedMistake == null,
                onClick = {
                    if (!isLoading) {
                        selectedMistake = null
                        onGenerateTips(null, customFocusInput)
                    }
                },
                label = { Text("Top Amateur Fixes") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
                modifier = Modifier.testTag("tips_filter_all"),
            )
            SwingMistakeCategory.entries.forEach { category ->
                FilterChip(
                    selected = selectedMistake == category,
                    onClick = {
                        if (!isLoading) {
                            selectedMistake = category
                            onGenerateTips(category, customFocusInput)
                        }
                    },
                    label = { Text(category.displayName) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                    modifier = Modifier.testTag("tips_filter_${category.name.lowercase()}"),
                )
            }
        }

        // Optional custom miss / club focus input
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = customFocusInput,
                onValueChange = { customFocusInput = it },
                placeholder = { Text("Describe your miss (e.g. driver slice, fat 7-iron)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        if (!isLoading) {
                            onGenerateTips(selectedMistake, customFocusInput)
                        }
                    },
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = FairwayEmerald,
                    unfocusedBorderColor = PineBorder,
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("golf_tips_custom_input"),
            )

            Button(
                onClick = {
                    if (!isLoading) {
                        onGenerateTips(selectedMistake, customFocusInput)
                    }
                },
                enabled = !isLoading,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = FairwayEmerald,
                    contentColor = PineObsidian,
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                modifier = Modifier.testTag("golf_tips_generate_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = "Generate tips",
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        // Main Content
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            when (uiState) {
                GolfTipsUiState.Idle, is GolfTipsUiState.Loading -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        CircularProgressIndicator(
                            color = FairwayEmerald,
                            strokeWidth = 3.dp,
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = selectedMistake?.let { "Building ${it.displayName} corrections..." }
                                ?: "Generating amateur swing corrections...",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Gemini is analyzing causes, feels, drills & video checks",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                is GolfTipsUiState.Error -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            border = BorderStroke(1.dp, SignalCrimson.copy(alpha = 0.7f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ErrorOutline,
                                    contentDescription = null,
                                    tint = SignalCrimson,
                                    modifier = Modifier.size(34.dp),
                                )
                                Text(
                                    text = "Could not load Gemini Golf Tips",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                                Text(
                                    text = uiState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                                Button(
                                    onClick = { onGenerateTips(selectedMistake, customFocusInput) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = FairwayEmerald,
                                        contentColor = PineObsidian,
                                    ),
                                    modifier = Modifier.testTag("golf_tips_retry_button"),
                                ) {
                                    Text("Retry", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                is GolfTipsUiState.Success -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        itemsIndexed(uiState.tips) { index, tip ->
                            GolfTipCard(
                                index = index + 1,
                                tip = tip,
                                onAskCoach = { onAskCoachAboutTip(tip) },
                            )
                        }
                        item { Spacer(modifier = Modifier.height(16.dp)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun GolfTipCard(
    index: Int,
    tip: GolfCorrectionTip,
    onAskCoach: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = PineSurfaceElevated,
        border = BorderStroke(1.dp, PineBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("golf_tip_card_$index"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Badges row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = TourGold.copy(alpha = 0.16f),
                    ) {
                        Text(
                            text = tip.mistakeLabel.uppercase(),
                            style = TelemetryTextStyle,
                            color = TourGold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = LaserCyan.copy(alpha = 0.14f),
                    ) {
                        Text(
                            text = tip.swingPhase,
                            style = TelemetryTextStyle,
                            color = LaserCyan,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }

            // Title & Root Cause
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = tip.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = tip.rootCause,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Correction Cue highlight box
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, FairwayEmerald.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(FairwayEmerald.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lightbulb,
                            contentDescription = null,
                            tint = FairwayEmerald,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "SWING CORRECTION FEEL",
                            style = TelemetryTextStyle,
                            color = FairwayEmerald,
                        )
                        Text(
                            text = tip.correctionCue,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            // Drill Steps
            if (tip.drillSteps.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "RANGE DRILL · ${tip.drillTitle}",
                        style = TelemetryTextStyle,
                        color = TourGold,
                    )
                    tip.drillSteps.forEachIndexed { stepIdx, step ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = FairwayEmerald,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(15.dp),
                            )
                            Text(
                                text = "${stepIdx + 1}. $step",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            // Video Check Box (connects to SwingPlane drawing tools)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = PineObsidian.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, PineBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Straighten,
                        contentDescription = null,
                        tint = LaserCyan,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(16.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "CHECK ON SWINGPLANE VIDEO",
                            style = TelemetryTextStyle,
                            color = LaserCyan,
                        )
                        Text(
                            text = tip.whatToCheckOnVideo,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Follow-up button to Coach chat
            Surface(
                onClick = onAskCoach,
                shape = RoundedCornerShape(12.dp),
                color = PineObsidian,
                border = BorderStroke(1.dp, FairwayEmerald.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("golf_tip_ask_coach_$index"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp, horizontal = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = FairwayEmerald,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Ask Gemini Coach for a follow-up",
                        style = MaterialTheme.typography.labelLarge,
                        color = FairwayEmerald,
                    )
                }
            }
        }
    }
}
