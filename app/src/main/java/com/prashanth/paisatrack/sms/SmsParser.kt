package com.prashanth.paisatrack.sms

import com.prashanth.paisatrack.data.TxnEntity
import java.util.Locale

/**
 * Parses Indian bank / UPI / credit-card transaction SMS into structured transactions.
 *
 * It is deliberately forgiving: banks phrase things differently, so we rely on
 * amount + direction keywords + an account hint rather than any single template.
 * If a message has no amount or no clear debit/credit direction, it is ignored
 * (returns null) so that OTPs, promos and balance-only alerts don't create noise.
 */
object SmsParser {

    // ---- Amount, e.g. Rs.1,234.56 / INR 2000 / ₹ 499.00 ----
    // The comma-grouped form requires at least one comma; otherwise a plain run of
    // digits is taken whole (so "Rs 1200.00" is 1200, not 120).
    private val amountRegex = Regex(
        """(?:rs|inr|₹)\.?\s*([0-9]{1,3}(?:,[0-9]{2,3})+(?:\.[0-9]{1,2})?|[0-9]+(?:\.[0-9]{1,2})?)""",
        RegexOption.IGNORE_CASE
    )

    // ---- Direction keywords ----
    private val debitWords = listOf(
        "debited", "debit", "spent", "withdrawn", "paid", "sent", "purchase",
        "deducted", "transferred to", "payment of", "charged", "used for"
    )
    private val creditWords = listOf(
        "credited", "credit", "received", "deposited", "added", "refund",
        "reversed", "cashback"
    )

    // ---- Account / card hint: a/c XX1234, Acct ...4321, Card ending 1234 ----
    private val acctRegex = Regex(
        """(?:a/?c|acct|account|card|vpa)\D{0,12}?([x\*]{0,6}\s?\d{3,6})""",
        RegexOption.IGNORE_CASE
    )
    private val endingRegex = Regex(
        """ending\s*(?:with|in)?\s*(\d{3,6})""",
        RegexOption.IGNORE_CASE
    )

    // ---- Available balance ----
    private val balRegex = Regex(
        """(?:avl\.?\s*bal|available\s*bal(?:ance)?|bal(?:ance)?\s*(?:is|:))\D{0,6}(?:rs|inr|₹)?\.?\s*([0-9,]+(?:\.[0-9]{1,2})?)""",
        RegexOption.IGNORE_CASE
    )

    // ---- Counterparty ----
    private val vpaRegex = Regex("""(?:to|from|vpa)\s*[:]?\s*([a-z0-9._-]+@[a-z]+)""", RegexOption.IGNORE_CASE)
    private val atMerchantRegex = Regex("""\bat\s+([A-Za-z0-9&.\-']+(?:\s+[A-Za-z0-9&.\-']+){0,3})""")
    private val toNameRegex = Regex("""\bto\s+([A-Z][A-Za-z0-9&.\-']+(?:\s+[A-Za-z0-9&.\-']+){0,3})""")
    private val fromNameRegex = Regex("""\bfrom\s+([A-Z][A-Za-z0-9&.\-']+(?:\s+[A-Za-z0-9&.\-']+){0,3})""")

    // Trailing noise that should not be part of a merchant/payee label.
    private val noiseRegex = Regex("""\s+(?:on|dated|ref|via|upi|avbl|avl|txn|info|a/c|a/?c)\b.*""", RegexOption.IGNORE_CASE)
    private val beforeNumberRegex = Regex("""\s+\d.*""")

    // ---- Category rules: keyword -> category ----
    private val categoryRules: List<Pair<Regex, String>> = listOf(
        Regex("""zomato|swiggy|dominos|mcdonald|kfc|restaurant|cafe|hotel|eatery|dineout""", RegexOption.IGNORE_CASE) to "Food & Dining",
        Regex("""amazon|flipkart|myntra|ajio|meesho|nykaa|shopping|mall|store|retail""", RegexOption.IGNORE_CASE) to "Shopping",
        Regex("""uber|ola|rapido|irctc|redbus|metro|fuel|petrol|hpcl|iocl|bpcl|diesel""", RegexOption.IGNORE_CASE) to "Transport & Fuel",
        Regex("""electricity|water|gas|broadband|airtel|jio|vi |vodafone|recharge|dth|bill|bescom""", RegexOption.IGNORE_CASE) to "Bills & Utilities",
        Regex("""netflix|prime|hotstar|spotify|youtube|subscription""", RegexOption.IGNORE_CASE) to "Subscriptions",
        Regex("""atm|cash withdrawal|cash wdl""", RegexOption.IGNORE_CASE) to "Cash / ATM",
        Regex("""salary|stipend|payroll""", RegexOption.IGNORE_CASE) to "Income / Salary",
        Regex("""hospital|pharmacy|medical|apollo|clinic|diagnostic""", RegexOption.IGNORE_CASE) to "Health",
        Regex("""loan|emi|bajaj|finserv|credit card|cc bill|minimum due""", RegexOption.IGNORE_CASE) to "Loans & EMI",
        Regex("""mutual fund|sip|zerodha|groww|upstox|invest|nps|insurance|lic|policy""", RegexOption.IGNORE_CASE) to "Investments"
    )

    private val cardWords = Regex("""credit card|debit card|card ending|card no|card xx""", RegexOption.IGNORE_CASE)

    data class Parsed(
        val amount: Double,
        val type: String,          // "DEBIT" or "CREDIT"
        val account: String,       // e.g. "XX1234" or "Unknown"
        val counterparty: String,
        val category: String,
        val balance: Double?,      // available balance if reported
        val isCard: Boolean
    )

    fun parse(body: String): Parsed? {
        if (body.isBlank()) return null
        val lower = body.lowercase(Locale.ROOT)

        // Skip obvious non-transactions
        if (lower.contains("otp") || lower.contains("one time password") ||
            lower.contains("request") && lower.contains("collect")
        ) return null

        val amountMatch = amountRegex.find(body) ?: return null
        val amount = amountMatch.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
        if (amount <= 0.0) return null

        val isDebit = debitWords.any { lower.contains(it) }
        val isCredit = creditWords.any { lower.contains(it) }
        val type = when {
            isDebit && !isCredit -> "DEBIT"
            isCredit && !isDebit -> "CREDIT"
            isDebit && isCredit -> if (lower.indexOfFirst(debitWords) <= lower.indexOfFirst(creditWords)) "DEBIT" else "CREDIT"
            else -> return null   // no direction -> not a transaction
        }

        val account = extractAccount(body)
        val balance = balRegex.find(body)?.groupValues?.get(1)?.replace(",", "")?.toDoubleOrNull()
        val counterparty = extractCounterparty(body)
        val isCard = cardWords.containsMatchIn(body)
        val category = categorize(body, type)

        return Parsed(amount, type, account, counterparty, category, balance, isCard)
    }

    /** Convenience: parse and build a storable entity. Returns null if not a transaction. */
    fun toEntity(body: String, sender: String, timestamp: Long): TxnEntity? {
        val p = parse(body) ?: return null
        return TxnEntity.create(
            amount = p.amount,
            type = p.type,
            account = p.account,
            counterparty = p.counterparty,
            category = p.category,
            balance = p.balance,
            isCard = p.isCard,
            sender = sender,
            rawBody = body,
            timestamp = timestamp
        )
    }

    private fun extractAccount(body: String): String {
        endingRegex.find(body)?.let { return "XX" + it.groupValues[1].takeLast(4) }
        acctRegex.find(body)?.let {
            val digits = it.groupValues[1].filter { c -> c.isDigit() }
            if (digits.length >= 3) return "XX" + digits.takeLast(4)
        }
        return "Unknown"
    }

    private fun extractCounterparty(body: String): String {
        vpaRegex.find(body)?.let { return it.groupValues[1].trim() }
        atMerchantRegex.find(body)?.let { return clean(it.groupValues[1]) }
        toNameRegex.find(body)?.let { return clean(it.groupValues[1]) }
        fromNameRegex.find(body)?.let { return clean(it.groupValues[1]) }
        return "—"
    }

    private fun clean(raw: String): String {
        var s = raw.replace(noiseRegex, "")
        s = s.replace(beforeNumberRegex, "")
        return s.trim().trim('.', ' ').ifBlank { "—" }
    }

    private fun categorize(body: String, type: String): String {
        for ((rx, cat) in categoryRules) if (rx.containsMatchIn(body)) return cat
        return if (type == "CREDIT") "Other Income" else "Uncategorised"
    }

    private fun String.indexOfFirst(words: List<String>): Int {
        var best = Int.MAX_VALUE
        for (w in words) {
            val i = indexOf(w)
            if (i in 0 until best) best = i
        }
        return best
    }
}
