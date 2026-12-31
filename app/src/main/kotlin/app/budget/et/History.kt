package app.budget.et

import app.budget.parser.Bank
import app.budget.parser.BankReport
import app.budget.parser.Ledger
import app.budget.parser.Reading
import app.budget.parser.Report
import app.budget.parser.Senders
import app.budget.parser.Transaction
import java.time.Instant
import java.time.ZoneId

data class DatedTransaction(
    val id: Long,
    val transaction: Transaction,
    val receivedAt: Long,
    val unstatedFees: Long,
)

/** One bank's saved messages, with repeats removed and balances checked. */
class BankHistory(
    val ledger: Ledger,
    /** Newest first, without repeats. */
    val transactions: List<DatedTransaction>,
    val needsReview: List<StoredMessage>,
    /** Codes and adverts, straight from the inbox. They are never saved. */
    val other: List<BankMessage>,
) {
    companion object {
        fun build(saved: List<StoredMessage>, others: List<BankMessage>): Map<Bank, BankHistory> {
            val savedByBank = saved.groupBy { it.bank }
            val othersByBank = others.groupBy { it.bank }
            return (savedByBank.keys + othersByBank.keys).associateWith { bank ->
                val oldestFirst = savedByBank[bank].orEmpty()
                val ledger = Ledger.build(oldestFirst.map { it.reading }) { yearOf(oldestFirst[it].receivedAt) }
                BankHistory(
                    ledger = ledger,
                    transactions = ledger.entries.asReversed().map {
                        val message = oldestFirst[it.index]
                        DatedTransaction(message.id, it.transaction, message.receivedAt, it.unstatedFees)
                    },
                    needsReview = oldestFirst.filter { it.reading == Reading.NeedsReview }.asReversed(),
                    other = othersByBank[bank].orEmpty(),
                )
            }
        }

        private fun yearOf(time: Long): String =
            Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).year.toString()
    }
}

fun Map<Bank, BankHistory>.report(
    version: String,
    senders: Map<Bank, Set<String>>,
    inbox: List<InboxSender>,
): String =
    Report.write(
        version,
        entries.sortedBy { it.key }.map { (bank, history) ->
            BankReport(
                bank = bank,
                ledger = history.ledger,
                notUnderstood = history.needsReview.mapNotNull { it.body },
                other = history.other.map { it.body },
                senders = senders[bank].orEmpty(),
                similarSenders = Senders.similar(bank, senders, inbox.map { it.name }),
            )
        },
    )
