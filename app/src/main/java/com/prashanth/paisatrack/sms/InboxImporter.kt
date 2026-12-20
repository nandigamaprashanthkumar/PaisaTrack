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

    suspend fun importAll(context: Context): Int {
        val repo = TxnRepository(context.applicationContext)
        val resolver = context.contentResolver
        val projection = arrayOf(
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE
        )
        val parsed = ArrayList<TxnEntity>()
        resolver.query(
            Telephony.Sms.Inbox.CONTENT_URI, projection, null, null,
            Telephony.Sms.DATE + " DESC"
        )?.use { c ->
            val iAddr = c.getColumnIndex(Telephony.Sms.ADDRESS)
            val iBody = c.getColumnIndex(Telephony.Sms.BODY)
            val iDate = c.getColumnIndex(Telephony.Sms.DATE)
            while (c.moveToNext()) {
                val addr = if (iAddr >= 0) c.getString(iAddr) ?: "Unknown" else "Unknown"
                val body = if (iBody >= 0) c.getString(iBody) ?: "" else ""
                val date = if (iDate >= 0) c.getLong(iDate) else System.currentTimeMillis()
                SmsParser.toEntity(body, addr, date)?.let { parsed.add(it) }
            }
        }
        repo.addAll(parsed)
        return parsed.size
    }
}
