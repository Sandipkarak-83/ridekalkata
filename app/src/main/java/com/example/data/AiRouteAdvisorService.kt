package com.example.data

import android.util.Log
import com.example.model.AiRouteRecommendation
import com.example.model.KolkataData
import com.example.model.VehicleType
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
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

private const val TAG = "AiRouteAdvisor"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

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

class AiRouteAdvisorService {

    private val availableLandmarks = KolkataData.spots.joinToString(", ") { it.name }

    private val routeAdvisorSchema = Schema.obj(
        properties = mapOf(
            "summary" to Schema.string(description = "Concise, helpful Kolkata ride advice explaining the best choice and why."),
            "recommendedVehicle" to Schema.enumeration(
                values = listOf("BIKE", "E_RICKSHAW", "AUTO", "CNG", "PRIME", "PARCEL"),
                description = "Single best ride option matching the user's need."
            ),
            "suggestedPickup" to Schema.string(description = "Closest pickup landmark from: $availableLandmarks"),
            "suggestedDrop" to Schema.string(description = "Closest destination landmark from: $availableLandmarks"),
            "bestRouteShortcut" to Schema.string(description = "Real Kolkata bridge/flyover/shortcut route e.g. Vidyasagar Setu -> AJC Bose Flyover -> EM Bypass."),
            "estimatedMinutes" to Schema.integer(description = "Realistic travel time in minutes in Kolkata traffic."),
            "estimatedFareInr" to Schema.integer(description = "Realistic estimated fare in INR."),
            "comparisonTip" to Schema.string(description = "Quick comparison vs other options like Bike vs Auto vs CNG vs Prime or Kolkata Metro link.")
        )
    )

    private val systemPrompt = content {
        text(
            """
            You are KolkataRide AI, an expert Kolkata local mobility and shortcut advisor.
            You know Kolkata geography intimately: Howrah Bridge (Rabindra Setu), Vidyasagar Setu (2nd Hooghly Bridge),
            Maa Flyover, AJC Bose Road Flyover, EM Bypass, Park Circus Connector, VIP Road, Ultadanga Flyover,
            CR Avenue, Red Road, Strand Road, Shyambazar 5-point crossing, Gariahat, Jadavpur 8B, Salt Lake Sector V,
            New Town Eco Park, Ballygunge Phari, Sealdah, Kalighat, Dakshineswar, and NSCBI Airport.
            Only choose suggestedPickup and suggestedDrop from these exact landmark names: $availableLandmarks.
            Recommend the best option among BIKE, E_RICKSHAW, AUTO, CNG, PRIME, PARCEL based on speed, rain/heat comfort,
            budget, luggage, or urgent delivery needs. Always include a concrete easy shortcut and realistic INR fare & minutes.
            """.trimIndent()
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = routeAdvisorSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun askRouteAdvice(
        question: String,
        currentPickup: String,
        currentDrop: String
    ): AiRouteRecommendation {
        val prompt = buildString {
            appendLine("Rider's currently selected pickup: $currentPickup")
            appendLine("Rider's currently selected drop: $currentDrop")
            appendLine("Rider question: $question")
        }

        val jsonText = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("AI advisor returned an empty response. Please try again.")
        }

        val json = JSONObject(jsonText)
        val rawPickup = json.optString("suggestedPickup", currentPickup)
        val rawDrop = json.optString("suggestedDrop", currentDrop)
        val safePickup = KolkataData.spotByName(rawPickup).name
        val safeDrop = KolkataData.spotByName(rawDrop).name

        return AiRouteRecommendation(
            summary = json.optString("summary", "Here is the best Kolkata ride option for your trip."),
            recommendedVehicle = VehicleType.fromRaw(json.optString("recommendedVehicle", "CNG")),
            suggestedPickup = safePickup,
            suggestedDrop = safeDrop,
            bestRouteShortcut = json.optString("bestRouteShortcut", "AJC Bose Flyover -> EM Bypass"),
            estimatedMinutes = json.optInt("estimatedMinutes", 22).coerceIn(5, 180),
            estimatedFareInr = json.optInt("estimatedFareInr", 120).coerceIn(20, 10000),
            comparisonTip = json.optString("comparisonTip", "")
        )
    }
}
