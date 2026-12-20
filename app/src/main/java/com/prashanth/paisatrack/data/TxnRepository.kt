package com.prashanth.paisatrack.data

import android.content.Context

/** Single place that writes transactions. Duplicate SMS are ignored by the unique index. */
class TxnRepository(context: Context) {
    private val dao = AppDatabase.get(context).txnDao()

    fun observeAll() = dao.observeAll()
    suspend fun count() = dao.count()
    suspend fun clear() = dao.clear()

    /** Returns true if a new row was actually inserted (false = duplicate). */
    suspend fun add(txn: TxnEntity): Boolean = dao.insert(txn) > 0L

    suspend fun addAll(txns: List<TxnEntity>) = dao.insertAll(txns)
}
