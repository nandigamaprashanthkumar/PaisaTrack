package com.prashanth.paisatrack.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.prashanth.paisatrack.data.TxnRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Fires the instant an SMS arrives — even if the app is closed. Multipart messages
 * from the same sender are stitched together, parsed, and stored immediately, so the
 * dashboard reflects the transaction within a second of the bank's alert.
 */
class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        if (messages.isEmpty()) return

        val sender = messages.first().originatingAddress ?: "Unknown"
        val body = messages.joinToString("") { it.messageBody ?: "" }
        val ts = System.currentTimeMillis()

        val entity = SmsParser.toEntity(body, sender, ts) ?: return

        val repo = TxnRepository(context.applicationContext)
        // goAsync keeps the receiver alive long enough for the DB write.
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                repo.add(entity)
            } finally {
                pending.finish()
            }
        }
    }
}
