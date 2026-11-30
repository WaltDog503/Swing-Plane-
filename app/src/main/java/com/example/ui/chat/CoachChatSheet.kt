package com.example.ui.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.ai.ChatMessage
import com.example.ai.CoachModelMode
import com.example.ui.theme.FairwayEmerald
import com.example.ui.theme.LaserCyan
import com.example.ui.theme.PineBorder
import com.example.ui.theme.PineObsidian
import com.example.ui.theme.PineSurfaceElevated
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.TourGold

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoachChatBottomSheet(
    messages: List<ChatMessage>,
    streamingText: String?,
    isSending: Boolean,
    errorMessage: String?,
    modelMode: CoachModelMode,
    canAttachCurrentFrame: Boolean,
    isComparisonContext: Boolean,
    onSelectModelMode: (CoachModelMode) -> Unit,
    onSendMessage: (prompt: String, attachCurrentFrames: Boolean) -> Unit,
    onResetChat: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var inputText by remember { mutableStateOf("") }
    var attachFrames by remember(canAttachCurrentFrame) { mutableStateOf(canAttachCurrentFrame) }
    val listState = rememberLazyListState()

    val quickPrompts = remember(isComparisonContext, canAttachCurrentFrame) {
        if (isComparisonContext) {
            listOf(
                "Compare Swing A vs Swing B",
                "Check swing plane differences",
                "Which spine angle is more stable?",
                "Give me a transition drill",
            )
        } else if (canAttachCurrentFrame) {
            listOf(
                "Analyze this annotated frame",
                "How do I shallow the shaft?",
                "How to measure spine angle?",
                "Drill to stop early extension",
            )
        } else {
            listOf(
                "How should I draw a swing plane line?",
                "Key checkpoints for P1 to P7",
                "Fix an over-the-top downswing",
                "Best camera angle for filming swings",
            )
        }
    }

    LaunchedEffect(messages.size, streamingText) {
        val total = messages.size + (if (streamingText != null) 1 else 0)
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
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
                .fillMaxHeight(0.84f)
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
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = FairwayEmerald,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column {
                        Text(
                            text = "Gemini Swing Coach",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = if (isComparisonContext) {
                                "Side-by-side comparison & plane analysis"
                            } else {
                                "Ask mechanics, plane lines, or attach current frame"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row {
                    IconButton(
                        onClick = onResetChat,
                        modifier = Modifier.testTag("chat_reset_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "New conversation",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("chat_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close coach chat",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Model mode selector (Pro Coach vs Fast Tips)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CoachModelMode.entries.forEach { mode ->
                    val selected = mode == modelMode
                    Surface(
                        onClick = { if (!isSending) onSelectModelMode(mode) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else PineSurfaceElevated,
                        border = BorderStroke(1.dp, if (selected) FairwayEmerald else PineBorder),
                        modifier = Modifier.testTag("chat_mode_${mode.name.lowercase()}"),
                    ) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }

            // Messages area
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (messages.isEmpty() && streamingText == null) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = PineSurfaceElevated,
                            border = BorderStroke(1.dp, PineBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "Ready to break down your swing",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = FairwayEmerald,
                                )
                                Text(
                                    text = "Ask about swing plane lines, spine tilt, wrist hinge, or attach your current annotated frame so Gemini can inspect your drawn guides directly.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                items(messages, key = { it.id }) { msg ->
                    ChatBubble(message = msg)
                }

                if (streamingText != null) {
                    item(key = "streaming_bubble") {
                        ChatBubble(
                            message = ChatMessage(
                                id = "streaming",
                                isUser = false,
                                text = streamingText.ifBlank { "Analyzing swing..." },
                            ),
                            isStreaming = true,
                        )
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    item(key = "error_banner") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            border = BorderStroke(1.dp, SignalCrimson.copy(alpha = 0.7f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }
            }

            // Quick prompts row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                quickPrompts.forEach { prompt ->
                    Surface(
                        onClick = {
                            if (!isSending) {
                                onSendMessage(prompt, canAttachCurrentFrame && attachFrames)
                            }
                        },
                        shape = RoundedCornerShape(20.dp),
                        color = PineSurfaceElevated,
                        border = BorderStroke(1.dp, PineBorder),
                    ) {
                        Text(
                            text = prompt,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                }
            }

            // Input bar
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, PineBorder.copy(alpha = 0.6f)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (canAttachCurrentFrame) {
                        Surface(
                            onClick = { attachFrames = !attachFrames },
                            shape = RoundedCornerShape(10.dp),
                            color = if (attachFrames) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                PineSurfaceElevated
                            },
                            border = BorderStroke(
                                1.dp,
                                if (attachFrames) FairwayEmerald else PineBorder,
                            ),
                            modifier = Modifier.testTag("chat_attach_frame_toggle"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = if (attachFrames) {
                                        Icons.Filled.CheckCircle
                                    } else {
                                        Icons.Filled.AddPhotoAlternate
                                    },
                                    contentDescription = null,
                                    tint = if (attachFrames) FairwayEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = if (isComparisonContext) {
                                        if (attachFrames) "Attaching Swing A + B annotated frames" else "Tap to attach Swing A + B frames"
                                    } else {
                                        if (attachFrames) "Attaching current annotated frame" else "Tap to attach current frame"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (attachFrames) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            placeholder = { Text("Ask your golf swing coach...") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("chat_message_input"),
                            shape = RoundedCornerShape(16.dp),
                            maxLines = 3,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(
                                onSend = {
                                    val trimmed = inputText.trim()
                                    if (trimmed.isNotEmpty() && !isSending) {
                                        inputText = ""
                                        onSendMessage(trimmed, canAttachCurrentFrame && attachFrames)
                                    }
                                },
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = FairwayEmerald,
                                unfocusedBorderColor = PineBorder,
                            ),
                        )

                        Surface(
                            onClick = {
                                val trimmed = inputText.trim()
                                if (trimmed.isNotEmpty() && !isSending) {
                                    inputText = ""
                                    onSendMessage(trimmed, canAttachCurrentFrame && attachFrames)
                                }
                            },
                            enabled = inputText.isNotBlank() && !isSending,
                            shape = CircleShape,
                            color = if (inputText.isNotBlank() && !isSending) FairwayEmerald else PineSurfaceElevated,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("chat_send_button"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (isSending) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp,
                                        color = FairwayEmerald,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Send,
                                        contentDescription = "Send message",
                                        tint = if (inputText.isNotBlank()) PineObsidian else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp),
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

@Composable
private fun ChatBubble(
    message: ChatMessage,
    isStreaming: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isUser) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 320.dp),
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (message.isUser) 18.dp else 4.dp,
                bottomEnd = if (message.isUser) 4.dp else 18.dp,
            ),
            color = when {
                message.isError -> MaterialTheme.colorScheme.errorContainer
                message.isUser -> MaterialTheme.colorScheme.primaryContainer
                else -> PineSurfaceElevated
            },
            border = BorderStroke(
                1.dp,
                when {
                    message.isError -> SignalCrimson
                    message.isUser -> FairwayEmerald.copy(alpha = 0.55f)
                    else -> PineBorder
                },
            ),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                if (!message.isUser) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = if (isStreaming) TourGold else LaserCyan,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = if (isStreaming) "COACH · STREAMING" else "SWINGPLANE COACH",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isStreaming) TourGold else LaserCyan,
                        )
                    }
                } else if (message.attachedFramesCount > 0) {
                    Text(
                        text = if (message.attachedFramesCount > 1) {
                            "Attached ${message.attachedFramesCount} annotated frames"
                        } else {
                            "Attached annotated frame"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = FairwayEmerald,
                    )
                }

                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = if (message.isUser) FontWeight.Medium else FontWeight.Normal,
                    ),
                    color = if (message.isUser) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
            }
        }
    }
}
