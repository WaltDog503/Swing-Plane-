package com.example.ai

import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

enum class SwingMistakeCategory(
    val displayName: String,
    val promptFocus: String,
) {
    SLICE(
        displayName = "Slice",
        promptFocus = "slicing the golf ball to the right (for right-handed golfers) caused by an open clubface and out-to-in path",
    ),
    OVER_THE_TOP(
        displayName = "Over-the-Top",
        promptFocus = "steep over-the-top downswing transition above the original shaft plane",
    ),
    EARLY_EXTENSION(
        displayName = "Early Extension",
        promptFocus = "early extension where the hips thrust toward the golf ball and spine angle stands up before impact",
    ),
    CHUNKS_THINS(
        displayName = "Chunks & Thins",
        promptFocus = "inconsistent low-point control resulting in fat chunks behind the ball or thin topped shots",
    ),
    HIP_SWAY(
        displayName = "Hip Sway",
        promptFocus = "excessive lateral hip and head sway off the ball in the backswing instead of centered rotation",
    ),
    CASTING(
        displayName = "Casting",
        promptFocus = "early wrist release (casting) from the top of the backswing losing lag and shaft lean at impact",
    ),
    HOOK(
        displayName = "Hook / Pull",
        promptFocus = "snap hooks and hard pulls caused by an overly closed face or stalled body rotation",
    ),
}

data class GolfCorrectionTip(
    val title: String,
    val mistakeLabel: String,
    val swingPhase: String,
    val rootCause: String,
    val correctionCue: String,
    val drillTitle: String,
    val drillSteps: List<String>,
    val whatToCheckOnVideo: String,
)

sealed interface GolfTipsUiState {
    data object Idle : GolfTipsUiState
    data class Loading(
        val selectedMistake: SwingMistakeCategory?,
        val customFocus: String,
    ) : GolfTipsUiState

    data class Success(
        val tips: List<GolfCorrectionTip>,
        val selectedMistake: SwingMistakeCategory?,
        val customFocus: String,
    ) : GolfTipsUiState

    data class Error(
        val message: String,
        val selectedMistake: SwingMistakeCategory?,
        val customFocus: String,
    ) : GolfTipsUiState
}

class GolfTipsRepository {

    private val tipsSchema = Schema.obj(
        properties = mapOf(
            "tips" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Short, punchy title of the swing correction"),
                        "mistakeLabel" to Schema.string(description = "Name of the amateur swing mistake being fixed"),
                        "swingPhase" to Schema.string(description = "Primary swing checkpoint such as P1 Address, P4 Top, P5 Transition, or P7 Impact"),
                        "rootCause" to Schema.string(description = "Clear 1-2 sentence biomechanical cause of the mistake"),
                        "correctionCue" to Schema.string(description = "Simple, memorable swing feel or cue to fix the mistake"),
                        "drillTitle" to Schema.string(description = "Name of a practical driving range or mirror drill"),
                        "drillSteps" to Schema.array(
                            items = Schema.string(),
                            description = "2 to 3 short, actionable steps to perform the drill",
                        ),
                        "whatToCheckOnVideo" to Schema.string(description = "Specific line, angle, or box overlay to draw on swing video to verify progress"),
                    ),
                ),
                description = "List of 4 practical golf swing correction tips",
            ),
        ),
    )

    private val model by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = tipsSchema
            },
            systemInstruction = content {
                text(
                    "You are a PGA-certified golf biomechanics instructor inside the SwingPlane " +
                        "video analysis app. Generate practical, accurate, encouraging swing corrections " +
                        "tailored to amateur golfers. Always include what geometric reference line, " +
                        "spine angle, or head/hip stability box to check on slow-motion video.",
                )
            },
        )
    }

    suspend fun fetchCorrectionTips(
        mistake: SwingMistakeCategory?,
        customFocus: String = "",
    ): List<GolfCorrectionTip> = withTimeout(60_000L) {
        val cleanCustom = customFocus.trim()
        val prompt = buildString {
            append("Generate 4 high-impact golf swing correction tips for amateur golfers. ")
            if (mistake != null) {
                append("Focus specifically on fixing: ${mistake.promptFocus}. ")
            } else {
                append("Cover the 4 most common amateur mistakes: slicing, over-the-top downswing, early extension, and poor low-point contact. ")
            }
            if (cleanCustom.isNotEmpty()) {
                append("Also tailor the advice to this golfer's specific note: \"$cleanCustom\". ")
            }
            append("Keep each explanation concise, actionable, and easy to apply on the driving range.")
        }

        val response = model.generateContent(prompt)
        val rawJson = response.text
            ?: throw IllegalStateException("Gemini returned an empty response. Please retry.")

        parseTipsJson(rawJson)
    }

    private fun parseTipsJson(rawJson: String): List<GolfCorrectionTip> {
        val root = JSONObject(rawJson)
        val tipsArray = root.getJSONArray("tips")
        val results = mutableListOf<GolfCorrectionTip>()
        for (i in 0 until tipsArray.length()) {
            val obj = tipsArray.getJSONObject(i)
            val stepsArray = obj.optJSONArray("drillSteps")
            val steps = mutableListOf<String>()
            if (stepsArray != null) {
                for (j in 0 until stepsArray.length()) {
                    val step = stepsArray.optString(j).trim()
                    if (step.isNotEmpty()) steps.add(step)
                }
            }
            results.add(
                GolfCorrectionTip(
                    title = obj.getString("title").trim(),
                    mistakeLabel = obj.getString("mistakeLabel").trim(),
                    swingPhase = obj.getString("swingPhase").trim(),
                    rootCause = obj.getString("rootCause").trim(),
                    correctionCue = obj.getString("correctionCue").trim(),
                    drillTitle = obj.getString("drillTitle").trim(),
                    drillSteps = steps,
                    whatToCheckOnVideo = obj.getString("whatToCheckOnVideo").trim(),
                ),
            )
        }
        if (results.isEmpty()) {
            throw IllegalStateException("No swing tips were returned. Please try again.")
        }
        return results
    }
}
