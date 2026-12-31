package app.budget.parser

enum class Direction { IN, OUT }

/** All amounts are in santim. */
data class Transaction(
    val bank: Bank,
    val direction: Direction,
    /** What the account balance changed by, including any fees. */
    val total: Long,
    /** The part of [total] that was service charge, VAT and similar. */
    val fees: Long,
    val balanceAfter: Long?,
    val reference: String?,
    /** Last digits of the account, when the message shows them. */
    val account: String?,
    val counterparty: String?,
    val pattern: String,
)

sealed interface Reading {
    data class Recognised(val transaction: Transaction) : Reading

    /** Mentions money moving, but in a format we do not know. */
    data object NeedsReview : Reading

    /** One-time codes, adverts and other notices. */
    data object NotATransaction : Reading
}

object MessageReader {
    fun read(bank: Bank, message: String): Reading {
        val body = message.trim()
        if (AIRTIME_GIFT.containsMatchIn(body)) return Reading.NotATransaction
        messagePatterns.forEach { pattern ->
            if (pattern.bank == bank) {
                val match = pattern.regex.find(body)
                val transaction = match?.let { toTransaction(pattern, it, body) }
                if (transaction != null) return Reading.Recognised(transaction)
            }
        }
        val isTransactionLike = AMOUNT.containsMatchIn(body) && MOVEMENT.containsMatchIn(body)
        // Banks also write "never share your OTP" under real transactions, but only those state a balance.
        val isCode = ONE_TIME_CODE.containsMatchIn(body) && !body.contains("balance", ignoreCase = true)
        return if (isTransactionLike && !isCode) {
            Reading.NeedsReview
        } else {
            Reading.NotATransaction
        }
    }

    private fun toTransaction(pattern: MessagePattern, match: MatchResult, body: String): Transaction? {
        fun text(name: String): String? =
            if (name in pattern.groups) match.groups[name]?.value?.trim()?.ifEmpty { null } else null

        fun money(name: String): Long? = text(name)?.let(Money::parseSantim)

        val direction = when (text("type")?.lowercase()) {
            "credited" -> Direction.IN
            "debited" -> Direction.OUT
            else -> pattern.direction
        }

        val stated = money("amount")
        val namesFees = listOf("totalFees", "serviceCharge", "vat").any { it in pattern.groups }
        var fees = when {
            direction == Direction.IN -> 0
            namesFees -> {
                val named = money("totalFees") ?: ((money("serviceCharge") ?: 0) + (money("vat") ?: 0))
                // Without a stated amount, every charge must be found or the rest looks like a payment.
                if (stated == null) maxOf(named, feesIn(body)) else named
            }
            // Many Totals patterns skip over the fees, which would understate what was spent.
            else -> feesIn(body)
        }
        val statedTotal = money("totalAmount")
            ?: TOTAL.find(body)?.groupValues?.get(1)?.let(Money::parseSantim)
        val total = when {
            direction == Direction.IN -> stated ?: return null
            statedTotal != null && statedTotal >= (stated ?: 0) -> {
                // The bank's own total also covers charges the pattern does not name.
                if (stated != null && statedTotal > stated) fees = statedTotal - stated
                fees = minOf(fees, statedTotal)
                statedTotal
            }
            stated == null -> return null
            FEES_INCLUDED.containsMatchIn(body) -> stated
            else -> stated + fees
        }
        if (total <= 0) return null

        val balance = money("balance")
        if ("balance" in pattern.groups && balance == null) return null

        val counterparty = when (direction) {
            Direction.IN -> text("sender") ?: text("source")
            Direction.OUT -> text("receiver") ?: text("merchant") ?: text("service") ?: text("phone")
        }

        return Transaction(
            bank = pattern.bank,
            direction = direction,
            total = total,
            fees = fees,
            balanceAfter = balance,
            reference = (text("reference") ?: LINK_REFERENCE.find(body)?.groupValues?.get(1))?.let(::cleanReference),
            // Telebirr has one wallet per SIM and only sometimes shows its number.
            account = if (pattern.bank == Bank.TELEBIRR) null else text("account")?.let(::lastDigits),
            counterparty = counterparty,
            pattern = pattern.name,
        )
    }

    private fun feesIn(body: String): Long = FEE.findAll(body).sumOf { Money.parseSantim(it.groupValues[1]) ?: 0 }

    /** CBE and BOA receipt links add account digits after the 12-character reference. */
    private fun cleanReference(raw: String): String =
        if (raw.startsWith("FT", ignoreCase = true)) raw.take(12).uppercase() else raw

    private fun lastDigits(masked: String): String? =
        masked.takeLastWhile(Char::isDigit).takeLast(4).ifEmpty { null }

    private val AMOUNT = Regex("""(?:ETB|Birr)[\s-]*\d|\d\s*(?:ETB|Birr)""", RegexOption.IGNORE_CASE)
    private val MOVEMENT = Regex(
        """\b(?:debited|credited|transferr?ed|received|paid|withdraw\w*|recharged|deposited|reversed|sent|payment of|transfer of|(?:debit|credit) transaction|has been made)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val ONE_TIME_CODE = Regex(
        """\bOTP\b|one[\s-]?time\s+(?:password|pin|code)|verification\s+code|security\s+code""",
        RegexOption.IGNORE_CASE,
    )
    private val FEE = Regex(
        """(?:service\s+charge|s\.\s*charge|service\s+fee(?:\s*\([^)]*\))?|VAT(?:\s*\(\d+%\))?(?:\s+on\s+the\s+service\s+fee)?|disaster\s+recovery(?:\s*\(\d+%\))?)\s*(?:of|is|:)?\s*(?:ETB)?\s*(\d[\d,.]*)(?!\s*%)""",
        RegexOption.IGNORE_CASE,
    )

    /** Airtime sent by someone else adds phone credit, not money. */
    private val AIRTIME_GIFT = Regex("""received\s+ETB\s*[\d,.]+\s+airtime""", RegexOption.IGNORE_CASE)
    private val TOTAL = Regex("""total\s+of\s+ETB\s*([\d,.]+)""", RegexOption.IGNORE_CASE)
    private val FEES_INCLUDED = Regex("""including\s+\.?(?:service\s+charge|s\.charge)""", RegexOption.IGNORE_CASE)
    private val LINK_REFERENCE = Regex(
        """(?:[?&]id=|[?&]trx=|/BranchReceipt/|/receipt/+|/rt/|/ft/)([A-Za-z0-9-]+)""",
        RegexOption.IGNORE_CASE,
    )
}
