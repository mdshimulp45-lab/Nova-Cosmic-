package com.example.data.backup

import com.example.data.model.CustomerEntity
import com.example.data.model.TransactionEntity
import com.example.data.model.TransactionType
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi

@JsonClass(generateAdapter = true)
data class BackupPayload(
    val version: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val customers: List<BackupCustomer>,
    val transactions: List<BackupTransaction>
)

@JsonClass(generateAdapter = true)
data class BackupCustomer(
    val id: Long,
    val name: String,
    val phone: String,
    val createdAt: Long
)

@JsonClass(generateAdapter = true)
data class BackupTransaction(
    val id: Long,
    val customerId: Long,
    val type: String,
    val amount: Double,
    val timestamp: Long,
    val note: String
)

class BackupManager(
    moshi: Moshi = Moshi.Builder().build()
) {
    private val adapter = moshi.adapter(BackupPayload::class.java).indent("  ")

    fun encodeBackup(
        customers: List<CustomerEntity>,
        transactions: List<TransactionEntity>,
        exportedAt: Long = System.currentTimeMillis()
    ): String {
        val payload = BackupPayload(
            version = 1,
            exportedAt = exportedAt,
            customers = customers.map {
                BackupCustomer(
                    id = it.id,
                    name = it.name,
                    phone = it.phone,
                    createdAt = it.createdAt
                )
            },
            transactions = transactions.map {
                BackupTransaction(
                    id = it.id,
                    customerId = it.customerId,
                    type = it.type.name,
                    amount = it.amount,
                    timestamp = it.timestamp,
                    note = it.note
                )
            }
        )
        return adapter.toJson(payload)
    }

    fun decodeBackup(json: String): BackupPayload {
        val trimmed = json.trim()
        require(trimmed.isNotEmpty()) { "Backup JSON is empty" }
        val parsed = adapter.fromJson(trimmed)
            ?: throw IllegalArgumentException("Invalid backup format")
        val validCustomerIds = parsed.customers
            .filter { it.id > 0 && it.name.isNotBlank() }
            .map { it.id }
            .toSet()

        val validCustomers = parsed.customers.filter { it.id > 0 && it.name.isNotBlank() }
        val validTransactions = parsed.transactions.filter { tx ->
            tx.customerId in validCustomerIds &&
                tx.amount > 0.0 &&
                TransactionType.entries.any { it.name == tx.type }
        }
        return parsed.copy(
            customers = validCustomers,
            transactions = validTransactions
        )
    }
}
