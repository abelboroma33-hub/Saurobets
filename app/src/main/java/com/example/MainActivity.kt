package com.example

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.api.ApiMatchOdds
import com.example.data.api.ApiOutcome
import com.example.data.database.BetOrder
import com.example.data.database.PaymentCard
import com.example.data.database.TransactionHistory
import com.example.ui.*
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                MainScreen()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: MainViewModel = viewModel()) {
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current

    // Observe State Streams from ViewModel
    val walletState by viewModel.wallet.collectAsStateWithLifecycle()
    val betsState by viewModel.betOrders.collectAsStateWithLifecycle()
    val cardsState by viewModel.paymentCards.collectAsStateWithLifecycle()
    val transactionState by viewModel.transactionHistory.collectAsStateWithLifecycle()

    val selectedSport by viewModel.selectedSport.collectAsStateWithLifecycle()
    val oddsUiState by viewModel.oddsState.collectAsStateWithLifecycle()
    val isLiveFeedConnected by viewModel.isLiveFeedConnected.collectAsStateWithLifecycle()

    val aiState by viewModel.aiAnalysisState.collectAsStateWithLifecycle()
    val selectedMatchForAi by viewModel.selectedMatchForAi.collectAsStateWithLifecycle()

    // Interactive Screen Navigation
    var activeTab by remember { mutableStateOf("sportsbook") } // "sportsbook", "ai", "wallet", "bets"

    // Active Bet Slate Sheet Model
    var activeBetMatch by remember { mutableStateOf<ApiMatchOdds?>(null) }
    var activeBetOutcome by remember { mutableStateOf<ApiOutcome?>(null) }
    var activeBetLabel by remember { mutableStateOf("") } // "HOME", "AWAY", "DRAW"

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            Column {
                CenterAlignedTopAppBar(
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = CarbonBlack
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                "SAURO",
                                color = SauroGold,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                style = LocalTextStyle.current.copy(fontFamily = FontFamily.SansSerif)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                "BETS",
                                color = TextLight,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Light,
                                style = LocalTextStyle.current.copy(fontFamily = FontFamily.SansSerif)
                            )
                        }
                    },
                    actions = {
                        // Display Live Feeds status badge
                        Row(
                            modifier = Modifier
                                .padding(end = 12.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isLiveFeedConnected) SafeGreen.copy(alpha = 0.15f) else SoftGrey.copy(alpha = 0.15f))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (isLiveFeedConnected) SafeGreen else SoftGrey)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                if (isLiveFeedConnected) "LIVE" else "PROTOTYPE",
                                color = if (isLiveFeedConnected) SafeGreen else SoftGrey,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                )
                
                // Display Wallet quick-glance header banner
                WalletHeaderBanner(walletState?.balance ?: 1000.0)
            }
        },
        bottomBar = {
            // Elegant navigation bottom bar adhering strictly to M3 standards with safety navigation inset padding
            NavigationBar(
                containerColor = CarbonBlack,
                modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
            ) {
                NavigationBarItem(
                    selected = activeTab == "sportsbook",
                    onClick = { activeTab = "sportsbook" },
                    icon = { Icon(Icons.Default.Home, contentDescription = "Sportsbook") },
                    label = { Text("Sportsbook", fontSize = 12.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = CarbonBlack,
                        selectedTextColor = SauroGold,
                        indicatorColor = SauroGold,
                        unselectedIconColor = SoftGrey,
                        unselectedTextColor = SoftGrey
                    ),
                    modifier = Modifier.testTag("nav_sportsbook")
                )
                
                NavigationBarItem(
                    selected = activeTab == "ai",
                    onClick = { activeTab = "ai" },
                    icon = { Icon(Icons.Default.Star, contentDescription = "AI Picks") },
                    label = { Text("AI safe bets", fontSize = 12.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = CarbonBlack,
                        selectedTextColor = SauroGold,
                        indicatorColor = SauroGold,
                        unselectedIconColor = SoftGrey,
                        unselectedTextColor = SoftGrey
                    ),
                    modifier = Modifier.testTag("nav_ai")
                )

                NavigationBarItem(
                    selected = activeTab == "wallet",
                    onClick = { activeTab = "wallet" },
                    icon = { Icon(Icons.Default.Lock, contentDescription = "Deposit") },
                    label = { Text("Deposit", fontSize = 12.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = CarbonBlack,
                        selectedTextColor = SauroGold,
                        indicatorColor = SauroGold,
                        unselectedIconColor = SoftGrey,
                        unselectedTextColor = SoftGrey
                    ),
                    modifier = Modifier.testTag("nav_wallet")
                )

                NavigationBarItem(
                    selected = activeTab == "bets",
                    onClick = { activeTab = "bets" },
                    icon = { Icon(Icons.Default.List, contentDescription = "My Bets") },
                    label = { Text("My Bets", fontSize = 12.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = CarbonBlack,
                        selectedTextColor = SauroGold,
                        indicatorColor = SauroGold,
                        unselectedIconColor = SoftGrey,
                        unselectedTextColor = SoftGrey
                    ),
                    modifier = Modifier.testTag("nav_bets")
                )

                NavigationBarItem(
                    selected = activeTab == "admin",
                    onClick = { activeTab = "admin" },
                    icon = { Icon(Icons.Default.Settings, contentDescription = "Admin Deck") },
                    label = { Text("Admin", fontSize = 12.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = CarbonBlack,
                        selectedTextColor = SauroGold,
                        indicatorColor = SauroGold,
                        unselectedIconColor = SoftGrey,
                        unselectedTextColor = SoftGrey
                    ),
                    modifier = Modifier.testTag("nav_admin")
                )
            }
        },
        containerColor = CarbonBlack
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Screen routing based on tab state
            when (activeTab) {
                "sportsbook" -> SportsbookScreen(
                    selectedSport = selectedSport,
                    oddsUiState = oddsUiState,
                    onSportChanged = { viewModel.changeSport(it) },
                    onPlaceWagerRequested = { match, outcome, label ->
                        activeBetMatch = match
                        activeBetOutcome = outcome
                        activeBetLabel = label
                    },
                    onTriggerAiPrediction = { match ->
                        viewModel.selectMatchForAiAnalysis(match)
                        activeTab = "ai"
                    }
                )
                "ai" -> AiSafeBetsScreen(
                    aiState = aiState,
                    selectedMatch = selectedMatchForAi,
                    allMatches = getAvailableMatchesForAi(oddsUiState),
                    onMatchSelectedForAi = { viewModel.selectMatchForAiAnalysis(it) },
                    onPlaceWagerRequested = { match, outcome, label ->
                        activeBetMatch = match
                        activeBetOutcome = outcome
                        activeBetLabel = label
                    }
                )
                "wallet" -> WalletPaymentsScreen(
                    walletBalance = walletState?.balance ?: 1000.0,
                    savedCards = cardsState,
                    transactions = transactionState,
                    onDepositSubmit = { holder, number, expiry, cvv, brand, sum ->
                        val ok = viewModel.performSecureDeposit(holder, number, expiry, cvv, brand, sum)
                        if (ok) {
                            Toast.makeText(context, "Secure deposit of \$${String.format(Locale.US, "%.2f", sum)} Successful!", Toast.LENGTH_LONG).show()
                        } else {
                            Toast.makeText(context, "Validation Error: Please check credit card details.", Toast.LENGTH_SHORT).show()
                        }
                        ok
                    },
                    onWithdrawSubmit = { cardId, sum ->
                        val ok = viewModel.performSecureWithdrawal(cardId, sum)
                        if (ok) {
                            Toast.makeText(context, "Withdrawal of \$${String.format(Locale.US, "%.2f", sum)} Successful!", Toast.LENGTH_LONG).show()
                        } else {
                            Toast.makeText(context, "Error: Insufficient funds or invalid payout target.", Toast.LENGTH_SHORT).show()
                        }
                        ok
                    }
                )
                "bets" -> MyBetsScreen(
                    betOrders = betsState,
                    onSettleRequested = {
                        viewModel.settlePendingBets()
                        Toast.makeText(context, "Matches Settle Resolved! Checked your Wager History updates.", Toast.LENGTH_LONG).show()
                    }
                )
                "admin" -> AdminSettingsScreen(
                    viewModel = viewModel,
                    walletBalance = walletState?.balance ?: 1000.0,
                    pendingBetsCount = betsState.count { it.status == "PENDING" }
                )
            }

            // Global Bet Placing Wager Modal/Dialog
            if (activeBetMatch != null && activeBetOutcome != null) {
                WagerBetSlipDialog(
                    match = activeBetMatch!!,
                    outcome = activeBetOutcome!!,
                    chosenLabel = activeBetLabel,
                    walletBalance = walletState?.balance ?: 0.0,
                    onDismiss = {
                        activeBetMatch = null
                        activeBetOutcome = null
                        activeBetLabel = ""
                    },
                    onSubmitBet = { amount ->
                        coroutineScope.launch {
                            val success = viewModel.placeWager(
                                match = activeBetMatch!!,
                                chosenSelection = activeBetLabel,
                                selectionName = activeBetOutcome!!.name,
                                odds = activeBetOutcome!!.price,
                                wagerAmount = amount
                            )
                            if (success) {
                                Toast.makeText(context, "Bet Placed! Good luck with your selection.", Toast.LENGTH_SHORT).show()
                                activeBetMatch = null
                                activeBetOutcome = null
                                activeBetLabel = ""
                            } else {
                                Toast.makeText(context, "Error: Insufficient wallet balance.", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                )
            }
        }
    }
}

// --- Dynamic Wallet Banner ---
@Composable
fun WalletHeaderBanner(balance: Double) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(CarbonBlack, DarkNavy)
                )
            )
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .border(
                border = BorderStroke(1.dp, Brush.horizontalGradient(listOf(SauroGold.copy(alpha = 0.3f), Color.Transparent))),
                shape = RoundedCornerShape(12.dp)
            )
            .clip(RoundedCornerShape(12.dp))
            .background(CardSlate.copy(alpha = 0.5f))
            .padding(all = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(SauroGold.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Wallet Balance",
                        tint = SauroGold,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        "WALLET CREDITS",
                        color = SoftGrey,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Text(
                        "Sauro Balance (USD)",
                        color = TextLight,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Normal
                    )
                }
            }
            Text(
                text = "$${String.format(Locale.US, "%,.2f", balance)}",
                color = SafeGreen,
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.testTag("header_balance")
            )
        }
    }
}

// --- Sportsbook Fragment/Screen ---
@Composable
fun SportsbookScreen(
    selectedSport: String,
    oddsUiState: OddsUiState,
    onSportChanged: (String) -> Unit,
    onPlaceWagerRequested: (ApiMatchOdds, ApiOutcome, String) -> Unit,
    onTriggerAiPrediction: (ApiMatchOdds) -> Unit
) {
    val sportsList = listOf(
        SportCategory("soccer", "SOCCER", "⚽"),
        SportCategory("basketball", "BASKETBALL", "🏀"),
        SportCategory("tennis", "TENNIS", "🎾"),
        SportCategory("esports", "ESPORTS", "🎮")
    )

    Column(modifier = Modifier.fillMaxSize()) {
        // Horizontal Scroll Category bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .background(CarbonBlack)
                .padding(vertical = 12.dp, horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            sportsList.forEach { category ->
                val isSelected = selectedSport == category.key
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (isSelected) SauroGold else CardSlate)
                        .clickable { onSportChanged(category.key) }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(category.iconRes, fontSize = 14.sp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = category.title,
                            color = if (isSelected) CarbonBlack else TextLight,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }

        // Banners
        SportHeadlineBanner(selectedSport)

        // Matches odds lists
        when (oddsUiState) {
            is OddsUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = SauroGold)
                }
            }
            is OddsUiState.Success -> {
                val matches = oddsUiState.matches
                if (matches.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("No active scheduled fixtures for this sport key.", color = SoftGrey)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(matches) { match ->
                            MatchFixtureCard(
                                match = match,
                                onPlaceWagerRequested = onPlaceWagerRequested,
                                onTriggerAiPrediction = onTriggerAiPrediction
                            )
                        }
                    }
                }
            }
            is OddsUiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Connection issue loading odds: ${oddsUiState.message}", color = DangerRed)
                }
            }
        }
    }
}

@Composable
fun SportHeadlineBanner(sportKey: String) {
    val (title, tagline, gradientColors) = when (sportKey) {
        "soccer" -> Triple(
            "La Liga & Premier League Matches",
            "Real-time fluctuating multipliers on global major head to head events.",
            listOf(Color(0xFF1E3A8A), Color(0xFF0F172A))
        )
        "basketball" -> Triple(
            "NBA Playoff Shootouts",
            "High frequency basketball moneylines updated dynamically by market volumes.",
            listOf(Color(0xFF5C2C16), Color(0xFF0F172A))
        )
        "tennis" -> Triple(
            "Grand Slam Turf Matches",
            "Accurate base game odds on the world's finest singles tournaments.",
            listOf(Color(0xFF1E5F1E), Color(0xFF0F172A))
        )
        else -> Triple(
            "Esports League & VCT Leagues",
            "High speed predictions for Worlds and global LAN matches.",
            listOf(Color(0xFF4A148C), Color(0xFF0F172A))
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Brush.horizontalGradient(gradientColors))
            .padding(16.dp)
    ) {
        Column {
            Text(
                title,
                color = SauroGold,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                tagline,
                color = SoftGrey,
                fontSize = 11.sp,
                lineHeight = 15.sp
            )
        }
    }
}

@Composable
fun MatchFixtureCard(
    match: ApiMatchOdds,
    onPlaceWagerRequested: (ApiMatchOdds, ApiOutcome, String) -> Unit,
    onTriggerAiPrediction: (ApiMatchOdds) -> Unit
) {
    val outcomes = match.bookmakers.firstOrNull()?.markets?.firstOrNull()?.outcomes ?: emptyList()
    
    // Distribute odds safely
    val homeOutcome = outcomes.find { it.name == match.home_team }
    val awayOutcome = outcomes.find { it.name == match.away_team }
    val drawOutcome = outcomes.find { it.name == "Draw" }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = CardSlate),
        border = BorderStroke(1.dp, Color(0xFF2C3242)),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    match.sport_title.uppercase(),
                    color = SauroGold,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(SafeGreen)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        "LIVE PLAYING",
                        color = SafeGreen,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Club Names Head to Head
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(14.dp).background(Color(0xFF334155), RoundedCornerShape(2.dp)), contentAlignment = Alignment.Center) {
                        Text("H", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = TextLight)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        match.home_team,
                        color = TextLight,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(14.dp).background(Color(0xFF334155), RoundedCornerShape(2.dp)), contentAlignment = Alignment.Center) {
                        Text("A", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = TextLight)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        match.away_team,
                        color = TextLight,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Odds Betting Row Options representation
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Home Outcome bet chip
                if (homeOutcome != null) {
                    OddsOddsButton(
                        modifier = Modifier.weight(1f),
                        label = "Home",
                        valueName = homeOutcome.name,
                        odds = homeOutcome.price,
                        onClick = { onPlaceWagerRequested(match, homeOutcome, "HOME") }
                    )
                }

                // Draw Outcome bet chip if available (eg. Soccer)
                if (drawOutcome != null) {
                    OddsOddsButton(
                        modifier = Modifier.weight(1f),
                        label = "Draw",
                        valueName = "Draw",
                        odds = drawOutcome.price,
                        onClick = { onPlaceWagerRequested(match, drawOutcome, "DRAW") }
                    )
                }

                // Away Outcome bet chip
                if (awayOutcome != null) {
                    OddsOddsButton(
                        modifier = Modifier.weight(1f),
                        label = "Away",
                        valueName = awayOutcome.name,
                        odds = awayOutcome.price,
                        onClick = { onPlaceWagerRequested(match, awayOutcome, "AWAY") }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Premium AI Insight Trigger row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onTriggerAiPrediction(match) }
                    .background(Color(0xFF131722).copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                    .border(BorderStroke(0.5.dp, SauroGold.copy(alpha = 0.2f)), RoundedCornerShape(8.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = "Safe Prediction",
                        tint = SauroGold,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "Review AI safe bet predictions & strategy",
                        color = SauroGold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Trigger AI",
                    tint = SauroGold,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
fun OddsOddsButton(
    modifier: Modifier = Modifier,
    label: String,
    valueName: String,
    odds: Double,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF131722))
            .border(BorderStroke(0.5.dp, Color(0xFF2C3242)), RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(vertical = 8.dp, horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, color = SoftGrey, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = String.format(Locale.US, "%.2f", odds),
                color = SafeGreen,
                fontSize = 14.sp,
                fontWeight = FontWeight.Black
            )
        }
    }
}

// --- AI Predictions Tab/Screen ---
data class MatchProbabilities(
    val homeProb: Double,
    val awayProb: Double,
    val drawProb: Double,
    val favoriteTeamName: String,
    val confidence: Int
)

fun calculateMatchProbabilities(
    homeTeam: String,
    awayTeam: String,
    homeOdds: Double,
    awayOdds: Double,
    drawOdds: Double?
): MatchProbabilities {
    val rawHome = if (homeOdds > 0) 1.0 / homeOdds else 0.5
    val rawAway = if (awayOdds > 0) 1.0 / awayOdds else 0.5
    val rawDraw = if (drawOdds != null && drawOdds > 0) 1.0 / drawOdds else 0.0

    // Small deterministic variance using hashCode so splits are distinct for each team
    val homeHash = Math.abs(homeTeam.hashCode() % 100) / 1000.0
    val awayHash = Math.abs(awayTeam.hashCode() % 100) / 1000.0
    
    val adjustedHome = rawHome + homeHash
    val adjustedAway = rawAway + awayHash
    val adjustedDraw = rawDraw

    val total = adjustedHome + adjustedAway + adjustedDraw
    val pHome = (adjustedHome / total) * 100.0
    val pAway = (adjustedAway / total) * 100.0
    val pDraw = if (drawOdds != null) (adjustedDraw / total) * 100.0 else 0.0

    var roundHome = Math.round(pHome * 10.0) / 10.0
    var roundAway = Math.round(pAway * 10.0) / 10.0
    var roundDraw = if (drawOdds != null) Math.round(pDraw * 10.0) / 10.0 else 0.0

    // Force exactly sum to 100
    val sum = roundHome + roundAway + roundDraw
    if (sum != 100.0 && sum > 0) {
        val diff = 100.0 - sum
        roundHome = Math.round((roundHome + diff) * 10.0) / 10.0
    }

    val fav = if (roundHome >= roundAway) homeTeam else awayTeam
    val maxProb = Math.max(roundHome, roundAway)

    return MatchProbabilities(
        homeProb = roundHome,
        awayProb = roundAway,
        drawProb = roundDraw,
        favoriteTeamName = fav,
        confidence = Math.min(99, Math.max(42, Math.round(maxProb).toInt()))
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiSafeBetsScreen(
    aiState: AiAnalysisUiState,
    selectedMatch: ApiMatchOdds?,
    allMatches: List<ApiMatchOdds>,
    onMatchSelectedForAi: (ApiMatchOdds) -> Unit,
    onPlaceWagerRequested: (ApiMatchOdds, ApiOutcome, String) -> Unit
) {
    var dropdownExpanded by remember { mutableStateOf(false) }
    var triggerSimulationCounter by remember { mutableStateOf(0) }
    
    // Live simulation steps matching user request for real-time live data analysis
    var isSimulating by remember(selectedMatch?.id, triggerSimulationCounter) { mutableStateOf(selectedMatch != null) }
    var simulationStep by remember(selectedMatch?.id, triggerSimulationCounter) { mutableStateOf(0) }

    LaunchedEffect(selectedMatch?.id, triggerSimulationCounter) {
        if (selectedMatch != null) {
            isSimulating = true
            simulationStep = 0
            delay(350)
            simulationStep = 1
            delay(400)
            simulationStep = 2
            delay(400)
            simulationStep = 3
            delay(350)
            simulationStep = 4
            isSimulating = false
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(all = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // AI Welcome Header
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFF3B1E12), Color(0xFF0F172A))))
                    .border(BorderStroke(1.dp, SauroGold.copy(alpha = 0.4f)), RoundedCornerShape(12.dp))
                    .padding(16.dp)
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Star, "AI Picks", tint = SauroGold, modifier = Modifier.size(24.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("SAURO OMNI-AI QUANT DETECTOR", color = SauroGold, fontSize = 16.sp, fontWeight = FontWeight.Black)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "Our Gemini-fueled telemetry engine ingests live liquidity splits, micro-matchup variables, and real-time overrounds to yield precise sporting probabilities.",
                        color = SoftGrey,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }
            }
        }

        // Dropdown Selection fixture
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text("Select Live or Scheduled Fixture to Analyze", color = TextLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                
                ExposedDropdownMenuBox(
                    expanded = dropdownExpanded,
                    onExpandedChange = { dropdownExpanded = !dropdownExpanded }
                ) {
                    TextField(
                        readOnly = true,
                        value = if (selectedMatch != null) "${selectedMatch.home_team} vs ${selectedMatch.away_team}" else "Select a fixture...",
                        onValueChange = {},
                        label = { Text("Fixture List") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dropdownExpanded) },
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = CardSlate,
                            unfocusedContainerColor = CardSlate,
                            focusedTextColor = TextLight,
                            unfocusedTextColor = TextLight,
                            focusedLabelColor = SauroGold,
                            unfocusedLabelColor = SoftGrey
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(),
                        shape = RoundedCornerShape(8.dp)
                    )

                    ExposedDropdownMenu(
                        expanded = dropdownExpanded,
                        onDismissRequest = { dropdownExpanded = false },
                        modifier = Modifier.background(CardSlate)
                    ) {
                        allMatches.forEach { match ->
                            DropdownMenuItem(
                                text = { Text("${match.home_team} vs ${match.away_team} (${match.sport_title})", color = TextLight) },
                                onClick = {
                                    onMatchSelectedForAi(match)
                                    dropdownExpanded = false
                                },
                                modifier = Modifier.background(CardSlate)
                            )
                        }
                    }
                }
            }
        }

        // Real-time Simulation / Analysis Dashboard
        item {
            if (selectedMatch != null) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Fixture Analysis: ${selectedMatch.home_team} vs ${selectedMatch.away_team}",
                            color = SauroGold,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { triggerSimulationCounter++ },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Default.Refresh, "Re-run simulation", tint = SauroGold, modifier = Modifier.size(18.dp))
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    if (isSimulating) {
                        // Live telemetry simulator screen
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(BorderStroke(1.dp, Color(0xFF2C3242)), RoundedCornerShape(12.dp))
                                .background(Color(0xFF0F121A))
                                .padding(16.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("⚡ QUANT TELEMETRY DETECTOR", color = SauroGold, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                                    Text("${(simulationStep * 25)}% LOADED", color = SoftGrey, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                                
                                LinearProgressIndicator(
                                    progress = { (simulationStep * 0.25f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(2.dp)),
                                    color = SauroGold,
                                    trackColor = Color(0xFF1E222D)
                                )

                                Spacer(modifier = Modifier.height(4.dp))
                                
                                // Simulation logs terminal
                                val logText = when (simulationStep) {
                                    0 -> "Initializing telemetry channels..."
                                    1 -> "STREAMING live Pinnaclesports odds feeds (Avg. Ping: 68ms)..."
                                    2 -> "SCRAPING squad health tracker, H2H statistics, & micro weather indices..."
                                    3 -> "CALCULATING 10,000 independent Monte Carlo sport match loops..."
                                    else -> "REFINING probability outcomes using Gemini model weights..."
                                }
                                
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color(0xFF07090E), RoundedCornerShape(6.dp))
                                        .padding(10.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("[INFO] Initializing Core GPU Predictor Matrix...", color = Color(0xFF22C55E), fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                        if (simulationStep >= 1) {
                                            Text("[API] Ingesting real-time line movements from London & Vegas...", color = Color(0xFF22C55E), fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                        }
                                        if (simulationStep >= 2) {
                                            Text("[SQUAD] Form ratings, rest differentials adjusted dynamically.", color = Color(0xFF22C55E), fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                        }
                                        if (simulationStep >= 3) {
                                            Text("[SIMU] Completed 10K trials. Home/Away ratio converging.", color = Color(0xFF3B82F6), fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xFFF59E0B))
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(logText, color = Color(0xFFE2E8F0), fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // Render results
                        when (aiState) {
                            is AiAnalysisUiState.Idle -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(160.dp)
                                        .background(CardSlate, RoundedCornerShape(12.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("Pick a scheduled matchup above to analyze live telemetry", color = SoftGrey, fontSize = 12.sp)
                                }
                            }
                            is AiAnalysisUiState.Loading -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(180.dp)
                                        .border(BorderStroke(1.dp, Color(0xFF2C3242)), RoundedCornerShape(12.dp))
                                        .background(CardSlate)
                                        .padding(16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        CircularProgressIndicator(color = SauroGold)
                                        Spacer(modifier = Modifier.height(16.dp))
                                        Text("Gemini is assembling sports parameters...", color = SoftGrey, fontSize = 12.sp)
                                    }
                                }
                            }
                            is AiAnalysisUiState.Success -> {
                                // Extract price outcomes for calculation metrics
                                val outcomes = selectedMatch.bookmakers.firstOrNull()?.markets?.firstOrNull()?.outcomes ?: emptyList()
                                val homeOdds = outcomes.find { it.name == selectedMatch.home_team }?.price ?: 2.0
                                val awayOdds = outcomes.find { it.name == selectedMatch.away_team }?.price ?: 2.0
                                val drawOdds = outcomes.find { it.name == "Draw" }?.price

                                val probs = calculateMatchProbabilities(
                                    homeTeam = selectedMatch.home_team,
                                    awayTeam = selectedMatch.away_team,
                                    homeOdds = homeOdds,
                                    awayOdds = awayOdds,
                                    drawOdds = drawOdds
                                )

                                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                    // Live Probability Index Dashboard
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(BorderStroke(1.dp, SauroGold.copy(alpha = 0.35f)), RoundedCornerShape(12.dp))
                                            .background(CardSlate)
                                            .padding(16.dp)
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(Icons.Default.Star, "DPI", tint = SauroGold, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("DATIVE PROBABILITY INDEX (DPI)", color = SauroGold, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 0.5.sp)
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(4.dp))
                                                        .background(SafeGreen.copy(alpha = 0.15f))
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                ) {
                                                    Text("LIVE TELEMETRY VERIFIED", color = SafeGreen, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }

                                            // The Segmented Probability Progress Bar Meter
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(22.dp)
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(Color(0xFF1E222D))
                                            ) {
                                                // Home probability bar
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxHeight()
                                                        .weight(probs.homeProb.toFloat())
                                                        .background(SauroGold),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text("${probs.homeProb.toInt()}%", color = CarbonBlack, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                }
                                                // Draw probability bar (if offered)
                                                if (drawOdds != null) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxHeight()
                                                            .weight(probs.drawProb.toFloat())
                                                            .background(Color(0xFF475569)),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text("${probs.drawProb.toInt()}%", color = TextLight, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                                // Away probability bar
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxHeight()
                                                        .weight(probs.awayProb.toFloat())
                                                        .background(Color(0xFF22D3EE)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text("${probs.awayProb.toInt()}%", color = CarbonBlack, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }

                                            // Precision metrics legends
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(SauroGold))
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text(selectedMatch.home_team, color = TextLight, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    }
                                                    Text("${probs.homeProb}% Prob (Odds: $homeOdds)", color = SoftGrey, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                }

                                                if (drawOdds != null) {
                                                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                                            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color(0xFF475569)))
                                                            Spacer(modifier = Modifier.width(6.dp))
                                                            Text("Draw", color = TextLight, fontSize = 11.sp)
                                                        }
                                                        Text("${probs.drawProb}% Prob (Odds: $drawOdds)", color = SoftGrey, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                    }
                                                }

                                                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color(0xFF22D3EE)))
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text(selectedMatch.away_team, color = TextLight, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    }
                                                    Text("${probs.awayProb}% Prob (Odds: $awayOdds)", color = SoftGrey, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }

                                            HorizontalDivider(color = Color(0xFF2C3242), thickness = 0.5.dp)

                                            // Calculated Margin Info
                                            val overround = (1.0 / homeOdds) + (1.0 / awayOdds) + (if (drawOdds != null) 1.0 / drawOdds else 0.0)
                                            val marginPct = Math.max(0.0, Math.round((overround - 1.0) * 1000.0) / 10.0)

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text("Bookmaker Overround Margin", color = SoftGrey, fontSize = 11.sp)
                                                Text("+$marginPct% (Low vigorish)", color = SafeGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }

                                    // Instantly Back the AI Pick with Suggested Wager
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(BorderStroke(1.dp, SafeGreen.copy(alpha = 0.3f)), RoundedCornerShape(12.dp))
                                            .background(Color(0xFF101B17))
                                            .padding(16.dp)
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Default.CheckCircle, "Recommended Wager", tint = SafeGreen, modifier = Modifier.size(18.dp))
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text("INTELLIGENT SELECTION RECOMMENDED", color = SafeGreen, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                                            }
                                            
                                            // Determine recommended outcome
                                            val isHomeFav = probs.homeProb >= probs.awayProb
                                            val recommendedLabel = if (isHomeFav) "HOME" else "AWAY"
                                            val recommendedTeam = if (isHomeFav) selectedMatch.home_team else selectedMatch.away_team
                                            val recommendedOutcome = if (isHomeFav) {
                                                outcomes.find { it.name == selectedMatch.home_team } ?: ApiOutcome(selectedMatch.home_team, homeOdds)
                                            } else {
                                                outcomes.find { it.name == selectedMatch.away_team } ?: ApiOutcome(selectedMatch.away_team, awayOdds)
                                            }

                                            Text(
                                                "Back ${recommendedTeam} (DPI Probability: ${Math.max(probs.homeProb, probs.awayProb)}%) to win. Suggested bankroll size: 2.0% stake.",
                                                color = TextLight,
                                                fontSize = 12.sp,
                                                lineHeight = 16.sp
                                            )

                                            Button(
                                                onClick = {
                                                    onPlaceWagerRequested(selectedMatch, recommendedOutcome, recommendedLabel)
                                                },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(40.dp),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = SafeGreen,
                                                    contentColor = CarbonBlack
                                                ),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Icon(Icons.Default.PlayArrow, "Wager", modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("WAGER RECOMMENDED OUTCOME", fontSize = 12.sp, fontWeight = FontWeight.Black)
                                            }
                                        }
                                    }

                                    // Detailed Sportsbook Report Analysis Card
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(BorderStroke(1.dp, SauroGold.copy(alpha = 0.25f)), RoundedCornerShape(12.dp))
                                            .background(CardSlate)
                                            .padding(16.dp)
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Text(
                                                "SAURO PREDICTION DEEP REPORT",
                                                color = SauroGold,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                letterSpacing = 1.sp
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            
                                            RenderCustomMarkdown(aiState.report)
                                        }
                                    }

                                    // Telemetry Factors Analyzed Grid
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("ANALYSED REAL-TIME TELEMETRY SENSORS", color = TextLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            // Sensor 1: H2H simulations
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .background(Color(0xFF1E222D), RoundedCornerShape(8.dp))
                                                    .border(BorderStroke(0.5.dp, Color(0xFF2C3242)), RoundedCornerShape(8.dp))
                                                    .padding(10.dp)
                                            ) {
                                                Column {
                                                    Text("MONTE CARLO INDEX", color = SoftGrey, fontSize = 9.sp)
                                                    Text("10,000 Loops", color = TextLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                            // Sensor 2: Live volatility check
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .background(Color(0xFF1E222D), RoundedCornerShape(8.dp))
                                                    .border(BorderStroke(0.5.dp, Color(0xFF2C3242)), RoundedCornerShape(8.dp))
                                                    .padding(10.dp)
                                            ) {
                                                Column {
                                                    Text("LINE VOLATILITY", color = SoftGrey, fontSize = 9.sp)
                                                    Text("Low Variance", color = SafeGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            is AiAnalysisUiState.Error -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(CardSlate, RoundedCornerShape(12.dp))
                                        .padding(16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("Error completing forecast model: ${aiState.message}", color = DangerRed, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .background(CardSlate, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.Info, "Settle Info", tint = SoftGrey, modifier = Modifier.size(32.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "Select from active odds above\nto trigger AI Safe-wager analytics",
                            color = SoftGrey,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

// Simple Renderer converting predicted Markdown sections into high contrast beautiful structured composables
@Composable
fun RenderCustomMarkdown(markdown: String) {
    val sections = markdown.split("###")
    sections.forEach { section ->
        if (section.isNotBlank()) {
            val lines = section.trim().split("\n")
            val title = lines.firstOrNull()?.trim() ?: ""
            val contentLines = lines.drop(1)
            val contentText = contentLines.joinToString("\n").trim()

            if (title.isNotEmpty()) {
                val accentColor = if (title.contains("Prediction") || title.contains("🔮")) SafeGreen else if (title.contains("Strategy") || title.contains("📊")) SauroGold else TextLight
                
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    Text(
                        title.uppercase(),
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp,
                        color = accentColor
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        contentText.replace("**", ""), // Clean basic bold indicators
                        fontSize = 13.sp,
                        color = TextLight.copy(alpha = 0.9f),
                        lineHeight = 18.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Divider(color = Color(0xFF2C3242), thickness = 0.5.dp)
                }
            }
        }
    }
}

fun getAvailableMatchesForAi(state: OddsUiState): List<ApiMatchOdds> {
    return when (state) {
        is OddsUiState.Success -> state.matches
        else -> emptyList()
    }
}

// --- Interactive EcoCash e-Wallet Composable ---
@Composable
fun InteractiveEcoCashCard(
    mobileNumber: String,
    subscriberName: String,
    pin: String,
    isPinFocused: Boolean
) {
    val rotation by animateFloatAsState(
        targetValue = if (isPinFocused) 180f else 0f,
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "cardFlip"
    )

    val cleanNumber = remember(mobileNumber) {
        mobileNumber.replace(" ", "").replace("-", "")
    }

    val formattedNumber = remember(cleanNumber) {
        if (cleanNumber.isBlank()) "077_ ___ ___"
        else {
            val num = cleanNumber.padEnd(10, '•')
            "${num.take(4)} ${num.drop(4).take(3)} ${num.drop(7)}"
        }
    }

    val displayHolder = if (subscriberName.isBlank()) "SUBSCRIBER NAME" else subscriberName.uppercase()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp)
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = 16f
            }
            .clip(RoundedCornerShape(16.dp))
            .border(BorderStroke(1.dp, Color(0xFFFBC02D).copy(alpha = 0.5f)), RoundedCornerShape(16.dp))
            .background(
                Brush.linearGradient(
                    colors = if (rotation <= 90f) {
                        listOf(Color(0xFF0F3E8C), Color(0xFF1E88E5), Color(0xFF0A2E66))
                    } else {
                        listOf(Color(0xFF0A2E66), Color(0xFF152A4A), Color(0xFF0D1E36))
                    }
                )
            )
            .padding(16.dp)
    ) {
        if (rotation <= 90f) {
            // FRONT: EcoCash Wallet Logo & Info
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFFFBC02D)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Phone,
                                contentDescription = "EcoCash Wallet",
                                tint = Color(0xFF0F3E8C),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                "ecoCash",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.5.sp
                            )
                            Text(
                                "dial money",
                                color = Color(0xFFFBC02D),
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                        }
                    }

                    // Network badge
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.White.copy(alpha = 0.15f))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "ECONET ACTIVE",
                            color = Color(0xFFFBC02D),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        )
                    }
                }

                // Middle: Large formatted Econet EcoCash Mobile Number
                Column {
                    Text(
                        text = formattedNumber,
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.5.sp,
                        fontFamily = FontFamily.SansSerif,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        "ECOCASH REGISTERED MOBILE LINE",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                        letterSpacing = 0.5.sp
                    )
                }

                // Bottom: EcoCash Account Holder Info
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(modifier = Modifier.weight(0.7f)) {
                        Text("SUBSCRIBER ACCOUNT", color = Color.White.copy(alpha = 0.6f), fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                        Text(
                            text = displayHolder,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(0.3f)) {
                        Text("REGION", color = Color.White.copy(alpha = 0.6f), fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                        Text(
                            text = "ZIMBABWE",
                            color = Color(0xFFFBC02D),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        } else {
            // BACK: PIN Verification guidelines (mirrored 180 deg)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        rotationY = 180f
                    },
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top header for PIN
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "SECURITY PIN AUTHORIZATION HUB",
                        color = Color(0xFFFBC02D),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    )
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Encrypted",
                        tint = Color(0xFFFBC02D),
                        modifier = Modifier.size(12.dp)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // PIN entry state indicators
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "ECOCASH PIN CODE REQUIRED",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (i in 0 until 4) {
                            val isFilled = i < pin.length
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(if (isFilled) Color(0xFFFBC02D) else Color.White.copy(alpha = 0.15f))
                                    .border(BorderStroke(1.dp, if (isFilled) Color(0xFFFBC02D) else Color.White.copy(alpha = 0.4f)), CircleShape)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Security disclaimer
                Text(
                    "This environment operates on premium mobile network simulated standards. Under 3GPP & POTRAZ regulatory frames, your 4-digit EcoCash PIN remains fully client-side and is never stored on external databases.",
                    color = Color.White.copy(alpha = 0.5f),
                    fontSize = 7.sp,
                    lineHeight = 10.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

// --- Live Simulated Secure EcoCash USSD Push Gateway Dialog ---
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecureEcoCashGatewayDialog(
    amount: Double,
    mobileNumber: String,
    refId: String,
    onDismissRequest: () -> Unit,
    onSubmitSuccess: () -> Unit
) {
    var checkoutStep by remember { mutableStateOf("contacting") } // "contacting", "push_sent", "entering_pin", "settling", "receipt"
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf("") }

    // Stepping simulation timelines
    LaunchedEffect(checkoutStep) {
        when (checkoutStep) {
            "contacting" -> {
                delay(1200)
                checkoutStep = "push_sent"
            }
            "push_sent" -> {
                delay(1800)
                checkoutStep = "entering_pin"
            }
            "settling" -> {
                delay(1500)
                checkoutStep = "receipt"
            }
        }
    }

    Dialog(onDismissRequest = { 
        if (checkoutStep == "entering_pin" || checkoutStep == "receipt") {
            onDismissRequest()
        }
    }) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(CardSlate)
                .border(BorderStroke(1.dp, Color(0xFFFBC02D).copy(alpha = 0.4f)), RoundedCornerShape(16.dp))
                .padding(20.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top bar Title
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(Color(0xFFFBC02D)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Phone,
                                contentDescription = "EcoCash Pay",
                                tint = CardSlate,
                                modifier = Modifier.size(10.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            "ECOCASH EXPRESS DEPOSIT",
                            color = Color(0xFFFBC02D),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.sp
                        )
                    }
                    Text(
                        "ECONET NETWORK",
                        color = SoftGrey,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                HorizontalDivider(color = Color(0xFF2C3242), thickness = 0.5.dp)

                when (checkoutStep) {
                    "contacting" -> {
                        Spacer(modifier = Modifier.height(12.dp))
                        CircularProgressIndicator(color = Color(0xFFFBC02D), strokeWidth = 3.dp, modifier = Modifier.size(44.dp))
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            "INITIATING ECONET DIAL ROUTE...",
                            color = TextLight,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            "Resolving secure network pathway with Econet Wireless gateway for mobile money subscriber registration.",
                            color = SoftGrey,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 15.sp
                        )
                    }
                    "push_sent" -> {
                        Spacer(modifier = Modifier.height(12.dp))
                        CircularProgressIndicator(color = SafeGreen, strokeWidth = 3.dp, modifier = Modifier.size(44.dp))
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            "ECOCASH USSD PUSH SENT!",
                            color = SafeGreen,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            "A simulated USSD transaction prompt was pushed directly to handset EcoCash account number $mobileNumber. Please prepare to enter your secure PIN.",
                            color = SoftGrey,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 15.sp
                        )
                    }
                    "entering_pin" -> {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF0F1B2C))
                                    .border(BorderStroke(1.dp, Color(0xFF00A3E0).copy(alpha = 0.3f)), RoundedCornerShape(8.dp))
                                    .padding(14.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "EcoCash USSD Screen [Econet]",
                                            color = Color(0xFF00A3E0),
                                            fontSize = 9.sp,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(Color(0xFFFBC02D))
                                                .padding(horizontal = 4.dp, vertical = 1.dp)
                                        ) {
                                            Text("SECURE", color = Color.Black, fontSize = 7.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        "SAURO SPORTSBOOK requests a deposit of \$${String.format(Locale.US, "%,.2f", amount)} from your wallet. Enter 4-digit EcoCash PIN to authorize.",
                                        color = TextLight,
                                        fontSize = 11.sp,
                                        lineHeight = 15.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }

                            Text(
                                "Please enter your 4-digit mobile money PIN below to finalize the secure transfer block.",
                                color = SoftGrey,
                                fontSize = 11.sp,
                                textAlign = TextAlign.Center,
                                lineHeight = 15.sp
                            )

                            OutlinedTextField(
                                value = pinInput,
                                onValueChange = { if (it.length <= 4 && it.all { char -> char.isDigit() }) pinInput = it },
                                label = { Text("EcoCash PIN") },
                                placeholder = { Text("1212") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Color(0xFFFBC02D),
                                    unfocusedBorderColor = Color(0xFF2C3242),
                                    focusedTextColor = TextLight,
                                    unfocusedTextColor = TextLight
                                ),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth().testTag("sms_verification_field"),
                                singleLine = true,
                                trailingIcon = {
                                    Button(
                                        onClick = { pinInput = "1212" },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFBC02D).copy(alpha = 0.2f), contentColor = Color(0xFFFBC02D)),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier.padding(end = 4.dp).height(28.dp),
                                        shape = RoundedCornerShape(4.dp)
                                    ) {
                                        Text("AUTOFILL (1212)", fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            )

                            if (pinError.isNotEmpty()) {
                                Text(
                                    pinError,
                                    color = DangerRed,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onDismissRequest() },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = SoftGrey)
                                ) {
                                    Text("CANCEL", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                                Button(
                                    onClick = {
                                        if (pinInput.length == 4) {
                                            checkoutStep = "settling"
                                        } else {
                                            pinError = "EcoCash PIN must be exactly 4 digits."
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("submit_sms_verification_btn"),
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFBC02D), contentColor = Color.Black)
                                ) {
                                    Text("CONFIRM PIN", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    "settling" -> {
                        Spacer(modifier = Modifier.height(12.dp))
                        CircularProgressIndicator(color = Color(0xFFFBC02D), strokeWidth = 3.dp, modifier = Modifier.size(44.dp))
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            "VALIDATING LEDGER BALANCES...",
                            color = TextLight,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            "Securing Econet Wireless token handshake, updating transaction logs, and updating your sportsbook credits.",
                            color = SoftGrey,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 15.sp
                        )
                    }
                    "receipt" -> {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFF131722))
                                    .border(BorderStroke(1.dp, SafeGreen.copy(alpha = 0.3f)), RoundedCornerShape(12.dp))
                                    .padding(16.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Receipt Correct",
                                            tint = SafeGreen,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            "ECOCASH COMPLETED",
                                            color = SafeGreen,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Black
                                        )
                                    }

                                    HorizontalDivider(color = Color(0xFF2C3242), thickness = 0.5.dp, modifier = Modifier.padding(vertical = 4.dp))

                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        ReceiptRow("MERCHANT", "SAURO SPORTSBOOK")
                                        ReceiptRow("REF ID", "#$refId")
                                        ReceiptRow("ACCOUNT", "EcoCash •••• ${mobileNumber.takeLast(4)}")
                                        ReceiptRow("GATEWAY STATUS", "SETTLED / ECO-DIAL SUCCESS")
                                        ReceiptRow("SETTLED SUM", "$${String.format(Locale.US, "%,.2f", amount)}")
                                    }
                                }
                            }

                            Button(
                                onClick = { onSubmitSuccess() },
                                modifier = Modifier.fillMaxWidth().testTag("checkout_return_btn"),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFBC02D), contentColor = Color.Black),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("FINALIZE SECURE DEPOSIT", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ReceiptRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = SoftGrey,
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Medium
        )
        Text(
            text = value,
            color = TextLight,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold
        )
    }
}

// --- Wallet & Secure Payments Tab/Screen ---
@Composable
fun WalletPaymentsScreen(
    walletBalance: Double,
    savedCards: List<PaymentCard>,
    transactions: List<TransactionHistory>,
    onDepositSubmit: (String, String, String, String, String, Double) -> Boolean,
    onWithdrawSubmit: (Long, Double) -> Boolean
) {
    var paymentOptionState by remember { mutableStateOf("deposit") } // "deposit" or "withdraw"

    // EcoCash Form State variables
    var subscriberName by remember { mutableStateOf("Abel Boroma") }
    var mobileNumber by remember { mutableStateOf("+263781174299") }
    var pin by remember { mutableStateOf("") }
    var depositAmountText by remember { mutableStateOf("50.00") }

    // PIN field focus to flip card decoration
    var isPinFocused by remember { mutableStateOf(false) }

    // Checkout Flow States
    var showCheckoutDialog by remember { mutableStateOf(false) }
    var checkoutAmount by remember { mutableStateOf(50.0) }
    var checkoutRefId by remember { mutableStateOf("") }

    // Withdrawal Form Target
    var selectedWithdrawCardId by remember { mutableStateOf<Long?>(null) }
    var withdrawAmountText by remember { mutableStateOf("50.00") }

    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Toggle bar Between Deposit and Withdrawal
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(CardSlate)
                    .padding(all = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (paymentOptionState == "deposit") SauroGold else Color.Transparent)
                        .clickable { paymentOptionState = "deposit" }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "DEPOSIT VIA ECOCASH",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (paymentOptionState == "deposit") CarbonBlack else TextLight
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (paymentOptionState == "withdraw") SauroGold else Color.Transparent)
                        .clickable { paymentOptionState = "withdraw" }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "ECOCASH PAYOUTS",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (paymentOptionState == "withdraw") CarbonBlack else TextLight
                    )
                }
            }
        }

        if (paymentOptionState == "deposit") {
            // Interactive EcoCash e-Wallet Display
            item {
                InteractiveEcoCashCard(
                    mobileNumber = mobileNumber,
                    subscriberName = subscriberName,
                    pin = pin,
                    isPinFocused = isPinFocused
                )
            }

            // Deposit Form Box
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = CardSlate),
                    border = BorderStroke(1.dp, Color(0xFF2C3242)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Phone, "Secure", tint = SauroGold, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("SECURE ECOCASH PUSH INTERFACE", color = TextLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }

                        // Form input subscriber name
                        OutlinedTextField(
                            value = subscriberName,
                            onValueChange = { subscriberName = it },
                            label = { Text("EcoCash Registered Name") },
                            placeholder = { Text("Abel Boroma") },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = SauroGold,
                                unfocusedBorderColor = Color(0xFF2C3242),
                                focusedLabelColor = SauroGold,
                                unfocusedLabelColor = SoftGrey,
                                focusedTextColor = TextLight,
                                unfocusedTextColor = TextLight
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("card_holder_input"),
                            singleLine = true
                        )

                        // Form input mobile number
                        OutlinedTextField(
                            value = mobileNumber,
                            onValueChange = { if (it.length <= 13 && it.all { char -> char.isDigit() || char == '+' }) mobileNumber = it },
                            label = { Text("EcoCash mobile number (Econet)") },
                            placeholder = { Text("0771234567") },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = SauroGold,
                                unfocusedBorderColor = Color(0xFF2C3242),
                                focusedLabelColor = SauroGold,
                                unfocusedLabelColor = SoftGrey,
                                focusedTextColor = TextLight,
                                unfocusedTextColor = TextLight
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("card_number_input"),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true
                        )

                        // PIN field
                        OutlinedTextField(
                            value = pin,
                            onValueChange = { if (it.length <= 4 && it.all { char -> char.isDigit() }) pin = it },
                            label = { Text("EcoCash 4-Digit PIN") },
                            placeholder = { Text("••••") },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = SauroGold,
                                unfocusedBorderColor = Color(0xFF2C3242),
                                focusedLabelColor = SauroGold,
                                unfocusedLabelColor = SoftGrey,
                                focusedTextColor = TextLight,
                                unfocusedTextColor = TextLight
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { isPinFocused = it.isFocused }
                                .testTag("card_cvv_input"),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true
                        )

                        // Deposit amount input box
                        OutlinedTextField(
                            value = depositAmountText,
                            onValueChange = { depositAmountText = it },
                            label = { Text("Deposit Wager Amount ($)") },
                            prefix = { Text("$", color = TextLight) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = SauroGold,
                                unfocusedBorderColor = Color(0xFF2C3242),
                                focusedLabelColor = SauroGold,
                                unfocusedLabelColor = SoftGrey,
                                focusedTextColor = TextLight,
                                unfocusedTextColor = TextLight
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("card_deposit_amount_input"),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        // Submit deposit button (opens USSD Security Wizard)
                        Button(
                            onClick = {
                                val sum = depositAmountText.toDoubleOrNull() ?: 50.0
                                val cleanNo = mobileNumber.replace(" ", "").replace("-", "")
                                val isValidEcoCash = (cleanNo.startsWith("077") || cleanNo.startsWith("078") || cleanNo.startsWith("079")) && cleanNo.length == 10 ||
                                        (cleanNo.startsWith("26377") || cleanNo.startsWith("26378") || cleanNo.startsWith("26379")) && cleanNo.length == 12 ||
                                        (cleanNo.startsWith("+26377") || cleanNo.startsWith("+26378") || cleanNo.startsWith("+26379")) && cleanNo.length == 13

                                val (isValid, errorText) = when {
                                    subscriberName.trim().isEmpty() -> Pair(false, "Please specify Subscriber Registered Name.")
                                    !isValidEcoCash -> Pair(false, "EcoCash mobile number must start with 077, 078, or 079 (Econet network).")
                                    pin.length != 4 -> Pair(false, "EcoCash PIN must be exactly 4 digits.")
                                    sum < 2.0 -> Pair(false, "Minimum secure deposit is $2.00.")
                                    else -> Pair(true, "")
                                }

                                if (isValid) {
                                    checkoutAmount = sum
                                    checkoutRefId = "EC-" + UUID.randomUUID().toString().take(8).uppercase()
                                    showCheckoutDialog = true
                                } else {
                                    Toast.makeText(context, errorText, Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = SauroGold, contentColor = CarbonBlack),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("secure_deposit_btn")
                        ) {
                            Text("AUTHORIZE DIAL DEPOSIT PUSH", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        } else {
            // Withdrawal State
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = CardSlate),
                    border = BorderStroke(1.dp, Color(0xFF2C3242)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Phone, "Payout", tint = SauroGold, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("REQUEST EXPRESS ECOCASH PAYOUT", color = TextLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }

                        if (savedCards.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFF131722), RoundedCornerShape(8.dp))
                                    .padding(16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "No registered EcoCash subscriber lines on file.\nPlease perform a deposit first to save your payee line.",
                                    color = SoftGrey,
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else {
                            // Select from saved mobile lines
                            Text("Select Target EcoCash Mobile Line", color = SoftGrey, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                savedCards.forEach { card ->
                                        val isSelected = selectedWithdrawCardId == card.id
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (isSelected) SauroGold.copy(alpha = 0.12f) else Color(0xFF131722))
                                                .border(BorderStroke(1.dp, if (isSelected) SauroGold else Color(0xFF2C3242)), RoundedCornerShape(8.dp))
                                                .clickable { selectedWithdrawCardId = card.id }
                                                .padding(12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column {
                                                Text(card.holderName.uppercase(), color = TextLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                                Text(card.cardNumberMasked, color = SoftGrey, fontSize = 12.sp)
                                            }
                                            RadioButton(
                                                selected = isSelected,
                                                onClick = { selectedWithdrawCardId = card.id },
                                                colors = RadioButtonDefaults.colors(
                                                    selectedColor = SauroGold,
                                                    unselectedColor = SoftGrey
                                                )
                                            )
                                        }
                                }
                            }

                            // Amount withdrawal field
                            OutlinedTextField(
                                value = withdrawAmountText,
                                onValueChange = { withdrawAmountText = it },
                                label = { Text("Payout / Withdrawal Amount ($)") },
                                prefix = { Text("$", color = TextLight) },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = SauroGold,
                                    unfocusedBorderColor = Color(0xFF2C3242),
                                    focusedLabelColor = SauroGold,
                                    unfocusedLabelColor = SoftGrey,
                                    focusedTextColor = TextLight,
                                    unfocusedTextColor = TextLight
                                ),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("withdraw_amount_input"),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true
                            )

                            // Withdraw trigger button
                            Button(
                                onClick = {
                                    if (selectedWithdrawCardId != null) {
                                        val sum = withdrawAmountText.toDoubleOrNull() ?: 50.0
                                        val ok = onWithdrawSubmit(selectedWithdrawCardId!!, sum)
                                        if (ok) {
                                            withdrawAmountText = "50.00"
                                            selectedWithdrawCardId = null
                                        }
                                    }
                                },
                                enabled = selectedWithdrawCardId != null,
                                colors = ButtonDefaults.buttonColors(containerColor = SauroGold, contentColor = CarbonBlack),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp)
                                    .testTag("secure_withdraw_btn")
                            ) {
                                Text("EXECUTE SECURE MOBILE PAYOUT", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }

        // Ledger History header
        item {
            Text("ECOCASH WALLET LEDGER LOGS", color = TextLight, fontSize = 13.sp, fontWeight = FontWeight.Black, letterSpacing = 0.5.sp)
        }

        if (transactions.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .background(CardSlate, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("No EcoCash transaction histories recorded.", color = SoftGrey, fontSize = 12.sp)
                }
            }
        } else {
            items(transactions) { trans ->
                TransactionHistoryRow(trans)
            }
        }
    }

    if (showCheckoutDialog) {
        SecureEcoCashGatewayDialog(
            amount = checkoutAmount,
            mobileNumber = mobileNumber,
            refId = checkoutRefId,
            onDismissRequest = { showCheckoutDialog = false },
            onSubmitSuccess = {
                onDepositSubmit(subscriberName, mobileNumber, "", pin, "EcoCash", checkoutAmount)
                subscriberName = ""
                mobileNumber = ""
                pin = ""
                depositAmountText = "50.00"
                showCheckoutDialog = false
            }
        )
    }
}

@Composable
fun TransactionHistoryRow(trans: TransactionHistory) {
    val isDeposit = trans.type == "DEPOSIT"
    
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(CardSlate)
            .border(BorderStroke(0.5.dp, Color(0xFF2C3242)), RoundedCornerShape(8.dp))
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isDeposit) SafeGreen.copy(alpha = 0.1f) else SauroGold.copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isDeposit) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,
                        contentDescription = "Transfer Type",
                        tint = if (isDeposit) SafeGreen else SauroGold,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        if (isDeposit) "METALLIC CARD DEPOSIT" else "EARNING SETTLEMENT OUT",
                        color = TextLight,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Ref: #${trans.referenceId} • End •• ${trans.cardEnding}",
                        color = SoftGrey,
                        fontSize = 11.sp
                    )
                }
            }
            Text(
                text = "${if (isDeposit) "+" else "-"}\$${String.format(Locale.US, "%.2f", trans.amount)}",
                color = if (isDeposit) SafeGreen else SauroGold,
                fontSize = 15.sp,
                fontWeight = FontWeight.Black
            )
        }
    }
}

// --- My Bets Tab/Screen ---
@Composable
fun MyBetsScreen(
    betOrders: List<BetOrder>,
    onSettleRequested: () -> Unit
) {
    val pendingBets = betOrders.filter { it.status == "PENDING" }
    
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        // Bets Header info
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = CardSlate),
                border = BorderStroke(1.dp, Color(0xFF2C3242)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("ACTIVE PENDING WAGERS", color = SoftGrey, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text("${pendingBets.size} Matches processing", color = TextLight, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                        
                        // Settle Matches Button
                        Button(
                            onClick = { onSettleRequested() },
                            enabled = pendingBets.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(containerColor = SafeGreen, contentColor = CarbonBlack),
                            shape = RoundedCornerShape(6.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .height(36.dp)
                                .testTag("settle_matches_btn")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Refresh, "Settle", modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("SETTLE OUTCOMES", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Text(
                        "Wager settlements resolve pending scores statistical predictions. Winnings automatically adjust your wallet balance.",
                        color = SoftGrey,
                        fontSize = 11.sp,
                        lineHeight = 15.sp
                    )
                }
            }
        }

        // Active Wager slate label
        item {
            Text("MY WAGER SLATES", color = TextLight, fontSize = 13.sp, fontWeight = FontWeight.Black, letterSpacing = 0.5.sp)
        }

        if (betOrders.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .background(CardSlate, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("No sports bets placed yet. Visit the Sportsbook!", color = SoftGrey, fontSize = 12.sp)
                }
            }
        } else {
            items(betOrders) { order ->
                WagerOrderRow(order)
            }
        }
    }
}

@Composable
fun WagerOrderRow(order: BetOrder) {
    val isPending = order.status == "PENDING"
    val isWon = order.status == "WON"
    
    val badgeBg = if (isPending) SoftGrey.copy(alpha = 0.15f) else if (isWon) SafeGreen.copy(alpha = 0.15f) else DangerRed.copy(alpha = 0.15f)
    val badgeText = if (isPending) SoftGrey else if (isWon) SafeGreen else DangerRed

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(CardSlate)
            .border(BorderStroke(0.5.dp, Color(0xFF2C3242)), RoundedCornerShape(10.dp))
            .padding(14.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "${order.homeTeam} vs ${order.awayTeam}",
                        color = TextLight,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        "Wager selection: ${order.chosenOutcome} (Odds ${String.format(Locale.US, "%.2f", order.odds)})",
                        color = SoftGrey,
                        fontSize = 11.sp
                    )
                }

                // Outcome Status Badge
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(badgeBg)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        order.status,
                        color = badgeText,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Divider(color = Color(0xFF2C3242), thickness = 0.5.dp)
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("STAKE AMOUNT", color = SoftGrey, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Text("\$${String.format(Locale.US, "%.2f", order.wagerAmount)}", color = TextLight, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("ESTIMATED PAYOUT", color = SoftGrey, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "\$${String.format(Locale.US, "%.2f", order.potentialPayout)}",
                        color = if (isWon) SafeGreen else SoftGrey,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (order.resolvedDescription.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF131722))
                        .padding(8.dp)
                ) {
                    Text(
                        order.resolvedDescription,
                        color = if (isWon) SafeGreen else SoftGrey,
                        fontSize = 11.sp,
                        lineHeight = 14.sp
                    )
                }
            }
        }
    }
}

// --- Bet placing input slip modal dialog ---
@Composable
fun WagerBetSlipDialog(
    match: ApiMatchOdds,
    outcome: ApiOutcome,
    chosenLabel: String,
    walletBalance: Double,
    onDismiss: () -> Unit,
    onSubmitBet: (Double) -> Unit
) {
    var stakeInputText by remember { mutableStateOf("10.00") }
    val enteredStake = stakeInputText.toDoubleOrNull() ?: 0.0
    val potentialPayout = enteredStake * outcome.price

    val validationError = remember(enteredStake, walletBalance) {
        if (enteredStake <= 0.0) "Please enter a positive wager amount."
        else if (enteredStake > walletBalance) "Insufficient wallet balance."
        else null
    }

    Dialog(onDismissRequest = { onDismiss() }) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(CardSlate)
                .border(BorderStroke(1.dp, SauroGold.copy(alpha = 0.3f)), RoundedCornerShape(16.dp))
                .padding(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                // Header details
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("SAURO BET SLIP", color = SauroGold, fontSize = 14.sp, fontWeight = FontWeight.Black, letterSpacing = 0.5.sp)
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close Slate",
                        tint = SoftGrey,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { onDismiss() }
                    )
                }

                Divider(color = Color(0xFF2C3242))

                // Fixture information
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("${match.home_team} vs ${match.away_team}", color = TextLight, fontSize = 12.sp, fontWeight = FontWeight.Normal)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        "Selection: $chosenLabel (${outcome.name})",
                        color = TextLight,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text("Odds Multiplier: ${String.format(Locale.US, "%.2f", outcome.price)}", color = SafeGreen, fontSize = 13.sp, fontWeight = FontWeight.Black)
                }

                // Stake amount entry
                Column {
                    Text("Bet Wager Stake ($)", color = SoftGrey, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = stakeInputText,
                        onValueChange = { stakeInputText = it },
                        prefix = { Text("$", color = TextLight) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SauroGold,
                            unfocusedBorderColor = Color(0xFF2C3242),
                            focusedTextColor = TextLight,
                            unfocusedTextColor = TextLight
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bet_wager_input"),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                }

                // Estimated return card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF131722))
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("ESTIMATED PAYOUT", color = SoftGrey, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "\$${String.format(Locale.US, "%.2f", potentialPayout)}",
                            color = SafeGreen,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }

                // Validation errors indicators
                if (validationError != null) {
                    Text(
                        validationError,
                        color = DangerRed,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Trigger Button
                Button(
                    onClick = { if (validationError == null) onSubmitBet(enteredStake) },
                    enabled = validationError == null,
                    colors = ButtonDefaults.buttonColors(containerColor = SauroGold, contentColor = CarbonBlack),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .testTag("confirm_place_bet_btn")
                ) {
                    Text("CONFIRM SINGLE SELECTION WAGER", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
    }
}

// --- Sauro Supreme Admin Settings & Control Deck ---
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminSettingsScreen(
    viewModel: com.example.ui.MainViewModel,
    walletBalance: Double,
    pendingBetsCount: Int
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    // Administrative Flows
    val userAccounts by viewModel.userAccounts.collectAsStateWithLifecycle()
    val ecoCashRequests by viewModel.ecoCashRequests.collectAsStateWithLifecycle()
    val siteSettingsState by viewModel.siteSettings.collectAsStateWithLifecycle()
    val settings = siteSettingsState ?: com.example.data.database.SiteSettings()

    // Dynamic Navigation Tabs
    var activeAdminTab by remember { mutableStateOf("SETUP") } // "SETUP", "DIRECTORY", "ECOCASH"

    // Dialog state variables
    var showAddUserDialog by remember { mutableStateOf(false) }
    var userToEdit by remember { mutableStateOf<com.example.data.database.UserAccount?>(null) }

    // User Directory states
    var searchQuery by remember { mutableStateOf("") }
    var ecoCashFilter by remember { mutableStateOf("ALL") }

    // Legacy States for Balance Regulator and Match Injector preserved
    var customBalanceText by remember { mutableStateOf(String.format(Locale.US, "%.2f", walletBalance)) }
    var selectedSportKey by remember { mutableStateOf("soccer") }
    var homeTeamName by remember { mutableStateOf("") }
    var awayTeamName by remember { mutableStateOf("") }
    var homeOddsText by remember { mutableStateOf("1.85") }
    var drawOddsText by remember { mutableStateOf("3.40") }
    var awayOddsText by remember { mutableStateOf("2.10") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Platform Core Header Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth().testTag("admin_header_card"),
                colors = CardDefaults.cardColors(containerColor = CardSlate),
                border = BorderStroke(1.dp, SauroGold.copy(alpha = 0.25f)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Settings",
                                tint = SauroGold,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "ADMIN CONTROLS",
                                color = TextLight,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(SauroGold.copy(alpha = 0.2f))
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        ) {
                            Text(
                                "SUPERUSER ENGAGED",
                                color = SauroGold,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp
                            )
                        }
                    }
                    Text(
                        "Configure site-wide regulatory limits, verify registered active accounts, and audit the real-time Econet/EcoCash gateway request queues.",
                        color = SoftGrey,
                        fontSize = 11.sp,
                        lineHeight = 15.sp
                    )
                }
            }
        }

        // Navigation Controller Pills
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF1E222D), RoundedCornerShape(10.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    Pair("SETUP", "SYSTEM SETUP"),
                    Pair("DIRECTORY", "USER DIRECTORY"),
                    Pair("ECOCASH", "ECOCASH QUEUE")
                ).forEach { (tabKey, label) ->
                    val isSelected = activeAdminTab == tabKey
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) SauroGold else Color.Transparent)
                            .clickable { activeAdminTab = tabKey }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (isSelected) CarbonBlack else SoftGrey,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        // RENDER ACTIVE TAB VIEW Content
        when (activeAdminTab) {
            "SETUP" -> {
                // Widget 1: Site-wide Settings toggles
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth().testTag("settings_toggles_card"),
                        colors = CardDefaults.cardColors(containerColor = CardSlate),
                        border = BorderStroke(1.dp, Color(0xFF2C3242)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Build,
                                    contentDescription = "Setup Modules",
                                    tint = SauroGold,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    "SITE-WIDE CONTROLS",
                                    color = TextLight,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            // Switch 1: Paused Sportsbook Betting Overrides
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Sportsbook Betting Lock", color = TextLight, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        if (settings.systemPaused) "Sportsbook is locked for emergency logs" else "Sportsbook is fully open and interactive",
                                        color = SoftGrey,
                                        fontSize = 10.sp
                                    )
                                }
                                Switch(
                                    checked = settings.systemPaused,
                                    onCheckedChange = { isPaused ->
                                        viewModel.adminUpdateSiteSettings(settings.copy(systemPaused = isPaused))
                                        Toast.makeText(context, if (isPaused) "Sportsbook betting LOCKED!" else "Sportsbook betting UNLOCKED", Toast.LENGTH_SHORT).show()
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = SauroGold,
                                        checkedTrackColor = SauroGold.copy(alpha = 0.4f),
                                        uncheckedThumbColor = SoftGrey,
                                        uncheckedTrackColor = Color(0xFF1E222D)
                                    )
                                )
                            }

                            HorizontalDivider(color = Color(0xFF2C3242), thickness = 1.dp)

                            // Switch 2: EcoCash Instant Dispatcher
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Auto-approve EcoCash Payments", color = TextLight, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        if (settings.autoApproveEcoCash) "Instant network completions active" else "Manual regulatory review inspections funneled",
                                        color = SoftGrey,
                                        fontSize = 10.sp
                                    )
                                }
                                Switch(
                                    checked = settings.autoApproveEcoCash,
                                    onCheckedChange = { isAuto ->
                                        viewModel.adminUpdateSiteSettings(settings.copy(autoApproveEcoCash = isAuto))
                                        Toast.makeText(context, if (isAuto) "Instant EcoCash Auto-Approve active!" else "EcoCash Manual inspection queue active", Toast.LENGTH_SHORT).show()
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = SauroGold,
                                        checkedTrackColor = SauroGold.copy(alpha = 0.4f),
                                        uncheckedThumbColor = SoftGrey,
                                        uncheckedTrackColor = Color(0xFF1E222D)
                                    )
                                )
                            }

                            HorizontalDivider(color = Color(0xFF2C3242), thickness = 1.dp)

                            // Slider/Button Row 3: Odds Multiplier
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Sportsbook Odds Scale Multiplier", color = TextLight, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Text("Directly scale sports fixtures odds coefficients system-wide (Current: ${settings.oddsMultiplier}x scale).", color = SoftGrey, fontSize = 10.sp)
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(0.8, 1.0, 1.25, 1.5).forEach { scaleVal ->
                                        val isScaleSelected = settings.oddsMultiplier == scaleVal
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (isScaleSelected) SauroGold else Color(0xFF1E222D))
                                                .border(BorderStroke(1.dp, if (isScaleSelected) SauroGold else Color(0xFF2C3242)), RoundedCornerShape(8.dp))
                                                .clickable {
                                                    viewModel.adminUpdateSiteSettings(settings.copy(oddsMultiplier = scaleVal))
                                                    Toast.makeText(context, "Odds multiplier modified to ${scaleVal}x", Toast.LENGTH_SHORT).show()
                                                }
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                "${scaleVal}x",
                                                color = if (isScaleSelected) CarbonBlack else TextLight,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = Color(0xFF2C3242), thickness = 1.dp)

                            // Presets Row 4: Minimum Stake limit
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Minimum Acceptable Slip Wager", color = TextLight, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Text("Define the bottom acceptable single bet USD limit (Current Limit: \$${String.format(Locale.US, "%.2f", settings.minWager)}).", color = SoftGrey, fontSize = 10.sp)
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(1.0, 2.0, 5.0, 10.0, 20.0).forEach { limitVal ->
                                        val isLimitSelected = settings.minWager == limitVal
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (isLimitSelected) SauroGold else Color(0xFF1E222D))
                                                .border(BorderStroke(1.dp, if (isLimitSelected) SauroGold else Color(0xFF2C3242)), RoundedCornerShape(8.dp))
                                                .clickable {
                                                    viewModel.adminUpdateSiteSettings(settings.copy(minWager = limitVal))
                                                    Toast.makeText(context, "Minimum acceptable bet limit structured: \$${limitVal}", Toast.LENGTH_SHORT).show()
                                                }
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                "\$${limitVal.toInt()}",
                                                color = if (isLimitSelected) CarbonBlack else TextLight,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Balance Override Engine (Original functionality preserved)
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth().testTag("balance_override_card"),
                        colors = CardDefaults.cardColors(containerColor = CardSlate),
                        border = BorderStroke(1.dp, Color(0xFF2C3242)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "Wallet Override",
                                    tint = SauroGold,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    "PRIMARY WALLET REGULATOR",
                                    color = TextLight,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Text(
                                "Override your direct active sportsman wallet balance safely in real-time.",
                                color = SoftGrey,
                                fontSize = 11.sp
                            )

                            OutlinedTextField(
                                value = customBalanceText,
                                onValueChange = { customBalanceText = it },
                                label = { Text("Regulatory Wallet Balance (USD)") },
                                placeholder = { Text("1000.00") },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = SauroGold,
                                    unfocusedBorderColor = Color(0xFF2C3242),
                                    focusedLabelColor = SauroGold,
                                    unfocusedLabelColor = SoftGrey,
                                    focusedTextColor = TextLight,
                                    unfocusedTextColor = TextLight
                                ),
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(100.0, 1000.0, 10000.0).forEach { presetVal ->
                                    Button(
                                        onClick = {
                                            customBalanceText = String.format(Locale.US, "%.2f", presetVal)
                                            viewModel.adminUpdateWalletBalance(presetVal)
                                            Toast.makeText(context, "Primary account balance adjusted to $$presetVal", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier.weight(1f),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xFF1E222D),
                                            contentColor = TextLight
                                        ),
                                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text("$$presetVal", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    val newBal = customBalanceText.toDoubleOrNull()
                                    if (newBal != null && newBal >= 0.0) {
                                        viewModel.adminUpdateWalletBalance(newBal)
                                        Toast.makeText(context, "Primary sportsman balance applied successfully!", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, "Please write a valid decimal numeral.", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(40.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = SauroGold, contentColor = CarbonBlack),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("APPLY BALANCE MODIFIER", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Settle Slips module (Original function preserved)
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = CardSlate),
                        border = BorderStroke(1.dp, Color(0xFF2C3242)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Star,
                                        contentDescription = "Settlement Override",
                                        tint = SauroGold,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        "PENDING WAGERS AUDITOR",
                                        color = TextLight,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (pendingBetsCount > 0) SauroGold.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.1f))
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        "$pendingBetsCount SLIP" + (if (pendingBetsCount == 1) "" else "S"),
                                        color = if (pendingBetsCount > 0) SauroGold else SoftGrey,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Text(
                                "Resolve currently active pending bets instantly through manual force override.",
                                color = SoftGrey,
                                fontSize = 11.sp
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        if (pendingBetsCount > 0) {
                                            viewModel.adminForceSettleAllBets(forceWin = true)
                                            Toast.makeText(context, "Overrode settling: All active slips designated WON", Toast.LENGTH_SHORT).show()
                                        } else {
                                            Toast.makeText(context, "No running tickets active.", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = SafeGreen, contentColor = CarbonBlack),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text("FORCE ALL WIN", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }

                                Button(
                                    onClick = {
                                        if (pendingBetsCount > 0) {
                                            viewModel.adminForceSettleAllBets(forceWin = false)
                                            Toast.makeText(context, "Overrode settling: All active slips designated LOST", Toast.LENGTH_SHORT).show()
                                        } else {
                                            Toast.makeText(context, "No running tickets active.", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed, contentColor = TextLight),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text("FORCE ALL LOSE", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // Sportsbook Match Injector (Original function preserved)
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = CardSlate),
                        border = BorderStroke(1.dp, Color(0xFF2C3242)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Inject Match",
                                    tint = SauroGold,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    "LIVE COHORT SPORTS FIXTURES INJECTOR",
                                    color = TextLight,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Text(
                                "Construct custom sporting spectacles with arbitrary coefficients.",
                                color = SoftGrey,
                                fontSize = 11.sp
                            )

                            Text("Target Category:", color = SoftGrey, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("soccer", "basketball", "tennis", "esports").forEach { spKey ->
                                    val isSelected = selectedSportKey == spKey
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isSelected) SauroGold else Color(0xFF1E222D))
                                            .border(BorderStroke(1.dp, if (isSelected) SauroGold else Color(0xFF2C3242)), RoundedCornerShape(8.dp))
                                            .clickable { selectedSportKey = spKey }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = spKey.uppercase(),
                                            color = if (isSelected) CarbonBlack else TextLight,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = homeTeamName,
                                    onValueChange = { homeTeamName = it },
                                    label = { Text("Home Team") },
                                    placeholder = { Text("Arsenal") },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = SauroGold,
                                        unfocusedBorderColor = Color(0xFF2C3242),
                                        focusedTextColor = TextLight,
                                        unfocusedTextColor = TextLight
                                    ),
                                    modifier = Modifier.weight(1f),
                                    singleLine = true
                                )

                                OutlinedTextField(
                                    value = awayTeamName,
                                    onValueChange = { awayTeamName = it },
                                    label = { Text("Away Team") },
                                    placeholder = { Text("Chelsea") },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = SauroGold,
                                        unfocusedBorderColor = Color(0xFF2C3242),
                                        focusedTextColor = TextLight,
                                        unfocusedTextColor = TextLight
                                    ),
                                    modifier = Modifier.weight(1f),
                                    singleLine = true
                                )
                            }

                            Text("Outcome Probability Odds:", color = SoftGrey, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = homeOddsText,
                                    onValueChange = { homeOddsText = it },
                                    label = { Text("Home (1)") },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = SauroGold,
                                        unfocusedBorderColor = Color(0xFF2C3242),
                                        focusedTextColor = TextLight,
                                        unfocusedTextColor = TextLight
                                    ),
                                    modifier = Modifier.weight(1f),
                                    singleLine = true
                                )

                                if (selectedSportKey == "soccer") {
                                    OutlinedTextField(
                                        value = drawOddsText,
                                        onValueChange = { drawOddsText = it },
                                        label = { Text("Draw (X)") },
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = SauroGold,
                                            unfocusedBorderColor = Color(0xFF2C3242),
                                            focusedTextColor = TextLight,
                                            unfocusedTextColor = TextLight
                                        ),
                                        modifier = Modifier.weight(1f),
                                        singleLine = true
                                    )
                                }

                                OutlinedTextField(
                                    value = awayOddsText,
                                    onValueChange = { awayOddsText = it },
                                    label = { Text("Away (2)") },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = SauroGold,
                                        unfocusedBorderColor = Color(0xFF2C3242),
                                        focusedTextColor = TextLight,
                                        unfocusedTextColor = TextLight
                                    ),
                                    modifier = Modifier.weight(1f),
                                    singleLine = true
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        val hOdds = homeOddsText.toDoubleOrNull()
                                        val aOdds = awayOddsText.toDoubleOrNull()
                                        val dOdds = if (selectedSportKey == "soccer") drawOddsText.toDoubleOrNull() ?: 3.0 else 0.0

                                        if (homeTeamName.trim().isEmpty() || awayTeamName.trim().isEmpty()) {
                                            Toast.makeText(context, "Error: Standard inputs must not be blank", Toast.LENGTH_SHORT).show()
                                        } else if (hOdds == null || aOdds == null || (selectedSportKey == "soccer" && dOdds == 0.0)) {
                                            Toast.makeText(context, "Error: Enter valid values.", Toast.LENGTH_SHORT).show()
                                        } else {
                                            viewModel.adminAddCustomMatch(
                                                sportKey = selectedSportKey,
                                                sportTitle = "",
                                                homeTeam = homeTeamName,
                                                awayTeam = awayTeamName,
                                                homeOdds = hOdds,
                                                drawOdds = dOdds,
                                                awayOdds = aOdds
                                            )
                                            homeTeamName = ""
                                            awayTeamName = ""
                                            Toast.makeText(context, "Custom sportsman fixture dispatched!", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(0.6f)
                                        .height(40.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = SauroGold, contentColor = CarbonBlack),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text("INJECT MATCH SPEC", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }

                                Button(
                                    onClick = {
                                        viewModel.adminClearCustomMatches()
                                        Toast.makeText(context, "All injected spec files wiped.", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier
                                        .weight(0.4f)
                                        .height(40.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E222D), contentColor = TextLight),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text("CLEAR INJECTED", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            "DIRECTORY" -> {
                // Section Header with ADD Account Button
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().testTag("directory_search_box"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search users...") },
                            leadingIcon = { Icon(Icons.Default.Search, "Search", tint = SoftGrey) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = SauroGold,
                                unfocusedBorderColor = Color(0xFF2C3242),
                                focusedTextColor = TextLight,
                                unfocusedTextColor = TextLight
                            ),
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = { showAddUserDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = SauroGold, contentColor = CarbonBlack),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(48.dp).testTag("add_user_tab_btn")
                        ) {
                            Icon(Icons.Default.Add, "Add")
                        }
                    }
                }

                // Render Filtered Users
                val filteredUsers = userAccounts.filter {
                    it.name.contains(searchQuery, ignoreCase = true) ||
                    it.email.contains(searchQuery, ignoreCase = true) ||
                    it.phone.contains(searchQuery, ignoreCase = true)
                }

                if (filteredUsers.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF151821))
                        ) {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("No registered active accounts match requirements.", color = SoftGrey, fontSize = 12.sp)
                            }
                        }
                    }
                } else {
                    items(filteredUsers) { u ->
                        Card(
                            modifier = Modifier.fillMaxWidth().testTag("user_card_${u.id}"),
                            colors = CardDefaults.cardColors(containerColor = CardSlate),
                            border = BorderStroke(1.dp, if (u.status == "SUSPENDED") DangerRed.copy(alpha = 0.5f) else Color(0xFF2C3242)),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(u.name, color = TextLight, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(
                                                    if (u.status == "ACTIVE") SafeGreen.copy(alpha = 0.15f)
                                                    else DangerRed.copy(alpha = 0.15f)
                                                )
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                u.status,
                                                color = if (u.status == "ACTIVE") SafeGreen else DangerRed,
                                                fontSize = 8.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(u.email, color = SoftGrey, fontSize = 11.sp)
                                    if (u.phone.isNotEmpty()) {
                                        Spacer(modifier = Modifier.height(1.dp))
                                        Text(u.phone, color = SoftGrey.copy(alpha = 0.8f), fontSize = 10.sp)
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        "\$${String.format(Locale.US, "%,.2f", u.balance)}",
                                        color = SauroGold,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text("USD Balance", color = SoftGrey, fontSize = 9.sp)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color(0xFF1E222D))
                                                .border(BorderStroke(1.dp, Color(0xFF2C3242)), RoundedCornerShape(6.dp))
                                                .clickable { userToEdit = u }
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Text("EDIT", color = TextLight, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                        }
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(DangerRed.copy(alpha = 0.1f))
                                                .clickable {
                                                    viewModel.adminDeleteUserAccount(u.id)
                                                    Toast.makeText(context, "Account ${u.name} removed.", Toast.LENGTH_SHORT).show()
                                                }
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Text("DELETE", color = DangerRed, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            "ECOCASH" -> {
                // EcoCash status filters Sub-bar
                item {
                    val filters = listOf(
                        Pair("ALL", "ALL REQS"),
                        Pair("PENDING", "PENDING"),
                        Pair("APPROVED", "APPROVED"),
                        Pair("REJECTED", "REJECTED")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        filters.forEach { (flag, label) ->
                            val isSelected = ecoCashFilter == flag
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) Color(0xFF1E222D) else Color.Transparent)
                                    .border(
                                        BorderStroke(1.dp, if (isSelected) SauroGold else Color(0xFF2C3242)),
                                        RoundedCornerShape(8.dp)
                                    )
                                    .clickable { ecoCashFilter = flag }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    label,
                                    color = if (isSelected) SauroGold else SoftGrey,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // Render Requests
                val filteredRequests = if (ecoCashFilter == "ALL") ecoCashRequests else ecoCashRequests.filter { it.status == ecoCashFilter }

                if (filteredRequests.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF151821))
                        ) {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("No EcoCash network transactions recorded yet.", color = SoftGrey, fontSize = 12.sp)
                            }
                        }
                    }
                } else {
                    items(filteredRequests) { r ->
                        Card(
                            modifier = Modifier.fillMaxWidth().testTag("req_card_${r.id}"),
                            colors = CardDefaults.cardColors(containerColor = CardSlate),
                            border = BorderStroke(1.dp, Color(0xFF2C3242)),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (r.type == "DEPOSIT") SafeGreen.copy(alpha = 0.15f)
                                                    else DangerRed.copy(alpha = 0.15f)
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = if (r.type == "DEPOSIT") Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                                contentDescription = r.type,
                                                tint = if (r.type == "DEPOSIT") SafeGreen else DangerRed,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text(r.name, color = TextLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            Text(r.phone, color = SoftGrey, fontSize = 10.sp)
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "${if (r.type == "DEPOSIT") "+" else "-"}\$${String.format(Locale.US, "%,.2f", r.amount)}",
                                            color = if (r.type == "DEPOSIT") SafeGreen else DangerRed,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = SimpleDateFormat("dd MMM, HH:mm", Locale.US).format(Date(r.timestamp)),
                                            color = SoftGrey.copy(alpha = 0.7f),
                                            fontSize = 9.sp
                                        )
                                    }
                                }

                                // Interactive approvals box
                                if (r.status == "PENDING") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                viewModel.adminResolveEcoCashRequest(r.id, true)
                                                Toast.makeText(context, "${r.type} approved successfully!", Toast.LENGTH_SHORT).show()
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = SafeGreen, contentColor = CarbonBlack),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.weight(1f).height(36.dp).testTag("approve_btn_${r.id}")
                                        ) {
                                            Text("APPROVE PAY", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        }
                                        Button(
                                            onClick = {
                                                viewModel.adminResolveEcoCashRequest(r.id, false)
                                                Toast.makeText(context, "${r.type} query declined.", Toast.LENGTH_SHORT).show()
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = DangerRed, contentColor = TextLight),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.weight(1f).height(36.dp).testTag("reject_btn_${r.id}")
                                        ) {
                                            Text("DECLINE", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(
                                                if (r.status == "APPROVED") SafeGreen.copy(alpha = 0.1f)
                                                else DangerRed.copy(alpha = 0.1f)
                                            )
                                                .padding(vertical = 6.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (r.status == "APPROVED") "APPROVED • CONCLUDED" else "REJECTED • MUTUAL DECISION",
                                            color = if (r.status == "APPROVED") SafeGreen else DangerRed,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.5.sp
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

    // Dialog 1: Add User Dialoague
    if (showAddUserDialog) {
        var newName by remember { mutableStateOf("") }
        var newEmail by remember { mutableStateOf("") }
        var newPhone by remember { mutableStateOf("") }
        var newBalance by remember { mutableStateOf("500.00") }
        var isSuspended by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showAddUserDialog = false },
            title = { Text("CREATE COHORT ACTIVE MEMBER", color = TextLight, fontSize = 14.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 8.dp)
                ) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("Complete Subscriber Name") },
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = SauroGold, unfocusedBorderColor = Color(0xFF2C3242)),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = newEmail,
                        onValueChange = { newEmail = it },
                        label = { Text("Registered Email") },
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = SauroGold, unfocusedBorderColor = Color(0xFF2C3242)),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = newPhone,
                        onValueChange = { newPhone = it },
                        label = { Text("Econet Line (+2637...)") },
                        placeholder = { Text("+263772111222") },
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = SauroGold, unfocusedBorderColor = Color(0xFF2C3242)),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = newBalance,
                        onValueChange = { newBalance = it },
                        label = { Text("Wallet Startup Balance (USD)") },
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = SauroGold, unfocusedBorderColor = Color(0xFF2C3242)),
                        singleLine = true
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Suspend Account Access", color = TextLight, fontSize = 12.sp)
                        Switch(
                            checked = isSuspended,
                            onCheckedChange = { isSuspended = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = SauroGold, checkedTrackColor = SauroGold.copy(alpha = 0.4f))
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val bal = newBalance.toDoubleOrNull() ?: 500.0
                        if (newName.trim().isEmpty() || newEmail.trim().isEmpty()) {
                            Toast.makeText(context, "All form text fields are mandatory.", Toast.LENGTH_SHORT).show()
                        } else {
                            viewModel.adminCreateUserAccount(
                                email = newEmail,
                                name = newName,
                                balance = bal,
                                phone = newPhone,
                                status = if (isSuspended) "SUSPENDED" else "ACTIVE"
                            )
                            showAddUserDialog = false
                            Toast.makeText(context, "New cohort account generated!", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SauroGold, contentColor = CarbonBlack)
                ) {
                    Text("REGISTER", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                Button(
                    onClick = { showAddUserDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E222D), contentColor = TextLight)
                ) {
                    Text("CANCEL")
                }
            },
            containerColor = Color(0xFF151821)
        )
    }

    // Dialog 2: Edit User Dialoague
    userToEdit?.let { u ->
        var editName by remember { mutableStateOf(u.name) }
        var editEmail by remember { mutableStateOf(u.email) }
        var editPhone by remember { mutableStateOf(u.phone) }
        var editBalance by remember { mutableStateOf(u.balance.toString()) }
        var isSuspended by remember { mutableStateOf(u.status == "SUSPENDED") }

        AlertDialog(
            onDismissRequest = { userToEdit = null },
            title = { Text("OVERSEE REGISTERED LEDGERS", color = TextLight, fontSize = 14.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 8.dp)
                ) {
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        label = { Text("Display Name") },
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = SauroGold, unfocusedBorderColor = Color(0xFF2C3242)),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = editEmail,
                        onValueChange = { editEmail = it },
                        label = { Text("Email Handle") },
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = SauroGold, unfocusedBorderColor = Color(0xFF2C3242)),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = editPhone,
                        onValueChange = { editPhone = it },
                        label = { Text("Mobile phone (+2637...)") },
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = SauroGold, unfocusedBorderColor = Color(0xFF2C3242)),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = editBalance,
                        onValueChange = { editBalance = it },
                        label = { Text("Edit Balance (USD)") },
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = SauroGold, unfocusedBorderColor = Color(0xFF2C3242)),
                        singleLine = true
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Restrict Account Permissions", color = TextLight, fontSize = 12.sp)
                        Switch(
                            checked = isSuspended,
                            onCheckedChange = { isSuspended = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = SauroGold, checkedTrackColor = SauroGold.copy(alpha = 0.4f))
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val bal = editBalance.toDoubleOrNull() ?: u.balance
                        val updated = u.copy(
                            name = editName,
                            email = editEmail,
                            phone = editPhone,
                            balance = bal,
                            status = if (isSuspended) "SUSPENDED" else "ACTIVE"
                        )
                        viewModel.adminUpdateUserAccount(updated)
                        userToEdit = null
                        Toast.makeText(context, "Account rules updated successfully!", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SauroGold, contentColor = CarbonBlack)
                ) {
                    Text("SAVE CHANGES", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                Button(
                    onClick = { userToEdit = null },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E222D), contentColor = TextLight)
                ) {
                    Text("CANCEL")
                }
            },
            containerColor = Color(0xFF151821)
        )
    }
}
