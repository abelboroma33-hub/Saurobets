package com.example.data.database

import androidx.room.*
import kotlinx.coroutines.flow.Flow

// --- Room Entities ---

@Entity(tableName = "user_wallet")
data class UserWallet(
    @PrimaryKey val id: Int = 1,
    val balance: Double,
    val currency: String = "USD"
)

@Entity(tableName = "bet_orders")
data class BetOrder(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val matchId: String,
    val sport: String,
    val homeTeam: String,
    val awayTeam: String,
    val chosenOutcome: String, // "HOME", "AWAY", "DRAW"
    val odds: Double,
    val wagerAmount: Double,
    val potentialPayout: Double,
    val timestamp: Long = System.currentTimeMillis(),
    val status: String, // "PENDING", "WON", "LOST"
    val resolvedDescription: String = ""
)

@Entity(tableName = "payment_cards")
data class PaymentCard(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val holderName: String,
    val cardNumberMasked: String,
    val expiryDate: String,
    val cardBrand: String,
    val cardToken: String
)

@Entity(tableName = "transaction_history")
data class TransactionHistory(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val amount: Double,
    val type: String, // "DEPOSIT", "WITHDRAW"
    val timestamp: Long = System.currentTimeMillis(),
    val cardEnding: String,
    val referenceId: String,
    val status: String // "SUCCESS", "FAILED"
)

@Entity(tableName = "user_accounts")
data class UserAccount(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val email: String,
    val name: String,
    val balance: Double,
    val status: String = "ACTIVE", // "ACTIVE", "SUSPENDED"
    val phone: String = ""
)

@Entity(tableName = "ecocash_requests")
data class EcoCashRequest(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val phone: String,
    val amount: Double,
    val type: String, // "DEPOSIT", "WITHDRAWAL"
    val timestamp: Long = System.currentTimeMillis(),
    val status: String = "PENDING" // "PENDING", "APPROVED", "REJECTED"
)

@Entity(tableName = "site_settings")
data class SiteSettings(
    @PrimaryKey val id: Int = 1,
    val autoApproveEcoCash: Boolean = false,
    val oddsMultiplier: Double = 1.0,
    val systemPaused: Boolean = false,
    val minWager: Double = 1.0
)

// --- DAO Interface ---

@Dao
interface BetDao {
    @Query("SELECT * FROM user_wallet WHERE id = 1")
    fun getWalletFlow(): Flow<UserWallet?>

    @Query("SELECT * FROM user_wallet WHERE id = 1")
    suspend fun getWalletDirect(): UserWallet?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWallet(wallet: UserWallet)

    @Query("SELECT * FROM bet_orders ORDER BY timestamp DESC")
    fun getAllBetsFlow(): Flow<List<BetOrder>>

    @Query("SELECT * FROM bet_orders WHERE status = 'PENDING'")
    suspend fun getPendingBets(): List<BetOrder>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBet(bet: BetOrder)

    @Update
    suspend fun updateBet(bet: BetOrder)

    @Query("SELECT * FROM payment_cards")
    fun getAllCardsFlow(): Flow<List<PaymentCard>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCard(card: PaymentCard)

    @Query("SELECT * FROM transaction_history ORDER BY timestamp DESC")
    fun getAllTransactionsFlow(): Flow<List<TransactionHistory>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: TransactionHistory)

    // User Accounts administrative operations
    @Query("SELECT * FROM user_accounts ORDER BY id ASC")
    fun getAllUserAccountsFlow(): Flow<List<UserAccount>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUserAccount(user: UserAccount)

    @Update
    suspend fun updateUserAccount(user: UserAccount)

    @Query("DELETE FROM user_accounts WHERE id = :id")
    suspend fun deleteUserAccount(id: Long)

    @Query("SELECT * FROM user_accounts WHERE id = :id")
    suspend fun getUserAccountDirect(id: Long): UserAccount?

    @Query("SELECT * FROM user_accounts")
    suspend fun getUserAccountsDirect(): List<UserAccount>

    // EcoCash Requests administrative operations
    @Query("SELECT * FROM ecocash_requests ORDER BY timestamp DESC")
    fun getAllEcoCashRequestsFlow(): Flow<List<EcoCashRequest>>

    @Query("SELECT * FROM ecocash_requests")
    suspend fun getEcoCashRequestsDirect(): List<EcoCashRequest>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEcoCashRequest(request: EcoCashRequest)

    @Update
    suspend fun updateEcoCashRequest(request: EcoCashRequest)

    // Site Settings administrative operations
    @Query("SELECT * FROM site_settings WHERE id = 1")
    fun getSiteSettingsFlow(): Flow<SiteSettings?>

    @Query("SELECT * FROM site_settings WHERE id = 1")
    suspend fun getSiteSettingsDirect(): SiteSettings?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSiteSettings(settings: SiteSettings)
}

// --- AppDatabase class ---

@Database(
    entities = [
        UserWallet::class,
        BetOrder::class,
        PaymentCard::class,
        TransactionHistory::class,
        UserAccount::class,
        EcoCashRequest::class,
        SiteSettings::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): BetDao
}
