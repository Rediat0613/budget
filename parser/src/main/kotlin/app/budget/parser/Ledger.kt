package app.budget.parser

/** Why a stated balance does not follow from the one before it. */
enum class Mismatch(val label: String) {
    AFTER_UNREAD("after a message that was not understood"),
    OUT_OF_ORDER("messages arrived out of order"),
    LOWER("balance lower than expected"),
    HIGHER("balance higher than expected"),
}

data class PatternResult(val read: Int, val checked: Int, val matched: Int)

/** Of [checked] messages in a period, [matched] state a balance that follows from the one before. */
data class PeriodResult(val checked: Int, val matched: Int)

/**
 * One bank's messages with repeats removed and balances followed.
 *
 * Banks sometimes send several messages at once, such as a payment and its charge, that all state
 * the balance after the last of them. So messages stating the same balance in a row are checked as
 * a group: the previous balance plus all their changes should give the stated one.
 */
class Ledger private constructor(
    /** Oldest first. */
    val entries: List<Entry>,
    val repeats: Int,
    val mismatches: Map<Mismatch, Int>,
    val patterns: Map<String, PatternResult>,
    val periods: Map<String, PeriodResult>,
    /** What the unexplained differences have in common, by pattern name. */
    val clues: Map<String, Map<String, Int>>,
    /** Messages whose balance follows once a small charge they did not mention is added. */
    val adjusted: Int,
) {
    /** [index] is the message's place in the original list. */
    data class Entry(
        val index: Int,
        /** Includes [unstatedFees], which the message left out but the balance shows. */
        val transaction: Transaction,
        val unstatedFees: Long,
    )

    val checked: Int get() = patterns.values.sumOf { it.checked }
    val matched: Int get() = patterns.values.sumOf { it.matched }

    private class Item(val index: Int, val transaction: Transaction, val unreadBefore: Int)

    private class Group(val items: MutableList<Item> = mutableListOf(), var balance: Long? = null)

    /** Which messages of a group really count, and what is left unexplained if they do. */
    private class Choice(val items: List<Item>, val gap: Long?)

    private class Builder(private val period: (Int) -> String) {
        val entries = mutableListOf<Entry>()
        val mismatches = mutableMapOf<Mismatch, Int>()
        val patterns = mutableMapOf<String, PatternResult>()
        val periods = mutableMapOf<String, PeriodResult>()
        val clues = mutableMapOf<String, MutableMap<String, Int>>()
        var repeats = 0
        var adjusted = 0

        private class Unexplained(val group: Int, val pattern: String, val clue: String)

        fun addAccount(items: List<Item>) {
            var earlier: Long? = null
            var previous: Long? = null
            var unreadSeen = 0
            var last: Transaction? = null
            val gaps = mutableListOf<Long>()
            val unexplained = mutableListOf<Unexplained>()
            group(items).forEach { group ->
                val allRead = group.items.last().unreadBefore == unreadSeen
                val choice = choose(group, previous, allRead)
                val gap = choice.gap
                gaps += gap ?: 0
                repeats += group.items.size - choice.items.size

                val payment = choice.items.filter { it.transaction.direction == Direction.OUT }
                    .maxByOrNull { it.transaction.total }
                val unstated = if (gap != null && allRead && isUnstatedCharge(gap, choice.items)) -gap else 0
                if (unstated > 0) adjusted += choice.items.size

                choice.items.forEach { item ->
                    val extra = if (item === payment) unstated else 0
                    val transaction = item.transaction
                    entries += Entry(
                        item.index,
                        transaction.copy(total = transaction.total + extra, fees = transaction.fees + extra),
                        extra,
                    )
                    count(item, gap)
                }
                if (gap != null && gap != 0L && unstated == 0L) {
                    val change = choice.items.sumOf { it.transaction.change }
                    val reason = when {
                        !allRead -> Mismatch.AFTER_UNREAD
                        earlier?.plus(change) == group.balance -> Mismatch.OUT_OF_ORDER
                        gap < 0 -> Mismatch.LOWER
                        else -> Mismatch.HIGHER
                    }
                    mismatches.merge(reason, 1, Int::plus)
                    if (reason == Mismatch.LOWER || reason == Mismatch.HIGHER) {
                        val pattern = choice.items.joinToString(" + ") { it.transaction.pattern }
                        unexplained += Unexplained(gaps.lastIndex, pattern, clue(gap, choice.items, last))
                    }
                }
                if (group.balance != null) {
                    earlier = previous
                    previous = group.balance
                    unreadSeen = group.items.last().unreadBefore
                }
                last = choice.items.last().transaction
            }
            unexplained.forEach {
                val clue = if (Math.abs(gaps[it.group]) > FEE_SIZED && evensOut(gaps, it.group)) "${it.clue}, evened out nearby" else it.clue
                clues.getOrPut(it.pattern) { mutableMapOf() }.merge(clue, 1, Int::plus)
            }
        }

        /** Messages in the wrong order give differences that cancel. A missing message does not. */
        private fun evensOut(gaps: List<Long>, at: Int): Boolean =
            (2..NEARBY).any { size ->
                (at - size + 1..at).any { start ->
                    start >= 0 && start + size <= gaps.size &&
                        Math.abs(gaps.subList(start, start + size).sum()) <= MOST_UNSTATED
                }
            }

        /** Each payment in the group may have had its own charge. */
        private fun isUnstatedCharge(gap: Long, items: List<Item>): Boolean =
            -gap in 1..MOST_UNSTATED * items.count { it.transaction.direction == Direction.OUT }

        /** Messages that state no balance belong with the next one that does. */
        private fun group(items: List<Item>): List<Group> {
            val groups = mutableListOf<Group>()
            items.forEach { item ->
                val stated = item.transaction.balanceAfter
                val group = groups.lastOrNull()?.takeIf { it.balance == null || it.balance == stated }
                    ?: Group().also(groups::add)
                group.items += item
                if (stated != null) group.balance = stated
            }
            return groups
        }

        private fun choose(group: Group, previous: Long?, allRead: Boolean): Choice {
            val items = group.items
            val balance = group.balance
            val withoutRepeats = items.filterIndexed { index, item ->
                items.subList(0, index).none { it.transaction.sameAmountAs(item.transaction) }
            }
            if (balance == null) return Choice(items, null)
            if (previous == null) return Choice(withoutRepeats, null)

            fun gapOf(chosen: List<Item>) = balance - previous - chosen.sumOf { it.transaction.change }
            // Every message counts if that explains the balance. If not, some are repeats.
            val options = if (items.size <= MOST_COMPARED) subsets(items) else listOf(items, withoutRepeats)
            val choices = options.map { Choice(it, gapOf(it)) }
            return choices.firstOrNull { it.gap == 0L }
                ?: choices.firstOrNull { choice ->
                    allRead && isUnstatedCharge(choice.gap!!, choice.items)
                }
                ?: Choice(withoutRepeats, gapOf(withoutRepeats))
        }

        /** Largest first, without the empty one. */
        private fun subsets(items: List<Item>): List<List<Item>> =
            (1 until (1 shl items.size))
                .map { bits -> items.filterIndexed { index, _ -> bits and (1 shl index) != 0 } }
                .sortedByDescending { it.size }

        private fun count(item: Item, gap: Long?) {
            val isChecked = if (gap != null) 1 else 0
            val isMatched = if (gap == 0L) 1 else 0
            val pattern = patterns[item.transaction.pattern] ?: PatternResult(0, 0, 0)
            patterns[item.transaction.pattern] =
                PatternResult(pattern.read + 1, pattern.checked + isChecked, pattern.matched + isMatched)
            if (gap != null) {
                val name = period(item.index)
                val soFar = periods[name] ?: PeriodResult(0, 0)
                periods[name] = PeriodResult(soFar.checked + 1, soFar.matched + isMatched)
            }
        }

        /** Describes a difference by what it equals. Only fee-sized amounts are spelled out. */
        private fun clue(gap: Long, items: List<Item>, before: Transaction?): String {
            val size = Math.abs(gap)
            val side = if (gap < 0) "lower" else "higher"
            val change = items.sumOf { it.transaction.change }
            return when {
                gap == -2 * change -> "direction looks reversed"
                gap == -change -> "balance did not move"
                before != null && size == before.total -> "$side by the previous amount"
                size <= FEE_SIZED -> "$side by ${Money.format(size)}"
                else -> "$side by something else"
            }
        }
    }

    companion object {
        /** [period] names the time each message belongs to, such as its year. */
        fun build(oldestFirst: List<Reading>, period: (Int) -> String = { "all" }): Ledger {
            val onlyAccount = oldestFirst.mapNotNull { (it as? Reading.Recognised)?.transaction?.account }
                .distinct().singleOrNull()
            val accounts = linkedMapOf<String?, MutableList<Item>>()
            val byReference = mutableMapOf<Pair<String, Direction>, Transaction>()
            val builder = Builder(period)
            var unread = 0

            oldestFirst.forEachIndexed { index, reading ->
                if (reading == Reading.NeedsReview) unread++
                val transaction = (reading as? Reading.Recognised)?.transaction ?: return@forEachIndexed
                val first = transaction.reference?.let { byReference.putIfAbsent(it to transaction.direction, transaction) }
                if (first != null && transaction.sameAmountAs(first)) {
                    builder.repeats++
                } else {
                    accounts.getOrPut(transaction.account ?: onlyAccount) { mutableListOf() } +=
                        Item(index, transaction, unread)
                }
            }
            accounts.values.forEach(builder::addAccount)
            return Ledger(
                builder.entries.sortedBy { it.index }, builder.repeats, builder.mismatches,
                builder.patterns, builder.periods, builder.clues, builder.adjusted,
            )
        }

        private val Transaction.change: Long get() = if (direction == Direction.IN) total else -total

        /** Two messages about one payment may differ only in whether they include the fee. */
        private fun Transaction.sameAmountAs(other: Transaction): Boolean =
            direction == other.direction &&
                (total == other.total || total - fees == other.total || total == other.total - other.fees)

        private const val FEE_SIZED = 30_00L
        private const val MOST_COMPARED = 6

        /**
         * Banks often take small charges their messages do not mention, such as CBE's 5% disaster
         * recovery fee. A payment that lowered the balance too far by up to this much is taken to
         * include one.
         */
        private const val MOST_UNSTATED = 15_00L
        private const val NEARBY = 5
    }
}
