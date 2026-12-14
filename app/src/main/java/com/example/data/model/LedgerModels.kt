package com.example.data.model

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

enum class TransactionType {
    CREDIT, // বাকি দিলাম
    PAYMENT // টাকা পেলাম
}

@Entity(tableName = "customers")
data class CustomerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phone: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = CustomerEntity::class,
            parentColumns = ["id"],
            childColumns = ["customerId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["customerId"]),
        Index(value = ["timestamp"])
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val customerId: Long,
    val type: TransactionType,
    val amount: Double,
    val timestamp: Long,
    val note: String = ""
)

data class CustomerWithTransactions(
    @Embedded val customer: CustomerEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "customerId"
    )
    val transactions: List<TransactionEntity>
)

data class CustomerLedgerSummary(
    val customer: CustomerEntity,
    val totalCredit: Double,
    val totalPayment: Double,
    val transactionCount: Int,
    val lastActivityAt: Long
) {
    val currentDue: Double get() = totalCredit - totalPayment
}
