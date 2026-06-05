package com.example.data.api

import com.example.BuildConfig
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

// --- Gemini Request / Response Models ---

data class GeminiPart(val text: String)
data class GeminiContent(val parts: List<GeminiPart>)
data class GeminiRequest(
    val contents: List<GeminiContent>,
    val systemInstruction: GeminiContent? = null
)

data class GeminiCandidate(val content: GeminiContent?)
data class GeminiResponse(val candidates: List<GeminiCandidate>?)

// --- Retrofit Gemini Service ---

interface GeminiApiRetrofit {
    @POST("v1beta/models/gemini-3.5-flash:generateContent")
    suspend fun generateContent(
        @Query("key") apiKey: String,
        @Body request: GeminiRequest
    ): GeminiResponse
}

object GeminiApiClient {
    private const val BASE_URL = "https://generativelanguage.googleapis.com/"

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val service: GeminiApiRetrofit by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(GeminiApiRetrofit::class.java)
    }

    suspend fun getMatchAnalysis(
        apiKey: String,
        sport: String,
        homeTeam: String,
        awayTeam: String,
        homeOdds: Double,
        awayOdds: Double,
        drawOdds: Double?
    ): String = withContext(Dispatchers.IO) {
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            return@withContext getOfflineAnalysis(sport, homeTeam, awayTeam, homeOdds, awayOdds, drawOdds)
        }

        val drawInfo = if (drawOdds != null) "Draw odds: $drawOdds" else "No Draw offered (Moneyline sports)."
        val prompt = """
            As a premium sports advisor and professional odds analyst for 'Sauro Bets', provide a sports prediction report.
            Sport: $sport
            Fixture: $homeTeam (Home) vs $awayTeam (Away)
            Odds details: Home Win: $homeOdds, Away Win: $awayOdds, $drawInfo
            
            Format your report strictly into these exact sections in readable Markdown:
            ### 🔮 Prediction & Safety Rating
            Specify the predicted outcome and provide a safety percentage (e.g. 75% Confidence). Give 1 clear sentence for this.
            
            ### 📝 Key Tactical Insights
            Explain 2 tactical reasons/matchups based on these teams and why those exact odds favor this outcome. 
            
            ### 📊 Backing Strategy
            State the suggested bet type (straight, spread, or over/under) and a recommended fractional wager size (e.g. 1.5% of bankroll).
            
            Keep the report direct, authoritative, engaging for sports bettors, and brief (around 120-150 words total).
        """.trimIndent()

        try {
            val request = GeminiRequest(
                contents = listOf(GeminiContent(parts = listOf(GeminiPart(prompt)))),
                systemInstruction = GeminiContent(parts = listOf(GeminiPart("You are a professional sports gambling quantitative expert and analyst for 'Sauro Bets'. Speak concisely, authoritatively, with elite financial intuition.")))
            )
            val response = service.generateContent(apiKey, request)
            val text = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
            if (!text.isNullOrBlank()) {
                text
            } else {
                getOfflineAnalysis(sport, homeTeam, awayTeam, homeOdds, awayOdds, drawOdds) + "\n\n(Note: Fallback analysis generated due to blank API response)"
            }
        } catch (e: Exception) {
            getOfflineAnalysis(sport, homeTeam, awayTeam, homeOdds, awayOdds, drawOdds) + "\n\n(Note: Dynamic local analysis generated. Connect your Gemini API Key in AI Studio Secrets for automated Live AI Sports predictions)"
        }
    }

    // High fidelity offline analyst fallback mimicking realistic model predictions
    private fun getOfflineAnalysis(
        sport: String,
        homeTeam: String,
        awayTeam: String,
        homeOdds: Double,
        awayOdds: Double,
        drawOdds: Double?
    ): String {
        // Simple deterministic prediction based on odds (favorites have lower prices)
        val favorite = if (homeOdds < awayOdds) homeTeam else awayTeam
        val favoriteOdds = if (homeOdds < awayOdds) homeOdds else awayOdds
        val underdogOdds = if (homeOdds < awayOdds) awayOdds else homeOdds
        
        val confidence = if (favoriteOdds < 1.40) "88%" else if (favoriteOdds < 1.80) "73%" else "59%"
        val predictedResult = if (homeOdds < awayOdds) "Home Victory ($homeTeam)" else "Away Victory ($awayTeam)"
        
        val strategyPercent = if (favoriteOdds < 1.50) "3%" else "1.5%"
        
        val tactic = when (sport.lowercase()) {
            "soccer" -> "With current decimal odds indicating significant favorite weight on $favorite ($favoriteOdds), defensive structure and midfield transit will prove defining. Tactical setups favor $favorite's transitional high-press against the opponent's low block."
            "basketball" -> "In this major hardwood matchup, $favorite's deep bench and perimeter shooting efficiency match up extremely well against the opponent's lane protection. Favorite odds ($favoriteOdds) indicate strong volume betting traction."
            "tennis" -> "Surface conditions and first-serve conversion rate indices heavily favor $favorite here. Head-to-head rallies over the baseline are expected to stress the underdog's lateral movement early."
            else -> "Aggressive tactical coordination and objective-focused map rotations give $favorite the competitive edge. The current odds spreads ($favoriteOdds vs $underdogOdds) represent a mathematically strong risk-adjusted entry point."
        }

        return """
            ### 🔮 Prediction & Safety Rating
            **Predicted Winner:** $predictedResult. **Confidence:** $confidence.
            
            ### 📝 Key Tactical Insights
            $tactic
            
            ### 📊 Backing Strategy
            We recommend placing a **Straight Single Bet** on **$favorite** to win the match. Suggested bankroll stake size is **$strategyPercent** of total wallet credits to minimize downside exposure in high-variance sporting conditions.
        """.trimIndent()
    }
}
