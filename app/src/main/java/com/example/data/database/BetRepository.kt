package com.example.data.database

import android.content.Context
import androidx.room.Room
import kotlinx.coroutines.flow.Flow

class BetRepository(context: Context) {
    private val db = Room.databaseBuilder(
        context.applicationContext,
        AppDatabase::class.java, "sauro_bets_db"
    ).fallbackToDestructiveMigration().build()

    private val dao = db.dao()

    fun getWalletFlow(): Flow<UserWallet?> = dao.getWalletFlow()

    suspend fun checkAndInitializeWallet(startingBalance: Double = 1000.0) {
        if (dao.getWalletDirect() == null) {
            dao.insertWallet(UserWallet(balance = startingBalance))
        }
    }

    suspend fun updateWalletBalance(newBalance: Double) {
        val current = dao.getWalletDirect() ?: UserWallet(balance = 0.0)
        dao.insertWallet(current.copy(balance = newBalance))
    }

    suspend fun getWalletDirect(): UserWallet? = dao.getWalletDirect()

    fun getAllBetsFlow(): Flow<List<BetOrder>> = dao.getAllBetsFlow()

    suspend fun getPendingBets(): List<BetOrder> = dao.getPendingBets()

    suspend fun placeBet(bet: BetOrder) {
        dao.insertBet(bet)
    }

    suspend fun updateBet(bet: BetOrder) {
        dao.updateBet(bet)
    }

    fun getAllCardsFlow(): Flow<List<PaymentCard>> = dao.getAllCardsFlow()

    suspend fun addCard(card: PaymentCard) {
        dao.insertCard(card)
    }

    fun getAllTransactionsFlow(): Flow<List<TransactionHistory>> = dao.getAllTransactionsFlow()

    suspend fun addTransaction(transaction: TransactionHistory) {
        dao.insertTransaction(transaction)
    }

    // --- Administrative Operations ---

    fun getAllUserAccountsFlow(): Flow<List<UserAccount>> = dao.getAllUserAccountsFlow()

    suspend fun insertUserAccount(user: UserAccount) {
        dao.insertUserAccount(user)
    }

    suspend fun updateUserAccount(user: UserAccount) {
        dao.updateUserAccount(user)
    }

    suspend fun deleteUserAccount(id: Long) {
        dao.deleteUserAccount(id)
    }

    suspend fun getUserAccountDirect(id: Long): UserAccount? = dao.getUserAccountDirect(id)

    suspend fun getUserAccountsDirect(): List<UserAccount> = dao.getUserAccountsDirect()

    fun getAllEcoCashRequestsFlow(): Flow<List<EcoCashRequest>> = dao.getAllEcoCashRequestsFlow()

    suspend fun insertEcoCashRequest(request: EcoCashRequest) {
        dao.insertEcoCashRequest(request)
    }

    suspend fun updateEcoCashRequest(request: EcoCashRequest) {
        dao.updateEcoCashRequest(request)
    }

    fun getSiteSettingsFlow(): Flow<SiteSettings?> = dao.getSiteSettingsFlow()

    suspend fun getSiteSettingsDirect(): SiteSettings? = dao.getSiteSettingsDirect()

    suspend fun updateSiteSettings(settings: SiteSettings) {
        dao.insertSiteSettings(settings)
    }

    suspend fun checkAndInitializeAdminData(userEmail: String = "abelboroma33@gmail.com") {
        // Initialize simple settings
        if (dao.getSiteSettingsDirect() == null) {
            dao.insertSiteSettings(SiteSettings())
        }

        // Initialize user accounts if empty
        val accounts = dao.getUserAccountsDirect()
        if (accounts.isEmpty()) {
            dao.insertUserAccount(UserAccount(email = userEmail, name = "Abel Boroma", balance = 1000.0, status = "ACTIVE", phone = "+263781174299"))
            dao.insertUserAccount(UserAccount(email = "tendai.mhazo@sauro.zw", name = "Tendai Mhazo", balance = 350.00, status = "ACTIVE", phone = "+263772888999"))
            dao.insertUserAccount(UserAccount(email = "john.ndlovu@gmail.com", name = "John Ndlovu", balance = 50.00, status = "SUSPENDED", phone = "+263784111222"))
            dao.insertUserAccount(UserAccount(email = "nyasha.chigoro@outlook.com", name = "Nyasha Chigoro", balance = 2450.00, status = "ACTIVE", phone = "+263773444555"))
        }

        // Initialize mock EcoCash requests if empty
        val reqs = dao.getEcoCashRequestsDirect()
        if (reqs.isEmpty()) {
            dao.insertEcoCashRequest(EcoCashRequest(name = "Tendai Mhazo", phone = "+263772888999", amount = 120.0, type = "DEPOSIT", status = "PENDING"))
            dao.insertEcoCashRequest(EcoCashRequest(name = "John Ndlovu", phone = "+263784111222", amount = 30.0, type = "WITHDRAWAL", status = "PENDING"))
            dao.insertEcoCashRequest(EcoCashRequest(name = "Nyasha Chigoro", phone = "+263773444555", amount = 500.0, type = "DEPOSIT", status = "APPROVED"))
        }
    }
}
