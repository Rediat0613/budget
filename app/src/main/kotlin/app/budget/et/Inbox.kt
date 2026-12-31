package app.budget.et

import android.content.Context
import android.provider.Telephony.Sms
import app.budget.parser.Bank
import app.budget.parser.Senders

data class InboxSender(val name: String, val count: Int, val lastReceivedAt: Long)

data class BankMessage(
    val bank: Bank,
    val sender: String,
    val body: String,
    val receivedAt: Long,
    val fromInbox: Boolean = true,
)

object Inbox {
    /** Asks Android for senders and dates only, never message text. */
    fun businessSenders(context: Context): List<InboxSender> {
        val bySender = mutableMapOf<String, InboxSender>()
        context.contentResolver.query(
            Sms.Inbox.CONTENT_URI, arrayOf(Sms.ADDRESS, Sms.DATE), null, null, null,
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val name = cursor.getString(0)?.trim().orEmpty()
                if (name.isEmpty() || Senders.looksLikePerson(name)) continue
                val date = cursor.getLong(1)
                val key = Senders.key(name)
                val seen = bySender[key]
                bySender[key] = InboxSender(
                    seen?.name ?: name, (seen?.count ?: 0) + 1, maxOf(seen?.lastReceivedAt ?: 0, date),
                )
            }
        }
        return bySender.values.sortedByDescending { it.count }
    }

    /** Android filters by sender, so the text of any other message never reaches this app. */
    fun bankMessages(context: Context, senders: Map<Bank, Set<String>>): List<BankMessage> {
        val spellings = allAddresses(context).groupBy { Senders.bankFor(it, senders) }
        return Bank.entries.flatMap { bank ->
            // The query needs each address exactly as stored, including odd case and spaces.
            val names = spellings[bank].orEmpty()
            if (names.isEmpty()) return@flatMap emptyList()
            val messages = mutableListOf<BankMessage>()
            context.contentResolver.query(
                Sms.Inbox.CONTENT_URI,
                arrayOf(Sms.BODY, Sms.DATE, Sms.ADDRESS),
                "${Sms.ADDRESS} IN (${names.joinToString { "?" }})",
                names.toTypedArray(),
                "${Sms.DATE} ASC, ${Sms._ID} ASC",
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    messages += BankMessage(
                        bank, cursor.getString(2), cursor.getString(0).orEmpty(), cursor.getLong(1),
                    )
                }
            }
            messages
        }
    }

    private fun allAddresses(context: Context): Set<String> {
        val addresses = mutableSetOf<String>()
        context.contentResolver.query(
            Sms.Inbox.CONTENT_URI, arrayOf(Sms.ADDRESS), null, null, null,
        )?.use { cursor ->
            while (cursor.moveToNext()) cursor.getString(0)?.let(addresses::add)
        }
        return addresses
    }
}
