package com.example.ai

import android.graphics.Bitmap
import com.google.firebase.Firebase
import com.google.firebase.ai.Chat
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

enum class CoachModelMode(val label: String, val modelId: String) {
    PRO_COACH("Pro Coach", "gemini-3.8-flash"),
    FAST_TIPS("Fast Tips", "gemini-3.5-flash-lite"),
}

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val attachedFramesCount: Int = 0,
    val isError: Boolean = false,
)

class SwingCoachRepository {

    private val systemPrompt = content {
        text(
            "You are SwingPlane Coach, an expert PGA-certified golf biomechanics and swing " +
                "video analyst inside the SwingPlane Android app. You help golfers interpret " +
                "swing plane lines, spine tilt angles, head stability boxes, hip sway walls, " +
                "and P1-P10 positions. When annotated swing frames are attached, observe the " +
                "golfer's posture, shaft plane, and drawn reference lines specifically. Keep " +
                "responses clear, encouraging, structured, and actionable with 1-2 specific drills.",
        )
    }

    private val proModel by lazy {
        Firebase.ai.generativeModel(
            modelName = CoachModelMode.PRO_COACH.modelId,
            systemInstruction = systemPrompt,
        )
    }

    private val fastModel by lazy {
        Firebase.ai.generativeModel(
            modelName = CoachModelMode.FAST_TIPS.modelId,
            systemInstruction = systemPrompt,
        )
    }

    private var activeMode: CoachModelMode = CoachModelMode.PRO_COACH
    private var chatSession: Chat? = null

    fun setMode(mode: CoachModelMode) {
        if (activeMode != mode) {
            activeMode = mode
            chatSession = null
        }
    }

    private fun getOrCreateChat(): Chat {
        val model = when (activeMode) {
            CoachModelMode.PRO_COACH -> proModel
            CoachModelMode.FAST_TIPS -> fastModel
        }
        return chatSession ?: model.startChat().also { chatSession = it }
    }

    fun resetConversation() {
        chatSession = null
    }

    fun sendMessageStream(
        promptText: String,
        attachedFrames: List<Bitmap> = emptyList(),
        contextSummary: String? = null,
    ): Flow<String> {
        val chat = getOrCreateChat()
        val messageContent: Content = content("user") {
            attachedFrames.forEach { bitmap ->
                image(bitmap)
            }
            val fullPrompt = buildString {
                if (!contextSummary.isNullOrBlank()) {
                    append("[Swing Context: ")
                    append(contextSummary)
                    append("]\n")
                }
                append(promptText)
            }
            text(fullPrompt)
        }
        return chat.sendMessageStream(messageContent).map { chunk ->
            chunk.text.orEmpty()
        }
    }
}
