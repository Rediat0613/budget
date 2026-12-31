package app.budget.parser

/** A transaction with its saved id, its time in milliseconds, and the category the user gave it, if any. */
data class Movement(val id: Long, val transaction: Transaction, val time: Long, val chosen: Category? = null)

enum class SortedBy { YOU, RULE, MATCH, AUTOMATIC, NOTHING }

data class Sorted(val movement: Movement, val category: Category, val by: SortedBy)

/** Decides what each transaction was for. The user's own choices always win. */
object Sorter {
    /** Identifies who was paid, however the name was spaced or masked. */
    fun payeeKey(counterparty: String?): String? =
        counterparty?.replace(MASKED_NUMBER, "")?.trim()?.replace(SPACES, " ")?.lowercase()?.ifEmpty { null }

    /** [rules] maps a [payeeKey] to a category. */
    fun sort(movements: List<Movement>, rules: Map<String, Category>, categories: Categories = Categories()): List<Sorted> {
        val decided = mutableMapOf<Long, Sorted>()
        movements.forEach { movement ->
            fun usable(category: Category?) =
                category?.let(categories::resolve)?.takeIf { it.fits(movement.transaction.direction) }
            val chosen = usable(movement.chosen)
            val rule = usable(payeeKey(movement.transaction.counterparty)?.let(rules::get))
            if (chosen != null) {
                decided[movement.id] = Sorted(movement, chosen, SortedBy.YOU)
            } else if (rule != null) {
                decided[movement.id] = Sorted(movement, rule, SortedBy.RULE)
            }
        }
        val open = movements.filter { it.id !in decided }
        val matched = matchReturned(open).toMutableSet()
        matched += matchOwnTransfers(open.filter { it.id !in matched })
        open.forEach { movement ->
            val guess = guess(movement.transaction)?.let(categories::resolve)
            decided[movement.id] = when {
                movement.id in matched -> Sorted(movement, Category.NOT_SPENDING, SortedBy.MATCH)
                guess != null -> Sorted(movement, guess, SortedBy.AUTOMATIC)
                else -> Sorted(movement, Category.UNSORTED, SortedBy.NOTHING)
            }
        }
        return movements.map { decided.getValue(it.id) }
    }

    /**
     * Money received that is almost an own transfer: the right amount too late, or a slightly
     * different amount at the right time. Counts only, to tune the matching.
     */
    fun nearMisses(sorted: List<Sorted>): Map<String, Int> {
        val sent = sorted.filter { it.category == Category.UNSORTED || it.by == SortedBy.AUTOMATIC && it.category == Category.PEOPLE }.map { it.movement }
        return sorted.filter { it.category == Category.INCOME && it.by == SortedBy.AUTOMATIC }.mapNotNull { item ->
            val received = item.movement
            val others = sent.filter { it.transaction.isOtherAccountThan(received.transaction) }
            fun apart(it: Movement) = Math.abs(it.time - received.time)
            fun difference(it: Movement) = Math.abs(it.transaction.principal - received.transaction.total)
            val late = others.filter { apart(it) <= DAY && difference(it) == 0L }.minByOrNull(::apart)
            val close = others.filter { apart(it) <= HOUR && difference(it) in 1..minOf(SMALL, received.transaction.total / 20) }
                .minByOrNull(::difference)
            when {
                late != null -> "${late.transaction.pattern} -> ${received.transaction.pattern}, same amount within a day"
                close != null -> "${close.transaction.pattern} -> ${received.transaction.pattern}, nearly the same amount"
                else -> null
            }
        }.groupingBy { it }.eachCount()
    }

    /** What was paid without the fees. This is the amount that arrives on the other side. */
    val Transaction.principal: Long get() = total - fees

    /** A payment that came back was not spent. */
    private fun matchReturned(open: List<Movement>): Set<Long> {
        val matched = mutableSetOf<Long>()
        open.filter { it.transaction.direction == Direction.IN && it.transaction.isReversal }.forEach { returned ->
            val payment = open.filter {
                it.id !in matched && it.transaction.direction == Direction.OUT &&
                    it.transaction.bank == returned.transaction.bank &&
                    returned.transaction.total in setOf(it.transaction.principal, it.transaction.total) &&
                    returned.time - it.time in 0..WEEK
            }.maxByOrNull { it.time }
            matched += listOfNotNull(payment, payment?.let { returned }).map { it.id }
        }
        return matched
    }

    /** The same amount leaving one account and reaching another at about the same time. Closest pairs first. */
    private fun matchOwnTransfers(open: List<Movement>): Set<Long> {
        val sent = open.filter { it.transaction.direction == Direction.OUT }.groupBy { it.transaction.principal }
        val matched = mutableSetOf<Long>()
        open.filter { it.transaction.direction == Direction.IN }
            .flatMap { received ->
                sent[received.transaction.total].orEmpty()
                    .filter {
                        val delay = received.time - it.time
                        // A message that names the bank the money came from can be trusted for longer.
                        val longest = if (received.transaction.isFrom(it.transaction.bank)) DAY else HOUR
                        delay in -HOUR..longest && it.transaction.isOtherAccountThan(received.transaction)
                    }
                    .map { it to received }
            }
            .sortedBy { (from, to) -> Math.abs(from.time - to.time) }
            .forEach { (from, to) -> if (from.id !in matched && to.id !in matched) matched += listOf(from.id, to.id) }
        return matched
    }

    private fun Transaction.isOtherAccountThan(other: Transaction): Boolean =
        bank != other.bank || (account != null && other.account != null && account != other.account)

    private fun Transaction.isFrom(other: Bank): Boolean =
        counterparty != null && Regex(other.keywords.joinToString("|", """\b(?:""", """)\b"""), RegexOption.IGNORE_CASE).containsMatchIn(counterparty)

    private val Transaction.isReversal: Boolean get() = pattern.contains("revers", ignoreCase = true)

    private fun guess(transaction: Transaction): Category? {
        if (transaction.direction == Direction.IN) {
            return if (transaction.isReversal) Category.NOT_SPENDING else Category.INCOME
        }
        // Some banks send the charge for a payment as a message of its own.
        if (transaction.principal == 0L) return Category.FEES
        val byName = transaction.counterparty?.let { name -> WORDS.entries.find { it.value.containsMatchIn(name) }?.key }
        return byName ?: when {
            AIRTIME.containsMatchIn(transaction.pattern) -> Category.AIRTIME
            CASH.containsMatchIn(transaction.pattern) -> Category.CASH
            transaction.pattern.contains("Bill Payment") -> Category.BILLS
            transaction.counterparty != null && TO_PERSON.containsMatchIn(transaction.pattern) -> Category.PEOPLE
            else -> null
        }
    }

    private fun words(words: String) = Regex("""\b(?:$words)\b""", RegexOption.IGNORE_CASE)

    private val AIRTIME = Regex("airtime|package", RegexOption.IGNORE_CASE)
    private val CASH = Regex("""\bATM\b|Agent Withdrawal""")
    private val TO_PERSON = Regex("^(?:Telebirr P2P Transfer|CBE Transfer Debit with Name|CBE Account Transfer)")
    private val WORDS = mapOf(
        Category.CASH to words("ATM|cash withdrawal|telebirr agent"),
        Category.EATING_OUT to words("restaurant|cafe|café|coffee|burger|pizza|kitchen|bakery|pastry"),
        Category.GROCERIES to words("supermarket|minimarket|market|mart|grocery|butchery"),
        Category.TRANSPORT to words("taxi|ride|feres|transport|fuel|parking|petroleum|gas station|railway|airlines"),
        Category.HEALTH to words("pharmacy|hospital|clinic|medical|dental|diagnostic"),
        Category.EDUCATION to words("school|college|university|academy|kindergarten"),
        Category.BILLS to words("water|electric|electricity|utility|internet|canal|dstv"),
    )
    private val MASKED_NUMBER = Regex("""\(\s*[\d*+]+\s*\)?\s*$""")
    private val SPACES = Regex("""\s+""")
    private const val HOUR = 60 * 60 * 1000L
    private const val DAY = 24 * HOUR
    private const val WEEK = 7 * DAY
    private const val SMALL = 30_00L
}
