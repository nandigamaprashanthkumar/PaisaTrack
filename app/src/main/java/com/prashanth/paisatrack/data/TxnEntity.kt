package com.prashanth.paisatrack.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One parsed transaction. `dedupeKey` prevents the same SMS being counted twice
 * (e.g. when the inbox import and the live receiver both see a message).
 */
@Entity(
    tableName = "transactions",
    indices = [Index(value = ["dedupeKey"], unique = true)]
)
data class TxnEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amount: Double,
    val type: String,            // DEBIT / CREDIT
    val account: String,         // XX1234 or Unknown
    val counterparty: String,
    val category: String,
    val balance: Double?,        // available balance if the SMS reported one
    val isCard: Boolean,
    val isTransfer: Boolean = false,   // internal move between the user's own accounts
    val sender: String,          // SMS sender id, e.g. HDFCBK
    val rawBody: String,
    val timestamp: Long,
    val dedupeKey: String
) {
    companion object {
        fun create(
            amount: Double, type: String, account: String, counterparty: String,
            category: String, balance: Double?, isCard: Boolean, sender: String,
            rawBody: String, timestamp: Long
        ): TxnEntity = TxnEntity(
            amount = amount, type = type, account = account, counterparty = counterparty,
            category = category, balance = balance, isCard = isCard, sender = sender,
            rawBody = rawBody, timestamp = timestamp,
            dedupeKey = "$timestamp|$amount|$type|$account|${rawBody.take(24)}"
        )
    }
}
