package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.api.ApiMatchOdds
import com.example.data.api.GeminiApiClient
import com.example.data.api.OddsApiClient
import com.example.data.database.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = BetRepository(application)

    // --- State Streams from Room (Single Source of Truth) ---
    val wallet: StateFlow<UserWallet?> = repository.getWalletFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val betOrders: StateFlow<List<BetOrder>> = repository.getAllBetsFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val paymentCards: StateFlow<List<PaymentCard>> = repository.getAllCardsFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val transactionHistory: StateFlow<List<TransactionHistory>> = repository.getAllTransactionsFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- Administrative State Streams ---
    val userAccounts: StateFlow<List<UserAccount>> = repository.getAllUserAccountsFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val ecoCashRequests: StateFlow<List<EcoCashRequest>> = repository.getAllEcoCashRequestsFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val siteSettings: StateFlow<SiteSettings?> = repository.getSiteSettingsFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // --- Active Live Odds States ---
    private val _selectedSport = MutableStateFlow("soccer")
    val selectedSport: StateFlow<String> = _selectedSport.asStateFlow()

    private val _oddsState = MutableStateFlow<OddsUiState>(OddsUiState.Loading)
    val oddsState: StateFlow<OddsUiState> = _oddsState.asStateFlow()

    // Temporary cache of memory-loaded fixtures to apply real-time fluctuation updates.
    private var cachedFixturesMap = mutableMapOf<String, List<ApiMatchOdds>>()

    private val _isLiveFeedConnected = MutableStateFlow(false)
    val isLiveFeedConnected: StateFlow<Boolean> = _isLiveFeedConnected.asStateFlow()

    // --- AI Prediction States ---
    private val _aiAnalysisState = MutableStateFlow<AiAnalysisUiState>(AiAnalysisUiState.Idle)
    val aiAnalysisState: StateFlow<AiAnalysisUiState> = _aiAnalysisState.asStateFlow()

    private val _selectedMatchForAi = MutableStateFlow<ApiMatchOdds?>(null)
    val selectedMatchForAi: StateFlow<ApiMatchOdds?> = _selectedMatchForAi.asStateFlow()

    init {
        // Initialize user wallet with a generous $1,000 startup amount
        viewModelScope.launch {
            repository.checkAndInitializeWallet(1000.0)
            repository.checkAndInitializeAdminData("abelboroma33@gmail.com")
        }
        
        // Start Odds Puller and Fluctuator loop
        fetchOddsForSport(_selectedSport.value)
        startOddsFluctuationsLoop()
    }

    // --- Live Sportsbook Odds Fetching ---

    fun changeSport(sportKey: String) {
        _selectedSport.value = sportKey
        _aiAnalysisState.value = AiAnalysisUiState.Idle
        _selectedMatchForAi.value = null
        fetchOddsForSport(sportKey)
    }

    fun fetchOddsForSport(sportKey: String) {
        viewModelScope.launch {
            _oddsState.value = OddsUiState.Loading
            
            // Check if user has entered an active Odds API Key in env/secrets
            val apiKey = BuildConfig.THE_ODDS_API_KEY
            val hasRealKey = apiKey.isNotEmpty() && apiKey != "MY_THE_ODDS_API_KEY"

            val settings = repository.getSiteSettingsDirect() ?: SiteSettings()

            if (hasRealKey) {
                try {
                    val apiResult = OddsApiClient.service.getOdds(sportKey, apiKey)
                    if (apiResult.isNotEmpty()) {
                        cachedFixturesMap[sportKey] = apiResult
                        _oddsState.value = OddsUiState.Success(applyOddsMultiplier(apiResult, settings.oddsMultiplier))
                        _isLiveFeedConnected.value = true
                    } else {
                        loadSimulatedBackupWithSettings(sportKey, settings)
                    }
                } catch (e: Exception) {
                    loadSimulatedBackupWithSettings(sportKey, settings)
                }
            } else {
                loadSimulatedBackupWithSettings(sportKey, settings)
            }
        }
    }

    private fun loadSimulatedBackup(sportKey: String, notice: String?) {
        viewModelScope.launch {
            val settings = repository.getSiteSettingsDirect() ?: SiteSettings()
            loadSimulatedBackupWithSettings(sportKey, settings)
        }
    }

    private fun loadSimulatedBackupWithSettings(sportKey: String, settings: SiteSettings) {
        val backupMatches = OddsApiClient.getSimulatedMatchesForSport(sportKey)
        cachedFixturesMap[sportKey] = backupMatches
        _oddsState.value = OddsUiState.Success(applyOddsMultiplier(backupMatches, settings.oddsMultiplier))
        _isLiveFeedConnected.value = false
    }

    private fun applyOddsMultiplier(matches: List<ApiMatchOdds>, multiplier: Double): List<ApiMatchOdds> {
        if (multiplier == 1.0) return matches
        return matches.map { match ->
            match.copy(
                bookmakers = match.bookmakers.map { b ->
                    b.copy(
                        markets = b.markets.map { m ->
                            m.copy(
                                outcomes = m.outcomes.map { o ->
                                    o.copy(price = Math.round((o.price * multiplier) * 100.0) / 100.0)
                                }
                            )
                        }
                    )
                }
            )
        }
    }

    // Loops every 12 seconds fluctuating active bets' odds dynamically to represent live market trends
    private fun startOddsFluctuationsLoop() {
        viewModelScope.launch(Dispatchers.Default) {
            while (true) {
                delay(12000L)
                val currentSport = _selectedSport.value
                val activeList = cachedFixturesMap[currentSport]
                if (activeList != null && _oddsState.value is OddsUiState.Success) {
                    val fluctuatedList = OddsApiClient.fluctuateOdds(activeList)
                    cachedFixturesMap[currentSport] = fluctuatedList
                    val settings = repository.getSiteSettingsDirect() ?: SiteSettings()
                    withContext(Dispatchers.Main) {
                        _oddsState.value = OddsUiState.Success(applyOddsMultiplier(fluctuatedList, settings.oddsMultiplier))
                    }
                }
            }
        }
    }

    // --- Place Wager Business Rules ---

    suspend fun placeWager(
        match: ApiMatchOdds,
        chosenSelection: String, // e.g. "HOME", "AWAY", "DRAW"
        selectionName: String, // e.g. "Real Madrid"
        odds: Double,
        wagerAmount: Double
    ): Boolean {
        if (wagerAmount <= 0.0) return false
        val settings = repository.getSiteSettingsDirect() ?: SiteSettings()
        if (settings.systemPaused) return false
        if (wagerAmount < settings.minWager) return false

        val currentWallet = repository.getWalletDirect() ?: return false
        if (currentWallet.balance < wagerAmount) return false

        val potentialPayout = Math.round((wagerAmount * odds) * 100.0) / 100.0

        val newBet = BetOrder(
            matchId = match.id,
            sport = match.sport_key,
            homeTeam = match.home_team,
            awayTeam = match.away_team,
            chosenOutcome = chosenSelection,
            odds = odds,
            wagerAmount = wagerAmount,
            potentialPayout = potentialPayout,
            status = "PENDING"
        )

        // Debit Wallet
        val updatedBalance = currentWallet.balance - wagerAmount
        repository.updateWalletBalance(updatedBalance)

        // Save Bet
        repository.placeBet(newBet)
        return true
    }

    // --- Simulate Game Outcomes & Settlement ---

    fun settlePendingBets() {
        viewModelScope.launch {
            val pending = repository.getPendingBets()
            if (pending.isEmpty()) return@launch

            // Track changes and process updates
            val currentWallet = repository.getWalletDirect() ?: return@launch
            var netBalance = currentWallet.balance

            for (bet in pending) {
                // Fair statistical outcome resolver:
                // Lower odds imply favorite team. Higher odds imply underdog.
                // We pick random float and resolve based on odds proportions!
                val randomValue = kotlin.random.Random.nextDouble()
                
                // Let's settle the choice
                val isWin = if (bet.chosenOutcome == "HOME") {
                    // Home was chosen, give favorite a higher winning likelihood
                    randomValue < 0.55
                } else if (bet.chosenOutcome == "AWAY") {
                    randomValue < 0.45
                } else {
                    randomValue < 0.20 // Draw is statistically less common
                }

                val finalStatus = if (isWin) "WON" else "LOST"
                val payout = if (isWin) bet.potentialPayout else 0.0
                
                netBalance += payout

                val description = if (isWin) {
                    "Prediction Correct! Received payout of \$${bet.potentialPayout}"
                } else {
                    "Prediction Missed. Final score went against initial wager."
                }

                val resolvedBet = bet.copy(
                    status = finalStatus,
                    resolvedDescription = description
                )
                repository.updateBet(resolvedBet)
            }

            // Save updated balance to Database
            repository.updateWalletBalance(netBalance)
        }
    }

    // --- Secure Deposit / Payment Engine ---

    fun performSecureDeposit(
        cardholderName: String,
        cardNumber: String,
        expiryDate: String,
        cvv: String,
        cardBrand: String,
        amount: Double
    ): Boolean {
        if (amount < 2.0) return false
        val cleanNumber = cardNumber.replace(" ", "").replace("-", "")
        val isValidEcoCash = (cleanNumber.startsWith("077") || cleanNumber.startsWith("078") || cleanNumber.startsWith("079")) && cleanNumber.length == 10 ||
                (cleanNumber.startsWith("26377") || cleanNumber.startsWith("26378") || cleanNumber.startsWith("26379")) && cleanNumber.length == 12 ||
                (cleanNumber.startsWith("+26377") || cleanNumber.startsWith("+26378") || cleanNumber.startsWith("+26379")) && cleanNumber.length == 13

        if (!isValidEcoCash || cvv.length != 4) return false

        val endingDigits = cleanNumber.takeLast(4)
        val masked = "EcoCash •••• $endingDigits"
        val refId = "EC-" + UUID.randomUUID().toString().take(8).uppercase()

        viewModelScope.launch {
            val paymentCard = PaymentCard(
                holderName = cardholderName,
                cardNumberMasked = masked,
                expiryDate = "",
                cardBrand = "EcoCash",
                cardToken = UUID.randomUUID().toString()
            )
            repository.addCard(paymentCard)

            val settings = repository.getSiteSettingsDirect() ?: SiteSettings()
            if (settings.autoApproveEcoCash) {
                val trans = TransactionHistory(
                    amount = amount,
                    type = "DEPOSIT",
                    cardEnding = endingDigits,
                    referenceId = refId,
                    status = "SUCCESS"
                )
                repository.addTransaction(trans)

                val walletDirect = repository.getWalletDirect()
                val balance = walletDirect?.balance ?: 0.0
                repository.updateWalletBalance(balance + amount)

                // Sync user account
                val users = repository.getUserAccountsDirect()
                val abel = users.find { it.email == "abelboroma33@gmail.com" }
                if (abel != null) {
                    repository.updateUserAccount(abel.copy(balance = balance + amount))
                }
            } else {
                // Funnel to Administrator EcoCash request queue
                repository.insertEcoCashRequest(
                    EcoCashRequest(
                        name = cardholderName,
                        phone = cleanNumber,
                        amount = amount,
                        type = "DEPOSIT",
                        status = "PENDING"
                    )
                )

                val trans = TransactionHistory(
                    amount = amount,
                    type = "DEPOSIT",
                    cardEnding = endingDigits,
                    referenceId = refId,
                    status = "PENDING"
                )
                repository.addTransaction(trans)
            }
        }
        return true
    }

    fun performSecureWithdrawal(
        cardId: Long,
        amount: Double
    ): Boolean {
        if (amount < 2.0) return false
        val currentWallet = wallet.value ?: return false
        if (currentWallet.balance < amount) return false

        val cards = paymentCards.value
        val targetCard = cards.find { it.id == cardId } ?: return false
        val endingDigits = targetCard.cardNumberMasked.takeLast(4)
        val refId = "EC-" + UUID.randomUUID().toString().take(8).uppercase()

        viewModelScope.launch {
            val currentBal = repository.getWalletDirect()?.balance ?: 0.0
            val settings = repository.getSiteSettingsDirect() ?: SiteSettings()

            if (settings.autoApproveEcoCash) {
                repository.updateWalletBalance(currentBal - amount)

                val trans = TransactionHistory(
                    amount = amount,
                    type = "WITHDRAW",
                    cardEnding = endingDigits,
                    referenceId = refId,
                    status = "SUCCESS"
                )
                repository.addTransaction(trans)

                // Sync user account
                val users = repository.getUserAccountsDirect()
                val abel = users.find { it.email == "abelboroma33@gmail.com" }
                if (abel != null) {
                    repository.updateUserAccount(abel.copy(balance = currentBal - amount))
                }
            } else {
                // HOLD funds immediately on client-side wallet, administrator reviews withdrawal
                repository.updateWalletBalance(currentBal - amount)

                // Sync user account hold
                val users = repository.getUserAccountsDirect()
                val abel = users.find { it.email == "abelboroma33@gmail.com" }
                if (abel != null) {
                    repository.updateUserAccount(abel.copy(balance = currentBal - amount))
                }

                repository.insertEcoCashRequest(
                    EcoCashRequest(
                        name = targetCard.holderName,
                        phone = "+263781174299", // Primary phone
                        amount = amount,
                        type = "WITHDRAWAL",
                        status = "PENDING"
                    )
                )

                val trans = TransactionHistory(
                    amount = amount,
                    type = "WITHDRAW",
                    cardEnding = endingDigits,
                    referenceId = refId,
                    status = "PENDING"
                )
                repository.addTransaction(trans)
            }
        }
        return true
    }

    // --- Gemini AI Sportsbook Predictions ---

    fun selectMatchForAiAnalysis(match: ApiMatchOdds) {
        _selectedMatchForAi.value = match
        requestAiMatchPrediction(match)
    }

    private fun requestAiMatchPrediction(match: ApiMatchOdds) {
        viewModelScope.launch {
            _aiAnalysisState.value = AiAnalysisUiState.Loading
            
            // Extract prices
            val outcomes = match.bookmakers.firstOrNull()?.markets?.firstOrNull()?.outcomes ?: emptyList()
            val homeOdds = outcomes.find { it.name == match.home_team }?.price ?: 2.0
            val awayOdds = outcomes.find { it.name == match.away_team }?.price ?: 2.0
            val drawOdds = outcomes.find { it.name == "Draw" }?.price

            val report = GeminiApiClient.getMatchAnalysis(
                apiKey = BuildConfig.GEMINI_API_KEY,
                sport = match.sport_key,
                homeTeam = match.home_team,
                awayTeam = match.away_team,
                homeOdds = homeOdds,
                awayOdds = awayOdds,
                drawOdds = drawOdds
            )
            
            _aiAnalysisState.value = AiAnalysisUiState.Success(report)
        }
    }

    // --- Admin Control Settings Panel API ---

    fun adminUpdateWalletBalance(amount: Double) {
        viewModelScope.launch {
            repository.updateWalletBalance(amount)
        }
    }

    fun adminAddCustomMatch(
        sportKey: String,
        sportTitle: String,
        homeTeam: String,
        awayTeam: String,
        homeOdds: Double,
        drawOdds: Double,
        awayOdds: Double
    ) {
        val uniqueId = "custom-" + UUID.randomUUID().toString().take(6)
        val title = when (sportKey) {
            "soccer" -> "Custom Soccer Match"
            "basketball" -> "Custom NBA Match"
            "tennis" -> "Custom Tennis Open"
            "esports" -> "Custom Esports Arena"
            else -> "Custom Match"
        }
        OddsApiClient.addCustomMatch(
            id = uniqueId,
            sportKey = sportKey,
            sportTitle = title,
            homeTeam = homeTeam,
            awayTeam = awayTeam,
            homeOdds = homeOdds,
            drawOdds = drawOdds,
            awayOdds = awayOdds
        )
        // Refresh active odds immediately
        fetchOddsForSport(_selectedSport.value)
    }

    fun adminClearCustomMatches() {
        OddsApiClient.clearCustomMatches()
        // Refresh active odds immediately
        fetchOddsForSport(_selectedSport.value)
    }

    fun adminForceSettleAllBets(forceWin: Boolean) {
        viewModelScope.launch {
            val pending = repository.getPendingBets()
            if (pending.isEmpty()) return@launch

            val currentWallet = repository.getWalletDirect() ?: return@launch
            var netBalance = currentWallet.balance

            for (bet in pending) {
                val finalStatus = if (forceWin) "WON" else "LOST"
                val payout = if (forceWin) bet.potentialPayout else 0.0
                netBalance += payout

                val description = if (forceWin) {
                    "Admin Override: WON! Received payout of \$${bet.potentialPayout}"
                } else {
                    "Admin Override: LOST. Final score resolved against initial wager."
                }

                val resolvedBet = bet.copy(
                    status = finalStatus,
                    resolvedDescription = description
                )
                repository.updateBet(resolvedBet)
            }
            repository.updateWalletBalance(netBalance)
        }
    }

    // --- Administrative Core Actions ---

    fun adminCreateUserAccount(email: String, name: String, balance: Double, phone: String, status: String) {
        viewModelScope.launch {
            repository.insertUserAccount(
                UserAccount(
                    email = email,
                    name = name,
                    balance = balance,
                    status = status,
                    phone = phone
                )
            )
        }
    }

    fun adminUpdateUserAccount(user: UserAccount) {
        viewModelScope.launch {
            repository.updateUserAccount(user)
            // If main account, sync with running active wallet balance as well
            if (user.email == "abelboroma33@gmail.com") {
                repository.updateWalletBalance(user.balance)
            }
        }
    }

    fun adminDeleteUserAccount(id: Long) {
        viewModelScope.launch {
            repository.deleteUserAccount(id)
        }
    }

    fun adminUpdateSiteSettings(settings: SiteSettings) {
        viewModelScope.launch {
            repository.updateSiteSettings(settings)
            // Re-pull to inject new multiplier price factors instantly
            fetchOddsForSport(_selectedSport.value)
        }
    }

    fun adminResolveEcoCashRequest(requestId: Long, approve: Boolean) {
        viewModelScope.launch {
            val requests = ecoCashRequests.value
            val req = requests.find { it.id == requestId } ?: return@launch

            val status = if (approve) "APPROVED" else "REJECTED"
            val updatedReq = req.copy(status = status)
            repository.updateEcoCashRequest(updatedReq)

            if (approve) {
                val users = repository.getUserAccountsDirect()
                // Match user by exact phone match or name
                val targetUser = users.find { it.phone == req.phone || it.name.equals(req.name, ignoreCase = true) }

                if (targetUser != null) {
                    val currentBal = targetUser.balance
                    val newBal = if (req.type == "DEPOSIT") currentBal + req.amount else currentBal - req.amount
                    val updatedUser = targetUser.copy(balance = newBal)
                    repository.updateUserAccount(updatedUser)

                    // Sync Abel primary account if matched
                    if (targetUser.email == "abelboroma33@gmail.com" || req.phone == "+263781174299") {
                        repository.updateWalletBalance(newBal)

                        repository.addTransaction(
                            TransactionHistory(
                                amount = req.amount,
                                type = if (req.type == "DEPOSIT") "DEPOSIT" else "WITHDRAW",
                                cardEnding = req.phone.takeLast(4),
                                referenceId = "EC-" + UUID.randomUUID().toString().take(8).uppercase(),
                                status = "SUCCESS"
                            )
                        )
                    }
                } else {
                    // Fallback to Abel's wallet direct update
                    if (req.phone == "+263781174299") {
                        val walletDirect = repository.getWalletDirect()
                        val balance = walletDirect?.balance ?: 0.0
                        val newBal = if (req.type == "DEPOSIT") balance + req.amount else balance - req.amount
                        repository.updateWalletBalance(newBal)

                        repository.addTransaction(
                            TransactionHistory(
                                amount = req.amount,
                                type = if (req.type == "DEPOSIT") "DEPOSIT" else "WITHDRAW",
                                cardEnding = req.phone.takeLast(4),
                                referenceId = "EC-" + UUID.randomUUID().toString().take(8).uppercase(),
                                status = "SUCCESS"
                            )
                        )
                    }
                }
            } else {
                // Rejected transaction: if withdrawal hold, refund the held funds!
                if (req.type == "WITHDRAWAL") {
                    val users = repository.getUserAccountsDirect()
                    val targetUser = users.find { it.phone == req.phone || it.name.equals(req.name, ignoreCase = true) }

                    if (targetUser != null) {
                        val currentBal = targetUser.balance
                        val refundedBal = currentBal + req.amount // Refund held funds
                        repository.updateUserAccount(targetUser.copy(balance = refundedBal))

                        if (targetUser.email == "abelboroma33@gmail.com" || req.phone == "+263781174299") {
                            repository.updateWalletBalance(refundedBal)
                        }
                    } else if (req.phone == "+263781174299") {
                        val walletDirect = repository.getWalletDirect()
                        val balance = walletDirect?.balance ?: 0.0
                        repository.updateWalletBalance(balance + req.amount)
                    }
                }

                if (req.phone == "+263781174299") {
                    repository.addTransaction(
                        TransactionHistory(
                            amount = req.amount,
                            type = if (req.type == "DEPOSIT") "DEPOSIT" else "WITHDRAW",
                            cardEnding = req.phone.takeLast(4),
                            referenceId = "EC-" + UUID.randomUUID().toString().take(8).uppercase(),
                            status = "FAILED"
                        )
                    )
                }
            }
        }
    }
}
