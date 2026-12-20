package com.prashanth.paisatrack.vm

import com.prashanth.paisatrack.data.TxnEntity
import java.util.Calendar
import kotlin.math.abs

data class AccountSummary(
    val account: String,
    val inflow: Double,
    val outflow: Double,
    val latestBalance: Double?,
    val txnCount: Int
) {
    val net: Double get() = inflow - outflow
}

data class CategorySummary(val category: String, val total: Double, val count: Int)

data class DayPoint(val label: String, val inflow: Double, val outflow: Double)

data class DashboardState(
    val totalInflow: Double = 0.0,
    val totalOutflow: Double = 0.0,
    val transferTotal: Double = 0.0,
    val accounts: List<AccountSummary> = emptyList(),
    val categories: List<CategorySummary> = emptyList(),
    val trend: List<DayPoint> = emptyList(),
    val transferIds: Set<Long> = emptySet(),
    val txnCount: Int = 0
) {
    val netFlow: Double get() = totalInflow - totalOutflow
}

/** Pure function: full transaction list -> everything the dashboard shows. */
object Aggregator {

    private const val WINDOW_MS = 6 * 60 * 1000L

    fun build(txns: List<TxnEntity>): DashboardState {
        if (txns.isEmpty()) return DashboardState()

        // 1) Flag internal transfers: opposite direction, same amount, different
        //    account, close in time. Both legs are excluded from real income/expense.
        val transferIds = findTransfers(txns)

        val real = txns.filter { it.id !in transferIds }

        var inflow = 0.0
        var outflow = 0.0
        var transferTotal = 0.0

        txns.forEach { t ->
            if (t.id in transferIds) {
                if (t.type == "DEBIT") transferTotal += t.amount
            } else if (t.type == "CREDIT") inflow += t.amount
            else outflow += t.amount
        }

        // 2) Per-account summary (real flows only; keep latest reported balance)
        val accounts = real.groupBy { it.account }.map { (acct, list) ->
            val inf = list.filter { it.type == "CREDIT" }.sumOf { it.amount }
            val outf = list.filter { it.type == "DEBIT" }.sumOf { it.amount }
            val latestBal = list.maxByOrNull { it.timestamp }?.balance
                ?: list.firstOrNull { it.balance != null }?.balance
            AccountSummary(acct, inf, outf, latestBal, list.size)
        }.sortedByDescending { abs(it.net) }

        // 3) Spending by category (debits only, excluding transfers)
        val categories = real.filter { it.type == "DEBIT" }
            .groupBy { it.category }
            .map { (cat, list) -> CategorySummary(cat, list.sumOf { it.amount }, list.size) }
            .sortedByDescending { it.total }

        // 4) 14-day trend
        val trend = buildTrend(real, 14)

        return DashboardState(
            totalInflow = inflow,
            totalOutflow = outflow,
            transferTotal = transferTotal,
            accounts = accounts,
            categories = categories,
            trend = trend,
            transferIds = transferIds,
            txnCount = txns.size
        )
    }

    private fun findTransfers(txns: List<TxnEntity>): Set<Long> {
        val ids = HashSet<Long>()
        val sorted = txns.sortedBy { it.timestamp }
        for (i in sorted.indices) {
            val a = sorted[i]
            if (a.id in ids || a.account == "Unknown") continue
            for (j in i + 1 until sorted.size) {
                val b = sorted[j]
                if (b.timestamp - a.timestamp > WINDOW_MS) break
                if (b.id in ids || b.account == "Unknown") continue
                if (a.type != b.type && a.account != b.account &&
                    abs(a.amount - b.amount) < 0.01
                ) {
                    ids.add(a.id); ids.add(b.id); break
                }
            }
        }
        return ids
    }

    private fun buildTrend(txns: List<TxnEntity>, days: Int): List<DayPoint> {
        val cal = Calendar.getInstance()
        val dayMs = 24 * 60 * 60 * 1000L
        cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
        val todayStart = cal.timeInMillis
        val labels = arrayOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
        val points = ArrayList<DayPoint>()
        for (d in days - 1 downTo 0) {
            val start = todayStart - d * dayMs
            val end = start + dayMs
            val slice = txns.filter { it.timestamp in start until end }
            val c = Calendar.getInstance().apply { timeInMillis = start }
            val lbl = labels[c.get(Calendar.DAY_OF_WEEK) - 1]
            points.add(
                DayPoint(
                    lbl,
                    slice.filter { it.type == "CREDIT" }.sumOf { it.amount },
                    slice.filter { it.type == "DEBIT" }.sumOf { it.amount }
                )
            )
        }
        return points
    }
}
