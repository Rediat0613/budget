package app.budget.parser

class BankReport(
    val bank: Bank,
    val ledger: Ledger,
    val notUnderstood: List<String>,
    val other: List<String>,
    val senders: Collection<String> = emptyList(),
    val similarSenders: Collection<String> = emptyList(),
)

/**
 * A summary that is safe to share: counts, message outlines and fee-sized differences, never names,
 * transaction amounts, balances or links.
 */
object Report {
    fun write(version: String, banks: List<BankReport>): String = buildString {
        appendLine("Budget $version report")
        banks.forEach { report ->
            val ledger = report.ledger
            appendLine()
            appendLine("== ${report.bank.name}")
            appendLine("sender: ${report.senders.joinToString()}")
            if (report.similarSenders.isNotEmpty()) {
                appendLine("similar senders not used: ${report.similarSenders.joinToString()}")
            }
            appendLine(
                "read ${ledger.entries.size}, repeats ${ledger.repeats}, " +
                    "not understood ${report.notUnderstood.size}, other ${report.other.size}",
            )
            appendLine(
                "balance adds up ${ledger.matched} of ${ledger.checked}, " +
                    "and ${ledger.adjusted} more after small unstated charges",
            )
            ledger.mismatches.entries.sortedByDescending { it.value }.forEach { (reason, count) ->
                appendLine("  $count ${reason.label}")
            }
            ledger.patterns.entries.sortedByDescending { it.value.read }.forEach { (name, result) ->
                appendLine("- $name: ${result.read} read, ${result.matched} of ${result.checked} add up")
            }
            if (ledger.periods.isNotEmpty()) {
                appendLine(
                    "by year: " + ledger.periods.entries.sortedBy { it.key }
                        .joinToString { (year, result) -> "$year ${result.matched} of ${result.checked}" },
                )
            }
            ledger.clues.forEach { (name, counts) ->
                appendLine("clues for $name:")
                counts.entries.sortedByDescending { it.value }.take(MAX_CLUES).forEach { (clue, count) ->
                    appendLine("  ${count}x $clue")
                }
            }
            appendOutlines("not understood", report.notUnderstood)
            if (ledger.entries.isEmpty()) {
                appendOutlines("other", report.other, most = 30)
            } else {
                // Only messages that mention an amount could be a transaction in disguise.
                appendOutlines("other with an amount", report.other.filter(AMOUNT::containsMatchIn))
            }
        }
    }

    private fun StringBuilder.appendOutlines(title: String, messages: List<String>, most: Int = 12) {
        if (messages.isEmpty()) return
        val outlines = messages.groupingBy(Redactor::outline).eachCount().entries.sortedByDescending { it.value }
        appendLine("$title, ${outlines.size} layouts:")
        outlines.take(most).forEach { (outline, count) -> appendLine("  ${count}x ${outline.take(MAX_LENGTH)}") }
    }

    private val AMOUNT = Regex("""(?:ETB|Birr)\s*\d|\d\s*(?:ETB|Birr)""", RegexOption.IGNORE_CASE)
    private const val MAX_CLUES = 6
    private const val MAX_LENGTH = 500
}
