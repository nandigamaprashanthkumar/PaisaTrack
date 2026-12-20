package com.prashanth.paisatrack.sms

import android.content.Context
import android.provider.Telephony
import com.prashanth.paisatrack.data.TxnEntity
import com.prashanth.paisatrack.data.TxnRepository

/**
 * One-time backfill: reads the existing SMS inbox and imports every message that
 * parses as a transaction, so the dashboard starts full instead of empty.
 * Safe to run repeatedly — the unique index drops duplicates.
 */
object InboxImporter {

    data class Result(val scanned: Int, val parsed: Int)

    suspend fun importAll(context: Context): Result {
        val repo = TxnRepository(context.applicationContext)
        val resolver = context.contentResolver
        val projection = arrayOf(
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE
        )
        var scanned = 0
        val parsed = ArrayList<TxnEntity>()
        try {
            resolver.query(
                Telephony.Sms.Inbox.CONTENT_URI, projection, null, null,
                Telephony.Sms.DATE + " DESC"
            )?.use { c ->
                val iAddr = c.getColumnIndex(Telephony.Sms.ADDRESS)
                val iBody = c.getColumnIndex(Telephony.Sms.BODY)
                val iDate = c.getColumnIndex(Telephony.Sms.DATE)
                while (c.moveToNext()) {
                    scanned++
                    val addr = if (iAddr >= 0) c.getString(iAddr) ?: "Unknown" else "Unknown"
                    val body = if (iBody >= 0) c.getString(iBody) ?: "" else ""
                    val date = if (iDate >= 0) c.getLong(iDate) else System.currentTimeMillis()
                    try {
                        SmsParser.toEntity(body, addr, date)?.let { parsed.add(it) }
                    } catch (_: Exception) {
                        // A single malformed message must never break the whole import.
                    }
                }
            }
            if (parsed.isNotEmpty()) repo.addAll(parsed)
        } catch (_: Exception) {
            // Reading the inbox can fail on some OEM ROMs; fail soft instead of crashing.
        }
        return Result(scanned, parsed.size)
    }
}
