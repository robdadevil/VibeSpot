package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "PhotoAvatarAI"
private const val PRIMARY_ANALYSIS_TIMEOUT_MS = 25_000L
private const val FALLBACK_ANALYSIS_TIMEOUT_MS = 35_000L
private const val IMAGE_GEN_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

enum class PhotoAngle(
    val id: String,
    val label: String,
    val hint: String,
    val isRequired: Boolean
) {
    FRONT("front", "Front", "Face camera straight on", true),
    LEFT("left", "Left Side", "Turn 90° to your left", true),
    RIGHT("right", "Right Side", "Turn 90° to your right", true),
    BACK("back", "Back / 3/4", "Rear hair or 3/4 view", true),
    CLOSEUP("closeup", "Close-Up", "Optional detail shot", false),
    OUTFIT("outfit", "Outfit", "Optional full-body look", false);
}

data class LikenessAnalysis(
    val skinToneHex: String,
    val hairStyle: String,
    val hairColorHex: String,
    val eyeColorHex: String,
    val suggestedOutfitId: String,
    val suggestedAccessoryId: String,
    val likenessSummary: String
) {
    fun toAvatarAppearance(baseAuraId: String = "aura_pulse"): AvatarAppearance = AvatarAppearance(
        skinTone = skinToneHex,
        hairStyle = hairStyle,
        hairColor = hairColorHex,
        eyeColor = eyeColorHex,
        outfitId = suggestedOutfitId,
        accessoryId = suggestedAccessoryId,
        auraId = baseAuraId
    )
}

class PhotoAvatarAiService {

    private val likenessSchema = Schema.obj(
        properties = mapOf(
            "skinToneHex" to Schema.string(description = "Hex color (#RRGGBB) matching the person's skin tone"),
            "hairStyle" to Schema.enumeration(
                values = listOf("waves", "spiky", "bob", "bun", "fade", "twintails"),
                description = "Closest matching hair silhouette across front, side, and back photos"
            ),
            "hairColorHex" to Schema.string(description = "Hex color (#RRGGBB) matching natural or dyed hair color"),
            "eyeColorHex" to Schema.string(description = "Hex color (#RRGGBB) matching the person's eye color"),
            "suggestedOutfitId" to Schema.enumeration(
                values = listOf(
                    "outfit_hoodie_cyan",
                    "outfit_tee_coral",
                    "outfit_varsity",
                    "outfit_cyber_vest",
                    "outfit_sakura_coat",
                    "outfit_gold_blazer"
                ),
                description = "Starter or wardrobe outfit closest to the person's vibe in the photos"
            ),
            "suggestedAccessoryId" to Schema.enumeration(
                values = listOf("acc_none", "acc_beanie", "acc_shades", "acc_headphones"),
                description = "Closest accessory visible or acc_none if none"
            ),
            "likenessSummary" to Schema.string(
                description = "Concise 2-sentence visual description covering face shape, brow/eye/nose/lip proportions, hair texture and length from all angles, and distinctive traits"
            )
        )
    )

    private fun analysisConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = likenessSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryAnalysisModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = analysisConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackAnalysisModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = analysisConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val avatarImageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runAnalysisWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_ANALYSIS_TIMEOUT_MS) { block(primaryAnalysisModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary likeness model timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary likeness model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_ANALYSIS_TIMEOUT_MS) { block(fallbackAnalysisModel) }
    }

    suspend fun analyzeMultiAnglePhotos(
        anglePhotos: Map<PhotoAngle, Bitmap>
    ): LikenessAnalysis {
        require(anglePhotos.size >= 4) { "At least 4 photos from different angles are required." }

        val prompt = content {
            text(
                "You are a 3D character artist analyzing multiple reference angles of the SAME person " +
                    "to build a faithful avatar for a social hangout game. Examine all supplied angles carefully " +
                    "(front, sides, back/3-4 view) to accurately match skin tone, hair texture, hairline, length, " +
                    "eye color, facial geometry, and clothing style. Return valid JSON matching the schema."
            )
            anglePhotos.forEach { (angle, bitmap) ->
                text("Reference angle: ${angle.label} (${angle.hint})")
                image(bitmap)
            }
            text("Extract the person's exact visual likeness traits and write a detailed likenessSummary.")
        }

        val jsonString = runAnalysisWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                chunk.text?.let { buffer.append(it) }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Likeness analysis returned an empty response.")
        }

        val json = JSONObject(jsonString)
        return LikenessAnalysis(
            skinToneHex = normalizeHex(json.optString("skinToneHex", "#F1C27D"), "#F1C27D"),
            hairStyle = json.optString("hairStyle", "waves").takeIf {
                it in setOf("waves", "spiky", "bob", "bun", "fade", "twintails")
            } ?: "waves",
            hairColorHex = normalizeHex(json.optString("hairColorHex", "#1E1D2F"), "#1E1D2F"),
            eyeColorHex = normalizeHex(json.optString("eyeColorHex", "#1D2448"), "#1D2448"),
            suggestedOutfitId = json.optString("suggestedOutfitId", "outfit_hoodie_cyan").takeIf {
                WardrobeCatalog.findItem(it)?.slot == WardrobeSlot.OUTFIT
            } ?: "outfit_hoodie_cyan",
            suggestedAccessoryId = json.optString("suggestedAccessoryId", "acc_none").takeIf {
                WardrobeCatalog.findItem(it)?.slot == WardrobeSlot.ACCESSORY
            } ?: "acc_none",
            likenessSummary = json.optString("likenessSummary", "").trim()
        )
    }

    suspend fun generateLifelikeAvatarPortrait(
        anglePhotos: Map<PhotoAngle, Bitmap>,
        analysis: LikenessAnalysis,
        stylePrompt: String
    ): Bitmap {
        require(anglePhotos.size >= 4) { "At least 4 photos from different angles are required." }

        val prompt = content {
            text(
                "Create a single lifelike high-detail 3D character avatar portrait (three-quarter upper body to head, " +
                    "centered, facing forward with a friendly confident expression) that faithfully looks like the " +
                    "exact person shown across these ${anglePhotos.size} multi-angle reference photos. " +
                    "Match their exact facial structure, jawline, eyes, eyebrows, nose, lips, skin tone, hairline, " +
                    "and hairstyle silhouette seen from front, sides, and back. " +
                    "Visual likeness notes: ${analysis.likenessSummary}. " +
                    "Style direction: $stylePrompt. " +
                    "Lighting & background: sleek dark midnight-indigo studio backdrop (#0C0F21) with soft cyan (#22E4D6) " +
                    "and warm coral (#FF5C8A) rim lighting, crisp subsurface skin shading, no text, no watermarks, no frames, " +
                    "no split-screen collage — render one single cohesive lifelike 3D avatar character."
            )
            anglePhotos.forEach { (angle, bitmap) ->
                text("Angle reference — ${angle.label}:")
                image(bitmap)
            }
        }

        val response = withTimeout(IMAGE_GEN_TIMEOUT_MS) {
            avatarImageModel.generateContent(prompt)
        }
        val imagePart = response.candidates.firstOrNull()
            ?.content?.parts?.filterIsInstance<ImagePart>()
            ?.firstOrNull()

        return imagePart?.image
            ?: throw IllegalStateException("The avatar generator did not return an image. Please try again.")
    }

    private fun normalizeHex(raw: String, fallback: String): String {
        val cleaned = raw.trim().uppercase()
        val match = Regex("#[0-9A-F]{6}").find(cleaned)
        return match?.value ?: fallback
    }
}
