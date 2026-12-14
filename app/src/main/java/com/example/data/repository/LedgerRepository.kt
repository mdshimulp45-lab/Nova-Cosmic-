package com.example.data.repository

import android.content.Context
import com.example.data.backup.BackupManager
import com.example.data.backup.BackupPayload
import com.example.data.local.LedgerDao
import com.example.data.model.CustomerEntity
import com.example.data.model.CustomerWithTransactions
import com.example.data.model.TransactionEntity
import com.example.data.model.TransactionType
import kotlinx.coroutines.flow.Flow
import java.util.Calendar

interface SeedFlagStore {
    fun isSampleSeeded(): Boolean
    fun markSampleSeeded()
}

class SharedPreferencesSeedFlagStore(context: Context) : SeedFlagStore {
    private val prefs by lazy {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    override fun isSampleSeeded(): Boolean = prefs.getBoolean(KEY_SAMPLE_SEEDED, false)

    override fun markSampleSeeded() {
        prefs.edit().putBoolean(KEY_SAMPLE_SEEDED, true).apply()
    }

    companion object {
        private const val PREFS_NAME = "bakir_khata_prefs"
        private const val KEY_SAMPLE_SEEDED = "sample_seeded"
    }
}

class LedgerRepository(
    private val ledgerDao: LedgerDao,
    private val seedFlagStore: SeedFlagStore,
    private val backupManager: BackupManager = BackupManager()
) {
    constructor(
        ledgerDao: LedgerDao,
        context: Context,
        backupManager: BackupManager = BackupManager()
    ) : this(
        ledgerDao = ledgerDao,
        seedFlagStore = SharedPreferencesSeedFlagStore(context),
        backupManager = backupManager
    )

    fun observeCustomersWithTransactions(): Flow<List<CustomerWithTransactions>> =
        ledgerDao.observeCustomersWithTransactions()

    fun observeCustomerWithTransactions(customerId: Long): Flow<CustomerWithTransactions?> =
        ledgerDao.observeCustomerWithTransactions(customerId)

    suspend fun ensureSampleDataSeeded() {
        if (seedFlagStore.isSampleSeeded()) return
        if (ledgerDao.getCustomerCount() == 0) {
            seedSampleCustomers()
        }
        seedFlagStore.markSampleSeeded()
    }

    private suspend fun seedSampleCustomers() {
        val now = System.currentTimeMillis()
        val oneDayMs = 24L * 60L * 60L * 1000L
        val todayNoon = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 11)
            set(Calendar.MINUTE, 30)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val karimId = ledgerDao.insertCustomer(
            CustomerEntity(
                name = "মোঃ করিম মিয়া",
                phone = "01712345678",
                createdAt = now - 5 * oneDayMs
            )
        )
        val rahimaId = ledgerDao.insertCustomer(
            CustomerEntity(
                name = "রহিমা বেগম",
                phone = "01819876543",
                createdAt = now - 4 * oneDayMs
            )
        )
        val jamalId = ledgerDao.insertCustomer(
            CustomerEntity(
                name = "জামাল উদ্দিন",
                phone = "01911223344",
                createdAt = now - 4 * oneDayMs
            )
        )
        val sumonId = ledgerDao.insertCustomer(
            CustomerEntity(
                name = "সুমন আহমেদ",
                phone = "01677889900",
                createdAt = now - 3 * oneDayMs
            )
        )
        val kashemId = ledgerDao.insertCustomer(
            CustomerEntity(
                name = "হাজী আবুল কাশেম",
                phone = "01555667788",
                createdAt = now - 6 * oneDayMs
            )
        )

        val sampleTransactions = listOf(
            // মোঃ করিম মিয়া (মোট বাকি: ২,৮০০)
            TransactionEntity(
                customerId = karimId,
                type = TransactionType.CREDIT,
                amount = 2450.0,
                timestamp = todayNoon - oneDayMs,
                note = "চাল, ডাল ও সয়াবিন তেল"
            ),
            TransactionEntity(
                customerId = karimId,
                type = TransactionType.CREDIT,
                amount = 850.0,
                timestamp = todayNoon - 60 * 60 * 1000L,
                note = "চিনি ও চা পাতা"
            ),
            TransactionEntity(
                customerId = karimId,
                type = TransactionType.PAYMENT,
                amount = 500.0,
                timestamp = todayNoon,
                note = "আংশিক নগদ পরিশোধ"
            ),

            // রহিমা বেগম (মোট বাকি: ২,০০০)
            TransactionEntity(
                customerId = rahimaId,
                type = TransactionType.CREDIT,
                amount = 1600.0,
                timestamp = todayNoon - 2 * oneDayMs,
                note = "আটা, লবণ ও কাপড়ের সাবান"
            ),
            TransactionEntity(
                customerId = rahimaId,
                type = TransactionType.CREDIT,
                amount = 400.0,
                timestamp = todayNoon - 30 * 60 * 1000L,
                note = "গুঁড়ো দুধ ও বিস্কুট"
            ),

            // জামাল উদ্দিন (মোট বাকি: ১,২০০)
            TransactionEntity(
                customerId = jamalId,
                type = TransactionType.CREDIT,
                amount = 3200.0,
                timestamp = todayNoon - 3 * oneDayMs,
                note = "৫ লিটার তেল ও মসলাপাতি"
            ),
            TransactionEntity(
                customerId = jamalId,
                type = TransactionType.PAYMENT,
                amount = 2000.0,
                timestamp = todayNoon + 15 * 60 * 1000L,
                note = "নগদ জমা"
            ),

            // সুমন আহমেদ (মোট বাকি: ৯০০)
            TransactionEntity(
                customerId = sumonId,
                type = TransactionType.CREDIT,
                amount = 750.0,
                timestamp = todayNoon - oneDayMs,
                note = "নাস্তা ও চানাচুর"
            ),
            TransactionEntity(
                customerId = sumonId,
                type = TransactionType.CREDIT,
                amount = 150.0,
                timestamp = todayNoon - 2 * 60 * 60 * 1000L,
                note = "খাতা ও কলম"
            ),

            // হাজী আবুল কাশেম (মোট বাকি: ০ - পরিশোধিত)
            TransactionEntity(
                customerId = kashemId,
                type = TransactionType.CREDIT,
                amount = 1000.0,
                timestamp = todayNoon - 4 * oneDayMs,
                note = "মুদি সদাই"
            ),
            TransactionEntity(
                customerId = kashemId,
                type = TransactionType.PAYMENT,
                amount = 1000.0,
                timestamp = todayNoon - oneDayMs,
                note = "সম্পূর্ণ পরিশোধ"
            )
        )
        ledgerDao.insertTransactions(sampleTransactions)
    }

    suspend fun addCustomer(name: String, phone: String): Long {
        return ledgerDao.insertCustomer(
            CustomerEntity(
                name = name.trim(),
                phone = phone.trim()
            )
        )
    }

    suspend fun updateCustomer(customer: CustomerEntity, name: String, phone: String) {
        ledgerDao.updateCustomer(
            customer.copy(
                name = name.trim(),
                phone = phone.trim()
            )
        )
    }

    suspend fun deleteCustomer(customerId: Long) {
        ledgerDao.deleteCustomerById(customerId)
    }

    suspend fun addTransaction(
        customerId: Long,
        type: TransactionType,
        amount: Double,
        timestamp: Long,
        note: String
    ) {
        ledgerDao.insertTransaction(
            TransactionEntity(
                customerId = customerId,
                type = type,
                amount = amount,
                timestamp = timestamp,
                note = note.trim()
            )
        )
    }

    suspend fun deleteTransaction(transactionId: Long) {
        ledgerDao.deleteTransactionById(transactionId)
    }

    suspend fun exportBackupToJson(): String {
        val customers = ledgerDao.getAllCustomersOnce()
        val transactions = ledgerDao.getAllTransactionsOnce()
        return backupManager.encodeBackup(customers, transactions)
    }

    fun parseBackupJson(json: String): BackupPayload {
        return backupManager.decodeBackup(json)
    }

    suspend fun restoreFromBackup(payload: BackupPayload) {
        val customers = payload.customers.map {
            CustomerEntity(
                id = it.id,
                name = it.name.trim(),
                phone = it.phone.trim(),
                createdAt = it.createdAt
            )
        }
        val transactions = payload.transactions.map {
            TransactionEntity(
                id = it.id,
                customerId = it.customerId,
                type = TransactionType.valueOf(it.type),
                amount = it.amount,
                timestamp = it.timestamp,
                note = it.note.trim()
            )
        }
        ledgerDao.replaceAllData(customers, transactions)
        seedFlagStore.markSampleSeeded()
    }
}
