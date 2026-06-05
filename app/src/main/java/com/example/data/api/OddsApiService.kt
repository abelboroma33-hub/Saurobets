package com.example.data.api

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit
import kotlin.random.Random

// --- API Models ---

data class ApiOutcome(
    val name: String,
    val price: Double
)

data class ApiMarket(
    val key: String,
    val outcomes: List<ApiOutcome>
)

data class ApiBookmaker(
    val key: String,
    val title: String,
    val markets: List<ApiMarket>
)

data class ApiMatchOdds(
    val id: String,
    val sport_key: String,
    val sport_title: String,
    val commence_time: String,
    val home_team: String,
    val away_team: String,
    val bookmakers: List<ApiBookmaker>
)

// --- Retrofit Interface ---

interface OddsApiService {
    @GET("v4/sports/{sport}/odds")
    suspend fun getOdds(
        @Path("sport") sport: String,
        @Query("apiKey") apiKey: String,
        @Query("regions") regions: String = "us,eu",
        @Query("markets") markets: String = "h2h",
        @Query("oddsFormat") oddsFormat: String = "decimal"
    ): List<ApiMatchOdds>
}

// --- Network client and high-fidelity fallback service ---

object OddsApiClient {
    private const val BASE_URL = "https://api.the-odds-api.com/"

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    val service: OddsApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(OddsApiService::class.java)
    }

    // --- High Fidelity Data Generator Fallback ---
    val customSimulatedMatches = java.util.concurrent.CopyOnWriteArrayList<ApiMatchOdds>()

    fun addCustomMatch(
        id: String,
        sportKey: String,
        sportTitle: String,
        homeTeam: String,
        awayTeam: String,
        homeOdds: Double,
        drawOdds: Double,
        awayOdds: Double
    ) {
        val match = createSimMatch(id, sportKey, sportTitle, homeTeam, awayTeam, homeOdds, drawOdds, awayOdds)
        customSimulatedMatches.add(match)
    }

    fun clearCustomMatches() {
        customSimulatedMatches.clear()
    }

    fun getSimulatedMatchesForSport(sportKey: String): List<ApiMatchOdds> {
        val now = System.currentTimeMillis()
        val formattedTime = "2026-06-05T20:00:00Z"
        
        val list = when (sportKey) {
            "soccer" -> listOf(
                createSimMatch("soc1", "soccer", "La Liga", "Real Madrid", "Barcelona", 1.85, 3.40, 3.75),
                createSimMatch("soc2", "soccer", "Premier League", "Manchester City", "Liverpool", 2.10, 3.50, 3.10),
                createSimMatch("soc3", "soccer", "Champions League", "Bayern Munich", "PSG", 1.95, 3.60, 3.30),
                createSimMatch("soc4", "soccer", "Serie A", "Juventus", "AC Milan", 2.25, 3.20, 3.15),
                createSimMatch("soc5", "soccer", "Ligue 1", "Marseille", "Monaco", 2.40, 3.30, 2.70)
            )
            "basketball" -> listOf(
                createSimMatch("bsk1", "basketball", "NBA Finals", "Boston Celtics", "LA Lakers", 1.62, 0.0, 2.30),
                createSimMatch("bsk2", "basketball", "NBA Western Conference", "Golden State Warriors", "Phoenix Suns", 1.90, 0.0, 1.90),
                createSimMatch("bsk3", "basketball", "NBA Eastern Conference", "Milwaukee Bucks", "Miami Heat", 1.50, 0.0, 2.60),
                createSimMatch("bsk4", "basketball", "EuroLeague", "Real Madrid Basketball", "Olympiacos", 1.75, 0.0, 2.10)
            )
            "tennis" -> listOf(
                createSimMatch("ten1", "tennis", "Wimbledon Men's", "Carlos Alcaraz", "Novak Djokovic", 1.72, 0.0, 2.10),
                createSimMatch("ten2", "tennis", "Roland Garros Women's", "Iga Swiatek", "Aryna Sabalenka", 1.55, 0.0, 2.45),
                createSimMatch("ten3", "tennis", "US Open Men's", "Jannik Sinner", "Daniil Medvedev", 1.65, 0.0, 2.25)
            )
            "esports" -> listOf(
                createSimMatch("esp1", "esports", "League of Legends Worlds", "T1", "Gen.G", 2.05, 0.0, 1.70),
                createSimMatch("esp2", "esports", "VCT Champions", "Sentinels", "Fnatic", 1.80, 0.0, 1.95),
                createSimMatch("esp3", "esports", "CS2 Major", "Natus Vincere", "FaZe Clan", 1.88, 0.0, 1.88),
                createSimMatch("esp4", "esports", "Dota 2 TI", "Team Spirit", "Gaimin Gladiators", 2.15, 0.0, 1.65)
            )
            else -> emptyList()
        }
        return list + customSimulatedMatches.filter { it.sport_key == sportKey }
    }

    private fun createSimMatch(
        id: String,
        sportKey: String,
        sportTitle: String,
        homeTeam: String,
        awayTeam: String,
        homeOdds: Double,
        drawOdds: Double,
        awayOdds: Double
    ): ApiMatchOdds {
        val outcomes = mutableListOf(
            ApiOutcome(homeTeam, homeOdds),
            ApiOutcome(awayTeam, awayOdds)
        )
        if (drawOdds > 0.0) {
            outcomes.add(ApiOutcome("Draw", drawOdds))
        }

        return ApiMatchOdds(
            id = id,
            sport_key = sportKey,
            sport_title = sportTitle,
            commence_time = "2026-06-05T20:00:00Z",
            home_team = homeTeam,
            away_team = awayTeam,
            bookmakers = listOf(
                ApiBookmaker(
                    key = "h2h_average",
                    title = "Avg Bookmaker Odds",
                    markets = listOf(
                        ApiMarket(
                            key = "h2h",
                            outcomes = outcomes
                        )
                    )
                )
            )
        )
    }

    // Fluctuates odds mildly (e.g. -0.15 to +0.15) to simulate real-time live trading!
    fun fluctuateOdds(matches: List<ApiMatchOdds>): List<ApiMatchOdds> {
        val random = Random(System.currentTimeMillis())
        return matches.map { match ->
            val updatedBookmakers = match.bookmakers.map { bkm ->
                val updatedMarkets = bkm.markets.map { mkt ->
                    val updatedOutcomes = mkt.outcomes.map { out ->
                        // Only fluctuate standard odds; keep them bounded between 1.10 and 15.0
                        val delta = (random.nextDouble(-0.12, 0.12))
                        val newPrice = Math.round((out.price + delta) * 100.0) / 100.0
                        val finalPrice = if (newPrice < 1.10) 1.10 else if (newPrice > 15.0) 15.0 else newPrice
                        out.copy(price = finalPrice)
                    }
                    mkt.copy(outcomes = updatedOutcomes)
                }
                bkm.copy(markets = updatedMarkets)
            }
            match.copy(bookmakers = updatedBookmakers)
        }
    }
}
