package app.budget.et

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.provider.Telephony
import android.util.Log
import app.budget.parser.Senders
import kotlin.concurrent.thread

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        // A long SMS arrives in several parts that share one sender.
        val parts = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        val sender = parts.firstOrNull()?.originatingAddress ?: return

        val store = Store(context)
        val bank = Senders.bankFor(sender, store.senders) ?: return
        val state = when {
            MainActivity.openedInThisProcess -> AppState.OPEN
            context.bootCount() != store.bootCountAtLastOpen -> AppState.CLOSED_SINCE_RESTART
            else -> AppState.CLOSED
        }
        val now = System.currentTimeMillis()
        store.addDetection(Detection(bank, sender, now, state))

        val body = parts.joinToString("") { it.messageBody.orEmpty() }
        val result = goAsync()
        thread {
            try {
                MessageDatabase.get(context).save(listOf(BankMessage(bank, sender, body, now, fromInbox = false)))
            } catch (e: Exception) {
                // Not lost: the message is still in the inbox, which is read when the app opens.
                Log.w("Budget", "Could not save a message as it arrived: ${e.javaClass.simpleName}")
            } finally {
                result.finish()
            }
        }
    }
}

fun Context.bootCount(): Int = Settings.Global.getInt(contentResolver, Settings.Global.BOOT_COUNT, 0)
